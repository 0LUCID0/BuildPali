package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.ImagePalette;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.edit.paint.BlockPicture;
import dev.buildpali.core.logic.edit.paint.MapArt;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Direction;

import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * {@code /bp generate image}: a picture from buildpali/heightmaps in blocks ({@link BlockPicture}), see-through pixels left
 * empty. Flat, it lies in the layer under your feet from a block ahead, its top edge farthest away; as a wall it stands two
 * blocks ahead; both run to your right. For a map ({@link MapArt}) it lies with its top to the north, as maps are drawn.
 * One session: one undo takes it back.
 */
public final class ImageBlocks {

    public static final int ERR_NO_IMAGE = -1;
    public static final int ERR_TOO_LARGE = -2;
    public static final int ERR_NO_BLOCKS = -3;

    /** Longest side of a picture, in blocks. */
    public static final int MAX_SIDE = 256;

    private ImageBlocks() {}

    /** How a map is to see the picture: not at all, on level ground, or with steps that shade it. */
    public enum ForMap { NO, FLAT, STEPS }

    /**
     * What to lay.
     *
     * @param width  blocks across (the height follows the picture's shape); 0 keeps one block a pixel
     * @param mixing how colours no block has are made of several
     * @param named  the building blocks to use, or null for the picture blocks
     * @param at     where the bottom left block goes (for a map the north-west one), or null for in front of the player
     */
    public record Picture(String file, int width, boolean wall, BlockPicture.Mixing mixing, Predicate<String> named,
                          ForMap forMap, int[] at) {}

    /** @return 1 when queued, or a negative {@code ERR_*} code (the player has been told why) */
    public static int place(ServerPlayerEntity player, Picture picture) {
        int[][] argb;
        try {
            argb = Heightmaps.loadArgb(picture.file());
        } catch (IOException | IllegalArgumentException e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", e), false);
            return ERR_NO_IMAGE;
        }
        int iw = argb.length, ih = iw == 0 ? 0 : argb[0].length;
        if (iw == 0 || ih == 0) return ERR_NO_IMAGE;
        int w = picture.width() > 0 ? picture.width() : iw;
        int h = Math.max(1, (int) Math.round(ih * (double) w / iw));
        if (w > MAX_SIDE || h > MAX_SIDE) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.gen.image.too_large",
                "width", String.valueOf(w), "height", String.valueOf(h), "max", String.valueOf(MAX_SIDE)), false);
            return ERR_TOO_LARGE;
        }
        String id = player.getUuidAsString();
        Map<String, Integer> palette = picture.forMap() == ForMap.NO ? ImagePalette.colorsFor(id, picture.named())
            : MapArt.palette(PlatformBlockInfo.get().mapColors(), picture.named(), picture.forMap() == ForMap.STEPS);
        if (palette.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.gen.image.no_blocks"), false);
            return ERR_NO_BLOCKS;
        }
        String[][] cells = BlockPicture.of(argb, w, h, picture.mixing(), palette);
        Map<BlockPos3i, String> blocks = picture.forMap() == ForMap.NO ? inFront(player, picture, cells) : northUp(player, picture, cells);
        int top = 0;
        for (BlockPos3i p : blocks.keySet()) top = Math.max(top, p.getY());
        if (top >= player.getServerWorld().getTopY()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.gen.image.too_high", "y", String.valueOf(top)), false);
            return ERR_TOO_LARGE;
        }
        SessionEditRunner.apply(player, session -> {
            Map<String, FabricBlockImpl> made = new HashMap<>();
            blocks.forEach((pos, block) -> session.setBlock(pos, made.computeIfAbsent(block, FabricBlockImpl::new)));
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.gen.image.done",
                "count", String.valueOf(blocks.size()), "width", String.valueOf(w), "height", String.valueOf(h)), false);
        });
        return 1;
    }

    /** Flat or standing, running to the player's right. */
    private static Map<BlockPos3i, String> inFront(ServerPlayerEntity player, Picture picture, String[][] cells) {
        Direction facing = player.getHorizontalFacing();
        int fx = facing.getOffsetX(), fz = facing.getOffsetZ();
        int rx = -fz, rz = fx;   // your right
        BlockPos3i feet = Placement.resolve(player);
        int ahead = picture.wall() ? 2 : 1;
        BlockPos3i from = picture.at() != null ? BlockPos3i.of(picture.at()[0], picture.at()[1], picture.at()[2])
            : BlockPos3i.of(feet.getX() + ahead * fx, feet.getY() - (picture.wall() ? 0 : 1), feet.getZ() + ahead * fz);
        Map<BlockPos3i, String> out = new LinkedHashMap<>();
        int h = cells[0].length;
        for (int x = 0; x < cells.length; x++) {
            for (int y = 0; y < h; y++) {
                if (cells[x][y] == null) continue;
                int row = h - 1 - y;   // 0 = the picture's bottom row
                out.put(picture.wall()
                    ? BlockPos3i.of(from.getX() + x * rx, from.getY() + row, from.getZ() + x * rz)
                    : BlockPos3i.of(from.getX() + row * fx + x * rx, from.getY(), from.getZ() + row * fz + x * rz), cells[x][y]);
            }
        }
        return out;
    }

    /** Lying with its top to the north, one more row north of it for the map to shade the first row against. */
    private static Map<BlockPos3i, String> northUp(ServerPlayerEntity player, Picture picture, String[][] cells) {
        BlockPos3i feet = Placement.resolve(player);
        BlockPos3i corner = picture.at() != null ? BlockPos3i.of(picture.at()[0], picture.at()[1], picture.at()[2])
            : BlockPos3i.of(feet.getX() + 1, feet.getY() - 1, feet.getZ() + 1);
        int[][] heights = MapArt.heights(cells);
        Map<BlockPos3i, String> out = new LinkedHashMap<>();
        for (int x = 0; x < cells.length; x++) {
            for (int row = -1; row < cells[x].length; row++) {
                String cell = cells[x][Math.max(row, 0)];
                if (cell == null) continue;
                out.put(BlockPos3i.of(corner.getX() + x, corner.getY() + heights[x][row + 1], corner.getZ() + row), MapArt.block(cell));
            }
        }
        return out;
    }
}
