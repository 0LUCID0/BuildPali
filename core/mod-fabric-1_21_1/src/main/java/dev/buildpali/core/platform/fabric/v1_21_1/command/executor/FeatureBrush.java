package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.service.VanillaGeneration;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.world.OverlayStructureWorld;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.registry.tag.BlockTags;

/**
 * WorldEdit's feature brush — and, given a tree, its forest brush: a vanilla configured
 * feature tried on the ground of {@code density}% of the columns under the brush. The ground
 * is the highest solid block under open air within the brush's reach. All the tries
 * generate into one {@link OverlayStructureWorld}, so they see each other (two trees don't
 * grow into one another), and what they make goes through the brush's session and mask.
 */
public final class FeatureBrush implements BrushTool {

    private final String featureId;
    private final int density;
    private int size;
    private Block material = new FabricBlockImpl("minecraft:air");

    /** @param density percent (1-100) of the columns under the brush that get a try */
    public FeatureBrush(int radius, String featureId, int density) {
        this.size = Math.clamp(radius, 1, dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits.brushRadius());
        this.featureId = featureId == null || featureId.isBlank() ? "minecraft:oak" : featureId.trim();
        this.density = Math.clamp(density, 1, 100);
    }

    public String getFeatureId() {
        return featureId;
    }

    @Override
    public String getBrushId() {
        return "feature";
    }

    @Override
    public String getDisplayName() {
        return "Feature (" + featureId + ", " + density + "%)";
    }

    @Override
    public void apply(BrushContext context) {
        if (!(context instanceof SessionBrushContext ctx)) return;
        ServerWorld world = ctx.mcWorld();
        Identifier id = Identifier.tryParse(featureId.contains(":") ? featureId : "minecraft:" + featureId);
        ConfiguredFeature<?, ?> feature = id == null ? null : VanillaGeneration.feature(world, id);
        if (feature == null) {
            ctx.sendKey("msg.brush.feature.unknown", "id", featureId);
            return;
        }
        if (VanillaGeneration.writesChunksDirectly(feature)) {
            ctx.sendMessage("§c" + featureId + " is an ore feature; ores write chunks directly and couldn't be undone");
            return;
        }
        OverlayStructureWorld overlay = new OverlayStructureWorld(world);
        BlockPos3i c = ctx.getTargetPos();
        Random random = world.getRandom();
        var generator = world.getChunkManager().getChunkGenerator();
        BlockPos.Mutable at = new BlockPos.Mutable();
        for (int dx = -size; dx <= size; dx++) {
            for (int dz = -size; dz <= size; dz++) {
                if (dx * dx + dz * dz > size * size || random.nextInt(100) >= density) continue;
                // down the column from just above the brush: the first solid block under open air
                boolean open = !solid(overlay.getBlockState(at.set(c.getX() + dx, c.getY() + size + 1, c.getZ() + dz)));
                for (int y = c.getY() + size; y >= c.getY() - size; y--) {
                    boolean isSolid = solid(overlay.getBlockState(at.set(c.getX() + dx, y, c.getZ() + dz)));
                    if (isSolid && open) {
                        try {
                            feature.generate(overlay, generator, random, at.up().toImmutable());
                        } catch (RuntimeException ignored) {
                            // one spot that fails leaves the others
                        }
                        break;
                    }
                    open = !isSolid;
                }
            }
        }
        VanillaGeneration.writeChanges(overlay, world, ctx::setBlock);
    }

    /** Ground a feature can stand on; leaves aren't (no tree on another tree's canopy). */
    private static boolean solid(BlockState state) {
        return !state.isAir() && !state.isReplaceable() && state.getFluidState().isEmpty()
            && !state.isIn(BlockTags.LEAVES);
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (Math.PI * size * size * density / 100.0) * 60;
    }

    @Override
    public int getSize() {
        return size;
    }

    @Override
    public void setSize(int size) {
        this.size = Math.clamp(size, 1, 32);
    }

    @Override
    public Block getMaterial() {
        return material;
    }

    @Override
    public void setMaterial(Block block) {
        if (block != null) material = block;
    }

    @Override
    public BrushTool copy() {
        FeatureBrush copy = new FeatureBrush(size, featureId, density);
        copy.material = material;
        copy.setMask(getMask());
        return copy;
    }
}
