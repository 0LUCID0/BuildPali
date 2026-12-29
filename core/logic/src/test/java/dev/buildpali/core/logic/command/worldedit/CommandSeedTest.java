package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A command's {@code seed=} gives its random patterns their seed, so the same seed repeats a result; without one each
 * command draws its own, which {@link WorldEditCommands#seed()} reports for a record to keep.
 */
class CommandSeedTest {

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
    }

    private static final BlockProvider BLOCKS = name ->
        name == null ? null : SimpleBlock.of(name.contains(":") ? name : "minecraft:" + name);

    private MapWorld world;
    private WorldEditCommands commands;

    private void fresh() {
        world = new MapWorld();
        HistoryServiceImpl history = new HistoryServiceImpl(10);
        AsyncEditSession session = new AsyncEditSession("player", new HistoryAwareBatchQueue(new NowScheduler(), world, history, true));
        commands = new WorldEditCommands(session, BLOCKS, world, "player", history);
        commands.setSelection(BlockPos3i.of(0, 0, 0), BlockPos3i.of(9, 3, 9));
    }

    private Map<String, String> set(String command) throws Exception {
        CommandResult r = commands.execute(command).get(30, TimeUnit.SECONDS);
        assertTrue(r.isSuccess(), r.getMessage());
        Map<String, String> out = new TreeMap<>();
        world.blocks.forEach((p, b) -> out.put(p.getX() + "," + p.getY() + "," + p.getZ(), b.getId()));
        return out;
    }

    @Test
    void theSeedIsAnnouncedForTheCommandsSourceSoAResultCanKeepIt() throws Exception {
        fresh();
        java.util.List<String> heard = new java.util.concurrent.CopyOnWriteArrayList<>();
        dev.buildpali.api.history.EditEvents.Listener l = new dev.buildpali.api.history.EditEvents.Listener() {
            @Override public void seeded(String sourceId, long seed) { heard.add(sourceId + " " + seed); }
        };
        dev.buildpali.api.history.EditEvents.addListener(l);
        try {
            set("set stone,dirt seed=42");
            set("set stone,dirt");
        } finally {
            dev.buildpali.api.history.EditEvents.removeListener(l);
        }
        assertEquals(java.util.Arrays.asList("player 42", "player " + commands.seed()), heard);
    }

    @Test
    void theSameSeedRepeatsASetAndTheSeedIsReported() throws Exception {
        fresh();
        Map<String, String> first = set("set stone,dirt,gold_block seed=7");
        assertEquals(7L, commands.seed());
        assertEquals(400, first.size(), "the seed word is not part of the pattern");
        fresh();
        assertEquals(first, set("set stone,dirt,gold_block seed=7"));
        fresh();
        assertNotEquals(first, set("set stone,dirt,gold_block seed=8"));
    }

    @Test
    void withoutASeedEachCommandDrawsItsOwnAndReplayingItRepeatsTheResult() throws Exception {
        fresh();
        Map<String, String> a = set("set stone,dirt,gold_block");
        long seedA = commands.seed();
        fresh();
        Map<String, String> b = set("set stone,dirt,gold_block");
        assertNotEquals(seedA, commands.seed(), "two commands in a row do not share a seed");
        assertNotEquals(a, b, "so two sets in a row do not repeat one pattern");
        fresh();
        assertEquals(a, set("set stone,dirt,gold_block seed=" + seedA), "the reported seed replays the first");
    }

    /** The result message tells a drawn seed, and only when something random read it. */
    @Test
    void aDrawnSeedIsToldOnlyWhenItWasUsed() throws Exception {
        fresh();
        set("set stone");
        assertNull(commands.generatedSeedUsed(), "nothing random in a set of one block");
        set("set stone,dirt seed=7");
        assertNull(commands.generatedSeedUsed(), "the player wrote it");
        Map<String, String> mixed = set("set stone,dirt");
        Long told = commands.generatedSeedUsed();
        assertEquals(commands.seed(), told);
        fresh();
        assertEquals(mixed, set("set stone,dirt seed=" + told), "the told seed repeats the result");
    }

    @Test
    void aMazeKeepsItsOwnSeedWordSoTheSameSeedRepeatsIt() throws Exception {
        Map<String, String>[] built = new Map[3];
        String[] seeds = {"42", "42", "43"};
        for (int i = 0; i < 3; i++) {
            fresh();
            commands.setSelection(BlockPos3i.of(0, 0, 0), BlockPos3i.of(20, 4, 20));
            built[i] = set("maze stone 3 1 width=3 entrances=n seed=" + seeds[i]);
            assertEquals(Long.parseLong(seeds[i]), commands.seed());
        }
        assertEquals(built[0], built[1], "the same seed gave another maze");
        assertNotEquals(built[0], built[2], "another seed gave the same maze");
    }

    @Test
    void aSeedThatIsNotANumberIsRefused() throws Exception {
        fresh();
        CommandResult r = commands.execute("set stone,dirt seed=abc").get(30, TimeUnit.SECONDS);
        assertFalse(r.isSuccess());
        assertTrue(world.blocks.isEmpty());
    }
}
