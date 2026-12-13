package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.BlockText;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/** Places block text ({@code /bp generate text}, the editor's text tool) in the world, with the font it asks for. */
public final class BlockTextPlacer {
    private static final int MAX_TEXT_BLOCKS = 250_000;

    private BlockTextPlacer() {}

    /**
     * Places {@code text} in blocks of {@code pat} centred on {@code c}, facing a reader who looks {@code facing}
     * (a horizontal direction; anything else is the player's facing), standing or lying on the floor.
     *
     * @return false when nothing was placed (blank or too long text, too many blocks, a bad pattern)
     */
    public static boolean place(ServerPlayerEntity player, String text, String pat, int scale, int depth, boolean floor,
                                String facing, String fontSpec, BlockPos c) {
        if (text == null || text.isBlank() || text.length() > 256) return false;
        scale = Math.clamp(scale, 1, 6);
        depth = Math.clamp(depth, 1, 8);
        Direction away = facing == null ? null : Direction.byName(facing);
        if (away == null || !away.getAxis().isHorizontal()) away = player.getHorizontalFacing();
        java.awt.Font awtFont = resolveTextToolFont(fontSpec == null || fontSpec.isBlank() ? "pixel" : fontSpec,
            12f + (scale - 1) * 3f);

        // the same layout the editor's preview draws (BlockText.placed: one place for both)
        List<BlockPos3i> at = BlockText.placed(text, scale, depth, BlockPos3i.of(c.getX(), c.getY(), c.getZ()),
            away.getOffsetX(), away.getOffsetZ(), floor, awtFont);
        if (at.size() > MAX_TEXT_BLOCKS) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.text.too_big",
                "count", String.valueOf(at.size()), "max", String.valueOf(MAX_TEXT_BLOCKS)), false);
            return false;
        }
        final Pattern pattern;
        try {
            pattern = PatternParser.parse(pat, ShapeBlockResolver::resolveBlock);
        } catch (IllegalArgumentException e) {
            return false;
        }
        SessionEditRunner.apply(player, session -> at.forEach(sp -> session.setBlockWithPattern(sp, pattern)));
        return true;
    }

    private static java.awt.Font resolveTextToolFont(String fontSpec, float pixelSize) {
        if (fontSpec == null || fontSpec.isBlank() || "pixel".equals(fontSpec)) {
            return null;
        }
        try {
            if ("suit".equals(fontSpec)) {
                try (InputStream in = BlockTextPlacer.class.getResourceAsStream("/assets/buildpali/font/suit_medium.ttf")) {
                    if (in == null) return null;
                    return java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, in).deriveFont(pixelSize);
                }
            }
            if (fontSpec.contains("..") || fontSpec.contains("/") || fontSpec.contains("\\")) {
                return null;
            }
            Path fontsDir = net.fabricmc.loader.api.FabricLoader.getInstance()
                .getConfigDir().resolve("buildpali").resolve("fonts").normalize();
            Path file = fontsDir.resolve(fontSpec).normalize();
            if (!file.startsWith(fontsDir) || !Files.isRegularFile(file)) {
                return null;
            }
            try (InputStream in = Files.newInputStream(file)) {
                return java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, in).deriveFont(pixelSize);
            }
        } catch (Exception ignored) {
            return null;
        }
    }
}
