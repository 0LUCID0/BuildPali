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
 *
 * <p>Parts: file header and atomic write · simple and compound change sets · palette-compressed sections ·
 * single-cell changes as one varint block · kept cells as bits · blocks and entity data
 */
final class BinaryChangeSetCodec {

    private static final int MAGIC = 0x42504831; // "BPH1"
    static final byte VERSION = 6;
    private static final byte DATA_NONE = 0;
    private static final byte DATA_SNBT = 1;
    private static final byte DATA_RAW = 2;
    private static final byte TAG_SIMPLE = 1;
    private static final byte TAG_COMPOUND = 2;
    private static final byte TAG_PLATFORM = 3;
    private static final int IO_BUFFER_BYTES = 65_536;

    private BinaryChangeSetCodec() {}

    /** Whether every part can be written: a compound may hold a change only memory can keep. */
    static boolean supports(ChangeSet changeSet) {
        if (changeSet instanceof CompoundChangeSet) {
            for (ChangeSet child : ((CompoundChangeSet) changeSet).getChildren()) {
                if (!supports(child)) return false;
            }
            return true;
        }
        return changeSet instanceof ChangeSetImpl || changeSet instanceof DiskBackedChangeSet || changeSet instanceof PlatformChangeSet;
    }

    /** Writes {@code changeSet} to {@code file}: afterwards the file is whole and on disk, or as it was before. */
    static void write(Path file, ChangeSet changeSet) throws IOException {
        SealedFile.write(file, raw -> {
            Deflater deflater = new Deflater(Deflater.BEST_SPEED);
            try {
                DeflaterOutputStream packed = new DeflaterOutputStream(raw, deflater, IO_BUFFER_BYTES);
                DataOutputStream out = new DataOutputStream(new BufferedOutputStream(packed, IO_BUFFER_BYTES));
                out.writeInt(MAGIC);
                out.writeByte(VERSION);
                writeChangeSet(out, changeSet);
                out.flush();
                packed.finish();
            } finally {
                deflater.end();
            }
        });
    }

    static ChangeSet read(Path file) throws IOException {
        Inflater inflater = new Inflater();
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(
                new InflaterInputStream(SealedFile.open(file),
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
        if (cs instanceof PlatformChangeSet) {
            PlatformChangeSet p = (PlatformChangeSet) cs;
            out.writeByte(TAG_PLATFORM);
            writeString(out, p.kind());
            writeString(out, p.getId());
            writeNullableString(out, p.getDescription());
            writeString(out, p.getSourceId());
            out.writeLong(p.getTimestampMillis());
            p.write(out);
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
        if (tag == TAG_PLATFORM) {
            String kind = readString(in);
            PlatformChangeSet.Reader reader = PlatformChangeSet.Kinds.of(kind);
            if (reader == null) throw new IOException("Unknown kind of step: " + kind);
            return reader.read(readString(in), readNullableString(in), readString(in), in.readLong(), in);
        }
        throw new IOException("Unknown ChangeSet tag: " + tag);
    }

    private static void writeSimple(DataOutputStream out, ChangeSetImpl impl) throws IOException {
        out.writeByte(TAG_SIMPLE);
        writeString(out, impl.getId());
        writeNullableString(out, impl.getDescription());
        writeString(out, impl.getSourceId());
        out.writeLong(impl.getTimestampMillis());
        writeNullableString(out, impl.getWorldName());

        BlockChangeTable table = impl.tableInternal();
        BlockChangeTable.Snapshot sparse = table.snapshot();
        List<BlockChangeTable.SectionEntry> sections = table.sectionSnapshots();

        List<Block> unifiedPalette = new ArrayList<Block>();
        IdentityHashMap<Block, Integer> paletteIndex = new IdentityHashMap<Block, Integer>();
        for (BlockChangeTable.SectionEntry sec : sections) {
            registerBlocks(sec.before.paletteRaw(), unifiedPalette, paletteIndex);
            registerBlocks(sec.after.paletteRaw(), unifiedPalette, paletteIndex);
        }
        for (int p = 0; p < sparse.pageCount; p++) {
            int[] pb = sparse.beforePages[p];
            int[] pa = sparse.afterPages[p];
            int len = sparse.pageLength(p);
            for (int i = 0; i < len; i++) {
                int bIdx = pb[i];
                if (bIdx >= 0 && bIdx < sparse.palette.length) {
                    registerBlock(sparse.palette[bIdx], unifiedPalette, paletteIndex);
                }
                int aIdx = pa[i];
                if (aIdx >= 0 && aIdx < sparse.palette.length) {
                    registerBlock(sparse.palette[aIdx], unifiedPalette, paletteIndex);
                }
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

        // one byte block: key deltas and palette indices as varints (millions of single stream calls cost more
        // than the data, and the deltas are small, so there is far less to deflate)
        // Precompute zig-zagged palette IDs once so the hot loop never branches/shifts per cell.
        long[] remapZig = new long[sparse.palette.length];
        for (int p = 0; p < remapZig.length; p++) {
            remapZig[p] = zigZag(indexOf(sparse.palette[p], paletteIndex));
        }
        long negOneZig = zigZag(-1);
        int remapLen = remapZig.length;
        // a cell takes about 5-9 bytes (key delta and two ids): write into fixed 64 KiB pages so it never doubles
        VarBuffer buf = new VarBuffer(Math.max(16, Math.min(65536, sparse.size * 7)));
        long prev = 0L;
        for (int p = 0; p < sparse.pageCount; p++) {
            long[] pk = sparse.keysPages[p];
            int[] pb = sparse.beforePages[p];
            int[] pa = sparse.afterPages[p];
            int len = sparse.pageLength(p);
            for (int i = 0; i < len; i++) {
                long key = pk[i];
                buf.putVarLong(zigZag(key - prev));
                prev = key;
                int b = pb[i], a = pa[i];
                buf.putVarLong(b >= 0 && b < remapLen ? remapZig[b] : negOneZig);
                buf.putVarLong(a >= 0 && a < remapLen ? remapZig[a] : negOneZig);
            }
        }
        out.writeInt(sparse.size);
        out.writeInt(buf.size);
        buf.writeTo(out);

        List<ChangeSetImpl.EntityChange> entities = impl.getEntityChangesInternal();
        out.writeInt(entities.size());
        for (ChangeSetImpl.EntityChange ec : entities) {
            out.writeByte(ec.type.ordinal());
            writeEntityData(out, ec.before);
            writeEntityData(out, ec.after);
        }
        writeKept(out, impl.kept().layers());
    }

    private static void writeKept(DataOutputStream out, Map<Long, KeptCells.Layer> sections) throws IOException {
        List<Block> blocks = new ArrayList<Block>();
        IdentityHashMap<Block, Integer> ids = new IdentityHashMap<Block, Integer>();
        int layers = 0;
        for (KeptCells.Layer first : sections.values()) {
            for (KeptCells.Layer l = first; l != null; l = l.next) {
                registerBlock(l.block, blocks, ids);
                layers++;
            }
        }
        out.writeInt(blocks.size());
        for (Block b : blocks) writeBlock(out, b);
        out.writeInt(layers);
        for (Map.Entry<Long, KeptCells.Layer> e : sections.entrySet()) {
            for (KeptCells.Layer l = e.getValue(); l != null; l = l.next) {
                out.writeLong(e.getKey());
                out.writeInt(indexOf(l.block, ids));
                out.writeBoolean(l.bits == KeptCells.ALL);
                if (l.bits != KeptCells.ALL) for (long word : l.bits) out.writeLong(word);
            }
        }
    }

    private static void readKept(DataInputStream in, ReadScratch scratch, KeptCells into) throws IOException {
        Block[] blocks = new Block[in.readInt()];
        for (int i = 0; i < blocks.length; i++) blocks[i] = readBlock(in, scratch);
        for (int left = in.readInt(); left > 0; left--) {
            long section = in.readLong();
            Block block = blocks[in.readInt()];
            long[] bits = KeptCells.ALL;
            if (!in.readBoolean()) {
                bits = new long[64];
                for (int w = 0; w < 64; w++) bits[w] = in.readLong();
            }
            into.put(section, block, bits);
        }
    }

    private static ChangeSetImpl readSimple(DataInputStream in) throws IOException {
        ReadScratch scratch = new ReadScratch();
        String id = readString(in, scratch, false);
        String desc = readNullableString(in, scratch, false);
        String sourceId = readString(in, scratch, false);
        long ts = in.readLong();
        String worldName = readNullableString(in, scratch, false);

        int paletteCount = in.readInt();
        Block[] unifiedPalette = new Block[paletteCount];
        for (int i = 0; i < paletteCount; i++) {
            unifiedPalette[i] = readBlock(in, scratch);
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
        byte[] sparseBytes = new byte[in.readInt()];
        in.readFully(sparseBytes);
        int pages = sparseCount == 0 ? 0 : (sparseCount + BlockChangeTable.PAGE_SIZE - 1) >>> BlockChangeTable.PAGE_SHIFT;
        long[][] kp = pages == 0 ? null : new long[pages][];
        int[][] bp = pages == 0 ? null : new int[pages][];
        int[][] ap = pages == 0 ? null : new int[pages][];
        int[] pos = {0};
        long prev = 0L;
        for (int p = 0; p < pages; p++) {
            int len = Math.min(BlockChangeTable.PAGE_SIZE, sparseCount - (p << BlockChangeTable.PAGE_SHIFT));
            long[] pk = new long[len];
            int[] pb = new int[len];
            int[] pa = new int[len];
            for (int i = 0; i < len; i++) {
                prev += unZigZag(readVarLong(sparseBytes, pos));
                pk[i] = prev;
                pb[i] = (int) unZigZag(readVarLong(sparseBytes, pos));
                pa[i] = (int) unZigZag(readVarLong(sparseBytes, pos));
            }
            kp[p] = pk;
            bp[p] = pb;
            ap[p] = pa;
        }
        if (pos[0] != sparseBytes.length) {
            throw new IOException("Corrupt sparse history block: " + pos[0] + " of " + sparseBytes.length + " bytes");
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

        BlockChangeTable table = BlockChangeTable.fromDecodedPages(sections, unifiedPalette, kp, bp, ap, pages, sparseCount);
        ChangeSetImpl read = ChangeSetImpl.fromDecoded(id, desc != null ? desc : "", sourceId, ts, table, entities).madeIn(worldName);
        readKept(in, scratch, read.kept());
        return read;
    }

    private static long zigZag(long v) {
        return (v << 1) ^ (v >> 63);
    }

    private static long unZigZag(long v) {
        return (v >>> 1) ^ -(v & 1);
    }

    private static long readVarLong(byte[] b, int[] pos) throws IOException {
        long v = 0L;
        int shift = 0, p = pos[0];
        while (true) {
            if (p >= b.length || shift > 63) throw new IOException("Corrupt varint in sparse history block");
            byte x = b[p++];
            v |= (long) (x & 0x7F) << shift;
            if ((x & 0x80) == 0) break;
            shift += 7;
        }
        pos[0] = p;
        return v;
    }

    /** A paged byte buffer for varints: avoids doubling multi-megabyte arrays and writes each page straight out. */
    private static final class VarBuffer {
        private static final int PAGE_SIZE = 65536;
        private byte[][] pages = new byte[4][];
        private int pageCount = 1;
        private byte[] cur;
        private int curPos;
        int size;

        VarBuffer(int initial) {
            cur = new byte[Math.max(16, initial)];
            pages[0] = cur;
        }

        void putVarLong(long v) {
            byte[] c = cur;
            int p = curPos;
            if ((v & ~0x7FL) == 0L) {
                if (p == c.length) {
                    nextPage();
                    c = cur;
                    p = 0;
                }
                c[p] = (byte) v;
                curPos = p + 1;
                size++;
                return;
            }
            if (c.length - p >= 10) {
                int start = p;
                while ((v & ~0x7FL) != 0L) {
                    c[p++] = (byte) ((v & 0x7F) | 0x80);
                    v >>>= 7;
                }
                c[p++] = (byte) v;
                curPos = p;
                size += p - start;
                return;
            }
            while ((v & ~0x7FL) != 0L) {
                putByte((byte) ((v & 0x7F) | 0x80));
                v >>>= 7;
            }
            putByte((byte) v);
        }

        private void putByte(byte b) {
            if (curPos == cur.length) {
                nextPage();
            }
            cur[curPos++] = b;
            size++;
        }

        private void nextPage() {
            if (pageCount == pages.length) {
                pages = java.util.Arrays.copyOf(pages, pages.length * 2);
            }
            cur = new byte[PAGE_SIZE];
            pages[pageCount++] = cur;
            curPos = 0;
        }

        void writeTo(DataOutputStream out) throws IOException {
            for (int p = 0; p < pageCount - 1; p++) {
                out.write(pages[p], 0, pages[p].length);
            }
            if (curPos > 0) {
                out.write(cur, 0, curPos);
            }
        }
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
        DiskBackedChangeSet.RawBlockDataCodec rawCodec = DiskBackedChangeSet.rawBlockDataCodec();
        if (rawCodec != null && rawCodec.writeIfSupported(b, out)) {
            return;
        }
        String dataKey = b.getDataKey();
        if (dataKey == null) {
            out.writeByte(DATA_NONE);
        } else {
            out.writeByte(DATA_SNBT);
            writeString(out, dataKey);
        }
    }

    private static Block readBlock(DataInputStream in, ReadScratch scratch) throws IOException {
        String id = readString(in, scratch, true);
        int propCount = in.readInt();
        Map<String, String> props;
        if (propCount <= 0) {
            props = null;
        } else {
            props = new HashMap<String, String>(propCount * 2);
            for (int i = 0; i < propCount; i++) {
                String k = readString(in, scratch, true);
                String v = readNullableString(in, scratch, true);
                if (v != null) {
                    props.put(k, v);
                }
            }
            if (props.isEmpty()) {
                props = null;
            } else {
                Map<String, String> cached = scratch.propMaps.get(props);
                if (cached != null) {
                    props = cached;
                } else if (scratch.propMaps.size() < 256) {
                    Map<String, String> unmod = java.util.Collections.unmodifiableMap(props);
                    scratch.propMaps.put(unmod, unmod);
                    props = unmod;
                }
            }
        }
        byte dataTag = in.readByte();
        if (dataTag == DATA_NONE) {
            return SimpleBlock.of(id, props, null);
        }
        if (dataTag == DATA_RAW) {
            DiskBackedChangeSet.RawBlockDataCodec rawCodec = DiskBackedChangeSet.rawBlockDataCodec();
            if (rawCodec == null) {
                throw new IOException("Binary block-entity data in history without a registered RawBlockDataCodec");
            }
            return rawCodec.read(id, props, in);
        }
        String dataKey = readString(in, scratch, false);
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

    private static final ThreadLocal<byte[]> WRITE_BUF = new ThreadLocal<byte[]>() {
        @Override
        protected byte[] initialValue() {
            return new byte[256];
        }
    };

    /** Per-decode scratch buffer and small deduplication caches for repeated block IDs and property maps. */
    private static final class ReadScratch {
        byte[] buf = new byte[256];
        final Map<String, String> strings = new HashMap<String, String>(64);
        final Map<Map<String, String>, Map<String, String>> propMaps = new HashMap<Map<String, String>, Map<String, String>>(32);

        String readUtf(DataInputStream in, int len, boolean cache) throws IOException {
            if (len == 0) return "";
            byte[] b = buf;
            if (len > b.length) {
                b = new byte[Math.max(len, b.length * 2)];
                buf = b;
            }
            in.readFully(b, 0, len);
            String s = new String(b, 0, len, StandardCharsets.UTF_8);
            if (cache && len <= 96) {
                String prev = strings.get(s);
                if (prev != null) return prev;
                if (strings.size() < 512) strings.put(s, s);
            }
            return s;
        }
    }

    static void writeString(DataOutputStream out, String s) throws IOException {
        int n = s.length();
        byte[] b = WRITE_BUF.get();
        if (n <= b.length) {
            boolean ascii = true;
            for (int i = 0; i < n; i++) {
                char c = s.charAt(i);
                if (c >= 0x80) {
                    ascii = false;
                    break;
                }
                b[i] = (byte) c;
            }
            if (ascii) {
                out.writeInt(n);
                out.write(b, 0, n);
                return;
            }
        }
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

    static String readString(DataInputStream in) throws IOException {
        int len = in.readInt();
        if (len < 0) {
            throw new IOException("Unexpected null string");
        }
        byte[] utf = new byte[len];
        in.readFully(utf);
        return new String(utf, StandardCharsets.UTF_8);
    }

    private static String readString(DataInputStream in, ReadScratch scratch, boolean cache) throws IOException {
        int len = in.readInt();
        if (len < 0) {
            throw new IOException("Unexpected null string");
        }
        return scratch.readUtf(in, len, cache);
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

    private static String readNullableString(DataInputStream in, ReadScratch scratch, boolean cache) throws IOException {
        int len = in.readInt();
        if (len < 0) {
            return null;
        }
        return scratch.readUtf(in, len, cache);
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
