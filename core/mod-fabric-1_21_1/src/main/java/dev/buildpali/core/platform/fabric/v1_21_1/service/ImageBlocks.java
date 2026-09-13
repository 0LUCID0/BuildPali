package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.ImagePalette;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Direction;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * {@code /bp gen image <image> [width] [flat|wall]} — FastAsyncWorldEdit's //img: a picture
 * from buildpali/heightmaps in blocks, each pixel the concrete, wool or terracotta nearest its
 * colour ({@link ImagePalette}); see-through pixels stay empty. Flat, it lies in the layer
 * under your feet, starting a block ahead of you, its top edge farthest away; as a wall it
 * stands two blocks ahead, its bottom at your feet. Either way it runs to your right. One
 * session: one undo takes it back.
 */
public final class ImageBlocks {

    public static final int ERR_NO_IMAGE = -1;
    public static final int ERR_TOO_LARGE = -2;

    /** Longest side of a picture, in blocks. */
    public static final int MAX_SIDE = 256;

    private ImageBlocks() {}

    /**
     * @param width blocks across (the height follows the picture's shape); 0 keeps one block a pixel
     * @return 1 when queued, or a negative {@code ERR_*} code (the player has been told why)
     */
    public static int place(ServerPlayerEntity player, String name, int width, boolean wall) {
        int[][] argb;
        try {
            argb = Heightmaps.loadArgb(name);
        } catch (IOException | IllegalArgumentException e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())), false);
            return ERR_NO_IMAGE;
        }
        int iw = argb.length, ih = iw == 0 ? 0 : argb[0].length;
        if (iw == 0 || ih == 0) return ERR_NO_IMAGE;
        int w = width > 0 ? width : iw;
        int h = Math.max(1, (int) Math.round(ih * (double) w / iw));
        if (w > MAX_SIDE || h > MAX_SIDE) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.gen.image.too_large",
                "width", String.valueOf(w), "height", String.valueOf(h), "max", String.valueOf(MAX_SIDE)), false);
            return ERR_TOO_LARGE;
        }
        BlockPos3i at = Placement.resolve(player);
        Direction facing = player.getHorizontalFacing();
        int fx = facing.getOffsetX(), fz = facing.getOffsetZ();
        int rx = -fz, rz = fx;   // your right
        SessionEditRunner.apply(player, session -> {
            Map<String, FabricBlockImpl> blocks = new HashMap<>();
            int placed = 0;
            for (int x = 0; x < w; x++) {
                for (int y = 0; y < h; y++) {
                    // nearest pixel: the picture stretched to w by h
                    int px = Math.min(iw - 1, (int) ((x + 0.5) * iw / w));
                    int py = Math.min(ih - 1, (int) ((y + 0.5) * ih / h));
                    String id = ImagePalette.forPixel(argb[px][py], player.getUuidAsString());
                    if (id == null) continue;
                    int row = h - 1 - y;   // 0 = the picture's bottom row
                    BlockPos3i pos = wall
                        ? BlockPos3i.of(at.getX() + 2 * fx + x * rx, at.getY() + row, at.getZ() + 2 * fz + x * rz)
                        : BlockPos3i.of(at.getX() + (1 + row) * fx + x * rx, at.getY() - 1, at.getZ() + (1 + row) * fz + x * rz);
                    session.setBlock(pos, blocks.computeIfAbsent(id, k -> new FabricBlockImpl(k)));
                    placed++;
                }
            }
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.gen.image.done",
                "count", String.valueOf(placed), "width", String.valueOf(w), "height", String.valueOf(h)), false);
        });
        return 1;
    }
}
