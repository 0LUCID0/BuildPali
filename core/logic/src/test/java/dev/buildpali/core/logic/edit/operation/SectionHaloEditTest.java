package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.command.worldedit.BlockProvider;
import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommands;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.mask.OffsetMask;
import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.pattern.SessionPatternContext;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies chunk-column section-halo streaming parity, box-fill coalescing, border eviction, fallback, and column commands.
 */
class SectionHaloEditTest {

    private static final Block AIR = SimpleBlock.of("minecraft:air");
    private static final Block STONE = SimpleBlock.of("minecraft:stone");
    private static final Block DIRT = SimpleBlock.of("minecraft:dirt");
    private static final Block GRASS = SimpleBlock.of("minecraft:grass_block");
    private static final Block BEDROCK = SimpleBlock.of("minecraft:bedrock");
    private static final Block OAK_STAIRS_EAST = SimpleBlock.of(
        "minecraft:oak_stairs", java.util.Collections.singletonMap("facing", "east"));

    private static final BlockProvider BLOCKS = name ->
        name == null ? null : SimpleBlock.of(name.contains(":") ? name : "minecraft:" + name);

    /** In-memory world whose batches write immediately on submit (worst case for dirty reads). */
    private static class MapWorld implements WorldAccess {
        final Map<BlockPos3i, Block> blocks = new HashMap<>();

        MapWorld copy() {
            MapWorld clone = new MapWorld();
            clone.blocks.putAll(this.blocks);
            return clone;
        }

        @Override
        public synchronized Block getBlock(BlockPos3i pos) {
            return blocks.get(BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ()));
        }

        @Override
        public synchronized void setBlock(BlockPos3i pos, Block block) {
            BlockPos3i key = BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ());
            if (block == null || "minecraft:air".equals(block.getId())) {
                blocks.remove(key);
            } else {
                blocks.put(key, block);
            }
        }

        @Override
        public String getWorldName() {
            return "test";
        }

        @Override
        public void flush() {}
    }

    /** Applies every submitted batch immediately to the world and counts box vs packed batches. */
    private static final class WriteNowQueue implements BatchQueue {
        final MapWorld world;
        int batches;
        int boxBatches;
        int packedBatches;

        WriteNowQueue(MapWorld world) {
            this.world = world;
        }

        @Override
        public CompletableFuture<BatchResult> submit(BatchOperation batch) {
            int n = 0;
            if (batch instanceof BoxFillBatchOperation) {
                boxBatches++;
            } else if (batch instanceof PackedBatchOperation) {
                packedBatches++;
            }
            for (BatchOperation.BlockChange c : batch.getBlockChanges()) {
                world.setBlock(c.getPosition(), c.getBlock());
                n++;
            }
            batches++;
            return CompletableFuture.completedFuture(new BatchResultImpl(batch.getBatchId(), n, 0, 0, false));
        }

        @Override public int cancelAllForSource(String sourceId) { return 0; }
        @Override public int stopAllForSource(String sourceId) { return 0; }
        @Override public boolean cancelBatch(String batchId) { return false; }
        @Override public int getQueueSize() { return 0; }
        @Override public int getActiveCount() { return 0; }
        @Override public BatchStats getStatsForSource(String sourceId) { return null; }
        @Override public void setMaxConcurrent(int maxConcurrent) {}
        @Override public void setRateLimit(int blocksPerSecond) {}
    }

    private static void seedCheckerTerrain(MapWorld world, int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                world.setBlock(BlockPos3i.of(x, minY, z), BEDROCK);
                for (int y = minY + 1; y <= minY + 4 && y <= maxY; y++) {
                    if (((x + y + z) & 3) == 0) {
                        world.setBlock(BlockPos3i.of(x, y, z), BEDROCK);
                    } else if (((x + z) & 1) == 0) {
                        world.setBlock(BlockPos3i.of(x, y, z), DIRT);
                    }
                }
            }
        }
    }

    private static void assertWorldsEqual(MapWorld expected, MapWorld actual,
                                          int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos3i p = BlockPos3i.of(x, y, z);
                    Block eb = expected.getBlock(p);
                    Block ab = actual.getBlock(p);
                    String eid = eb == null ? "minecraft:air" : eb.getId();
                    String aid = ab == null ? "minecraft:air" : ab.getId();
                    assertEquals(eid, aid, "mismatch at " + p);
                    if (eb != null && ab != null) {
                        assertEquals(eb.getProperties(), ab.getProperties(), "props mismatch at " + p);
                    }
                }
            }
        }
    }

    private static WorldEditCommands newCommands(MapWorld world, WriteNowQueue queue) {
        AsyncEditSession session = new AsyncEditSession("p", queue);
        return new WorldEditCommands(session, BLOCKS, world, "p", new HistoryServiceImpl(10));
    }

    @Test
    void materialOnlyEqualityCannotCollapseRandomStatesIntoSectionBoxes() throws Exception {
        // Like anystate(log), the choices share an ID and differ only in their properties.
        class Log implements Block {
            final String axis;
            Log(String axis) { this.axis = axis; }
            public String getId() { return "minecraft:oak_log"; }
            public Map<String, String> getProperties() { return java.util.Collections.singletonMap("axis", axis); }
            public Block withProperty(String key, String value) { return new Log(value); }
            public boolean equals(Object other) { return other instanceof Log; }
            public int hashCode() { return getId().hashCode(); }
        }
        MapWorld world = new MapWorld();
        WriteNowQueue queue = new WriteNowQueue(world);
        BlockProvider logs = axis -> new Log(axis);
        WorldEditCommands cmds = new WorldEditCommands(new AsyncEditSession("p", queue), logs, world, "p",
            new HistoryServiceImpl(10));
        Pattern scalar = PatternParser.parse("x,y,z", logs::getBlock);
        SessionPatternContext context = SessionPatternContext.of(world, "p", 123L);
        cmds.setSelection(BlockPos3i.of(-16, 15, 0), BlockPos3i.of(15, 32, 15));
        CommandResult result = cmds.execute("set x,y,z seed=123").get(30, TimeUnit.SECONDS);
        assertTrue(result.isSuccess(), result.getMessage());
        for (int x = -16; x < 16; x++) {
            for (int y = 15; y <= 32; y++) {
                for (int z = 0; z < 16; z++) {
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    assertEquals(scalar.apply(context, pos, null).getProperties(), world.getBlock(pos).getProperties());
                }
            }
        }
    }

    @Test
    void verticalNeighbourMaskStreams54kAndEmitsWholeSectionBoxes() throws Exception {
        // 48 x 48 x 24 = 55,296 cells: spans 3 x 3 x 2 chunk sections cleanly, above 50k session buffer
        int minX = 0, maxX = 47, minY = 0, maxY = 47, minZ = 0, maxZ = 23;
        MapWorld haloWorld = new MapWorld();
        seedCheckerTerrain(haloWorld, minX, maxX, minY, maxY, minZ, maxZ);
        MapWorld snapshot = haloWorld.copy();

        OffsetMask aboveBedrock = new OffsetMask(0, -1, 0, (p, id) -> "minecraft:bedrock".equals(id));
        assertEquals(1, aboveBedrock.readDistance());
        assertEquals(0, aboveBedrock.horizontalReadDistance());

        WriteNowQueue queue = new WriteNowQueue(haloWorld);
        WorldEditCommands cmds = newCommands(haloWorld, queue);
        cmds.setSelection(BlockPos3i.of(minX, minY, minZ), BlockPos3i.of(maxX, maxY, maxZ));

        CommandResult maskRes = cmds.execute("mask !above(bedrock)").get(30, TimeUnit.SECONDS);
        assertTrue(maskRes.isSuccess(), maskRes.getMessage());
        CommandResult setRes = cmds.execute("set stone").get(30, TimeUnit.SECONDS);
        assertTrue(setRes.isSuccess(), setRes.getMessage());

        // Upper sections (y >= 16) have no bedrock and coalesce into whole-section BoxFillBatchOperations
        assertTrue(queue.boxBatches > 0, "expected whole uniform sections to emit BoxFillBatchOperation");

        // Compute exact reference against untouched pre-edit snapshot
        Mask refMask = MaskParser.parse("!above(bedrock)");
        MaskBinding.bind(refMask, snapshot, BlockPos3i.of(minX, minY, minZ), BlockPos3i.of(maxX, maxY, maxZ));
        MapWorld expected = snapshot.copy();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos3i p = BlockPos3i.of(x, y, z);
                    Block cur = snapshot.getBlock(p);
                    String curId = cur == null ? "minecraft:air" : cur.getId();
                    if (refMask.test(p, curId)) {
                        expected.setBlock(p, STONE);
                    }
                }
            }
        }
        assertWorldsEqual(expected, haloWorld, minX, maxX, minY, maxY, minZ, maxZ);
    }

    @Test
    void horizontalDiagonalAndReplaceNeighbourMasksMatchPreEditSnapshot() throws Exception {
        int minX = -4, maxX = 35, minY = 2, maxY = 25, minZ = -4, maxZ = 35;
        String[] masks = {
            "offset(-1,0,0,bedrock)",
            "offset(0,0,-1,bedrock)",
            "offset(-1,-1,-1,dirt)",
            "offset(-3,0,-2,dirt)",
            "touching(dirt)",
            "surface()"
        };

        for (String maskExpr : masks) {
            MapWorld world = new MapWorld();
            seedCheckerTerrain(world, minX - 4, maxX + 4, minY - 2, maxY + 2, minZ - 4, maxZ + 4);
            // Put non-bedrock stone in the upper band too so #adjacent and #surface are rich
            for (int x = minX; x <= maxX; x += 3) {
                for (int z = minZ; z <= maxZ; z += 3) {
                    world.setBlock(BlockPos3i.of(x, minY + 6, z), STONE);
                    world.setBlock(BlockPos3i.of(x, minY + 7, z), DIRT);
                }
            }
            MapWorld snapshot = world.copy();
            WriteNowQueue queue = new WriteNowQueue(world);
            WorldEditCommands cmds = newCommands(world, queue);
            cmds.setSelection(BlockPos3i.of(minX, minY, minZ), BlockPos3i.of(maxX, maxY, maxZ));
            assertTrue(cmds.execute("mask " + maskExpr).get(30, TimeUnit.SECONDS).isSuccess());
            CommandResult res = cmds.execute("set dirt").get(30, TimeUnit.SECONDS);
            assertTrue(res.isSuccess(), maskExpr + ": " + res.getMessage());

            Mask refMask = MaskParser.parse(maskExpr);
            MaskBinding.bind(refMask, snapshot, BlockPos3i.of(minX, minY, minZ), BlockPos3i.of(maxX, maxY, maxZ));
            MapWorld expected = snapshot.copy();
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        BlockPos3i p = BlockPos3i.of(x, y, z);
                        Block cur = snapshot.getBlock(p);
                        String curId = cur == null ? "minecraft:air" : cur.getId();
                        if (refMask.test(p, curId)) {
                            expected.setBlock(p, DIRT);
                        }
                    }
                }
            }
            assertWorldsEqual(expected, world, minX, maxX, minY, maxY, minZ, maxZ);
        }

        // Also test ReplaceSelectionCommand with >bedrock and state preservation (^spruce_stairs)
        MapWorld world = new MapWorld();
        seedCheckerTerrain(world, minX - 1, maxX + 1, minY - 1, maxY + 1, minZ - 1, maxZ + 1);
        for (int x = minX; x <= maxX; x += 2) {
            for (int z = minZ; z <= maxZ; z += 2) {
                world.setBlock(BlockPos3i.of(x, minY + 1, z), OAK_STAIRS_EAST);
                world.setBlock(BlockPos3i.of(x, minY, z), BEDROCK);
            }
        }
        MapWorld snapshot = world.copy();
        WriteNowQueue queue = new WriteNowQueue(world);
        WorldEditCommands cmds = newCommands(world, queue);
        cmds.setSelection(BlockPos3i.of(minX, minY, minZ), BlockPos3i.of(maxX, maxY, maxZ));
        CommandResult repRes = cmds.execute("replace above(bedrock) keep(spruce_stairs)").get(30, TimeUnit.SECONDS);
        assertTrue(repRes.isSuccess(), repRes.getMessage());

        Mask aboveBedrock = MaskParser.parse("above(bedrock)");
        MaskBinding.bind(aboveBedrock, snapshot, BlockPos3i.of(minX, minY, minZ), BlockPos3i.of(maxX, maxY, maxZ));
        Block spruceEast = SimpleBlock.of(
            "minecraft:spruce_stairs", java.util.Collections.singletonMap("facing", "east"));
        Block spruceDefault = SimpleBlock.of("minecraft:spruce_stairs");
        MapWorld expected = snapshot.copy();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos3i p = BlockPos3i.of(x, y, z);
                    Block cur = snapshot.getBlock(p);
                    String curId = cur == null ? "minecraft:air" : cur.getId();
                    if (aboveBedrock.test(p, curId) && cur != null && !"minecraft:air".equals(curId)) {
                        boolean hasFacing = "east".equals(cur.getProperties().get("facing"));
                        expected.setBlock(p, hasFacing ? spruceEast : spruceDefault);
                    }
                }
            }
        }
        assertWorldsEqual(expected, world, minX, maxX, minY, maxY, minZ, maxZ);
    }

    @Test
    void haloReaderPreservesNullBlocksAndEvictsOldChunkRows() {
        MapWorld world = new MapWorld();
        // Put stone at (15, 5, 10) [east border of (0,0)] and leave (14, 5, 10) [east border when hR=2] as null/air
        world.setBlock(BlockPos3i.of(15, 5, 10), STONE);
        world.setBlock(BlockPos3i.of(10, 5, 15), DIRT);
        SectionHaloReader reader = new SectionHaloReader(world, 1, 0, 10);

        reader.captureColumnBorder(0, 0);
        // Wipe underlying chunk (0,0) as a flushed write would do
        world.setBlock(BlockPos3i.of(15, 5, 10), DIRT);
        world.setBlock(BlockPos3i.of(10, 5, 15), BEDROCK);
        world.setBlock(BlockPos3i.of(15, 6, 10), BEDROCK);

        // Border strips return pre-edit values including cached null!
        assertEquals("minecraft:stone", reader.getBlockSnapshot(15, 5, 10).getId());
        assertEquals("minecraft:dirt", reader.getBlockSnapshot(10, 5, 15).getId());
        assertNull(reader.getBlockSnapshot(15, 6, 10));

        // Walk cx = 0..9, cz = 0..3 and evict < cx - 1 on every cx advance: at most 2 * 4 columns retained
        reader.clear();
        for (int cx = 0; cx <= 9; cx++) {
            reader.evictBeforeChunkX(cx - 1);
            for (int cz = 0; cz <= 3; cz++) {
                reader.captureColumnBorder(cx, cz);
                assertTrue(reader.savedColumnCount() <= 8,
                    "expected at most 2 rows * 4 cols = 8, got " + reader.savedColumnCount());
            }
        }
    }

    @Test
    void stateMasksReadTheStateOfTheirOwnCell() throws Exception {
        Block north = SimpleBlock.of("minecraft:oak_stairs").withProperty("facing", "north");
        Block south = SimpleBlock.of("minecraft:oak_stairs").withProperty("facing", "south");
        BlockPos3i first = BlockPos3i.of(37, 21, 5), second = BlockPos3i.of(38, 21, 5);
        // as the "from" of a replace, and as the player's mask; the far corner (0,0,0) must not matter
        for (String[] commands : new String[][]{
                {"replace oak_stairs[facing=north] gold_block"}, {"mask [facing=north]", "set gold_block"}}) {
            for (Block atOrigin : new Block[]{null, north, south}) {
                MapWorld world = new MapWorld();
                if (atOrigin != null) world.setBlock(BlockPos3i.of(0, 0, 0), atOrigin);
                world.setBlock(first, north);
                world.setBlock(second, south);
                WorldEditCommands cmds = newCommands(world, new WriteNowQueue(world));
                cmds.setSelection(first, second);
                for (String c : commands) assertTrue(cmds.execute(c).get(30, TimeUnit.SECONDS).isSuccess(), c);
                String label = commands[0] + ", at 0,0,0: " + atOrigin;
                assertEquals("minecraft:gold_block", world.getBlock(first).getId(), label);
                assertEquals("minecraft:oak_stairs", world.getBlock(second).getId(), label);
            }
        }
    }

    @Test
    void unboundedMaskAndWriteTransformStillProduceAccurateResults() throws Exception {
        MapWorld world = new MapWorld();
        WriteNowQueue queue = new WriteNowQueue(world);
        AsyncEditSession session = new AsyncEditSession("p", queue).setHeldWritesLimit(5000);
        WorldEditCommands cmds = new WorldEditCommands(session, BLOCKS, world, "p", new HistoryServiceImpl(10));
        cmds.setSelection(BlockPos3i.of(0, 0, 0), BlockPos3i.of(7, 7, 7));

        // Unbounded expression mask with is() (expr(y>=4 || is('bedrock',-1,0,0)))
        String expr = "expr(y>=4 || is('bedrock',-1,0,0))";
        assertEquals(ReadDistance.UNBOUNDED, MaskParser.parse(expr).readDistance());
        assertTrue(cmds.execute("mask " + expr).get(30, TimeUnit.SECONDS).isSuccess());
        assertTrue(cmds.execute("set stone").get(30, TimeUnit.SECONDS).isSuccess());
        assertNull(world.getBlock(BlockPos3i.of(2, 3, 2)));
        assertEquals("minecraft:stone", world.getBlock(BlockPos3i.of(2, 4, 2)).getId());

        // Clear mask and apply writeTransform shift (0, +1, 0)
        assertTrue(cmds.execute("mask").get(30, TimeUnit.SECONDS).isSuccess());
        session.setWriteTransform(new java.util.function.Function<BlockPos3i, List<BlockPos3i>>() {
            @Override
            public List<BlockPos3i> apply(BlockPos3i p) {
                return java.util.Collections.singletonList(p.add(0, 1, 0));
            }
        });
        assertTrue(cmds.execute("set dirt").get(30, TimeUnit.SECONDS).isSuccess());
        assertEquals("minecraft:dirt", world.getBlock(BlockPos3i.of(2, 8, 2)).getId());
    }

    @Test
    void overlayNaturalizeAndSmoothWorkAcrossMultipleChunks() throws Exception {
        MapWorld world = new MapWorld();
        int minX = 0, maxX = 39, minY = 0, maxY = 19, minZ = 0, maxZ = 39;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int h = 5 + ((x + z) % 5);
                for (int y = 0; y <= h; y++) {
                    world.setBlock(BlockPos3i.of(x, y, z), STONE);
                }
            }
        }
        WriteNowQueue queue = new WriteNowQueue(world);
        WorldEditCommands cmds = newCommands(world, queue);
        cmds.setSelection(BlockPos3i.of(minX, minY, minZ), BlockPos3i.of(maxX, maxY, maxZ));

        // 1. Overlay: places 1 block above every surface column across chunks
        assertTrue(cmds.execute("overlay sand").get(30, TimeUnit.SECONDS).isSuccess());
        for (int x = minX; x <= maxX; x += 7) {
            for (int z = minZ; z <= maxZ; z += 7) {
                int h = 5 + ((x + z) % 5);
                Block top = world.getBlock(BlockPos3i.of(x, h + 1, z));
                assertNotNull(top, "overlay missing at (" + x + "," + z + ")");
                assertEquals("minecraft:sand", top.getId());
            }
        }

        // 2. Naturalize: converts top to grass_block and 2 underneath to dirt
        assertTrue(cmds.execute("naturalize").get(30, TimeUnit.SECONDS).isSuccess());
        int checkH = 5 + ((17 + 19) % 5);
        assertEquals("minecraft:grass_block", world.getBlock(BlockPos3i.of(17, checkH + 1, 19)).getId());
        assertEquals("minecraft:dirt", world.getBlock(BlockPos3i.of(17, checkH, 19)).getId());
        assertEquals("minecraft:dirt", world.getBlock(BlockPos3i.of(17, checkH - 1, 19)).getId());
        assertEquals("minecraft:stone", world.getBlock(BlockPos3i.of(17, checkH - 2, 19)).getId());

        // 3. Smooth: evens terrain across chunk boundaries and leaves top blocks intact
        assertTrue(cmds.execute("smooth 2").get(30, TimeUnit.SECONDS).isSuccess());
        Block smoothedMid = world.getBlock(BlockPos3i.of(20, 7, 20));
        assertNotNull(smoothedMid);
        assertEquals("minecraft:grass_block", smoothedMid.getId());
    }

    @Test
    void shortCircuitsUniformSectionsWhileRespectingLayerBoundaries() throws Exception {
        class CountingUniformWorld extends MapWorld {
            int getSnapshotCalls;

            @Override
            public synchronized Block getBlockSnapshot(int x, int y, int z) {
                getSnapshotCalls++;
                Block b = super.getBlockSnapshot(x, y, z);
                return b != null ? b : AIR;
            }

            @Override
            public synchronized Block uniformSectionSnapshot(int sectionX, int sectionY, int sectionZ) {
                // Section y=0 (0..15) contains bedrock at y=0, air above; sections y>=1 (16..47) are uniform air.
                return sectionY == 0 ? null : AIR;
            }
        }

        CountingUniformWorld world = new CountingUniformWorld();
        // Fill bedrock on bottom of section 0 (y=15) for chunk (0,0) only, and y=0 for chunk (1,0).
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                world.setBlock(BlockPos3i.of(x, 15, z), BEDROCK);
                world.setBlock(BlockPos3i.of(16 + x, 0, z), BEDROCK);
            }
        }

        WriteNowQueue queue = new WriteNowQueue(world);
        WorldEditCommands cmds = newCommands(world, queue);
        cmds.execute("mask !above(bedrock)").get(30, TimeUnit.SECONDS);
        // Box spans two chunk columns and 3 vertical sections (y=16..47):
        // - section sy=1 (y=16..31) touches boundary sy=0 (null -> falls back to cell checks so y=16 in chunk (0,0) is skipped!)
        // - section sy=2 (y=32..47) touches only sy=1 and sy=2 (both uniform AIR -> short-circuits with 0 snapshot cell reads!)
        cmds.setSelection(BlockPos3i.of(0, 16, 0), BlockPos3i.of(31, 47, 15));
        assertTrue(cmds.execute("set stone").get(30, TimeUnit.SECONDS).isSuccess());

        // Chunk (0,0) y=16 had bedrock at y=15, so it must stay air (null in MapWorld) while y=17 became stone
        assertNull(world.getBlock(BlockPos3i.of(5, 16, 5)));
        assertEquals("minecraft:stone", world.getBlock(BlockPos3i.of(5, 17, 5)).getId());
        // Chunk (1,0) y=16 had air below at y=15, so y=16 became stone
        assertEquals("minecraft:stone", world.getBlock(BlockPos3i.of(20, 16, 5)).getId());
        // Both chunks' upper section y=32..47 became stone via O(1) short-circuit
        assertEquals("minecraft:stone", world.getBlock(BlockPos3i.of(5, 40, 5)).getId());
        assertEquals("minecraft:stone", world.getBlock(BlockPos3i.of(20, 40, 5)).getId());
        // Only the 2 boundary sy=1 sections (2 * 4096 = 8192) plus 1 OffsetMask lookup per uniform sy=2 section (2)
        // should call getBlockSnapshot — 8194 instead of 16384!
        assertEquals(8194, world.getSnapshotCalls);
    }
}
