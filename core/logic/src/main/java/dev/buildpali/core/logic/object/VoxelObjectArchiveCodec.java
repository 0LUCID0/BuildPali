package dev.buildpali.core.logic.object;

import dev.buildpali.api.io.SafeFiles;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.ObjectOrigin;
import dev.buildpali.api.object.ProceduralRecipe;
import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.RotationMode;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectMetadata;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;
import dev.buildpali.api.world.Vector3f;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.operation.PackedBatchOperation;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ArchiveHeader;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ArchiveSummary;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ObjectEntry;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ObjectSummary;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.core.logic.util.Lz4BlockCodec;
import dev.buildpali.core.logic.util.Lz4BlockCodec.FastByteReader;
import dev.buildpali.core.logic.util.Lz4BlockCodec.FastByteWriter;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reads and writes {@code .bpobj} object archives ({@code BPO1}) and bakes their objects into world edit batches.
 *
 * <p>Parts: section container (TLV directory) · header and block palette · shared voxel assets · object entries
 * (transforms, entities, procedural recipes) · summary read and batch baking
 *
 * <p>Uses a TLV section directory ({@code HEAD}, {@code PALT}, {@code ASST}, {@code OBJT},
 * optional {@code THMB}) so metadata/thumbnails can be scanned without decompressing voxel assets,
 * shared geometries are instanced once in {@code ASST} using {@link Lz4BlockCodec}, and world
 * baking can stream straight into {@link PackedBatchOperation} without allocating intermediate maps.</p>
 */
public final class VoxelObjectArchiveCodec {

    private static final byte[] MAGIC = new byte[]{'B', 'P', 'O', '1'};
    private static final int FORMAT_VERSION = 3;  // 3: what a scan found an object to be (kind, origin, confidence)

    private static final String TAG_HEAD = "HEAD";
    private static final String TAG_PALT = "PALT";
    private static final String TAG_ASST = "ASST";
    private static final String TAG_OBJT = "OBJT";
    private static final String TAG_THMB = "THMB";
    private static final String TAG_ENTS = "ENTS";

    private static final byte RECIPE_GENERIC = 0;
    private static final byte RECIPE_SHAPE_GRAMMAR = 1;
    private static final byte RECIPE_NOISE_TERRAIN = 2;
    private static final byte RECIPE_SHAPE_FIELD = 3;

    private static final Gson GSON = new Gson();
    private static final Type NBT_MAP_TYPE = new TypeToken<Map<String, Object>>() {}.getType();

    private VoxelObjectArchiveCodec() {}

    public static boolean isArchive(byte[] data) {
        return data != null
            && data.length >= 8
            && data[0] == MAGIC[0]
            && data[1] == MAGIC[1]
            && data[2] == MAGIC[2]
            && data[3] == MAGIC[3];
    }

    public static void write(Path path, VoxelObjectArchive archive) throws IOException {
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        SafeFiles.write(path, writeArchive(archive));
    }

    public static void writeObjects(Path path, String sceneName, int dataVersion, List<VoxelObject> objects) throws IOException {
        write(path, VoxelObjectArchive.ofObjects(sceneName, dataVersion, objects));
    }

    /**
     * Replaces or inserts the {@code THMB} section in an existing {@code .bpobj} file without
     * decompressing voxel assets. Passing {@code null} or empty removes the thumbnail section.
     */
    public static void replaceThumbnail(Path path, byte[] thumbnail) throws IOException {
        byte[] updated = replaceThumbnail(Files.readAllBytes(path), thumbnail);
        SafeFiles.write(path, updated);
    }

    /**
     * Replaces or inserts the {@code THMB} section in an encoded {@code BPO1} container without
     * decompressing voxel assets.
     */
    public static byte[] replaceThumbnail(byte[] archiveBytes, byte[] thumbnail) throws IOException {
        return replaceSection(archiveBytes, TAG_THMB, thumbnail);
    }

    /** Replaces or inserts the optional {@code ENTS} section in an existing {@code .bpobj} file. */
    public static void replaceEntities(Path path, byte[] entities) throws IOException {
        byte[] updated = replaceEntities(Files.readAllBytes(path), entities);
        SafeFiles.write(path, updated);
    }

    /** Replaces or inserts the optional {@code ENTS} section in an encoded {@code BPO1} container. */
    public static byte[] replaceEntities(byte[] archiveBytes, byte[] entities) throws IOException {
        return replaceSection(archiveBytes, TAG_ENTS, entities);
    }

    /** Returns the raw bytes of the optional {@code ENTS} section, or {@code null} when absent. */
    public static byte[] readEntities(byte[] archiveBytes) throws IOException {
        ParsedContainer container = parseContainer(archiveBytes);
        SectionSlice slice = container.sections.get(TAG_ENTS);
        return slice == null ? null : slice.copyBytes();
    }

    private static byte[] replaceSection(byte[] archiveBytes, String tag, byte[] payload) throws IOException {
        ParsedContainer container = parseContainer(archiveBytes);
        container.requireSection(TAG_HEAD);
        container.requireSection(TAG_PALT);
        container.requireSection(TAG_ASST);
        container.requireSection(TAG_OBJT);

        List<SectionChunk> sections = new ArrayList<>(container.sections.size() + 1);
        for (Map.Entry<String, SectionSlice> e : container.sections.entrySet()) {
            if (!tag.equals(e.getKey())) {
                sections.add(new SectionChunk(e.getKey(), e.getValue().copyBytes()));
            }
        }
        if (payload != null && payload.length > 0) {
            sections.add(new SectionChunk(tag, Arrays.copyOf(payload, payload.length)));
        }
        return packContainer(sections);
    }

    public static byte[] writeArchive(VoxelObjectArchive archive) {
        List<Block> palette = new ArrayList<>();
        Map<BlockKey, Integer> paletteIndex = new HashMap<>();

        List<EncodedAsset> uniqueAssets = new ArrayList<>();
        Map<ByteKey, Integer> assetDedup = new HashMap<>();

        List<ObjectEntry> entries = archive.entries();
        int[] entryAssetIndices = new int[entries.size()];

        for (int i = 0; i < entries.size(); i++) {
            VoxelObject obj = entries.get(i).object();
            byte[] rawAsset = encodeAssetBlocks(obj.blocks(), palette, paletteIndex);
            ByteKey assetKey = new ByteKey(rawAsset);
            Integer existingAsset = assetDedup.get(assetKey);
            if (existingAsset != null) {
                entryAssetIndices[i] = existingAsset;
            } else {
                int newIdx = uniqueAssets.size();
                byte[] framed = Lz4BlockCodec.compressFrame(rawAsset, rawAsset.length);
                uniqueAssets.add(new EncodedAsset(obj.blockCount(), framed));
                assetDedup.put(assetKey, newIdx);
                entryAssetIndices[i] = newIdx;
            }
        }

        List<SectionChunk> sections = new ArrayList<>(5);
        sections.add(new SectionChunk(TAG_HEAD, encodeHead(archive.header())));
        sections.add(new SectionChunk(TAG_PALT, encodePalette(palette)));
        sections.add(new SectionChunk(TAG_ASST, encodeAssets(uniqueAssets)));
        sections.add(new SectionChunk(TAG_OBJT, encodeObjects(entries, entryAssetIndices)));

        byte[] thumb = archive.thumbnail();
        if (thumb != null && thumb.length > 0) {
            sections.add(new SectionChunk(TAG_THMB, thumb));
        }

        return packContainer(sections);
    }

    public static VoxelObjectArchive read(Path path) throws IOException {
        return readArchive(Files.readAllBytes(path));
    }

    public static VoxelObjectArchive readArchive(byte[] data) throws IOException {
        ParsedContainer container = parseContainer(data);
        ArchiveHeader header = decodeHead(container.requireSection(TAG_HEAD));
        Block[] palette = decodePalette(container.requireSection(TAG_PALT));
        List<DecodedAsset> assets = decodeAllAssets(container.requireSection(TAG_ASST), palette);
        List<ParsedObjectSpec> specs = decodeObjectSpecs(container.requireSection(TAG_OBJT));
        byte[] thumbnail = container.optionalSection(TAG_THMB);

        List<ObjectEntry> entries = new ArrayList<>(specs.size());
        for (ParsedObjectSpec spec : specs) {
            if (spec.assetIndex < 0 || spec.assetIndex >= assets.size()) {
                throw new IOException("Invalid asset index: " + spec.assetIndex);
            }
            DecodedAsset asset = assets.get(spec.assetIndex);
            Map<BlockPos3i, ClipboardBlockEntry> blocks = asset.toBlockMap();
            VoxelObject obj = new VoxelObject(
                spec.id,
                spec.name,
                spec.pivot,
                blocks,
                spec.transform,
                spec.metadata,
                spec.objectType,
                spec.recipe,
                spec.rotationMode,
                spec.bakeRule
            );
            entries.add(new ObjectEntry(obj, spec.parentId, spec.assetIndex));
        }

        return new VoxelObjectArchive(header, entries, thumbnail, assets.size());
    }

    public static ArchiveSummary readSummary(Path path) throws IOException {
        return readSummary(Files.readAllBytes(path));
    }

    /**
     * Reads archive header, object summaries, and thumbnail without decompressing {@code ASST} voxels.
     */
    public static ArchiveSummary readSummary(byte[] data) throws IOException {
        ParsedContainer container = parseContainer(data);
        ArchiveHeader header = decodeHead(container.requireSection(TAG_HEAD));
        int assetCount = readAssetCountOnly(container.requireSection(TAG_ASST));
        List<ParsedObjectSpec> specs = decodeObjectSpecs(container.requireSection(TAG_OBJT));
        byte[] thumbnail = container.optionalSection(TAG_THMB);

        List<ObjectSummary> summaries = new ArrayList<>(specs.size());
        for (ParsedObjectSpec spec : specs) {
            summaries.add(new ObjectSummary(
                spec.id,
                spec.name,
                spec.parentId,
                spec.assetIndex,
                spec.blockCount,
                spec.pivot,
                spec.transform,
                spec.metadata,
                spec.objectType,
                spec.recipe != null ? spec.recipe.toSummaryString() : null
            ));
        }
        return new ArchiveSummary(header, assetCount, summaries, thumbnail);
    }

    /**
     * Track B streaming bake: transforms archived voxel assets straight into
     * {@link PackedBatchOperation} instances without constructing intermediate {@link VoxelObject} maps.
     */
    public static List<PackedBatchOperation> bakeToPackedBatches(
        byte[] data,
        String batchIdPrefix,
        String sourceId,
        int priority,
        boolean includeHidden
    ) throws IOException {
        ParsedContainer container = parseContainer(data);
        Block[] palette = decodePalette(container.requireSection(TAG_PALT));
        int[] globalPaletteIds = new int[palette.length];
        for (int i = 0; i < palette.length; i++) {
            globalPaletteIds[i] = GlobalBlockPalette.getOrCreateId(palette[i]);
        }

        List<byte[]> rawAssetFrames = readAssetFramesOnly(container.requireSection(TAG_ASST));
        List<ParsedObjectSpec> specs = decodeObjectSpecs(container.requireSection(TAG_OBJT));
        Map<Integer, DecodedPrimitives> assetCache = new HashMap<>();

        List<PackedBatchOperation> batches = new ArrayList<>(specs.size());
        for (int i = 0; i < specs.size(); i++) {
            ParsedObjectSpec spec = specs.get(i);
            if (!includeHidden && !spec.metadata.isVisible()) {
                continue;
            }
            if (spec.assetIndex < 0 || spec.assetIndex >= rawAssetFrames.size()) {
                throw new IOException("Invalid asset index: " + spec.assetIndex);
            }

            DecodedPrimitives prim = assetCache.get(spec.assetIndex);
            if (prim == null) {
                prim = decodeAssetPrimitives(rawAssetFrames.get(spec.assetIndex));
                assetCache.put(spec.assetIndex, prim);
            }

            int n = prim.count;
            long[] positions = new long[n];
            int[] ids = new int[n];

            BlockPos3i anchor = spec.pivot.floorBlock();
            if (spec.transform.isIdentity()) {
                for (int k = 0; k < n; k++) {
                    positions[k] = PackedPos.pack(anchor.getX() + prim.relX[k], anchor.getY() + prim.relY[k], anchor.getZ() + prim.relZ[k]);
                    ids[k] = globalPaletteIds[prim.paletteIndices[k]];
                }
            } else {
                // Placed objects go through the one bake rule (exact turns, block states turned too).
                Map<BlockPos3i, ClipboardBlockEntry> source = new HashMap<>(n * 2);
                for (int k = 0; k < n; k++) {
                    BlockPos3i rel = new BlockPos3i(prim.relX[k], prim.relY[k], prim.relZ[k]);
                    source.put(rel, new ClipboardBlockEntry(rel, palette[prim.paletteIndices[k]]));
                }
                VoxelObjectBaker.Bake bake = VoxelObjectBaker.bake(source, spec.pivot, spec.transform,
                    spec.rotationMode, VoxelObjectBaker.Options.defaults());
                positions = new long[bake.blocks().size()];
                ids = new int[positions.length];
                int k = 0;
                for (Map.Entry<BlockPos3i, ClipboardBlockEntry> e : bake.blocks().entrySet()) {
                    BlockPos3i w = e.getKey();
                    positions[k] = PackedPos.pack(w.getX(), w.getY(), w.getZ());
                    ids[k++] = GlobalBlockPalette.getOrCreateId(e.getValue().block());
                }
            }

            String batchId = (batchIdPrefix != null ? batchIdPrefix : "bpo") + "-" + spec.id;
            batches.add(new PackedBatchOperation(batchId, sourceId, priority, positions, ids));
        }

        return batches;
    }

    // -------------------------------------------------------------------------
    // Container TLV Packing / Parsing
    // -------------------------------------------------------------------------

    private static byte[] packContainer(List<SectionChunk> sections) {
        FastByteWriter dirWriter = new FastByteWriter(64 + sections.size() * 12);
        dirWriter.writeBytes(MAGIC, 0, MAGIC.length);
        dirWriter.writeShortBE(0); // reserved flags
        dirWriter.writeVarInt(sections.size());

        int payloadOffset = 0;
        for (SectionChunk s : sections) {
            byte[] tagBytes = s.tag.getBytes(StandardCharsets.US_ASCII);
            if (tagBytes.length != 4) {
                throw new IllegalArgumentException("Section tag must be 4 ASCII chars: " + s.tag);
            }
            dirWriter.writeBytes(tagBytes, 0, 4);
            dirWriter.writeVarInt(payloadOffset);
            dirWriter.writeVarInt(s.payload.length);
            payloadOffset += s.payload.length;
        }

        byte[] dirBytes = dirWriter.buffer();
        int dirLen = dirWriter.size();
        byte[] out = new byte[dirLen + payloadOffset];
        System.arraycopy(dirBytes, 0, out, 0, dirLen);
        int cursor = dirLen;
        for (SectionChunk s : sections) {
            System.arraycopy(s.payload, 0, out, cursor, s.payload.length);
            cursor += s.payload.length;
        }
        return out;
    }

    private static ParsedContainer parseContainer(byte[] data) throws IOException {
        if (!isArchive(data)) {
            throw new IOException("Invalid BPO1 magic header");
        }
        FastByteReader in = new FastByteReader(data);
        in.skip(4); // magic
        in.readShortBE(); // flags
        int sectionCount = in.readVarInt();
        if (sectionCount < 0 || sectionCount > 1024) {
            throw new IOException("Invalid section count: " + sectionCount);
        }

        List<DirectoryEntry> dirs = new ArrayList<>(sectionCount);
        for (int i = 0; i < sectionCount; i++) {
            String tag = new String(in.readBytes(4), StandardCharsets.US_ASCII);
            int relOffset = in.readVarInt();
            int len = in.readVarInt();
            dirs.add(new DirectoryEntry(tag, relOffset, len));
        }

        int payloadStart = in.position();
        Map<String, SectionSlice> map = new LinkedHashMap<>();
        for (DirectoryEntry d : dirs) {
            if (d.offset < 0 || d.length < 0 || payloadStart + d.offset + d.length > data.length) {
                throw new IOException("Corrupt section bounds for tag " + d.tag);
            }
            map.put(d.tag, new SectionSlice(data, payloadStart + d.offset, d.length));
        }
        return new ParsedContainer(map);
    }

    // -------------------------------------------------------------------------
    // HEAD
    // -------------------------------------------------------------------------

    private static byte[] encodeHead(ArchiveHeader header) {
        FastByteWriter out = new FastByteWriter(64);
        out.writeVarInt(FORMAT_VERSION);
        out.writeVarInt(header.dataVersion());
        out.writeLongBE(header.createdAtMillis());
        out.writeString(header.sceneName());
        return out.toRawBytes();
    }

    private static ArchiveHeader decodeHead(SectionSlice slice) throws IOException {
        FastByteReader in = slice.reader();
        int version = in.readVarInt();
        if (version != FORMAT_VERSION) {
            throw new IOException("Unsupported BPO1 HEAD version: " + version + " (this build reads " + FORMAT_VERSION + ")");
        }
        int dataVersion = in.readVarInt();
        long createdAt = in.readLongBE();
        String sceneName = in.readString();
        return new ArchiveHeader(version, dataVersion, createdAt, sceneName);
    }

    // -------------------------------------------------------------------------
    // PALT
    // -------------------------------------------------------------------------

    private static byte[] encodePalette(List<Block> palette) {
        FastByteWriter out = new FastByteWriter(Math.max(64, palette.size() * 32));
        out.writeVarInt(palette.size());
        for (Block block : palette) {
            out.writeString(block.getId());
            Map<String, String> props = block.getProperties();
            if (props == null || props.isEmpty()) {
                out.writeVarInt(0);
            } else {
                Map<String, String> sorted = new TreeMap<>(props);
                out.writeVarInt(sorted.size());
                for (Map.Entry<String, String> entry : sorted.entrySet()) {
                    out.writeString(entry.getKey());
                    out.writeString(entry.getValue());
                }
            }
            String dataKey = block.getDataKey();
            if (dataKey != null) {
                out.writeBoolean(true);
                out.writeString(dataKey);
            } else {
                out.writeBoolean(false);
            }
        }
        return out.toRawBytes();
    }

    private static Block[] decodePalette(SectionSlice slice) throws IOException {
        FastByteReader in = slice.reader();
        int size = in.readVarInt();
        Block[] palette = new Block[size];
        for (int i = 0; i < size; i++) {
            String id = in.readString();
            int propCount = in.readVarInt();
            Block base;
            if (propCount == 0) {
                base = SimpleBlock.of(id);
            } else {
                Map<String, String> props = new HashMap<>(propCount * 2);
                for (int p = 0; p < propCount; p++) {
                    props.put(in.readString(), in.readString());
                }
                base = SimpleBlock.of(id, props);
            }
            boolean hasDataKey = in.readBoolean();
            palette[i] = hasDataKey ? new DataKeyBlock(base, in.readString()) : base;
        }
        return palette;
    }

    // -------------------------------------------------------------------------
    // ASST
    // -------------------------------------------------------------------------

    private static byte[] encodeAssetBlocks(
        Map<BlockPos3i, ClipboardBlockEntry> blocks,
        List<Block> palette,
        Map<BlockKey, Integer> paletteIndex
    ) {
        List<Map.Entry<BlockPos3i, ClipboardBlockEntry>> sorted = new ArrayList<>(blocks.entrySet());
        Collections.sort(sorted, new Comparator<Map.Entry<BlockPos3i, ClipboardBlockEntry>>() {
            @Override
            public int compare(Map.Entry<BlockPos3i, ClipboardBlockEntry> a, Map.Entry<BlockPos3i, ClipboardBlockEntry> b) {
                BlockPos3i pa = a.getKey();
                BlockPos3i pb = b.getKey();
                int cmp = Integer.compare(pa.getY(), pb.getY());
                if (cmp != 0) return cmp;
                cmp = Integer.compare(pa.getZ(), pb.getZ());
                if (cmp != 0) return cmp;
                return Integer.compare(pa.getX(), pb.getX());
            }
        });

        FastByteWriter out = new FastByteWriter(Math.max(32, sorted.size() * 4));
        out.writeVarInt(sorted.size());
        int prevX = 0;
        int prevY = 0;
        int prevZ = 0;

        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> entry : sorted) {
            BlockPos3i pos = entry.getKey();
            ClipboardBlockEntry val = entry.getValue();
            int pIdx = internBlock(val.block(), palette, paletteIndex);
            EntityData entity = val.entityData();

            int x = pos.getX();
            int y = pos.getY();
            int z = pos.getZ();
            int dx = x - prevX;
            int dy = y - prevY;
            int dz = z - prevZ;

            int mask = ((dx != 0) ? 1 : 0)
                | ((dy != 0) ? 2 : 0)
                | ((dz != 0) ? 4 : 0)
                | ((entity != null) ? 8 : 0);

            out.writeByte(mask);
            if ((mask & 1) != 0) out.writeZigZagVarInt(dx);
            if ((mask & 2) != 0) out.writeZigZagVarInt(dy);
            if ((mask & 4) != 0) out.writeZigZagVarInt(dz);
            out.writeVarInt(pIdx);

            if (entity != null) {
                writeEntity(out, entity);
            }

            prevX = x;
            prevY = y;
            prevZ = z;
        }
        return out.toRawBytes();
    }

    private static byte[] encodeAssets(List<EncodedAsset> assets) {
        FastByteWriter out = new FastByteWriter(64 + assets.size() * 128);
        out.writeVarInt(assets.size());
        for (EncodedAsset asset : assets) {
            out.writeVarInt(asset.blockCount);
            out.writeVarInt(asset.framedBytes.length);
            out.writeBytes(asset.framedBytes, 0, asset.framedBytes.length);
        }
        return out.toRawBytes();
    }

    private static int readAssetCountOnly(SectionSlice slice) throws IOException {
        return slice.reader().readVarInt();
    }

    private static List<byte[]> readAssetFramesOnly(SectionSlice slice) throws IOException {
        FastByteReader in = slice.reader();
        int count = in.readVarInt();
        List<byte[]> frames = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            in.readVarInt(); // blockCount
            int len = in.readVarInt();
            frames.add(in.readBytes(len));
        }
        return frames;
    }

    private static List<DecodedAsset> decodeAllAssets(SectionSlice slice, Block[] palette) throws IOException {
        List<byte[]> frames = readAssetFramesOnly(slice);
        List<DecodedAsset> assets = new ArrayList<>(frames.size());
        for (byte[] framed : frames) {
            assets.add(decodeAssetFull(framed, palette));
        }
        return assets;
    }

    private static DecodedAsset decodeAssetFull(byte[] framed, Block[] palette) throws IOException {
        byte[] raw = Lz4BlockCodec.decompressFrame(framed);
        FastByteReader in = new FastByteReader(raw);
        int count = in.readVarInt();

        int[] xs = new int[count];
        int[] ys = new int[count];
        int[] zs = new int[count];
        Block[] blocks = new Block[count];
        EntityData[] entities = null;

        int prevX = 0;
        int prevY = 0;
        int prevZ = 0;
        for (int i = 0; i < count; i++) {
            int mask = in.readByte();
            if ((mask & 1) != 0) prevX += in.readZigZagVarInt();
            if ((mask & 2) != 0) prevY += in.readZigZagVarInt();
            if ((mask & 4) != 0) prevZ += in.readZigZagVarInt();
            int pIdx = in.readVarInt();
            if (pIdx < 0 || pIdx >= palette.length) {
                throw new IOException("Invalid palette index in ASST: " + pIdx);
            }
            xs[i] = prevX;
            ys[i] = prevY;
            zs[i] = prevZ;
            blocks[i] = palette[pIdx];
            if ((mask & 8) != 0) {
                if (entities == null) {
                    entities = new EntityData[count];
                }
                entities[i] = readEntity(in);
            }
        }
        return new DecodedAsset(count, xs, ys, zs, blocks, entities);
    }

    private static DecodedPrimitives decodeAssetPrimitives(byte[] framed) throws IOException {
        byte[] raw = Lz4BlockCodec.decompressFrame(framed);
        FastByteReader in = new FastByteReader(raw);
        int count = in.readVarInt();

        int[] xs = new int[count];
        int[] ys = new int[count];
        int[] zs = new int[count];
        int[] paletteIndices = new int[count];

        int prevX = 0;
        int prevY = 0;
        int prevZ = 0;
        for (int i = 0; i < count; i++) {
            int mask = in.readByte();
            if ((mask & 1) != 0) prevX += in.readZigZagVarInt();
            if ((mask & 2) != 0) prevY += in.readZigZagVarInt();
            if ((mask & 4) != 0) prevZ += in.readZigZagVarInt();
            int pIdx = in.readVarInt();
            xs[i] = prevX;
            ys[i] = prevY;
            zs[i] = prevZ;
            paletteIndices[i] = pIdx;
            if ((mask & 8) != 0) {
                skipEntity(in);
            }
        }
        return new DecodedPrimitives(count, xs, ys, zs, paletteIndices);
    }

    // -------------------------------------------------------------------------
    // OBJT
    // -------------------------------------------------------------------------

    private static byte[] encodeObjects(List<ObjectEntry> entries, int[] assetIndices) {
        FastByteWriter out = new FastByteWriter(128 + entries.size() * 96);
        out.writeVarInt(entries.size());
        for (int i = 0; i < entries.size(); i++) {
            ObjectEntry entry = entries.get(i);
            VoxelObject obj = entry.object();

            out.writeString(obj.id());
            out.writeString(obj.name());
            out.writeString(entry.parentId() != null ? entry.parentId() : "");
            out.writeVarInt(assetIndices[i]);
            out.writeVarInt(obj.blockCount());

            HalfBlockPos pivot = obj.pivot();
            out.writeZigZagVarInt(pivot.x2());
            out.writeZigZagVarInt(pivot.y2());
            out.writeZigZagVarInt(pivot.z2());

            Transform3d tr = obj.transform();
            out.writeDouble(tr.offsetX());
            out.writeDouble(tr.offsetY());
            out.writeDouble(tr.offsetZ());
            out.writeDouble(tr.angleX());
            out.writeDouble(tr.angleY());
            out.writeDouble(tr.angleZ());
            out.writeDouble(tr.scaleX());
            out.writeDouble(tr.scaleY());
            out.writeDouble(tr.scaleZ());
            out.writeVarInt((tr.mirrorX() ? 1 : 0) | (tr.mirrorY() ? 2 : 0) | (tr.mirrorZ() ? 4 : 0));
            out.writeString(obj.rotationMode().name());
            out.writeVarInt(obj.bakeRule());

            VoxelObjectMetadata meta = obj.metadata();
            out.writeString(meta.layerName());
            out.writeBoolean(meta.isVisible());
            out.writeBoolean(meta.isLocked());
            out.writeLongBE(meta.createdAt());
            out.writeString(meta.kind());
            out.writeString(meta.origin().name());
            out.writeDouble(meta.confidence());

            out.writeString(obj.objectType().id());
            writeRecipe(out, obj.recipe());
        }
        return out.toRawBytes();
    }

    private static ObjectOrigin parseOrigin(String name) {
        for (ObjectOrigin o : ObjectOrigin.values()) if (o.name().equals(name)) return o;
        return ObjectOrigin.UNKNOWN;
    }

    private static List<ParsedObjectSpec> decodeObjectSpecs(SectionSlice slice) throws IOException {
        FastByteReader in = slice.reader();
        int count = in.readVarInt();
        List<ParsedObjectSpec> specs = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String id = in.readString();
            String name = in.readString();
            String parentId = in.readString();
            int assetIdx = in.readVarInt();
            int blockCount = in.readVarInt();

            HalfBlockPos pivot = HalfBlockPos.ofDoubled(in.readZigZagVarInt(), in.readZigZagVarInt(), in.readZigZagVarInt());
            double ox = in.readDouble(), oy = in.readDouble(), oz = in.readDouble();
            double ax = in.readDouble(), ay = in.readDouble(), az = in.readDouble();
            double sx = in.readDouble(), sy = in.readDouble(), sz = in.readDouble();
            int mirrors = in.readVarInt();
            Transform3d transform = new Transform3d(ox, oy, oz, ax, ay, az, sx, sy, sz,
                (mirrors & 1) != 0, (mirrors & 2) != 0, (mirrors & 4) != 0);
            RotationMode rotationMode = parseRotationMode(in.readString());
            int bakeRule = in.readVarInt();

            String layerName = in.readString();
            boolean visible = in.readBoolean();
            boolean locked = in.readBoolean();
            long createdAt = in.readLongBE();
            VoxelObjectMetadata metadata = new VoxelObjectMetadata(layerName, visible, locked, createdAt, in.readString(),
                parseOrigin(in.readString()), in.readDouble());

            VoxelObjectType objectType = resolveObjectType(in.readString());
            ProceduralRecipe recipe = readRecipe(in);

            specs.add(new ParsedObjectSpec(
                id, name, parentId, assetIdx, blockCount, pivot, transform, rotationMode, bakeRule, metadata, objectType, recipe
            ));
        }
        return specs;
    }

    // -------------------------------------------------------------------------
    // Entity & Recipe Serialization Helpers
    // -------------------------------------------------------------------------

    private static void writeEntity(FastByteWriter out, EntityData entity) {
        out.writeString(entity.getEntityType() != null ? entity.getEntityType() : "");
        writeVector3f(out, entity.getPosition());
        writeVector3f(out, entity.getVelocity());
        Map<String, Object> nbt = entity.getNbtData();
        out.writeString((nbt == null || nbt.isEmpty()) ? "" : GSON.toJson(nbt));
    }

    private static EntityData readEntity(FastByteReader in) throws IOException {
        String type = in.readString();
        Vector3f pos = readVector3f(in);
        Vector3f vel = readVector3f(in);
        String nbtJson = in.readString();
        Map<String, Object> nbt = nbtJson.isEmpty()
            ? Collections.<String, Object>emptyMap()
            : GSON.<Map<String, Object>>fromJson(nbtJson, NBT_MAP_TYPE);
        return new ArchivedEntityData(type, pos, vel, nbt);
    }

    private static void skipEntity(FastByteReader in) throws IOException {
        in.readString(); // type
        in.skip(24);     // 6 floats (pos + vel)
        in.readString(); // nbtJson
    }

    private static void writeVector3f(FastByteWriter out, Vector3f v) {
        if (v == null) {
            out.writeIntBE(0);
            out.writeIntBE(0);
            out.writeIntBE(0);
        } else {
            out.writeIntBE(Float.floatToRawIntBits(v.getX()));
            out.writeIntBE(Float.floatToRawIntBits(v.getY()));
            out.writeIntBE(Float.floatToRawIntBits(v.getZ()));
        }
    }

    private static Vector3f readVector3f(FastByteReader in) throws IOException {
        float x = Float.intBitsToFloat(in.readIntBE());
        float y = Float.intBitsToFloat(in.readIntBE());
        float z = Float.intBitsToFloat(in.readIntBE());
        return new Vector3f(x, y, z);
    }

    private static void writeRecipe(FastByteWriter out, ProceduralRecipe recipe) {
        if (recipe == null) {
            out.writeBoolean(false);
            return;
        }
        out.writeBoolean(true);
        if (recipe instanceof ProceduralRecipe.ShapeGrammarRecipe) {
            out.writeByte(RECIPE_SHAPE_GRAMMAR);
        } else if (recipe instanceof ProceduralRecipe.NoiseTerrainRecipe) {
            out.writeByte(RECIPE_NOISE_TERRAIN);
        } else if (recipe instanceof ProceduralRecipe.ShapeFieldRecipe) {
            out.writeByte(RECIPE_SHAPE_FIELD);
        } else {
            out.writeByte(RECIPE_GENERIC);
        }

        out.writeString(recipe.id());
        out.writeString(recipe.ruleType());
        out.writeDouble(recipe.confidence());
        Map<String, String> params = recipe.parameters();
        if (params == null || params.isEmpty()) {
            out.writeVarInt(0);
        } else {
            Map<String, String> sorted = new TreeMap<>(params);
            out.writeVarInt(sorted.size());
            for (Map.Entry<String, String> e : sorted.entrySet()) {
                out.writeString(e.getKey());
                out.writeString(e.getValue());
            }
        }

        if (recipe instanceof ProceduralRecipe.ShapeGrammarRecipe) {
            ProceduralRecipe.ShapeGrammarRecipe sg = (ProceduralRecipe.ShapeGrammarRecipe) recipe;
            out.writeVarInt(sg.getPeriodX());
            out.writeVarInt(sg.getPeriodZ());
            out.writeVarInt(sg.getRepeatCountX());
            out.writeVarInt(sg.getRepeatCountZ());
        } else if (recipe instanceof ProceduralRecipe.NoiseTerrainRecipe) {
            ProceduralRecipe.NoiseTerrainRecipe nt = (ProceduralRecipe.NoiseTerrainRecipe) recipe;
            out.writeString(nt.getNoiseType());
            out.writeDouble(nt.getFrequency());
            out.writeDouble(nt.getAmplitude());
            out.writeVarInt(nt.getOctaves());
            out.writeDouble(nt.getRoughness());
        } else if (recipe instanceof ProceduralRecipe.ShapeFieldRecipe) {
            ProceduralRecipe.ShapeFieldRecipe sf = (ProceduralRecipe.ShapeFieldRecipe) recipe;
            out.writeString(sf.getShapeType());
            Map<String, Double> numbers = new TreeMap<>(sf.getShapeParameters());
            out.writeVarInt(numbers.size());
            for (Map.Entry<String, Double> e : numbers.entrySet()) {
                out.writeString(e.getKey());
                out.writeDouble(e.getValue());
            }
            out.writeBoolean(sf.isHollow());
            out.writeString(sf.getAxis());
            out.writeString(sf.getBlockState());
        }
    }

    private static ProceduralRecipe readRecipe(FastByteReader in) throws IOException {
        if (!in.readBoolean()) {
            return null;
        }
        int kind = in.readByte();
        String id = in.readString();
        String ruleType = in.readString();
        double confidence = in.readDouble();
        int paramCount = in.readVarInt();
        Map<String, String> params = new LinkedHashMap<>(paramCount * 2);
        for (int i = 0; i < paramCount; i++) {
            params.put(in.readString(), in.readString());
        }

        if (kind == RECIPE_SHAPE_GRAMMAR) {
            int px = in.readVarInt();
            int pz = in.readVarInt();
            int rx = in.readVarInt();
            int rz = in.readVarInt();
            return new ArchivedShapeGrammarRecipe(id, ruleType, confidence, params, px, pz, rx, rz);
        }
        if (kind == RECIPE_NOISE_TERRAIN) {
            String noiseType = in.readString();
            double freq = in.readDouble();
            double amp = in.readDouble();
            int octaves = in.readVarInt();
            double rough = in.readDouble();
            return new ArchivedNoiseTerrainRecipe(id, ruleType, confidence, params, noiseType, freq, amp, octaves, rough);
        }
        if (kind == RECIPE_SHAPE_FIELD) {
            String shapeType = in.readString();
            int count = in.readVarInt();
            Map<String, Double> numbers = new TreeMap<>();
            for (int i = 0; i < count; i++) numbers.put(in.readString(), in.readDouble());
            boolean hollow = in.readBoolean();
            String axis = in.readString();
            String blockState = in.readString();
            return new ShapeObjectRecipe(shapeType, numbers, hollow, axis, blockState);
        }
        return new ArchivedProceduralRecipe(id, ruleType, confidence, params);
    }

    private static VoxelObjectType resolveObjectType(String id) {
        for (VoxelObjectType t : VoxelObjectType.values()) {
            if (t.id().equals(id)) {
                return t;
            }
        }
        return VoxelObjectType.UNKNOWN;
    }

    private static int internBlock(Block block, List<Block> palette, Map<BlockKey, Integer> paletteIndex) {
        BlockKey key = new BlockKey(block.getId(), block.getProperties(), block.getDataKey());
        Integer existing = paletteIndex.get(key);
        if (existing != null) {
            return existing;
        }
        int idx = palette.size();
        palette.add(block);
        paletteIndex.put(key, idx);
        return idx;
    }

    // -------------------------------------------------------------------------
    // Internal Value Objects
    // -------------------------------------------------------------------------

    private static final class SectionChunk {
        final String tag;
        final byte[] payload;

        SectionChunk(String tag, byte[] payload) {
            this.tag = tag;
            this.payload = payload;
        }
    }

    private static final class DirectoryEntry {
        final String tag;
        final int offset;
        final int length;

        DirectoryEntry(String tag, int offset, int length) {
            this.tag = tag;
            this.offset = offset;
            this.length = length;
        }
    }

    private static final class SectionSlice {
        final byte[] data;
        final int offset;
        final int length;

        SectionSlice(byte[] data, int offset, int length) {
            this.data = data;
            this.offset = offset;
            this.length = length;
        }

        FastByteReader reader() {
            return new FastByteReader(data, offset, length);
        }

        byte[] copyBytes() {
            return Arrays.copyOfRange(data, offset, offset + length);
        }
    }

    private static final class ParsedContainer {
        final Map<String, SectionSlice> sections;

        ParsedContainer(Map<String, SectionSlice> sections) {
            this.sections = sections;
        }

        SectionSlice requireSection(String tag) throws IOException {
            SectionSlice s = sections.get(tag);
            if (s == null) {
                throw new IOException("Missing required BPO1 section: " + tag);
            }
            return s;
        }

        byte[] optionalSection(String tag) {
            SectionSlice s = sections.get(tag);
            return s != null ? s.copyBytes() : null;
        }
    }

    private static final class EncodedAsset {
        final int blockCount;
        final byte[] framedBytes;

        EncodedAsset(int blockCount, byte[] framedBytes) {
            this.blockCount = blockCount;
            this.framedBytes = framedBytes;
        }
    }

    private static final class DecodedAsset {
        final int count;
        final int[] xs;
        final int[] ys;
        final int[] zs;
        final Block[] blocks;
        final EntityData[] entities;

        DecodedAsset(int count, int[] xs, int[] ys, int[] zs, Block[] blocks, EntityData[] entities) {
            this.count = count;
            this.xs = xs;
            this.ys = ys;
            this.zs = zs;
            this.blocks = blocks;
            this.entities = entities;
        }

        Map<BlockPos3i, ClipboardBlockEntry> toBlockMap() {
            Map<BlockPos3i, ClipboardBlockEntry> map = new HashMap<>(count * 2);
            for (int i = 0; i < count; i++) {
                BlockPos3i pos = new BlockPos3i(xs[i], ys[i], zs[i]);
                EntityData ent = entities != null ? entities[i] : null;
                map.put(pos, new ClipboardBlockEntry(pos, blocks[i], ent));
            }
            return map;
        }
    }

    private static RotationMode parseRotationMode(String s) {
        for (RotationMode m : RotationMode.values()) if (m.name().equals(s)) return m;
        return RotationMode.SHEAR;
    }

    private static final class DecodedPrimitives {
        final int count;
        final int[] relX;
        final int[] relY;
        final int[] relZ;
        final int[] paletteIndices;

        DecodedPrimitives(int count, int[] relX, int[] relY, int[] relZ, int[] paletteIndices) {
            this.count = count;
            this.relX = relX;
            this.relY = relY;
            this.relZ = relZ;
            this.paletteIndices = paletteIndices;
        }
    }

    private static final class ParsedObjectSpec {
        final String id;
        final String name;
        final String parentId;
        final int assetIndex;
        final int blockCount;
        final HalfBlockPos pivot;
        final Transform3d transform;
        final RotationMode rotationMode;
        final int bakeRule;
        final VoxelObjectMetadata metadata;
        final VoxelObjectType objectType;
        final ProceduralRecipe recipe;

        ParsedObjectSpec(
            String id,
            String name,
            String parentId,
            int assetIndex,
            int blockCount,
            HalfBlockPos pivot,
            Transform3d transform,
            RotationMode rotationMode,
            int bakeRule,
            VoxelObjectMetadata metadata,
            VoxelObjectType objectType,
            ProceduralRecipe recipe
        ) {
            this.id = id;
            this.name = name;
            this.parentId = parentId;
            this.assetIndex = assetIndex;
            this.blockCount = blockCount;
            this.pivot = pivot;
            this.transform = transform;
            this.rotationMode = rotationMode;
            this.bakeRule = bakeRule;
            this.metadata = metadata;
            this.objectType = objectType;
            this.recipe = recipe;
        }
    }

    private static final class BlockKey {
        final String id;
        final Map<String, String> sortedProps;
        final String dataKey;
        final int hash;

        BlockKey(String id, Map<String, String> props, String dataKey) {
            this.id = id;
            this.sortedProps = (props == null || props.isEmpty())
                ? Collections.<String, String>emptyMap()
                : new TreeMap<>(props);
            this.dataKey = dataKey;
            int h = 31 * id.hashCode() + this.sortedProps.hashCode();
            this.hash = 31 * h + (dataKey != null ? dataKey.hashCode() : 0);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof BlockKey)) return false;
            BlockKey other = (BlockKey) o;
            return id.equals(other.id)
                && sortedProps.equals(other.sortedProps)
                && (dataKey == null ? other.dataKey == null : dataKey.equals(other.dataKey));
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    private static final class ByteKey {
        final byte[] bytes;
        final int hash;

        ByteKey(byte[] bytes) {
            this.bytes = bytes;
            this.hash = Arrays.hashCode(bytes);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof ByteKey)) return false;
            return Arrays.equals(bytes, ((ByteKey) o).bytes);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    private static final class DataKeyBlock implements Block {
        private final Block delegate;
        private final String dataKey;

        DataKeyBlock(Block delegate, String dataKey) {
            this.delegate = delegate;
            this.dataKey = dataKey;
        }

        @Override
        public String getId() {
            return delegate.getId();
        }

        @Override
        public Map<String, String> getProperties() {
            return delegate.getProperties();
        }

        @Override
        public Block withProperty(String name, String value) {
            return new DataKeyBlock(delegate.withProperty(name, value), dataKey);
        }

        @Override
        public String getDataKey() {
            return dataKey;
        }
    }

    private static final class ArchivedEntityData implements EntityData {
        private final String entityType;
        private final Vector3f position;
        private final Vector3f velocity;
        private final Map<String, Object> nbtData;

        ArchivedEntityData(String entityType, Vector3f position, Vector3f velocity, Map<String, Object> nbtData) {
            this.entityType = entityType;
            this.position = position;
            this.velocity = velocity;
            this.nbtData = Collections.unmodifiableMap(new LinkedHashMap<>(nbtData));
        }

        @Override
        public String getEntityType() {
            return entityType;
        }

        @Override
        public Vector3f getPosition() {
            return position;
        }

        @Override
        public Vector3f getVelocity() {
            return velocity;
        }

        @Override
        public Map<String, Object> getNbtData() {
            return nbtData;
        }

        @Override
        @SuppressWarnings("unchecked")
        public EntityData withNbt(Object nbt) {
            Map<String, Object> next = (nbt instanceof Map)
                ? (Map<String, Object>) nbt
                : Collections.<String, Object>emptyMap();
            return new ArchivedEntityData(entityType, position, velocity, next);
        }
    }

    private static class ArchivedProceduralRecipe implements ProceduralRecipe {
        protected final String id;
        protected final String ruleType;
        protected final double confidence;
        protected final Map<String, String> parameters;

        ArchivedProceduralRecipe(String id, String ruleType, double confidence, Map<String, String> parameters) {
            this.id = id;
            this.ruleType = ruleType;
            this.confidence = confidence;
            this.parameters = Collections.unmodifiableMap(new LinkedHashMap<>(parameters));
        }

        @Override public String id() { return id; }
        @Override public String ruleType() { return ruleType; }
        @Override public double confidence() { return confidence; }
        @Override public Map<String, String> parameters() { return parameters; }
        @Override public String toSummaryString() {
            return ruleType + "(conf=" + confidence + ", params=" + parameters + ")";
        }
    }

    private static final class ArchivedShapeGrammarRecipe extends ArchivedProceduralRecipe
        implements ProceduralRecipe.ShapeGrammarRecipe {

        private final int periodX;
        private final int periodZ;
        private final int repeatCountX;
        private final int repeatCountZ;

        ArchivedShapeGrammarRecipe(
            String id,
            String ruleType,
            double confidence,
            Map<String, String> parameters,
            int periodX,
            int periodZ,
            int repeatCountX,
            int repeatCountZ
        ) {
            super(id, ruleType, confidence, parameters);
            this.periodX = periodX;
            this.periodZ = periodZ;
            this.repeatCountX = repeatCountX;
            this.repeatCountZ = repeatCountZ;
        }

        @Override public int getPeriodX() { return periodX; }
        @Override public int getPeriodZ() { return periodZ; }
        @Override public int getRepeatCountX() { return repeatCountX; }
        @Override public int getRepeatCountZ() { return repeatCountZ; }
        @Override public ShapeGrammarRecipe withRepeatCount(int newRepeatX, int newRepeatZ) {
            return new ArchivedShapeGrammarRecipe(id, ruleType, confidence, parameters, periodX, periodZ, newRepeatX, newRepeatZ);
        }
    }

    private static final class ArchivedNoiseTerrainRecipe extends ArchivedProceduralRecipe
        implements ProceduralRecipe.NoiseTerrainRecipe {

        private final String noiseType;
        private final double frequency;
        private final double amplitude;
        private final int octaves;
        private final double roughness;

        ArchivedNoiseTerrainRecipe(
            String id,
            String ruleType,
            double confidence,
            Map<String, String> parameters,
            String noiseType,
            double frequency,
            double amplitude,
            int octaves,
            double roughness
        ) {
            super(id, ruleType, confidence, parameters);
            this.noiseType = noiseType;
            this.frequency = frequency;
            this.amplitude = amplitude;
            this.octaves = octaves;
            this.roughness = roughness;
        }

        @Override public String getNoiseType() { return noiseType; }
        @Override public double getFrequency() { return frequency; }
        @Override public double getAmplitude() { return amplitude; }
        @Override public int getOctaves() { return octaves; }
        @Override public double getRoughness() { return roughness; }
    }
}
