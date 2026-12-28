package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.BatchProcessor;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import dev.buildpali.core.logic.edit.operation.SimpleBatchOperation;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import dev.buildpali.core.logic.util.ExpressionEvaluator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Selection info (SEL-04), region (REG-03), history (HIS-02), environment (UT-05) and calc (UT-07)
 * commands run through {@link WorldEditCommands} against an in-memory world, plus {@link BatchProcessor}.
 */
class SelectionAndEnvCommandsTest {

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
    private HistoryServiceImpl history;
    private WorldEditCommands commands;

    @BeforeEach
    void setUp() {
        world = new MapWorld();
        history = new HistoryServiceImpl(10);
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(new NowScheduler(), world, history, true);
        AsyncEditSession session = new AsyncEditSession("player", queue);
        commands = new WorldEditCommands(session, BLOCKS, world, "player", history);
    }

    private CommandResult run(String command) throws Exception {
        return commands.execute(command).get(30, TimeUnit.SECONDS);
    }

    private void floor(int size, int y, String id) {
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                world.put(x, y, z, id);
            }
        }
    }

    @Test
    void heightPatternFillsSignedInclusiveBandsAndLeavesOtherHeights() throws Exception {
        String cmd = "set height(-4..-2,minecraft:stone,-1..0,minecraft:dirt)";
        org.junit.jupiter.api.Assertions.assertFalse(run(cmd).isSuccess());
        commands.setSelection(BlockPos3i.of(0, -5, 0), BlockPos3i.of(0, 1, 0));
        assertTrue(run(cmd).isSuccess());
        assertEquals("minecraft:air", world.id(0, -5, 0));
        assertEquals("minecraft:stone", world.id(0, -2, 0));
        assertEquals("minecraft:dirt", world.id(0, 0, 0));
        assertEquals("minecraft:air", world.id(0, 1, 0));
        org.junit.jupiter.api.Assertions.assertFalse(run("set height(0..-1,stone)").isSuccess());
    }

    @Test
    void seededNoiseReplaysTheSameTerrainFromTheSameFloor() throws Exception {
        java.util.List<String> first = new java.util.ArrayList<>();
        for (int pass = 0; pass < 2; pass++) {
            setUp();
            floor(12, 64, "minecraft:stone");
            commands.setSelection(BlockPos3i.of(0, 56, 0), BlockPos3i.of(11, 72, 11));
            CommandResult result = run("noise simplex 1.5 seed=-42 rng=splitmix64 2 64 3");
            assertTrue(result.isSuccess(), result.getMessage());
            java.util.List<String> surface = new java.util.ArrayList<>();
            for (int x = 0; x < 12; x++) {
                for (int z = 0; z < 12; z++) surface.add(world.id(x, 65, z));
            }
            assertTrue(surface.contains("minecraft:stone"));
            assertTrue(surface.contains("minecraft:air"));
            if (pass == 0) first.addAll(surface);
            else assertEquals(first, surface);
        }
    }

    @Test
    void noiseIsRepeatableAcrossColumnOrdersAndUsesTheSelectedAlgorithms() {
        java.util.Set<java.util.List<Double>> fields = new java.util.HashSet<>();
        for (String type : new String[]{"simplex", "perlin", "value"}) {
            for (String rng : new String[]{"java", "splitmix64"}) {
                for (long seed : new long[]{-42, 42}) {
                    java.util.function.DoubleBinaryOperator first = WorldEditCommandsHelper.noiseField(type, seed, rng);
                    java.util.function.DoubleBinaryOperator replay = WorldEditCommandsHelper.noiseField(type, seed, rng);
                    double a = first.applyAsDouble(0.37, -4.21), b = first.applyAsDouble(1.42, 0.55);
                    assertEquals(b, replay.applyAsDouble(1.42, 0.55));
                    assertEquals(a, replay.applyAsDouble(0.37, -4.21));
                    assertTrue(fields.add(java.util.Arrays.asList(a, b)));
                }
            }
        }
    }

    @Test
    void shapeEvaluatesThePatternAtEachPlacedBlock() throws Exception {
        commands.setPosition(BlockPos3i.of(0, 64, 0));
        world.put(0, 64, 0, "minecraft:stone");
        CommandResult result = run("sphere if(stone,gold_block,glass) 2");
        assertTrue(result.isSuccess(), result.getMessage());
        assertEquals("minecraft:gold_block", world.id(0, 64, 0));
        assertEquals("minecraft:glass", world.id(1, 64, 0));
    }

    // ---- SEL-04: //count, //distr

    @Test
    void generateRefusesABadExpressionAndPlacesWhereAGoodOneHolds() throws Exception {
        commands.setSelection(BlockPos3i.of(0, 0, 0), BlockPos3i.of(4, 0, 0));
        for (String bad : new String[]{"x <", "nosuch(x) > 0", "x = 1"}) {
            org.junit.jupiter.api.Assertions.assertFalse(run("generate stone " + bad).isSuccess(), bad);
        }
        assertTrue(world.blocks.isEmpty());
        assertTrue(run("generate stone x > 0 && !is('stone', -1, 0, 0)").isSuccess());
        assertEquals("minecraft:air", world.id(2, 0, 0), "x counts from the middle");
        assertEquals("minecraft:stone", world.id(3, 0, 0));
    }

    @Test
    void countAndDistrReportTheSelectionContents() throws Exception {
        world.put(0, 64, 0, "minecraft:stone");
        world.put(1, 64, 0, "minecraft:stone");
        world.put(0, 64, 1, "minecraft:dirt");
        commands.setSelection(BlockPos3i.of(0, 64, 0), BlockPos3i.of(1, 65, 1));

        CommandResult all = run("count");
        assertTrue(all.isSuccess());
        assertTrue(all.getMessage().startsWith("Non-air blocks: 3 / 8"), all.getMessage());

        CommandResult stone = run("count stone");
        assertTrue(stone.getMessage().startsWith("'stone' count: 2 / 8"), stone.getMessage());

        CommandResult distr = run("distr");
        assertTrue(distr.isSuccess());
        assertTrue(distr.getMessage().startsWith("Distribution (8 total):"), distr.getMessage());
        assertTrue(distr.getMessage().contains("minecraft:air: 5"), distr.getMessage());
        assertTrue(distr.getMessage().contains("minecraft:stone: 2"), distr.getMessage());
        assertTrue(distr.getMessage().contains("minecraft:dirt: 1"), distr.getMessage());
    }

    // ---- REG-03: //overlay, //center

    @Test
    void overlayPlacesOnTopOfTheSurface() throws Exception {
        floor(2, 64, "minecraft:stone");
        commands.setSelection(BlockPos3i.of(0, 64, 0), BlockPos3i.of(1, 65, 1));

        CommandResult r = run("overlay oak_planks");
        assertTrue(r.isSuccess(), r.getMessage());
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                assertEquals("minecraft:stone", world.id(x, 64, z));
                assertEquals("minecraft:oak_planks", world.id(x, 65, z));
            }
        }
    }

    @Test
    void centerSetsOnlyTheMiddleOfAnOddSelection() throws Exception {
        commands.setSelection(BlockPos3i.of(0, 0, 0), BlockPos3i.of(2, 2, 2));

        CommandResult r = run("center glass");
        assertTrue(r.isSuccess(), r.getMessage());
        assertEquals("Set the centre: 1 blocks", r.getMessage());
        assertEquals("minecraft:glass", world.id(1, 1, 1));
        assertEquals("minecraft:air", world.id(0, 0, 0));
        assertEquals("minecraft:air", world.id(2, 2, 2));
    }

    // ---- UT-05: //snow, //thaw, //green

    @Test
    void snowLaysALayerOnEachTopBlock() throws Exception {
        floor(3, 64, "minecraft:stone");
        commands.setSelection(BlockPos3i.of(0, 64, 0), BlockPos3i.of(2, 66, 2));

        CommandResult r = run("snow");
        assertTrue(r.isSuccess(), r.getMessage());
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                assertEquals("minecraft:snow", world.id(x, 65, z));
                assertEquals("minecraft:stone", world.id(x, 64, z));
            }
        }
    }

    @Test
    void thawMeltsSnowAndIceOnlyAndLeavesOtherBlocks() throws Exception {
        world.put(0, 65, 0, "minecraft:snow");
        world.put(1, 65, 0, "snow_block");
        world.put(1, 64, 1, "minecraft:ice");
        world.put(2, 64, 2, "minecraft:packed_ice");
        world.put(0, 64, 0, "minecraft:stone");
        world.put(2, 65, 2, "minecraft:dirt");
        commands.setSelection(BlockPos3i.of(0, 64, 0), BlockPos3i.of(2, 65, 2));

        CommandResult r = run("thaw");
        assertTrue(r.isSuccess(), r.getMessage());
        assertEquals("minecraft:air", world.id(0, 65, 0));
        assertEquals("minecraft:air", world.id(1, 65, 0));
        assertEquals("minecraft:water", world.id(1, 64, 1));
        assertEquals("minecraft:water", world.id(2, 64, 2));
        assertEquals("minecraft:stone", world.id(0, 64, 0), "stone must not be touched");
        assertEquals("minecraft:dirt", world.id(2, 65, 2), "dirt must not be touched");
    }

    @Test
    void greenTurnsTopDirtIntoGrass() throws Exception {
        floor(2, 64, "minecraft:dirt");
        world.put(0, 63, 0, "minecraft:dirt");
        commands.setSelection(BlockPos3i.of(0, 63, 0), BlockPos3i.of(1, 65, 1));

        CommandResult r = run("green");
        assertTrue(r.isSuccess(), r.getMessage());
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                assertEquals("minecraft:grass_block", world.id(x, 64, z));
            }
        }
        assertEquals("minecraft:dirt", world.id(0, 63, 0), "only the top block turns green");
    }

    // ---- HIS-02: //clearhistory

    @Test
    void clearHistoryDropsTheUndoStack() throws Exception {
        floor(2, 64, "minecraft:stone");
        commands.setSelection(BlockPos3i.of(0, 64, 0), BlockPos3i.of(1, 65, 1));
        assertTrue(run("snow").isSuccess());
        assertEquals(1, history.undoList("player", 10).size(), "the snow edit was recorded");

        CommandResult cleared = run("clearhistory");
        assertTrue(cleared.isSuccess(), cleared.getMessage());
        assertEquals(0, history.undo("player", 1, world));
        assertEquals("minecraft:snow", world.id(0, 65, 0), "clearing history does not change the world");
    }

    // ---- UT-07: //calc

    @Test
    void calcEvaluatesConstantExpressions() {
        assertEquals(7.0, ExpressionEvaluator.evaluate("1+2*3"), 1e-9);
        assertEquals(4.0, ExpressionEvaluator.evaluate("sqrt(16)"), 1e-9);
        assertEquals(Math.PI, ExpressionEvaluator.evaluate("pi"), 1e-9);
        assertEquals(9.0, ExpressionEvaluator.evaluate("(1 + 2) ** 2"), 1e-9);
        assertEquals(3.0, ExpressionEvaluator.evaluate("max(2, 3)"), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> ExpressionEvaluator.evaluate("  "));
        assertThrows(RuntimeException.class, () -> ExpressionEvaluator.evaluate("1 +"));
    }

    // ---- BatchProcessor

    @Test
    void batchProcessorAppliesChangesAndSkipsCancelledBatches() throws Exception {
        BatchProcessor processor = new BatchProcessor(new NowScheduler(), world);

        SimpleBatchOperation batch = new SimpleBatchOperation.Builder("b1", "player")
            .addChange(BlockPos3i.of(5, 70, 5), SimpleBlock.of("minecraft:stone"))
            .addChange(BlockPos3i.of(6, 70, 5), SimpleBlock.of("minecraft:glass"))
            .build();
        processor.processBatch(batch).get(10, TimeUnit.SECONDS);
        assertEquals("minecraft:stone", world.id(5, 70, 5));
        assertEquals("minecraft:glass", world.id(6, 70, 5));

        SimpleBatchOperation cancelled = new SimpleBatchOperation.Builder("b2", "player")
            .addChange(BlockPos3i.of(7, 70, 5), SimpleBlock.of("minecraft:stone"))
            .build();
        cancelled.cancel();
        processor.processBatch(cancelled).get(10, TimeUnit.SECONDS);
        assertEquals("minecraft:air", world.id(7, 70, 5));
    }

    @Test
    void activeMaskFiltersSetCommandAndStacksWithGlobalMask() throws Exception {
        world.put(0, 64, 0, "minecraft:stone");
        world.put(1, 64, 0, "minecraft:stone");
        world.put(0, 64, 1, "minecraft:dirt");
        world.put(1, 64, 1, "minecraft:grass_block");
        commands.setSelection(BlockPos3i.of(0, 64, 0), BlockPos3i.of(1, 64, 1));
        commands.setActiveMask(MaskParser.parse("stone|dirt"));
        commands.setGlobalMask(MaskParser.parse("!dirt"));

        CommandResult res = run("set minecraft:gold_block");
        assertTrue(res.isSuccess(), res.getMessage());
        assertEquals("minecraft:gold_block", world.id(0, 64, 0));
        assertEquals("minecraft:gold_block", world.id(1, 64, 0));
        assertEquals("minecraft:dirt", world.id(0, 64, 1));
        assertEquals("minecraft:grass_block", world.id(1, 64, 1));
    }
}
