package dev.buildpali.core.platform.fabric.v1_21_1.event;
import dev.buildpali.core.logic.brush.RayTraceResult.Direction;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;


import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushManager;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Handles brush tool interactions.
 * When a player right-clicks with a brush-bound item, applies the brush.
 */
public class BrushEventHandler {

    public static void register() {
        UseBlockCallback.EVENT.register(BrushEventHandler::onUseBlock);
    }

    private static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand, BlockHitResult hitResult) {
        if (world.isClient() || !(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.PASS;
        }

        if (hand != Hand.MAIN_HAND) {
            return ActionResult.PASS;
        }

        ItemStack heldItem = serverPlayer.getStackInHand(hand);
        if (heldItem.isEmpty()) {
            return ActionResult.PASS;
        }

        // Skip wand (wooden axe) - handled by WandEventHandler
        if (heldItem.isOf(Items.WOODEN_AXE)) {
            return ActionResult.PASS;
        }

        BrushManager brushManager = BuildPaliCoreFabricMod.getBrushManager();
        if (brushManager == null) {
            return ActionResult.PASS;
        }

        String playerId = serverPlayer.getUuidAsString();
        String itemId = Registries.ITEM.getId(heldItem.getItem()).toString();

        BrushTool brush = brushManager.getPlayerBrush(playerId, itemId);
        if (brush == null) {
            return ActionResult.PASS;
        }

        // Apply brush at hit position
        BlockPos hitPos = hitResult.getBlockPos();
        ServerWorld serverWorld = (ServerWorld) world;

        // Create brush context and apply
        BrushApplicationContext context = new BrushApplicationContext(
            playerId,
            serverWorld,
            BlockPos3i.of(hitPos.getX(), hitPos.getY(), hitPos.getZ()),
            brush,
            serverPlayer
        );

        try {
            brush.apply(context);

            // Send feedback
            int blockCount = context.getPlacedCount();
            serverPlayer.sendMessage(BuildPaliCoreFabricMod.msg("msg.brush.applied",
                "count", String.valueOf(blockCount)), false);
        } catch (Exception e) {
            serverPlayer.sendMessage(BuildPaliCoreFabricMod.msg("msg.error",
                "message", e.getMessage()), false);
        }

        return ActionResult.SUCCESS;
    }

    /**
     * Context for brush application
     */
    private static class BrushApplicationContext implements BrushTool.BrushContext {
        private final String playerId;
        private final ServerWorld world;
        private final BlockPos3i targetPos;
        private final BrushTool brush;
        private final ServerPlayerEntity player;
        private int placedCount = 0;

        BrushApplicationContext(String playerId, ServerWorld world, BlockPos3i targetPos, BrushTool brush, ServerPlayerEntity player) {
            this.playerId = playerId;
            this.world = world;
            this.targetPos = targetPos;
            this.brush = brush;
            this.player = player;
        }

        @Override
        public String getPlayerId() {
            return playerId;
        }

        @Override
        public BlockPos3i getTargetPos() {
            return targetPos;
        }

        @Override
        public Direction getHitFace() {
            return Direction.UP;
        }

        @Override
        public boolean isPrimaryAction() {
            return false; // Right-click is secondary
        }

        @Override
        public void setBlock(BlockPos3i pos, dev.buildpali.api.world.Block block) {
            if (block == null) return;

            String blockId = block.getId();
            Identifier id = Identifier.tryParse(blockId);
            if (id == null) return;

            net.minecraft.block.Block mcBlock = Registries.BLOCK.get(id);
            if (mcBlock == Blocks.AIR) return;

            BlockPos mcPos = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
            world.setBlockState(mcPos, mcBlock.getDefaultState(), 3);
            placedCount++;
        }

        @Override
        public void setBlock(BlockPos3i pos) {
            setBlock(pos, brush.getMaterial());
        }

        @Override
        public dev.buildpali.api.world.Block getBlock(BlockPos3i pos) {
            BlockPos mcPos = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
            BlockState state = world.getBlockState(mcPos);
            String blockId = Registries.BLOCK.getId(state.getBlock()).toString();
            return new FabricBlockImpl(blockId);
        }

        @Override
        public boolean isWithinBounds(BlockPos3i pos) {
            return pos.getY() >= world.getBottomY() && pos.getY() < world.getHeight();
        }

        @Override
        public void sendMessage(String message) {
            if (player != null) {
                player.sendMessage(Text.literal(message), false);
            }
        }

        public int getPlacedCount() {
            return placedCount;
        }
    }
}



