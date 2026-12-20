package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.BlockColorTable;
import dev.buildpali.core.logic.object.VoxelObjectBaker;
import dev.buildpali.core.logic.util.Lz4BlockCodec;
import dev.buildpali.core.logic.util.Lz4BlockCodec.FastByteReader;
import dev.buildpali.core.logic.util.Lz4BlockCodec.FastByteWriter;
import dev.buildpali.core.logic.util.ThumbnailRaytracer;
import dev.buildpali.core.logic.util.ThumbnailRaytracer.BlockGeometry;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.EmptyBlockView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * An isometric picture of a blueprint for the browser, seen from above its south-east
 * corner the way a block item sits in the inventory: tops lit, south faces mid, east
 * faces dark, each block in its map colour. Every pixel marches a ray through the
 * blueprint's voxels (orthographic, direction -(1,1,1)) and takes the first face it hits.
 *
 * <p>Pixels are ABGR, the layout {@code MapColor.getRenderColor} returns and the
 * client's {@code NativeImage.setColor} takes. Pixels that miss are transparent, as are
 * blocks without a map colour (air, glass).</p>
 */
public final class BlueprintThumbnail {

    /** Voxel cells kept before a large blueprint is sampled coarser (one int each). */
    private static final long MAX_CELLS = 4_000_000L;

    private BlueprintThumbnail() {}

    private static final byte[] THUMB_MAGIC = new byte[]{'B', 'P', 'T', '1'};
    public static final int MAX_THUMBNAIL_DIM = 256;

    /** Decoded ABGR thumbnail bitmap stored in an archive's {@code THMB} section. */
    public record DecodedThumbnail(int width, int height, int[] abgrPixels) {}

    /** @return size*size ABGR pixels, row-major, top row first (classic isometric MapColor view) */
    public static int[] render(Clipboard clipboard, int size) {
        if (clipboard == null || clipboard.getBlockCount() == 0 || size <= 0) {
            return new int[Math.max(0, size) * Math.max(0, size)];
        }
        return renderEntries(clipboard.streamBlocks().collect(Collectors.toList()), size, null, false);
    }

    /**
     * Renders an enhanced thumbnail using the player's resource-pack {@link BlockColorTable},
     * optimal 4-corner facade selection, slightly tilted camera rays, voxel AO, and smooth
     * silhouette anti-aliasing. Intended for large schematics and archive thumbnails.
     */
    public static int[] renderEnhanced(Clipboard clipboard, int size, String playerUuid) {
        if (clipboard == null || clipboard.getBlockCount() == 0 || size <= 0) {
            return new int[Math.max(0, size) * Math.max(0, size)];
        }
        return renderEntries(
            clipboard.streamBlocks().collect(Collectors.toList()),
            size,
            BlockColorTable.forPlayer(playerUuid),
            true
        );
    }

    /** Renders a {@link VoxelObject} scene into a compressed {@code BPT1} {@code THMB} payload. */
    public static byte[] renderObjectArchiveThumbnail(Collection<VoxelObject> objects, int size) {
        return renderObjectArchiveThumbnail(objects, size, null);
    }

    /**
     * Renders a {@link VoxelObject} scene into a compressed {@code BPT1} {@code THMB} payload using the
     * player's pack {@link BlockColorTable} (falling back to vanilla pack colours, then {@link MapColor}).
     */
    public static byte[] renderObjectArchiveThumbnail(
        Collection<VoxelObject> objects,
        int size,
        String playerUuid
    ) {
        if (objects == null || objects.isEmpty() || size <= 0) {
            return null;
        }
        List<ClipboardBlockEntry> entries = new ArrayList<>();
        for (VoxelObject obj : objects) {
            if (obj == null || !obj.metadata().isVisible() || obj.blocks().isEmpty()) {
                continue;
            }
            entries.addAll(VoxelObjectBaker.bake(obj).blocks().values());
        }
        if (entries.isEmpty()) {
            return null;
        }
        int[] pixels = renderEntries(entries, size, BlockColorTable.forPlayer(playerUuid), true);
        return encodeAbgrThumbnail(size, size, pixels);
    }

    /** Encodes an ABGR bitmap using {@link Lz4BlockCodec} for archive {@code THMB} storage. */
    public static byte[] encodeAbgrThumbnail(int width, int height, int[] abgrPixels) {
        if (width <= 0 || height <= 0 || width > MAX_THUMBNAIL_DIM || height > MAX_THUMBNAIL_DIM
            || abgrPixels == null || abgrPixels.length < width * height) {
            return null;
        }
        FastByteWriter raw = new FastByteWriter(width * height * 4);
        int count = width * height;
        for (int i = 0; i < count; i++) {
            raw.writeIntBE(abgrPixels[i]);
        }
        byte[] framed = raw.toFramedBytes();
        FastByteWriter out = new FastByteWriter(8 + framed.length);
        out.writeBytes(THUMB_MAGIC, 0, THUMB_MAGIC.length);
        out.writeShortBE(width);
        out.writeShortBE(height);
        out.writeBytes(framed, 0, framed.length);
        return out.toRawBytes();
    }

    /** Decodes a {@code BPT1} thumbnail payload back into ABGR pixels. */
    public static DecodedThumbnail decodeAbgrThumbnail(byte[] encoded) throws IOException {
        if (encoded == null || encoded.length < 8
            || encoded[0] != THUMB_MAGIC[0] || encoded[1] != THUMB_MAGIC[1]
            || encoded[2] != THUMB_MAGIC[2] || encoded[3] != THUMB_MAGIC[3]) {
            throw new IOException("Invalid BPT1 thumbnail header");
        }
        FastByteReader in = new FastByteReader(encoded);
        in.skip(4);
        int width = in.readShortBE();
        int height = in.readShortBE();
        if (width <= 0 || height <= 0 || width > MAX_THUMBNAIL_DIM || height > MAX_THUMBNAIL_DIM) {
            throw new IOException("Invalid BPT1 dimensions: " + width + "x" + height);
        }
        byte[] raw = Lz4BlockCodec.decompressFrame(in.readBytes(in.remaining()));
        if (raw.length != width * height * 4) {
            throw new IOException("Thumbnail pixel byte count mismatch");
        }
        FastByteReader pxReader = new FastByteReader(raw);
        int[] pixels = new int[width * height];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = pxReader.readIntBE();
        }
        return new DecodedThumbnail(width, height, pixels);
    }

    /** @return size*size ABGR pixels, row-major, top row first */
    public static int[] renderEntries(Collection<ClipboardBlockEntry> entries, int size) {
        return renderEntries(entries, size, null, false);
    }

    private static int[] renderEntries(
        Collection<ClipboardBlockEntry> entries,
        int size,
        BlockColorTable colorTable,
        boolean enhanced
    ) {
        int[] out = new int[Math.max(0, size) * Math.max(0, size)];
        if (entries == null || entries.isEmpty() || size <= 0) return out;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (ClipboardBlockEntry e : entries) {
            BlockPos3i p = e.position();
            minX = Math.min(minX, p.getX()); maxX = Math.max(maxX, p.getX());
            minY = Math.min(minY, p.getY()); maxY = Math.max(maxY, p.getY());
            minZ = Math.min(minZ, p.getZ()); maxZ = Math.max(maxZ, p.getZ());
        }
        long w = maxX - minX + 1L, h = maxY - minY + 1L, l = maxZ - minZ + 1L;
        int k = 1;   // blocks per voxel edge
        while (ceilDiv(w, k) * ceilDiv(h, k) * ceilDiv(l, k) > MAX_CELLS) k++;
        int gw = (int) ceilDiv(w, k), gh = (int) ceilDiv(h, k), gl = (int) ceilDiv(l, k);

        // voxel grid of palette indices; 0 = empty
        int[] grid = new int[gw * gh * gl];
        List<int[]> palette = new ArrayList<>(); // [FACE_EAST, FACE_TOP, FACE_SOUTH] ABGR
        List<BlockGeometry> geometries = new ArrayList<>();
        palette.add(null);
        geometries.add(null);
        Map<String, Integer> paletteIndex = new HashMap<>();
        boolean fullResolution = (k == 1);
        int[] voteBalance = fullResolution ? null : new int[grid.length];

        for (ClipboardBlockEntry e : entries) {
            String key = e.block().getId() + e.block().getProperties();
            Integer idx = paletteIndex.get(key);
            if (idx == null) {
                BlockState state = resolveBlockState(e.block());
                int[] shades = resolveFaceShades(e.block(), state, colorTable);
                if (shades == null) {
                    paletteIndex.put(key, 0);
                    continue;
                }
                idx = palette.size();
                palette.add(shades);
                geometries.add(fullResolution ? resolveGeometry(state) : BlockGeometry.fullCube());
                paletteIndex.put(key, idx);
            }
            if (idx == 0) continue;
            BlockPos3i p = e.position();
            int x = (p.getX() - minX) / k, y = (p.getY() - minY) / k, z = (p.getZ() - minZ) / k;
            int cell = (y * gl + z) * gw + x;
            if (fullResolution) {
                grid[cell] = idx;
            } else if (voteBalance[cell] == 0) {
                grid[cell] = idx;
                voteBalance[cell] = 1;
            } else if (grid[cell] == idx) {
                voteBalance[cell]++;
            } else {
                voteBalance[cell]--;
            }
        }

        ThumbnailRaytracer.RenderOptions options;
        if (enhanced) {
            boolean[] fullCubes = new boolean[geometries.size()];
            for (int i = 1; i < geometries.size(); i++) {
                fullCubes[i] = geometries.get(i).fullOpaqueCube;
            }
            int corner = ThumbnailRaytracer.pickBestCorner(grid, gw, gh, gl, fullCubes);
            double[] ray = ThumbnailRaytracer.tiltedRayForCorner(corner);
            options = ThumbnailRaytracer.RenderOptions.enhanced(ray[0], ray[1], ray[2]);
        } else {
            options = ThumbnailRaytracer.RenderOptions.classic();
        }

        return ThumbnailRaytracer.render(
            grid, gw, gh, gl, geometries,
            (palIdx, face, u, v) -> palette.get(palIdx)[face],
            size,
            options
        );
    }

    private static BlockGeometry resolveGeometry(BlockState state) {
        if (state == null) return BlockGeometry.fullCube();
        if (state.isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN)) {
            return BlockGeometry.fullCube();
        }
        List<Box> boxes = state.getOutlineShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).getBoundingBoxes();
        if (!boxes.isEmpty()) {
            List<double[]> raw = new ArrayList<>(boxes.size());
            for (Box box : boxes) {
                raw.add(new double[]{box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ});
            }
            BlockGeometry geom = ThumbnailRaytracer.geometryFromBoxes(raw, false);
            return geom != null ? geom : BlockGeometry.fullCube();
        }
        if (!state.getFluidState().isEmpty()) {
            double fluidH = Math.max(0.125, Math.min(1.0, state.getFluidState().getHeight()));
            return BlockGeometry.ofBoxes(new double[]{0.0, 0.0, 0.0, 1.0, fluidH, 1.0}, false);
        }
        return BlockGeometry.fullCube();
    }

    private static int[] resolveFaceShades(Block block, BlockState state, BlockColorTable colorTable) {
        MapColor mc = state == null || state.isAir() ? null : state.getMapColor(null, null);
        if (colorTable != null && !colorTable.isEmpty()) {
            String id = block.getId() == null ? null : block.getId().toLowerCase(Locale.ROOT);
            int topRgb = colorTable.face(id, BlockColorTable.TOP);
            int sideRgb = colorTable.face(id, BlockColorTable.SIDE);
            if (topRgb >= 0 || sideRgb >= 0) {
                if (topRgb < 0) topRgb = sideRgb;
                if (sideRgb < 0) sideRgb = topRgb;
                if (mc == MapColor.CLEAR && topRgb < 0) {
                    return null;
                }
                return new int[]{
                    shadedAbgr(sideRgb, 0.68f), // FACE_EAST
                    shadedAbgr(topRgb, 1.00f),  // FACE_TOP
                    shadedAbgr(sideRgb, 0.82f), // FACE_SOUTH
                    shadedAbgr(sideRgb, 0.64f), // FACE_WEST
                    shadedAbgr(topRgb, 0.54f),  // FACE_BOTTOM
                    shadedAbgr(sideRgb, 0.78f)  // FACE_NORTH
                };
            }
        }
        if (mc == null || mc == MapColor.CLEAR) return null;
        return new int[]{
            mc.getRenderColor(MapColor.Brightness.LOW),
            mc.getRenderColor(MapColor.Brightness.HIGH),
            mc.getRenderColor(MapColor.Brightness.NORMAL),
            mc.getRenderColor(MapColor.Brightness.LOW),
            mc.getRenderColor(MapColor.Brightness.LOWEST),
            mc.getRenderColor(MapColor.Brightness.NORMAL)
        };
    }

    private static int shadedAbgr(int rgb, float shade) {
        int r = (int) (((rgb >> 16) & 0xFF) * shade);
        int g = (int) (((rgb >> 8) & 0xFF) * shade);
        int b = (int) ((rgb & 0xFF) * shade);
        return 0xFF000000 | (b << 16) | (g << 8) | r;
    }

    private static long ceilDiv(long a, int b) {
        return (a + b - 1) / b;
    }

    private static BlockState resolveBlockState(Block block) {
        Identifier id = Identifier.tryParse(block.getId());
        if (id == null || !Registries.BLOCK.containsId(id)) return null;
        return FabricBlockStates.withProperties(Registries.BLOCK.get(id).getDefaultState(), block.getProperties());
    }
}
