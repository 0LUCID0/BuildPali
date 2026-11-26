package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.HashMap;
import java.util.Map;
import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;

/**
 * WorldEdit's item brushes (//brush apply ... item, //brush paint ... item): an item used on
 * the blocks under the brush, as if you had right-clicked each — bone meal grows, a hoe tills,
 * a shovel makes paths, flint and steel lights. {@code density}% of the solid blocks in the
 * sphere get a use, on their {@code face}.
 *
 * <p>Vanilla item use writes the world directly, so the brush keeps a copy of the area around
 * the sphere (bone meal spreads flowers a few blocks off), lets the item work, puts every block
 * it changed back, and writes the changes through the brush's session: one undo takes them
 * back. Only blocks: an entity an item makes (a spawn egg's mob) stays.</p>
 */
public final class ItemUseBrush implements BrushTool {

    /** How far past the sphere an item's use reaches (bone meal on grass spreads plants). */
    private static final int REACH = 8;

    private final Item item;
    private final int density;
    private final Direction face;
    private int size;
    private Block material = new FabricBlockImpl("minecraft:air");

    public ItemUseBrush(int radius, Item item, int density, Direction face) {
        this.size = Math.clamp(radius, 0, 16);
        this.item = item;
        this.density = Math.clamp(density, 1, 100);
        this.face = face == null ? Direction.UP : face;
    }

    @Override
    public String getBrushId() {
        return "item";
    }

    @Override
    public String getDisplayName() {
        return "Item (" + Registries.ITEM.getId(item) + (density < 100 ? ", " + density + "%" : "") + ")";
    }

    @Override
    public void apply(BrushContext context) {
        if (!(context instanceof SessionBrushContext ctx)) return;
        ServerWorld world = ctx.mcWorld();
        ServerPlayerEntity player = ctx.player();
        BlockPos3i c = ctx.getTargetPos();
        Random random = world.getRandom();

        // the area the item may touch, as it is now
        int span = size + REACH;
        Map<BlockPos, BlockState> before = new HashMap<>();
        BlockPos.Mutable at = new BlockPos.Mutable();
        for (int x = -span; x <= span; x++) {
            for (int y = -span; y <= span; y++) {
                for (int z = -span; z <= span; z++) {
                    at.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                    if (world.isInBuildLimit(at)) before.put(at.toImmutable(), world.getBlockState(at));
                }
            }
        }

        for (int x = -size; x <= size; x++) {
            for (int y = -size; y <= size; y++) {
                for (int z = -size; z <= size; z++) {
                    if (x * x + y * y + z * z > size * size || random.nextInt(100) >= density) continue;
                    BlockPos pos = new BlockPos(c.getX() + x, c.getY() + y, c.getZ() + z);
                    if (world.getBlockState(pos).isAir()) continue;
                    ItemStack stack = new ItemStack(item);
                    BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(pos).add(Vec3d.of(face.getVector()).multiply(0.5)), face, pos, false);
                    try {
                        stack.useOnBlock(new ItemUsageContext(world, player, Hand.MAIN_HAND, stack, hit) {});
                    } catch (RuntimeException ignored) {
                        // one block the item fails on leaves the others
                    }
                }
            }
        }

        // what changed goes back, and then through the session
        Map<BlockPos, BlockState> after = new HashMap<>();
        for (Map.Entry<BlockPos, BlockState> e : before.entrySet()) {
            BlockState now = world.getBlockState(e.getKey());
            if (now != e.getValue()) after.put(e.getKey(), now);
        }
        for (Map.Entry<BlockPos, BlockState> e : after.entrySet()) {
            BlockState prevState = before.get(e.getKey());
            PlacementPhysics.clearBlockEntityForReplace(world, e.getKey(), prevState);
            world.setBlockState(e.getKey(), prevState, PlacementPhysics.QUIET_FLAGS);
        }
        for (Map.Entry<BlockPos, BlockState> e : after.entrySet()) {
            BlockPos p = e.getKey();
            BlockState s = e.getValue();
            ctx.setBlock(BlockPos3i.of(p.getX(), p.getY(), p.getZ()),
                new FabricBlockImpl(Registries.BLOCK.getId(s.getBlock()).toString(), FabricBlockStates.propertiesOf(s)));
        }
    }

    @Override
    public int getEstimatedBlockCount() {
        return (int) (4.0 / 3 * Math.PI * size * size * size * density / 100) + 1;
    }

    @Override
    public int getSize() {
        return size;
    }

    @Override
    public void setSize(int size) {
        this.size = Math.clamp(size, 0, 16);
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
        ItemUseBrush copy = new ItemUseBrush(size, item, density, face);
        copy.material = material;
        copy.setMask(getMask());
        return copy;
    }
}
