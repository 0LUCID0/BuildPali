package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.command.worldedit.BlockProvider;
import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommands;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link DeformSelectionCommand} option headers ({@code raw=true}, {@code origin=true})
 * and verifies that legacy inline {@code -r} / {@code -o} flags are no longer parsed as deform flags.
 */
class DeformSelectionCommandTest {

    private static final class NowScheduler implements Scheduler {
        @Override public CompletableFuture<Void> runAsync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runSync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public void runRepeating(Runnable task, int intervalTicks) { }
        @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
    }

    private static final class MapWorld implements WorldAccess {
        final Map<BlockPos3i, Block> blocks = new ConcurrentHashMap<>();
        @Override public String getWorldName() { return "test"; }
        @Override public Block getBlock(BlockPos3i pos) { return blocks.getOrDefault(pos, SimpleBlock.of("minecraft:air")); }
        @Override public void setBlock(BlockPos3i pos, Block block) { blocks.put(pos, block); }
        @Override public void flush() { }
        String id(int x, int y, int z) { return getBlock(BlockPos3i.of(x, y, z)).getId(); }
        void put(int x, int y, int z, String id) { blocks.put(BlockPos3i.of(x, y, z), SimpleBlock.of(id)); }
    }

    private static final BlockProvider BLOCKS = name ->
        name == null ? null : SimpleBlock.of(name.contains(":") ? name : "minecraft:" + name);

    private MapWorld world;
    private WorldEditCommands commands;

    @BeforeEach
    void setUp() {
        world = new MapWorld();
        HistoryServiceImpl history = new HistoryServiceImpl(10);
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(new NowScheduler(), world, history, true);
        AsyncEditSession session = new AsyncEditSession("player", queue);
        commands = new WorldEditCommands(session, BLOCKS, world, "player", history);
    }

    private CommandResult run(String command) throws Exception {
        return commands.execute(command).get(30, TimeUnit.SECONDS);
    }

    @Test
    void rawOptionMovesBlocksByWorldUnitsInsteadOfUnitCube() throws Exception {
        for (int y = 0; y <= 2; y++) world.put(0, y, 0, "minecraft:stone");
        commands.setSelection(BlockPos3i.of(-1, 0, -1), BlockPos3i.of(1, 6, 1));

        CommandResult res = run("deform raw=true -- y-=2");
        assertTrue(res.isSuccess(), res.getMessage());
        assertEquals("minecraft:air", world.id(0, 0, 0));
        assertEquals("minecraft:stone", world.id(0, 2, 0));
        assertEquals("minecraft:stone", world.id(0, 4, 0));
        assertEquals("minecraft:air", world.id(0, 5, 0));
    }

    @Test
    void originOptionOffsetsCoordinatesFromPlacementPosition() throws Exception {
        // Placement at y=10 -> y=12 has p[1]=2; origin-relative y-=1 shifts y=11 stone to y=12 (whereas unit-cube shifts by 2).
        world.put(0, 11, 0, "minecraft:stone");
        commands.setPosition(BlockPos3i.of(0, 10, 0));
        commands.setSelection(BlockPos3i.of(0, 10, 0), BlockPos3i.of(0, 14, 0));

        CommandResult res = run("deform origin=true -- y-=1");
        assertTrue(res.isSuccess(), res.getMessage());
        assertEquals("minecraft:air", world.id(0, 11, 0));
        assertEquals("minecraft:stone", world.id(0, 12, 0));
        assertEquals("minecraft:air", world.id(0, 13, 0));
    }

    @Test
    void plainSeparatorWorksAndLegacyDashRFlagIsRejected() throws Exception {
        world.put(0, 1, 0, "minecraft:stone");
        commands.setSelection(BlockPos3i.of(0, 0, 0), BlockPos3i.of(0, 2, 0));

        CommandResult legacy = run("deform -r y-=1");
        assertFalse(legacy.isSuccess(), "legacy -r flag should not execute as raw deform");
        assertEquals("minecraft:stone", world.id(0, 1, 0));

        CommandResult plain = run("deform -- y-=1");
        assertTrue(plain.isSuccess(), plain.getMessage());
        assertEquals("minecraft:stone", world.id(0, 2, 0));
    }
}
