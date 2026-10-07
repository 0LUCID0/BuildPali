package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.accessor.SpriteContentsAccessor;
import dev.buildpali.core.logic.edit.Oklab;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ExperienceDroppingBlock;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.InfestedBlock;
import net.minecraft.block.RedstoneOreBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.EmptyBlockView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * What a block looks like, as one colour: the average of its top face's texture (tinted, as grass
 * and leaves are; averaged in linear light, see {@link Oklab}), read from the loaded resource pack — the same pixels the blueprint pictures
 * sample. {@link #buildingBlocks()} are the plain building blocks a gradient may step through:
 * opaque full cubes that don't fall, hold no block entity and aren't ores.
 */
public final class BlockTextureColors {

    private static final Set<String> NOT_FOR_BUILDING = Set.of(
        "minecraft:bedrock", "minecraft:barrier", "minecraft:command_block", "minecraft:chain_command_block",
        "minecraft:repeating_command_block", "minecraft:structure_block", "minecraft:jigsaw",
        "minecraft:reinforced_deepslate", "minecraft:budding_amethyst", "minecraft:spawner",
        "minecraft:trial_spawner", "minecraft:vault");

    private static final Map<Block, Integer> COLORS = new ConcurrentHashMap<>();
    private static volatile List<Block> building;

    private BlockTextureColors() {}

    /** The block's colour as 0xRRGGBB, or -1 when its texture can't be read. */
    public static int color(Block block) {
        if (block == null) return -1;
        return COLORS.computeIfAbsent(block, BlockTextureColors::sample);
    }

    /** The plain building blocks (see the class note), in registry order. */
    public static List<Block> buildingBlocks() {
        List<Block> known = building;
        if (known != null) return known;
        List<Block> out = new ArrayList<>();
        for (Block b : Registries.BLOCK) {
            String id = Registries.BLOCK.getId(b).toString();
            BlockState st = b.getDefaultState();
            if (NOT_FOR_BUILDING.contains(id) || st.hasBlockEntity() || b instanceof FallingBlock
                    || b instanceof ExperienceDroppingBlock || b instanceof RedstoneOreBlock || b instanceof InfestedBlock) {
                continue;
            }
            try {
                if (!st.isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN)) continue;
            } catch (RuntimeException e) {
                continue;
            }
            out.add(b);
        }
        building = Collections.unmodifiableList(out);
        return building;
    }

    /** The building block {@code ok} accepts whose colour is nearest {@code rgb}, or null. */
    public static Block nearest(int rgb, Predicate<Block> ok) {
        double[] want = Oklab.fromRgb(rgb);
        Block best = null;
        double bestD = Double.MAX_VALUE;
        for (Block b : buildingBlocks()) {
            if (ok != null && !ok.test(b)) continue;
            int c = color(b);
            if (c < 0) continue;
            double d = Oklab.pickDistanceSq(want, Oklab.fromRgbCached(c));
            if (d < bestD) {
                bestD = d;
                best = b;
            }
        }
        return best;
    }

    /** How far apart two colours look, as the server's colour patterns measure it ({@link Oklab}). */
    public static double distance(int a, int c) {
        return Oklab.distance(a, c);
    }

    private static int sample(Block block) {
        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            BlockState state = block.getDefaultState();
            BakedModel model = mc.getBlockRenderManager().getModel(state);
            BakedQuad quad = first(model.getQuads(state, Direction.UP, Random.create(42L)));
            if (quad == null) quad = first(model.getQuads(state, null, Random.create(42L)));
            Sprite sprite = quad != null ? quad.getSprite() : model.getParticleSprite();
            NativeImage image = ((SpriteContentsAccessor) sprite.getContents()).buildpali$getImage();
            if (image == null) return -1;
            int w = sprite.getContents().getWidth(), h = sprite.getContents().getHeight();
            // the game multiplies each texel by the tint before it is drawn, so tint first, then average
            int tint = -1;
            if (quad != null && quad.hasColor()) tint = mc.getBlockColors().getColor(state, null, null, quad.getTintIndex());
            int tr = tint == -1 ? 255 : (tint >> 16) & 0xFF, tg = tint == -1 ? 255 : (tint >> 8) & 0xFF, tb = tint == -1 ? 255 : tint & 0xFF;
            Oklab.Mean mean = new Oklab.Mean();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int abgr = image.getColor(x, y);
                    if ((abgr >>> 24) < 128) continue;
                    mean.add((abgr & 0xFF) * tr / 255, ((abgr >> 8) & 0xFF) * tg / 255, ((abgr >> 16) & 0xFF) * tb / 255);
                }
            }
            return mean.rgb();
        } catch (RuntimeException e) {
            return -1;
        }
    }

    private static BakedQuad first(List<BakedQuad> quads) {
        return quads == null || quads.isEmpty() ? null : quads.get(0);
    }
}
