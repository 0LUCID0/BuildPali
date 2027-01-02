package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import dev.buildpali.ai.logic.execution.EditWatch;
import dev.buildpali.ai.logic.mcp.EditProposal;
import dev.buildpali.ai.logic.mcp.InMemoryMcpWorldAccess;
import dev.buildpali.ai.logic.mcp.McpCallerContext;
import dev.buildpali.ai.logic.mcp.McpToolServer.McpToolException;
import dev.buildpali.ai.logic.mcp.McpWorldAccess;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.KnownBuilders;
import dev.buildpali.core.platform.fabric.v1_21_1.command.OwnedBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * The world an outside program's owner stands in. Its edits go through the players' own edit path as an
 * {@link OwnedBuilder}, so masks, land claims, limits and undo hold for them; without a server an in-memory world answers.
 */
public class FabricMcpWorldAccess implements McpWorldAccess {
    private static final int UNDO_MINUTES = 5;

    private final Supplier<MinecraftServer> server;
    private final ServerWorld world;
    private final McpWorldAccess fallback;

    public FabricMcpWorldAccess(Supplier<MinecraftServer> server) {
        this(server, null, new InMemoryMcpWorldAccess("fabric-fallback", -64, 319));
    }

    private FabricMcpWorldAccess(Supplier<MinecraftServer> server, ServerWorld world, McpWorldAccess fallback) {
        this.server = server;
        this.world = world;
        this.fallback = fallback;
    }

    @Override
    public McpWorldAccess of(McpCallerContext caller) {
        MinecraftServer s = server.get();
        if (s == null) return this;
        return new FabricMcpWorldAccess(server, ServerThread.call(s, () -> builder(s, caller).getServerWorld()), fallback);
    }

    /** The caller's stand-in; a call from one whose owner has left fails. */
    static OwnedBuilder builder(MinecraftServer server, McpCallerContext caller) {
        OwnedBuilder b = OwnedBuilder.of(server, UUID.fromString(caller.getId()));
        if (b == null) throw new McpToolException("PERMISSION_DENIED", "Your owner is not in the game", -32003);
        return b;
    }

    /** Before new work of the caller: refuses it while approved work still reaches everywhere, and opens the reach if approved. */
    static void begin(McpCallerContext caller, boolean approved) {
        UUID id = UUID.fromString(caller.getId());
        if (KnownBuilders.runsApproved(id)) {
            throw new McpToolException("INVALID_STATE", "The edit your owner approved is still running", -32005);
        }
        if (approved) KnownBuilders.approve(id);
    }

    @Override
    public <T> T onWorldThread(Supplier<T> work) {
        MinecraftServer s = server.get();
        return s == null ? work.get() : ServerThread.call(s, work);
    }

    @Override
    public boolean reaches(McpCallerContext caller, BlockPos3i pos) {
        MinecraftServer s = server.get();
        return s == null || builder(s, caller).reaches(pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public String write(McpCallerContext caller, EditProposal proposal, boolean approved, HistoryService history) {
        MinecraftServer s = server.get();
        if (s == null) return McpWorldAccess.super.write(caller, proposal, approved, history);
        UUID id = UUID.fromString(caller.getId());
        try (EditWatch watch = EditWatch.open(caller.getId())) {
            ServerThread.call(s, () -> {
                OwnedBuilder b = builder(s, caller);
                begin(caller, approved);
                return SessionEditRunner.apply(b, session -> {
                    for (Map.Entry<BlockPos3i, String> e : proposal.getProposedBlocks().entrySet()) {
                        session.setBlock(e.getKey(), ShapeBlockResolver.resolveBlock(e.getValue()));
                    }
                });
            });
            ServerThread.await(s, () -> KnownBuilders.settle(id) && !watch.hasPending());
            if (watch.refusal() != null) throw new McpToolException("FAILED", watch.refusal(), -32000);
            List<String> ids = watch.editIds();
            return ids.isEmpty() ? null : ids.get(ids.size() - 1);
        }
    }

    @Override
    public List<ChangeSet> undo(McpCallerContext caller, int times, HistoryService history) {
        MinecraftServer s = server.get();
        if (s == null) return McpWorldAccess.super.undo(caller, times, history);
        CompletableFuture<List<ChangeSet>> done = ServerThread.call(s, () -> {
            begin(caller, false);
            OwnedBuilder b = builder(s, caller);
            for (ChangeSet step : history.undoList(caller.getId(), times)) {
                int[] box = HistoryServiceImpl.boundsOf(step);
                // cells out of reach would be skipped one by one and the step used up for nothing
                if (box != null && !(b.reaches(box[0], box[1], box[2]) && b.reaches(box[3], box[4], box[5]))) {
                    throw new McpToolException("PERMISSION_DENIED",
                        "That edit lies outside your owner's selection; only your owner can take it back", -32003);
                }
            }
            return undoInTurn(b, times, history);
        });
        try {
            return done.get(UNDO_MINUTES, TimeUnit.MINUTES);   // not on the server thread: a large one takes seconds
        } catch (TimeoutException e) {
            throw new McpToolException("TIMEOUT", "The undo did not run within " + UNDO_MINUTES + " minutes", -32000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new McpToolException("TIMEOUT", "Interrupted", -32000);
        } catch (CancellationException e) {
            throw new McpToolException("FAILED", e.getMessage(), -32000);
        } catch (ExecutionException e) {
            throw new McpToolException("FAILED", String.valueOf(e.getCause().getMessage()), -32000);
        }
    }

    /**
     * Takes back the builder's last {@code times} edits as its next job, off the server thread: moving the steps of a
     * large edit others built over takes seconds. To be asked for on the server thread.
     */
    static CompletableFuture<List<ChangeSet>> undoInTurn(OwnedBuilder b, int times, HistoryService history) {
        String id = b.getUuidAsString();
        FabricWorldAccess world = FabricWorldAccess.forPlayer(b.getServerWorld(), id);
        CompletableFuture<List<ChangeSet>> done = new CompletableFuture<>();
        SessionEditRunner.uncounted(b, () -> CompletableFuture.runAsync(() -> {
            try {
                done.complete(history.undoChangeSets(id, times, world));
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        }));
        endWhenIdle(b.getServer(), b.getUuid(), done);
        return done;
    }

    /** Ends what the owner approved once the builder's jobs are over, and the wait for one that was cancelled before it ran. */
    private static void endWhenIdle(MinecraftServer s, UUID id, CompletableFuture<?> done) {
        CommandServices.getSharedScheduler().schedule(() -> s.execute(() -> {
            if (KnownBuilders.settle(id)) done.completeExceptionally(new CancellationException("The undo was cancelled"));
            else endWhenIdle(s, id, done);
        }), 50, TimeUnit.MILLISECONDS);
    }

    @Override
    public Block getBlock(BlockPos3i pos) {
        if (world == null) return fallback.getBlock(pos);
        return onWorldThread(() -> {
            BlockState st = world.getBlockState(new BlockPos(pos.getX(), pos.getY(), pos.getZ()));
            return FabricWorldAccess.blockOf(st, null);
        });
    }

    @Override
    public String[] readBlockIds(BlockPos3i min, BlockPos3i max) {
        if (world == null) return fallback.readBlockIds(min, max);
        int lenX = max.getX() - min.getX() + 1;
        int lenY = max.getY() - min.getY() + 1;
        int lenZ = max.getZ() - min.getZ() + 1;
        long total = (long) lenX * lenY * lenZ;
        if (lenX <= 0 || lenY <= 0 || lenZ <= 0 || total > Integer.MAX_VALUE) {
            return new String[0];
        }
        return onWorldThread(() -> {
            String[] out = new String[(int) total];
            BlockPos.Mutable mpos = new BlockPos.Mutable();
            int idx = 0;
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    for (int x = min.getX(); x <= max.getX(); x++) {
                        BlockState st = world.getBlockState(mpos.set(x, y, z));
                        out[idx++] = Registries.BLOCK.getId(st.getBlock()).toString();
                    }
                }
            }
            return out;
        });
    }

    @Override
    public void setBlock(BlockPos3i pos, Block block) {
        if (world != null) throw new IllegalStateException("edits go through write()");
        fallback.setBlock(pos, block);
    }

    @Override
    public void setBlockId(BlockPos3i pos, String blockId) {
        if (world != null) throw new IllegalStateException("edits go through write()");
        fallback.setBlockId(pos, blockId);
    }

    @Override
    public String getWorldName() {
        return world == null ? fallback.getWorldName() : world.getRegistryKey().getValue().toString();
    }

    @Override
    public int getMinY() {
        return world == null ? fallback.getMinY() : world.getBottomY();
    }

    @Override
    public int getMaxY() {
        return world == null ? fallback.getMaxY() : world.getTopY() - 1;
    }

    @Override
    public void flush() {
        if (world == null) fallback.flush();
    }
}
