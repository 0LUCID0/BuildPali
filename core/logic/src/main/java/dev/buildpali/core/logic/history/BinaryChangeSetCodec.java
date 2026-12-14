package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.EntityData;
import dev.buildpali.api.world.Vector3f;
import dev.buildpali.api.world.impl.SimpleBlock;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

/**
 * Atomic, zlib-compressed binary serializer for {@link ChangeSetImpl} and {@link CompoundChangeSet}.
 */
final class BinaryChangeSetCodec {

    private static final int MAGIC = 0x42504831; // "BPH1"
    private static final byte VERSION = 1;
    private static final byte TAG_SIMPLE = 1;
    private static final byte TAG_COMPOUND = 2;
    private static final int IO_BUFFER_BYTES = 65_536;

    private BinaryChangeSetCodec() {}

    static boolean supports(ChangeSet changeSet) {
        return changeSet instanceof ChangeSetImpl
                || changeSet instanceof CompoundChangeSet
                || changeSet instanceof DiskBackedChangeSet;
    }

    static void write(Path file, ChangeSet changeSet) throws IOException {
        Path abs = file.toAbsolutePath();
        Path parent = abs.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path tmp = abs.resolveSibling(abs.getFileName().toString() + ".tmp");
        Deflater deflater = new Deflater(Deflater.BEST_SPEED);
        boolean moved = false;
        try {
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(
                    new DeflaterOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp), IO_BUFFER_BYTES),
                            deflater, IO_BUFFER_BYTES),
                    IO_BUFFER_BYTES))) {
                out.writeInt(MAGIC);
                out.writeByte(VERSION);
                writeChangeSet(out, changeSet);
                out.flush();
            }
            Files.move(tmp, abs, StandardCopyOption.REPLACE_EXISTING);
            moved = true;
        } finally {
            deflater.end();
            if (!moved) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException ignored) {
                }
            }
        }
    }

    static ChangeSet read(Path file) throws IOException {
        Inflater inflater = new Inflater();
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(
                new InflaterInputStream(new BufferedInputStream(Files.newInputStream(file), IO_BUFFER_BYTES),
                        inflater, IO_BUFFER_BYTES),
                IO_BUFFER_BYTES))) {
            int magic = in.readInt();
            if (magic != MAGIC) {
                throw new IOException("Invalid binary history magic: 0x" + Integer.toHexString(magic));
            }
            byte version = in.readByte();
            if (version != VERSION) {
                throw new IOException("Unsupported binary history version: " + version);
            }
            return readChangeSet(in);
        } finally {
            inflater.end();
        }
    }

    private static void writeChangeSet(DataOutputStream out, ChangeSet cs) throws IOException {
        if (cs instanceof DiskBackedChangeSet) {
            cs = ((DiskBackedChangeSet) cs).materialize();
        }
        if (cs instanceof CompoundChangeSet) {
            CompoundChangeSet c = (CompoundChangeSet) cs;
            out.writeByte(TAG_COMPOUND);
            writeString(out, c.getId());
            writeNullableString(out, c.getDescription());
            writeString(out, c.getSourceId());
            out.writeLong(c.getTimestampMillis());
            List<ChangeSet> children = c.getChildren();
            out.writeInt(children.size());
            for (ChangeSet child : children) {
                writeChangeSet(out, child);
            }
            return;
        }
        if (cs instanceof ChangeSetImpl) {
            writeSimple(out, (ChangeSetImpl) cs);
            return;
        }
        throw new IOException("Unsupported ChangeSet type: " + (cs == null ? "null" : cs.getClass().getName()));
    }

    private static ChangeSet readChangeSet(DataInputStream in) throws IOException {
        byte tag = in.readByte();
        if (tag == TAG_COMPOUND) {
            String id = readString(in);
            String desc = readNullableString(in);
            String sourceId = readString(in);
            long ts = in.readLong();
            int count = in.readInt();
            List<ChangeSet> children = new ArrayList<ChangeSet>(count);
            for (int i = 0; i < count; i++) {
                children.add(readChangeSet(in));
            }
            return new CompoundChangeSet(id, desc, sourceId, ts, children);
        }
        if (tag == TAG_SIMPLE) {
            return readSimple(in);
        }
        throw new IOException("Unknown ChangeSet tag: " + tag);
    }

    private static void writeSimple(DataOutputStream out, ChangeSetImpl impl) throws IOException {
        out.writeByte(TAG_SIMPLE);
        writeString(out, impl.getId());
        writeNullableString(out, impl.getDescription());
        writeString(out, impl.getSourceId());
        out.writeLong(impl.getTimestampMillis());

        BlockChangeTable table = impl.tableInternal();
        BlockChangeTable.Snapshot sparse = table.snapshot();
        List<BlockChangeTable.SectionEntry> sections = table.sectionSnapshots();

        List<Block> unifiedPalette = new ArrayList<Block>();
        IdentityHashMap<Block, Integer> paletteIndex = new IdentityHashMap<Block, Integer>();
        for (BlockChangeTable.SectionEntry sec : sections) {
            registerBlocks(sec.before.paletteRaw(), unifiedPalette, paletteIndex);
            registerBlocks(sec.after.paletteRaw(), unifiedPalette, paletteIndex);
        }
        for (int i = 0; i < sparse.size; i++) {
            int bIdx = sparse.before[i];
            if (bIdx >= 0 && bIdx < sparse.palette.length) {
                registerBlock(sparse.palette[bIdx], unifiedPalette, paletteIndex);
            }
            int aIdx = sparse.after[i];
            if (aIdx >= 0 && aIdx < sparse.palette.length) {
                registerBlock(sparse.palette[aIdx], unifiedPalette, paletteIndex);
            }
        }

        out.writeInt(unifiedPalette.size());
        for (Block b : unifiedPalette) {
            writeBlock(out, b);
        }

        out.writeInt(sections.size());
        for (BlockChangeTable.SectionEntry sec : sections) {
            out.writeInt(sec.sectionX);
            out.writeInt(sec.sectionY);
            out.writeInt(sec.sectionZ);
            out.writeInt(sec.changedCount);
            out.writeByte(sec.minLx);
            out.writeByte(sec.minLy);
            out.writeByte(sec.minLz);
            out.writeByte(sec.maxLx);
            out.writeByte(sec.maxLy);
            out.writeByte(sec.maxLz);
            writeCompressedSection(out, sec.before, paletteIndex);
            writeCompressedSection(out, sec.after, paletteIndex);
        }

        out.writeInt(sparse.size);
        for (int i = 0; i < sparse.size; i++) {
            out.writeLong(sparse.keys[i]);
            Block b = sparse.before[i] >= 0 && sparse.before[i] < sparse.palette.length
                    ? sparse.palette[sparse.before[i]] : null;
            Block a = sparse.after[i] >= 0 && sparse.after[i] < sparse.palette.length
                    ? sparse.palette[sparse.after[i]] : null;
            out.writeInt(indexOf(b, paletteIndex));
            out.writeInt(indexOf(a, paletteIndex));
        }

        List<ChangeSetImpl.EntityChange> entities = impl.getEntityChangesInternal();
        out.writeInt(entities.size());
        for (ChangeSetImpl.EntityChange ec : entities) {
            out.writeByte(ec.type.ordinal());
            writeEntityData(out, ec.before);
            writeEntityData(out, ec.after);
        }
    }

    private static ChangeSetImpl readSimple(DataInputStream in) throws IOException {
        String id = readString(in);
        String desc = readNullableString(in);
        String sourceId = readString(in);
        long ts = in.readLong();

        int paletteCount = in.readInt();
        Block[] unifiedPalette = new Block[paletteCount];
        for (int i = 0; i < paletteCount; i++) {
            unifiedPalette[i] = readBlock(in);
        }

        int secCount = in.readInt();
        List<BlockChangeTable.SectionEntry> sections = new ArrayList<BlockChangeTable.SectionEntry>(secCount);
        for (int i = 0; i < secCount; i++) {
            int sx = in.readInt();
            int sy = in.readInt();
            int sz = in.readInt();
            int changedCount = in.readInt();
            int minLx = in.readUnsignedByte();
            int minLy = in.readUnsignedByte();
            int minLz = in.readUnsignedByte();
            int maxLx = in.readUnsignedByte();
            int maxLy = in.readUnsignedByte();
            int maxLz = in.readUnsignedByte();
            CompressedSection before = readCompressedSection(in, unifiedPalette);
            CompressedSection after = readCompressedSection(in, unifiedPalette);
            sections.add(BlockChangeTable.SectionEntry.restore(
                    sx, sy, sz, before, after, changedCount, minLx, minLy, minLz, maxLx, maxLy, maxLz));
        }

        int sparseCount = in.readInt();
        long[] sparseKeys = new long[sparseCount];
        int[] sparseBefore = new int[sparseCount];
        int[] sparseAfter = new int[sparseCount];
        for (int i = 0; i < sparseCount; i++) {
            sparseKeys[i] = in.readLong();
            sparseBefore[i] = in.readInt();
            sparseAfter[i] = in.readInt();
        }

        int entityCount = in.readInt();
        List<ChangeSetImpl.EntityChange> entities = new ArrayList<ChangeSetImpl.EntityChange>(entityCount);
        ChangeSetImpl.EntityChange.Type[] entityTypes = ChangeSetImpl.EntityChange.Type.values();
        for (int i = 0; i < entityCount; i++) {
            int ord = in.readUnsignedByte();
            EntityData before = readEntityData(in);
            EntityData after = readEntityData(in);
            entities.add(new ChangeSetImpl.EntityChange(entityTypes[ord], before, after));
        }

        BlockChangeTable table = BlockChangeTable.fromDecoded(sections, unifiedPalette, sparseKeys, sparseBefore, sparseAfter);
        return ChangeSetImpl.fromDecoded(id, desc != null ? desc : "", sourceId, ts, table, entities);
    }

    private static void registerBlocks(Block[] blocks, List<Block> list, IdentityHashMap<Block, Integer> map) {
        if (blocks == null) return;
        for (Block b : blocks) {
            registerBlock(b, list, map);
        }
    }

    private static void registerBlock(Block b, List<Block> list, IdentityHashMap<Block, Integer> map) {
        if (b == null || map.containsKey(b)) return;
        map.put(b, Integer.valueOf(list.size()));
        list.add(b);
    }

    private static int indexOf(Block b, IdentityHashMap<Block, Integer> map) {
        if (b == null) return -1;
        Integer idx = map.get(b);
        return idx != null ? idx.intValue() : -1;
    }

    private static void writeCompressedSection(DataOutputStream out, CompressedSection sec,
                                               IdentityHashMap<Block, Integer> paletteIndex) throws IOException {
        Block[] localPal = sec.paletteRaw();
        out.writeInt(localPal.length);
        for (Block b : localPal) {
            out.writeInt(indexOf(b, paletteIndex));
        }
        int kind = sec.encodingKind();
        out.writeByte(kind);
        if (kind == 1) {
            int[] runs = sec.rleRunsRaw();
            out.writeInt(runs.length);
            for (int r : runs) {
                out.writeInt(r);
            }
        } else if (kind == 2) {
            out.write(sec.rawBytesRaw(), 0, CompressedSection.SECTION_SIZE);
        } else if (kind == 3) {
            short[] shorts = sec.rawShortsRaw();
            for (int i = 0; i < CompressedSection.SECTION_SIZE; i++) {
                out.writeShort(shorts[i]);
            }
        }
    }

    private static CompressedSection readCompressedSection(DataInputStream in, Block[] unifiedPalette)
            throws IOException {
        int palLen = in.readInt();
        Block[] localPal = new Block[palLen];
        for (int i = 0; i < palLen; i++) {
            int idx = in.readInt();
            localPal[i] = idx >= 0 ? unifiedPalette[idx] : null;
        }
        int kind = in.readUnsignedByte();
        if (kind == 0) {
            return CompressedSection.fromDecoded(localPal, null, null, null);
        }
        if (kind == 1) {
            int runCount = in.readInt();
            int[] runs = new int[runCount];
            for (int i = 0; i < runCount; i++) {
                runs[i] = in.readInt();
            }
            return CompressedSection.fromDecoded(localPal, runs, null, null);
        }
        if (kind == 2) {
            byte[] raw = new byte[CompressedSection.SECTION_SIZE];
            in.readFully(raw);
            return CompressedSection.fromDecoded(localPal, null, raw, null);
        }
        if (kind == 3) {
            short[] raw = new short[CompressedSection.SECTION_SIZE];
            for (int i = 0; i < CompressedSection.SECTION_SIZE; i++) {
                raw[i] = in.readShort();
            }
            return CompressedSection.fromDecoded(localPal, null, null, raw);
        }
        throw new IOException("Unknown compressed section kind: " + kind);
    }

    private static void writeBlock(DataOutputStream out, Block b) throws IOException {
        writeString(out, b.getId());
        Map<String, String> props = b.getProperties();
        if (props == null || props.isEmpty()) {
            out.writeInt(0);
        } else {
            out.writeInt(props.size());
            for (Map.Entry<String, String> e : props.entrySet()) {
                writeString(out, e.getKey());
                writeNullableString(out, e.getValue());
            }
        }
        writeNullableString(out, b.getDataKey());
    }

    private static Block readBlock(DataInputStream in) throws IOException {
        String id = readString(in);
        int propCount = in.readInt();
        Map<String, String> props;
        if (propCount <= 0) {
            props = null;
        } else {
            props = new HashMap<String, String>(propCount);
            for (int i = 0; i < propCount; i++) {
                String k = readString(in);
                String v = readNullableString(in);
                if (v != null) {
                    props.put(k, v);
                }
            }
        }
        String dataKey = readNullableString(in);
        return SimpleBlock.of(id, props, dataKey);
    }

    private static void writeEntityData(DataOutputStream out, EntityData data) throws IOException {
        if (data == null) {
            out.writeBoolean(false);
            return;
        }
        out.writeBoolean(true);
        writeString(out, data.getEntityType());
        Vector3f pos = data.getPosition();
        Vector3f vel = data.getVelocity();
        out.writeFloat(pos != null ? pos.getX() : 0f);
        out.writeFloat(pos != null ? pos.getY() : 0f);
        out.writeFloat(pos != null ? pos.getZ() : 0f);
        out.writeFloat(vel != null ? vel.getX() : 0f);
        out.writeFloat(vel != null ? vel.getY() : 0f);
        out.writeFloat(vel != null ? vel.getZ() : 0f);
        writeValue(out, data.getNbtData());
    }

    @SuppressWarnings("unchecked")
    private static EntityData readEntityData(DataInputStream in) throws IOException {
        if (!in.readBoolean()) {
            return null;
        }
        String type = readString(in);
        Vector3f pos = new Vector3f(in.readFloat(), in.readFloat(), in.readFloat());
        Vector3f vel = new Vector3f(in.readFloat(), in.readFloat(), in.readFloat());
        Object nbtObj = readValue(in);
        Map<String, Object> nbt = nbtObj instanceof Map ? (Map<String, Object>) nbtObj : null;
        return new SimpleEntityData(type, pos, vel, nbt);
    }

    private static void writeValue(DataOutputStream out, Object v) throws IOException {
        if (v == null) {
            out.writeByte(0);
        } else if (v instanceof Boolean) {
            out.writeByte(1);
            out.writeBoolean(((Boolean) v).booleanValue());
        } else if (v instanceof Byte) {
            out.writeByte(2);
            out.writeByte(((Byte) v).byteValue());
        } else if (v instanceof Short) {
            out.writeByte(3);
            out.writeShort(((Short) v).shortValue());
        } else if (v instanceof Integer) {
            out.writeByte(4);
            out.writeInt(((Integer) v).intValue());
        } else if (v instanceof Long) {
            out.writeByte(5);
            out.writeLong(((Long) v).longValue());
        } else if (v instanceof Float) {
            out.writeByte(6);
            out.writeFloat(((Float) v).floatValue());
        } else if (v instanceof Double) {
            out.writeByte(7);
            out.writeDouble(((Double) v).doubleValue());
        } else if (v instanceof String) {
            out.writeByte(8);
            writeString(out, (String) v);
        } else if (v instanceof byte[]) {
            out.writeByte(9);
            byte[] arr = (byte[]) v;
            out.writeInt(arr.length);
            out.write(arr);
        } else if (v instanceof int[]) {
            out.writeByte(10);
            int[] arr = (int[]) v;
            out.writeInt(arr.length);
            for (int i : arr) out.writeInt(i);
        } else if (v instanceof long[]) {
            out.writeByte(11);
            long[] arr = (long[]) v;
            out.writeInt(arr.length);
            for (long l : arr) out.writeLong(l);
        } else if (v instanceof List<?>) {
            out.writeByte(12);
            List<?> list = (List<?>) v;
            out.writeInt(list.size());
            for (Object item : list) {
                writeValue(out, item);
            }
        } else if (v instanceof Map<?, ?>) {
            out.writeByte(13);
            Map<?, ?> map = (Map<?, ?>) v;
            out.writeInt(map.size());
            for (Map.Entry<?, ?> e : map.entrySet()) {
                writeString(out, String.valueOf(e.getKey()));
                writeValue(out, e.getValue());
            }
        } else {
            out.writeByte(8);
            writeString(out, String.valueOf(v));
        }
    }

    private static Object readValue(DataInputStream in) throws IOException {
        int tag = in.readUnsignedByte();
        switch (tag) {
            case 0: return null;
            case 1: return Boolean.valueOf(in.readBoolean());
            case 2: return Byte.valueOf(in.readByte());
            case 3: return Short.valueOf(in.readShort());
            case 4: return Integer.valueOf(in.readInt());
            case 5: return Long.valueOf(in.readLong());
            case 6: return Float.valueOf(in.readFloat());
            case 7: return Double.valueOf(in.readDouble());
            case 8: return readString(in);
            case 9: {
                int len = in.readInt();
                byte[] arr = new byte[len];
                in.readFully(arr);
                return arr;
            }
            case 10: {
                int len = in.readInt();
                int[] arr = new int[len];
                for (int i = 0; i < len; i++) arr[i] = in.readInt();
                return arr;
            }
            case 11: {
                int len = in.readInt();
                long[] arr = new long[len];
                for (int i = 0; i < len; i++) arr[i] = in.readLong();
                return arr;
            }
            case 12: {
                int len = in.readInt();
                List<Object> list = new ArrayList<Object>(len);
                for (int i = 0; i < len; i++) list.add(readValue(in));
                return list;
            }
            case 13: {
                int len = in.readInt();
                Map<String, Object> map = new LinkedHashMap<String, Object>(len);
                for (int i = 0; i < len; i++) {
                    String k = readString(in);
                    map.put(k, readValue(in));
                }
                return map;
            }
            default:
                throw new IOException("Unknown NBT value tag: " + tag);
        }
    }

    private static void writeString(DataOutputStream out, String s) throws IOException {
        byte[] utf = s.getBytes(StandardCharsets.UTF_8);
        out.writeInt(utf.length);
        out.write(utf);
    }

    private static void writeNullableString(DataOutputStream out, String s) throws IOException {
        if (s == null) {
            out.writeInt(-1);
        } else {
            writeString(out, s);
        }
    }

    private static String readString(DataInputStream in) throws IOException {
        int len = in.readInt();
        if (len < 0) {
            throw new IOException("Unexpected null string");
        }
        byte[] utf = new byte[len];
        in.readFully(utf);
        return new String(utf, StandardCharsets.UTF_8);
    }

    private static String readNullableString(DataInputStream in) throws IOException {
        int len = in.readInt();
        if (len < 0) {
            return null;
        }
        byte[] utf = new byte[len];
        in.readFully(utf);
        return new String(utf, StandardCharsets.UTF_8);
    }

    private static final class SimpleEntityData implements EntityData {
        private final String entityType;
        private final Vector3f position;
        private final Vector3f velocity;
        private final Map<String, Object> nbt;

        SimpleEntityData(String entityType, Vector3f position, Vector3f velocity, Map<String, Object> nbt) {
            this.entityType = entityType;
            this.position = position;
            this.velocity = velocity;
            this.nbt = nbt;
        }

        @Override public String getEntityType() { return entityType; }
        @Override public Vector3f getPosition() { return position; }
        @Override public Vector3f getVelocity() { return velocity; }
        @Override public Map<String, Object> getNbtData() { return nbt; }

        @Override
        @SuppressWarnings("unchecked")
        public EntityData withNbt(Object nbtData) {
            Map<String, Object> next = nbtData instanceof Map ? (Map<String, Object>) nbtData : nbt;
            return new SimpleEntityData(entityType, position, velocity, next);
        }
    }
}
