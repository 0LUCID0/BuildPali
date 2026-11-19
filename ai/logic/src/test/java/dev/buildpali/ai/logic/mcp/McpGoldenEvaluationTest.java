package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonObject;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.impl.SimpleClipboard;
import dev.buildpali.api.command.model.CommandRegistry;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.command.spi.CommandHandler;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.shape.ShapeRegistry;
import dev.buildpali.api.spi.BrushRegistry;
import dev.buildpali.api.spi.ClipboardAccess;
import dev.buildpali.api.spi.ConfigAccess;
import dev.buildpali.api.spi.CoreServices;
import dev.buildpali.api.spi.SelectionAccess;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ROADMAP Phase 2 golden evaluation & opt-in trace filtering test suite.
 */
class McpGoldenEvaluationTest {

    @TempDir
    Path tempDir;

    @Test
    void goldenScenariosProduceSanitizedTracesAndClassifyPositiveVsNegative() throws Exception {
        Path traceFile = tempDir.resolve("mcp-trace.jsonl");
        McpServerConfig config = McpServerConfig.builder()
                .traceOptIn(true)
                .traceFile(traceFile)
                .build();
        InMemoryMcpWorldAccess world = new InMemoryMcpWorldAccess("overworld", -64, 319);
        world.setBlockId(BlockPos3i.of(0, 64, 0), "minecraft:dirt");
        StubCoreServices services = new StubCoreServices();
        McpToolServer server = new McpToolServer(services, world, config);
        McpCallerContext op = McpCallerContext.operator("player-golden", "sess-192.168.1.10");

        // Scenario 1: selection.set + region.read + edit.propose + approve + edit.apply (positive)
        JsonObject selArgs = new JsonObject();
        selArgs.add("pos1", pos(0, 64, 0));
        selArgs.add("pos2", pos(1, 64, 0));
        server.callTool("selection.set", selArgs, op);
        server.callTool("region.read", new JsonObject(), op);

        JsonObject prop1Args = new JsonObject();
        prop1Args.add("min", pos(0, 64, 0));
        prop1Args.add("max", pos(1, 64, 0));
        prop1Args.addProperty("block", "minecraft:stone_bricks");
        String prop1Id = server.callTool("edit.propose", prop1Args, op).get("proposalId").getAsString();
        server.getProposalStore().approve(prop1Id);
        JsonObject applyArgs = new JsonObject();
        applyArgs.addProperty("proposalId", prop1Id);
        server.callTool("edit.apply", applyArgs, op);

        // Scenario 2: edit.propose + edit.discard (negative)
        JsonObject prop2Args = new JsonObject();
        prop2Args.add("min", pos(3, 64, 3));
        prop2Args.add("max", pos(3, 64, 3));
        prop2Args.addProperty("block", "minecraft:glass");
        String prop2Id = server.callTool("edit.propose", prop2Args, op).get("proposalId").getAsString();
        JsonObject discardArgs = new JsonObject();
        discardArgs.addProperty("proposalId", prop2Id);
        server.callTool("edit.discard", discardArgs, op);

        // Scenario 3: history.undo (negative)
        server.callTool("history.undo", new JsonObject(), op);

        // Scenario 4: permission refusal (error bucket)
        McpCallerContext readOnly = McpCallerContext.withPermissions(
                "player-golden", "sess-ro", Collections.singletonList("buildpali.region.read"));
        assertThrows(McpToolServer.McpToolException.class,
                () -> server.callTool("edit.propose", prop2Args, readOnly));

        assertTrue(Files.exists(traceFile));
        String rawTrace = new String(Files.readAllBytes(traceFile), java.nio.charset.StandardCharsets.UTF_8);
        assertFalse(rawTrace.contains("192.168.1.10"), "IP addresses must be redacted in local traces");
        assertTrue(rawTrace.contains("[redacted-ip]"));

        List<JsonObject> entries = server.getTraceRecorder().readEntries();
        McpTraceDatasetFilter.FilterSummary summary = McpTraceDatasetFilter.filter(entries);
        assertEquals(1, summary.getPositiveExamples().size(), "1 approved apply");
        assertEquals(2, summary.getNegativeExamples().size(), "1 discard + 1 undo");
        assertEquals(1, summary.getErrorCount(), "1 permission error");
        assertEquals(1.0 / 3.0, summary.getApprovalRate(), 1e-9);
    }

    @Test
    void sanitizeStripsUrlsEmailsAndIps() {
        String clean = McpTraceRecorder.sanitize(
                "Connect https://play.example.com:25565 as alice@example.org from 10.0.0.42:8080");
        assertFalse(clean.contains("play.example.com"));
        assertFalse(clean.contains("alice@example.org"));
        assertFalse(clean.contains("10.0.0.42"));
    }

    private static JsonObject pos(int x, int y, int z) {
        JsonObject o = new JsonObject();
        o.addProperty("x", x);
        o.addProperty("y", y);
        o.addProperty("z", z);
        return o;
    }

    private static final class StubCoreServices implements CoreServices {
        private final Map<String, SelectionAccess> selections = new ConcurrentHashMap<>();
        private final Map<String, ClipboardAccess> clipboards = new ConcurrentHashMap<>();
        private final HistoryService history = new HistoryService() {
            private final Map<String, Deque<ChangeSet>> undo = new ConcurrentHashMap<>();
            @Override public void record(String sourceId, ChangeSet changeSet) {
                undo.computeIfAbsent(sourceId, k -> new ArrayDeque<>()).push(changeSet);
            }
            @Override public int undo(String sourceId, int times, WorldAccess world) {
                Deque<ChangeSet> q = undo.get(sourceId);
                if (q == null || q.isEmpty()) return 0;
                q.pop().revert(world);
                return 1;
            }
            @Override public int redo(String sourceId, int times, WorldAccess world) { return 0; }
            @Override public void clearHistory(String sourceId) { undo.remove(sourceId); }
            @Override public List<ChangeSet> undoList(String sourceId, int max) {
                Deque<ChangeSet> q = undo.get(sourceId);
                return q == null ? Collections.<ChangeSet>emptyList() : new ArrayList<>(q);
            }
            @Override public Set<String> sources() { return undo.keySet(); }
        };

        @Override public SelectionAccess getSelection(String playerId) {
            return selections.computeIfAbsent(playerId, k -> new SelectionAccess() {
                private BlockPos3i p1, p2;
                @Override public BlockPos3i getPos1() { return p1; }
                @Override public BlockPos3i getPos2() { return p2; }
                @Override public void setPos1(BlockPos3i pos) { p1 = pos; }
                @Override public void setPos2(BlockPos3i pos) { p2 = pos; }
                @Override public boolean isComplete() { return p1 != null && p2 != null; }
                @Override public BlockPos3i getMin() { return p1; }
                @Override public BlockPos3i getMax() { return p2; }
                @Override public void clear() { p1 = null; p2 = null; }
            });
        }
        @Override public ClipboardAccess getClipboard(String playerId) {
            return clipboards.computeIfAbsent(playerId, k -> new ClipboardAccess() {
                private Map<BlockPos3i, String> data = new LinkedHashMap<>();
                private BlockPos3i origin = BlockPos3i.ZERO;
                @Override public Map<BlockPos3i, String> getData() { return data; }
                @Override public BlockPos3i getOrigin() { return origin; }
                @Override public int setData(Map<BlockPos3i, String> d, BlockPos3i o) { data = new LinkedHashMap<>(d); origin = o; return d.size(); }
                @Override public int getSize() { return data.size(); }
                @Override public void rotate(int angleDegrees) {}
                @Override public void flip(String axis) {}
                @Override public void clear() { data.clear(); }
                @Override public Clipboard toClipboard() { return SimpleClipboard.fromBlockIds(data, origin); }
                @Override public void fromClipboard(Clipboard clipboard) {}
            });
        }
        @Override public HistoryService getHistoryService() { return history; }
        @Override public BatchQueue createBatchQueue(WorldAccess worldAccess) { return null; }
        @Override public CommandRegistry getCommandRegistry() {
            return new CommandRegistry() {
                @Override public void register(CommandSpec spec, CommandHandler handler) {}
                @Override public CommandSpec getCommand(String name) { return null; }
                @Override public CommandHandler getHandler(String name) { return null; }
                @Override public boolean hasCommand(String name) { return false; }
                @Override public void unregister(String name) {}
            };
        }
        @Override public BrushRegistry getBrushRegistry() { return null; }
        @Override public Scheduler getScheduler() { return null; }
        @Override public ConfigAccess getConfig() { return null; }
        @Override public ShapeRegistry getShapeRegistry() { return null; }
    }
}
