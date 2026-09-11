package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * A top-down, map-style picture of a blueprint for the browser: each pixel is the
 * topmost visible block of its footprint cell, coloured with the block's map colour and
 * shaded by height against its northern neighbour — how a Minecraft map draws terrain.
 *
 * <p>Pixels are ABGR, the layout {@code MapColor.getRenderColor} returns and the
 * client's {@code NativeImage.setColor} takes. Empty columns are transparent.</p>
 */
public final class BlueprintThumbnail {

    private BlueprintThumbnail() {}

    /** @return size*size ABGR pixels, row-major with +Z downwards (north at the top) */
    public static int[] render(Clipboard clipboard, int size) {
        int[] out = new int[size * size];
        if (clipboard == null || clipboard.getBlockCount() == 0) return out;
        List<ClipboardBlockEntry> entries = clipboard.streamBlocks().collect(Collectors.toList());
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (ClipboardBlockEntry e : entries) {
            BlockPos3i p = e.position();
            minX = Math.min(minX, p.getX()); maxX = Math.max(maxX, p.getX());
            minZ = Math.min(minZ, p.getZ()); maxZ = Math.max(maxZ, p.getZ());
        }
        int w = maxX - minX + 1, l = maxZ - minZ + 1;

        // topmost visible block per footprint column (CLEAR map colour — glass, air — is skipped)
        int[] topY = new int[w * l];
        MapColor[] topColor = new MapColor[w * l];
        java.util.Arrays.fill(topY, Integer.MIN_VALUE);
        Map<String, MapColor> colors = new HashMap<>();
        for (ClipboardBlockEntry e : entries) {
            MapColor c = colors.computeIfAbsent(e.block().getId() + e.block().getProperties(),
                    k -> mapColor(e.block()));
            if (c == null || c == MapColor.CLEAR) continue;
            BlockPos3i p = e.position();
            int i = (p.getZ() - minZ) * w + (p.getX() - minX);
            if (p.getY() > topY[i]) {
                topY[i] = p.getY();
                topColor[i] = c;
            }
        }

        // fit the footprint into the square, centred, keeping its aspect ratio
        double scale = Math.max(w, l) / (double) size;
        int offX = (int) Math.floor((size - w / scale) / 2), offZ = (int) Math.floor((size - l / scale) / 2);
        for (int py = 0; py < size; py++) {
            for (int px = 0; px < size; px++) {
                int x = (int) Math.floor((px - offX) * scale);
                int z = (int) Math.floor((py - offZ) * scale);
                if (x < 0 || z < 0 || x >= w || z >= l) continue;
                int i = z * w + x;
                if (topColor[i] == null) continue;
                MapColor.Brightness shade = MapColor.Brightness.NORMAL;
                if (z > 0 && topColor[i - w] != null) {
                    int north = topY[i - w];
                    if (topY[i] > north) shade = MapColor.Brightness.HIGH;
                    else if (topY[i] < north) shade = MapColor.Brightness.LOW;
                }
                out[py * size + px] = topColor[i].getRenderColor(shade);
            }
        }
        return out;
    }

    private static MapColor mapColor(dev.buildpali.api.world.Block block) {
        Identifier id = Identifier.tryParse(block.getId());
        if (id == null || !Registries.BLOCK.containsId(id)) return null;
        BlockState state = FabricBlockStates.withProperties(Registries.BLOCK.get(id).getDefaultState(), block.getProperties());
        if (state.isAir()) return null;
        // the map colour is fixed per state; the world/pos arguments are unused
        return state.getMapColor(null, null);
    }
}
