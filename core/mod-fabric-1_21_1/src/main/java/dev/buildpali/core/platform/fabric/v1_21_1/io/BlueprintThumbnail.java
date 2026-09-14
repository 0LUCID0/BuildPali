package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import dev.buildpali.api.world.Block;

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

    /** Voxel cells kept before a large blueprint is sampled coarser (one byte each). */
    private static final long MAX_CELLS = 4_000_000L;

    private static final double INV_SQRT2 = 1 / Math.sqrt(2);
    private static final double INV_SQRT6 = 1 / Math.sqrt(6);

    private static final int FACE_EAST = 0, FACE_TOP = 1, FACE_SOUTH = 2;

    private BlueprintThumbnail() {}

    /** @return size*size ABGR pixels, row-major, top row first */
    public static int[] render(Clipboard clipboard, int size) {
        int[] out = new int[Math.max(0, size) * Math.max(0, size)];
        if (clipboard == null || clipboard.getBlockCount() == 0 || size <= 0) return out;
        List<ClipboardBlockEntry> entries = clipboard.streamBlocks().collect(Collectors.toList());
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
        byte[] grid = new byte[gw * gh * gl];
        List<MapColor> palette = new ArrayList<>();
        palette.add(null);
        Map<MapColor, Integer> paletteIndex = new HashMap<>();
        Map<String, MapColor> colors = new HashMap<>();
        for (ClipboardBlockEntry e : entries) {
            MapColor c = colors.computeIfAbsent(e.block().getId() + e.block().getProperties(),
                    key -> mapColor(e.block()));
            if (c == null || c == MapColor.CLEAR) continue;
            Integer idx = paletteIndex.get(c);
            if (idx == null) {
                idx = palette.size();
                palette.add(c);
                paletteIndex.put(c, idx);
            }
            BlockPos3i p = e.position();
            int x = (p.getX() - minX) / k, y = (p.getY() - minY) / k, z = (p.getZ() - minZ) / k;
            grid[(y * gl + z) * gw + x] = (byte) (int) idx;
        }

        // screen right = (1,0,-1)/√2 (east to the right), screen up = (-1,2,-1)/√6;
        // fit the box's projection into the square with a small margin
        double cx = gw / 2.0, cy = gh / 2.0, cz = gl / 2.0;
        double spanRight = (gw + gl) * INV_SQRT2, spanUp = (gw + 2.0 * gh + gl) * INV_SQRT6;
        double scale = Math.max(spanRight, spanUp) / (size * 0.94);   // voxels per pixel
        double reach = gw + gh + gl;                                   // starts every ray outside
        for (int py = 0; py < size; py++) {
            for (int px = 0; px < size; px++) {
                double a = (px + 0.5 - size / 2.0) * scale;
                double b = (size / 2.0 - (py + 0.5)) * scale;
                double ox = cx + a * INV_SQRT2 - b * INV_SQRT6 + reach;
                double oy = cy + 2 * b * INV_SQRT6 + reach;
                double oz = cz - a * INV_SQRT2 - b * INV_SQRT6 + reach;
                int hit = march(grid, gw, gh, gl, ox, oy, oz);
                if (hit < 0) continue;
                MapColor c = palette.get(hit >> 2);
                MapColor.Brightness shade = switch (hit & 3) {
                    case FACE_TOP -> MapColor.Brightness.HIGH;
                    case FACE_SOUTH -> MapColor.Brightness.NORMAL;
                    default -> MapColor.Brightness.LOW;
                };
                out[py * size + px] = c.getRenderColor(shade);
            }
        }
        return out;
    }

    /**
     * Marches a ray from (ox,oy,oz) along (-1,-1,-1) through the grid (Amanatides-Woo).
     *
     * @return {@code paletteIndex << 2 | face} of the first filled voxel, or -1 on a miss
     */
    private static int march(byte[] grid, int gw, int gh, int gl, double ox, double oy, double oz) {
        // the ray enters through the box's east, top or south plane — the latest of the three
        double tx = ox - gw, ty = oy - gh, tz = oz - gl;
        double tEnter = Math.max(tx, Math.max(ty, tz));
        double tExit = Math.min(ox, Math.min(oy, oz));
        if (tEnter >= tExit) return -1;
        int face = tEnter == ty ? FACE_TOP : tEnter == tx ? FACE_EAST : FACE_SOUTH;
        double t = tEnter + 1e-9;
        int x = clamp((int) Math.floor(ox - t), gw), y = clamp((int) Math.floor(oy - t), gh),
            z = clamp((int) Math.floor(oz - t), gl);
        // t at which the ray crosses each cell's lower boundary
        double nextX = ox - x, nextY = oy - y, nextZ = oz - z;
        while (true) {
            int v = grid[(y * gl + z) * gw + x] & 0xFF;
            if (v != 0) return v << 2 | face;
            if (nextY <= nextX && nextY <= nextZ) {
                if (--y < 0) return -1;
                nextY += 1; face = FACE_TOP;
            } else if (nextX <= nextZ) {
                if (--x < 0) return -1;
                nextX += 1; face = FACE_EAST;
            } else {
                if (--z < 0) return -1;
                nextZ += 1; face = FACE_SOUTH;
            }
        }
    }

    private static long ceilDiv(long a, int b) {
        return (a + b - 1) / b;
    }

    private static int clamp(int v, int n) {
        return v < 0 ? 0 : v >= n ? n - 1 : v;
    }

    private static MapColor mapColor(Block block) {
        Identifier id = Identifier.tryParse(block.getId());
        if (id == null || !Registries.BLOCK.containsId(id)) return null;
        BlockState state = FabricBlockStates.withProperties(Registries.BLOCK.get(id).getDefaultState(), block.getProperties());
        if (state.isAir()) return null;
        // the map colour is fixed per state; the world/pos arguments are unused
        return state.getMapColor(null, null);
    }
}
