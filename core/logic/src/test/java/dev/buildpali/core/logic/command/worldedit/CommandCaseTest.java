package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which parts of a command {@link WorldEditCommands} reads case-insensitively: command words and block ids do,
 * block-entity SNBT and quoted text keep their case (CMD-PERM-05: set with NBT reaches the block-entity policy).
 */
class CommandCaseTest {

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
    }

    private final List<String> resolved = new CopyOnWriteArrayList<>();
    private MapWorld world;
    private WorldEditCommands commands;

    @BeforeEach
    void setUp() {
        world = new MapWorld();
        HistoryServiceImpl history = new HistoryServiceImpl(10);
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(new NowScheduler(), world, history, true);
        AsyncEditSession session = new AsyncEditSession("player", queue);
        // the platform resolver reads the SNBT; here the test sees the exact text it would get
        BlockProvider blocks = name -> {
            if (name == null) return null;
            resolved.add(name);
            String id = name.contains("{") ? name.substring(0, name.indexOf('{')) : name;
            return SimpleBlock.of(id.contains(":") ? id : "minecraft:" + id);
        };
        commands = new WorldEditCommands(session, blocks, world, "player", history);
        commands.setSelection(BlockPos3i.of(0, 0, 0), BlockPos3i.of(1, 0, 0));
    }

    private CommandResult run(String command) throws Exception {
        return commands.execute(command).get(30, TimeUnit.SECONDS);
    }

    private boolean resolvedExactly(String text) {
        return resolved.stream().anyMatch(n -> n.contains(text));
    }

    @Test
    void setWithMixedCaseNbtKeepsKeysAndValues() throws Exception {
        run("/bp set command_block{Command:\"say Hi\",TrackOutput:1b}");
        assertTrue(resolvedExactly("command_block{Command:\"say Hi\",TrackOutput:1b}"), "resolver got " + resolved);
        assertEquals("minecraft:command_block", world.id(0, 0, 0));
    }

    @Test
    void nestedSnbtWithSingleQuotedJsonKeepsCase() throws Exception {
        String sign = "oak_sign{front_text:{messages:['{\"text\":\"Hi\",\"clickEvent\":"
            + "{\"action\":\"run_command\",\"value\":\"/say Hi\"}}','\"\"','\"\"','\"\"']}}";
        run("/bp set " + sign);
        assertTrue(resolvedExactly("\"clickEvent\""), "resolver got " + resolved);
        assertTrue(resolvedExactly("/say Hi"), "resolver got " + resolved);
    }

    @Test
    void upperCaseWordsAndBlockIdsStillWork() throws Exception {
        run("/BP SET Minecraft:Stone");
        assertEquals("minecraft:stone", world.id(0, 0, 0));
        assertEquals("minecraft:stone", world.id(1, 0, 0));
        run("SET GLASS");
        assertEquals("minecraft:glass", world.id(0, 0, 0));
    }

    @Test
    void quotedTextKeepsItsSpacesAndCaseInEveryCommand() throws Exception {
        for (String line : new String[]{"set %s", "walls %s", "replace air %s", "sphere %s 2 0 0 0"}) {
            resolved.clear();
            CommandResult result = run("/bp " + String.format(line, "sign(Oak_Sign,'It''s No. 1 seed=x','B  c')"));
            assertTrue(result.isSuccess(), line + ": " + result.getMessage());
            assertTrue(resolvedExactly("It\\'s No. 1 seed=x"), line + ": resolver got " + resolved);
            assertTrue(resolvedExactly("B  c"), line + ": resolver got " + resolved);
        }
        run("/bp set nbt(chest,'{Lock:\"My Key\"}')");
        assertTrue(resolvedExactly("chest{Lock:\"My Key\"}"), "resolver got " + resolved);
    }

    @Test
    void spacesInBracketsDoNotEndAWord() throws Exception {
        for (String line : new String[]{"set weight(3, stone),dirt", "walls linear(stone, dirt)",
            "set nbt(chest, '{Lock:\"a  b\"}', i=1..3, where=$i == 2)"}) {
            CommandResult result = run("/bp " + line);
            assertTrue(result.isSuccess(), line + ": " + result.getMessage());
        }
        assertTrue(resolvedExactly("chest{Lock:\"a  b\"}"), "resolver got " + resolved);
    }

    @Test
    void lowersOnlyOutsideSnbtAndDoubleQuotes() {
        assertEquals("set chest{CustomName:'{\"text\":\"A}B\"}'}",
            WorldEditCommands.lowerOutsideLiterals("SET Chest{CustomName:'{\"text\":\"A}B\"}'}"));
        assertEquals("set \"Keep Me\" stone", WorldEditCommands.lowerOutsideLiterals("SET \"Keep Me\" STONE"));
        // an apostrophe outside SNBT is not a string: the words after it are still lowered
        assertEquals("it's stone", WorldEditCommands.lowerOutsideLiterals("IT'S STONE"));
    }
}
