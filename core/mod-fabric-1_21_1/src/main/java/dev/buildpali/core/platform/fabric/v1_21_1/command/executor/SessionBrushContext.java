package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import java.util.function.BiConsumer;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.logic.brush.RayTraceResult;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import dev.buildpali.core.logic.brush.BrushTransform;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import java.util.Random;

/**
 * {@link BrushTool.BrushContext} that routes writes through an
 * {@link AsyncEditSession} (→ batch queue → {@code HistoryAwareBatchQueue}),
 * so brush strokes triggered from the GUI are batched and undoable — unlike the
 * legacy right-click path in {@code BrushEventHandler}, which writes straight to
 * the world with no history.
 */
final class SessionBrushContext implements BrushTool.BrushContext {

    private final String playerId;
    private final AsyncEditSession session;
    private final WorldAccess world;
    private final ServerWorld mcWorld;
    private final BrushTool brush;
    private final BlockPos3i target;
    private final RayTraceResult.Direction hitFace;
    private final ServerPlayerEntity player;
    /** Optional filter: only positions passing this are written. Null = no filter. */
    private final Mask mask;
    /** FastAsyncWorldEdit's source mask: blocks it doesn't match read as air. Null = sees everything. */
    private Mask sourceMask;
    /** FastAsyncWorldEdit's transform: where each write really goes. Null = where it's asked. */
    private BrushTransform transform;
    private final Random random = new Random();
    /** Told every block written. Null = nobody asks. */
    private BiConsumer<BlockPos3i, Block> wrote;
    private int placed = 0;

    /** Terrain brushes (lower/erosion) pass {@code null} to mean "clear to air". */
    private static final Block AIR = new FabricBlockImpl("minecraft:air");

    SessionBrushContext(String playerId, AsyncEditSession session, WorldAccess world,
                        ServerWorld mcWorld, BrushTool brush, BlockPos3i target,
                        RayTraceResult.Direction hitFace, ServerPlayerEntity player, Mask mask) {
        this.playerId = playerId;
        this.session = session;
        this.world = world;
        this.mcWorld = mcWorld;
        this.brush = brush;
        this.target = target;
        this.hitFace = hitFace != null ? hitFace : RayTraceResult.Direction.UP;
        this.player = player;
        this.mask = mask;
    }

    @Override
    public String getPlayerId() {
        return playerId;
    }

    @Override
    public BlockPos3i getTargetPos() {
        return target;
    }

    @Override
    public RayTraceResult.Direction getHitFace() {
        return hitFace;
    }

    @Override
    public boolean isPrimaryAction() {
        return false;
    }

    /** The brush's source mask and transform (/smask, /transform, or the player's global ones). */
    SessionBrushContext withExtras(Mask sourceMask, BrushTransform transform) {
        this.sourceMask = sourceMask;
        this.transform = transform;
        return this;
    }

    /** The world the brush is in (for brushes that run vanilla generation, like {@link FeatureBrush}). */
    ServerWorld mcWorld() {
        return mcWorld;
    }

    /** The player using the brush (for brushes that run commands, like {@link CommandBrush}). */
    SessionBrushContext telling(BiConsumer<BlockPos3i, Block> listener) {
        this.wrote = listener;
        return this;
    }

    ServerPlayerEntity player() {
        return player;
    }

    @Override
    public void setBlock(BlockPos3i pos, Block block) {
        if (pos == null) return;
        if (transform != null) {
            for (BlockPos3i p : transform.apply(target, pos, random)) write(p, block);
            return;
        }
        write(pos, block);
    }

    private void write(BlockPos3i pos, Block block) {
        if (mask != null) {
            Block current = world.getBlock(pos);
            String id = current != null ? current.getId() : "minecraft:air";
            if (!mask.test(pos, id)) return;
        }
        session.setBlock(pos, block != null ? block : AIR);
        if (wrote != null) wrote.accept(pos, block != null ? block : AIR);
        placed++;
    }

    @Override
    public void setBlock(BlockPos3i pos) {
        setBlock(pos, brush.getMaterial());
    }

    @Override
    public Block getBlock(BlockPos3i pos) {
        Block b = world.getBlock(pos);
        if (sourceMask != null && !sourceMask.test(pos, b != null ? b.getId() : "minecraft:air")) return AIR;
        return b;
    }

    @Override
    public boolean isWithinBounds(BlockPos3i pos) {
        return pos.getY() >= mcWorld.getBottomY() && pos.getY() < mcWorld.getTopY();
    }

    @Override
    public void sendMessage(String message) {
        if (player != null && message != null) {
            // the brushes' own English sentences: their block counts grouped like every message's
            player.sendMessage(Text.literal(LocalizationService.groupBlockCounts(message)), false);
        }
    }

    @Override
    public void sendKey(String key, Object... args) {
        if (player != null && key != null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg(key, args), false);
        }
    }

    int getPlacedCount() {
        return placed;
    }
}
