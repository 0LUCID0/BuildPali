package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.command.model.ArgumentSpec;
import dev.buildpali.api.command.model.CommandMeta;
import dev.buildpali.api.command.model.CommandRegistry;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.command.spi.CommandHandler;
import dev.buildpali.api.command.syntax.ArgType;
import dev.buildpali.api.command.syntax.CommandValidation;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditIds;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.shape.ShapeRegistry;
import dev.buildpali.api.spi.BrushRegistry;
import dev.buildpali.api.spi.ClipboardAccess;
import dev.buildpali.api.spi.ConfigAccess;
import dev.buildpali.api.spi.CoreServices;
import dev.buildpali.api.spi.SelectionAccess;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests covering MCP-01..MCP-10 and NF-10 security/approval/undo boundaries.
 *
 * <p>Parts:
 * <ul>
 *   <li>Selection, region, edit proposal, clipboard, and history tool contract tests</li>
 *   <li>Command execution ({@code command.run}) and pre-execution validation ({@code command.validate}) tests</li>
 *   <li>HTTP loopback/auth transport checks and in-memory test doubles</li>
 * </ul>
 */
public class McpToolServerTest {

    private static final String ID = UUID.nameUUIDFromBytes("builder-one".getBytes(StandardCharsets.UTF_8)).toString();

    private InMemoryMcpWorldAccess world;
    private InMemoryCoreServices services;
    private McpServerConfig config;
    private McpToolServer server;
    private McpCallerContext fullCaller;
    /** The same program, let to edit by itself. */
    private McpCallerContext alone;

    @BeforeEach
    public void setUp(@TempDir Path tempDir) {
        world = new InMemoryMcpWorldAccess();
        services = new InMemoryCoreServices();
        config = McpServerConfig.builder()
                .bindAddress("127.0.0.1")
                .port(0)
                .maxRegionReadBlocks(256)
                .maxProposalBlocks(128)
                .traceOptIn(true)
                .traceFile(tempDir.resolve("mcp-traces.jsonl"))
                .build();
        server = new McpToolServer(services, world, config);
        fullCaller = caller(AccessLevel.PROPOSE);
        alone = caller(AccessLevel.OWNER);
    }

    private static McpCallerContext caller(AccessLevel level) {
        return TestCallers.withRights(ID, level, "buildpali.selection", "buildpali.region.read", "buildpali.edit",
                "buildpali.clipboard", "buildpali.history", "buildpali.command");
    }

    @Test
    public void selectionRegionAndInspectToolsWorkAndRespectVolumeLimits() {
        world.setBlockId(BlockPos3i.of(0, 64, 0), "minecraft:stone");
        world.setBlockId(BlockPos3i.of(1, 64, 0), "minecraft:stone");
        world.setBlockId(BlockPos3i.of(1, 65, 1), "minecraft:oak_planks");

        JsonObject setArgs = new JsonObject();
        setArgs.add("pos1", pos(0, 64, 0));
        setArgs.add("pos2", pos(1, 65, 1));
        JsonObject selSet = server.callTool("selection.set", setArgs, fullCaller);
        assertTrue(selSet.get("complete").getAsBoolean());
        assertEquals(8L, selSet.get("volume").getAsLong());

        JsonObject selGet = server.callTool("selection.get", new JsonObject(), fullCaller);
        assertEquals(8L, selGet.get("volume").getAsLong());

        JsonObject read = server.callTool("region.read", new JsonObject(), fullCaller);
        assertEquals(8L, read.get("volume").getAsLong());
        assertEquals(3, read.get("nonAirCount").getAsInt());
        assertEquals(8, read.getAsJsonArray("blocks").size());
        assertTrue(read.getAsJsonArray("palette").size() >= 3);

        JsonObject inspect = server.callTool("region.inspect", new JsonObject(), fullCaller);
        assertEquals(8L, inspect.get("volume").getAsLong());
        assertEquals(3, inspect.get("nonAirBlocks").getAsInt());
        assertEquals(5L, inspect.get("airBlocks").getAsLong());
        assertEquals(64, inspect.get("minSolidY").getAsInt());
        assertEquals(65, inspect.get("maxSolidY").getAsInt());

        JsonObject hugeRead = new JsonObject();
        hugeRead.add("min", pos(0, 60, 0));
        hugeRead.add("max", pos(20, 70, 20)); // volume > 256 limit
        McpToolServer.McpToolException limitEx = assertThrows(
                McpToolServer.McpToolException.class,
                () -> server.callTool("region.read", hugeRead, fullCaller));
        assertEquals("LIMIT_EXCEEDED", limitEx.getErrorCode());
    }

    @Test
    public void editProposalRequiresApprovalThenAppliesAndSessionUndoReverts() {
        world.setBlockId(BlockPos3i.of(2, 64, 2), "minecraft:grass_block");

        // Record an unrelated manual edit outside MCP session so we verify undo isolation
        services.getHistoryService().record("manual-player", new DummyChangeSet("manual-player", "manual build"));

        JsonObject proposeArgs = new JsonObject();
        proposeArgs.addProperty("description", "Place stone pad");
        JsonArray changes = new JsonArray();
        changes.add(change(2, 64, 2, "minecraft:stone"));
        changes.add(change(3, 64, 2, "minecraft:stone_bricks"));
        proposeArgs.add("changes", changes);

        JsonObject proposed = server.callTool("edit.propose", proposeArgs, fullCaller);
        String proposalId = proposed.get("proposalId").getAsString();
        assertEquals("PENDING", proposed.get("status").getAsString());
        assertEquals(ID, proposed.get("historySourceId").getAsString());

        // World must remain untouched until approved + applied
        assertEquals("minecraft:grass_block", world.getBlockId(BlockPos3i.of(2, 64, 2)));
        assertEquals("minecraft:air", world.getBlockId(BlockPos3i.of(3, 64, 2)));

        JsonObject applyArgs = new JsonObject();
        applyArgs.addProperty("proposalId", proposalId);
        McpToolServer.McpToolException approvalEx = assertThrows(
                McpToolServer.McpToolException.class,
                () -> server.callTool("edit.apply", applyArgs, fullCaller));
        assertEquals("APPROVAL_REQUIRED", approvalEx.getErrorCode());

        // Approve proposal and apply
        assertTrue(server.getProposalStore().approve(proposalId));
        JsonObject applied = server.callTool("edit.apply", applyArgs, fullCaller);
        assertEquals("APPLIED", applied.get("status").getAsString());
        assertEquals(2, applied.get("appliedBlocks").getAsInt());
        assertEquals("minecraft:stone", world.getBlockId(BlockPos3i.of(2, 64, 2)));
        assertEquals("minecraft:stone_bricks", world.getBlockId(BlockPos3i.of(3, 64, 2)));

        JsonObject histList = server.callTool("history.list", new JsonObject(), fullCaller);
        assertEquals(1, histList.getAsJsonArray("entries").size());

        // Attempting to undo non-MCP source must be rejected
        JsonObject crossSourceUndo = new JsonObject();
        crossSourceUndo.addProperty("sourceId", "manual-player");
        McpToolServer.McpToolException crossEx = assertThrows(
                McpToolServer.McpToolException.class,
                () -> server.callTool("history.undo", crossSourceUndo, alone));
        assertEquals("PERMISSION_DENIED", crossEx.getErrorCode());

        // taking an edit back changes the world too: not for one that only proposes
        assertEquals("PERMISSION_DENIED", refusal(() -> server.callTool("history.undo", new JsonObject(), fullCaller)));
        JsonObject undo = server.callTool("history.undo", new JsonObject(), alone);
        assertEquals(1, undo.get("undoneCount").getAsInt());
        assertEquals("minecraft:grass_block", world.getBlockId(BlockPos3i.of(2, 64, 2)));
        assertEquals("minecraft:air", world.getBlockId(BlockPos3i.of(3, 64, 2)));
    }

    @Test
    public void resultNamesTheEditAndUndoNamesTheEditItReverted() {
        JsonObject proposeArgs = new JsonObject();
        proposeArgs.addProperty("description", "One block");
        JsonArray changes = new JsonArray();
        changes.add(change(5, 64, 5, "minecraft:stone"));
        proposeArgs.add("changes", changes);
        String proposalId = server.callTool("edit.propose", proposeArgs, fullCaller).get("proposalId").getAsString();
        assertTrue(server.getProposalStore().approve(proposalId));
        JsonObject applyArgs = new JsonObject();
        applyArgs.addProperty("proposalId", proposalId);

        JsonObject applied = server.callTool("edit.apply", applyArgs, fullCaller).getAsJsonObject("result");
        assertTrue(applied.get("ok").getAsBoolean());
        assertEquals(1, applied.get("changedBlocks").getAsInt());
        String editId = applied.get("editId").getAsString();

        JsonObject undone = server.callTool("history.undo", new JsonObject(), alone).getAsJsonObject("result");
        assertEquals(1, undone.getAsJsonArray("undoneEditIds").size());
        assertEquals(editId, undone.getAsJsonArray("undoneEditIds").get(0).getAsString());

        List<JsonObject> trace = server.getTraceRecorder().readEntries();
        JsonObject undoEntry = trace.get(trace.size() - 1);
        assertEquals(editId, undoEntry.getAsJsonObject("result").getAsJsonArray("undoneEditIds").get(0).getAsString());
    }

    @Test
    public void aCommandThatReturnsZeroIsRecordedAsAFailure() {
        CommandSpec failing = new CommandSpec(
                new CommandMeta("nothing", Collections.<String>emptyList(), "Does nothing", null, "/bp nothing"),
                Collections.<ArgumentSpec>emptyList(),
                Collections.<dev.buildpali.api.command.model.SuggestionProvider>emptyList());
        services.getCommandRegistry().register(failing, ctx -> 0);
        server.exposeCommands(Collections.singletonList(failing));
        JsonObject args = new JsonObject();
        args.addProperty("name", "nothing");

        JsonObject result = server.callTool("command.run", args, alone).getAsJsonObject("result");

        assertFalse(result.get("ok").getAsBoolean());
        List<JsonObject> trace = server.getTraceRecorder().readEntries();
        assertEquals("fail", trace.get(trace.size() - 1).get("outcome").getAsString());
    }

    @Test
    public void editDiscardCancelsProposalAndClipboardCopyPasteStagesProposal() {
        world.setBlockId(BlockPos3i.of(0, 64, 0), "minecraft:oak_log");
        world.setBlockId(BlockPos3i.of(1, 64, 0), "minecraft:glass");

        JsonObject copyArgs = new JsonObject();
        copyArgs.add("min", pos(0, 64, 0));
        copyArgs.add("max", pos(1, 64, 0));
        JsonObject copied = server.callTool("clipboard.copy", copyArgs, fullCaller);
        assertEquals(2, copied.get("copiedBlocks").getAsInt());

        JsonObject pasteArgs = new JsonObject();
        pasteArgs.add("at", pos(10, 64, 10));
        JsonObject pasteProposal = server.callTool("clipboard.paste", pasteArgs, fullCaller);
        String propId = pasteProposal.get("proposalId").getAsString();
        assertEquals("PENDING", pasteProposal.get("status").getAsString());
        assertEquals(2, pasteProposal.get("changeCount").getAsInt());

        JsonObject discardArgs = new JsonObject();
        discardArgs.addProperty("proposalId", propId);
        JsonObject discarded = server.callTool("edit.discard", discardArgs, fullCaller);
        assertEquals("DISCARDED", discarded.get("status").getAsString());
        assertEquals("minecraft:air", world.getBlockId(BlockPos3i.of(10, 64, 10)));
    }

    @Test
    public void permissionsEnforcedOnToolsAndCommands() {
        McpCallerContext readOnly = TestCallers.withRights(ID, AccessLevel.OWNER, "buildpali.region.read");

        JsonObject proposeArgs = new JsonObject();
        proposeArgs.add("min", pos(0, 64, 0));
        proposeArgs.add("max", pos(0, 64, 0));
        proposeArgs.addProperty("block", "stone");

        McpToolServer.McpToolException denied = assertThrows(
                McpToolServer.McpToolException.class,
                () -> server.callTool("edit.propose", proposeArgs, readOnly));
        assertEquals("PERMISSION_DENIED", denied.getErrorCode());

        // Command execution respects CommandMeta.permission()
        CommandSpec buildCmd = new CommandSpec(
                new CommandMeta("setstone", Collections.<String>emptyList(), "Set stone", "buildpali.admin.setstone", "/bp setstone <count>"),
                Collections.singletonList(new ArgumentSpec("count", ArgType.INT, true, null)),
                Collections.<dev.buildpali.api.command.model.SuggestionProvider>emptyList());
        services.getCommandRegistry().register(buildCmd, ctx -> {
            int count = ctx.getArgument("count", Integer.class);
            ctx.getPlayer().sendMessage("Placed " + count);
            return 1;
        });
        server.exposeCommands(Collections.singletonList(buildCmd));

        JsonObject list = server.callTool("command.list", new JsonObject(), fullCaller);
        assertEquals(1, list.getAsJsonArray("commands").size());

        JsonObject cmdRunArgs = new JsonObject();
        cmdRunArgs.addProperty("name", "setstone");
        JsonObject cmdArgs = new JsonObject();
        cmdArgs.addProperty("count", 5);
        cmdRunArgs.add("arguments", cmdArgs);

        // the owner lacks buildpali.admin.setstone
        McpToolServer.McpToolException cmdDenied = assertThrows(
                McpToolServer.McpToolException.class,
                () -> server.callTool("command.run", cmdRunArgs, alone));
        assertEquals("PERMISSION_DENIED", cmdDenied.getErrorCode());

        // Operator caller succeeds
        McpCallerContext opCaller = TestCallers.at(ID, AccessLevel.OWNER);
        JsonObject cmdResult = server.callTool("command.run", cmdRunArgs, opCaller);
        assertEquals(1, cmdResult.get("exitCode").getAsInt());
        assertEquals("Placed 5", cmdResult.getAsJsonArray("messages").get(0).getAsString());
    }

    @Test
    public void bpCommandRunGoesThroughTheGameParserAsALineInListedOrder() {
        CommandSpec set = new CommandSpec(
                new CommandMeta("bp edit set", Collections.<String>emptyList(), "", "buildpali.command", "/bp edit set <pattern> [opts]"),
                java.util.Arrays.asList(new ArgumentSpec("pattern", ArgType.STRING, true, null),
                        new ArgumentSpec("opts", ArgType.STRING, false, null)),
                Collections.<dev.buildpali.api.command.model.SuggestionProvider>emptyList());
        server.exposeCommands(Collections.singletonList(set));
        final List<String> ran = new ArrayList<>();
        server.setCommandLineRunner((caller, line, approved) -> {
            ran.add(caller.getId() + " " + line);
            return new McpCommandLineRunner.Result(line.contains("bogus") ? 0 : 12, Collections.singletonList("done"));
        });
        McpCallerContext op = TestCallers.at(ID, AccessLevel.OWNER);

        JsonObject call = new JsonObject();
        call.addProperty("name", "bp edit set");
        JsonObject a = new JsonObject();
        a.addProperty("opts", "mask=air");
        a.addProperty("pattern", "height(0..3,stone)");
        call.add("arguments", a);
        JsonObject out = server.callTool("command.run", call, op);
        assertEquals(ID + " bp edit set height(0..3,stone) mask=air", ran.get(0));
        assertEquals(12, out.get("exitCode").getAsInt());
        assertEquals("done", out.getAsJsonArray("messages").get(0).getAsString());
        assertTrue(McpToolServer.structuredResult("command.run", out).get("ok").getAsBoolean());

        a.addProperty("pattern", "bogus");
        assertFalse(McpToolServer.structuredResult("command.run", server.callTool("command.run", call, op)).get("ok").getAsBoolean(),
                "a line the game refuses is not ok");

        a.remove("pattern");
        assertEquals("INVALID_PARAMS", assertThrows(McpToolServer.McpToolException.class,
                () -> server.callTool("command.run", call, op)).getErrorCode());
        a.addProperty("pattern", "stone");
        a.addProperty("radius", 3);
        assertEquals("INVALID_PARAMS", assertThrows(McpToolServer.McpToolException.class,
                () -> server.callTool("command.run", call, op)).getErrorCode());
        assertEquals(2, ran.size(), "a refused call never reaches the game");
    }

    @Test
    public void commandValidateChecksLinesAndPlansWithoutExecuting() {
        final List<String> ran = new ArrayList<>();
        server.setCommandLineRunner(new McpCommandLineRunner() {
            @Override
            public Result run(McpCallerContext caller, String line, boolean approved) {
                ran.add(line);
                return new Result(1, Collections.singletonList("ran"));
            }

            @Override
            public dev.buildpali.api.command.syntax.CommandValidation.Result validate(McpCallerContext caller, String line) {
                String clean = line.startsWith("/") ? line.substring(1).trim() : line.trim();
                if (clean.contains("bogus")) {
                    return dev.buildpali.api.command.syntax.CommandValidation.Result.fail(
                        clean, 8, "Unknown subcommand", Collections.singletonList("set"), "/bp edit set stone");
                }
                return dev.buildpali.api.command.syntax.CommandValidation.Result.ok(clean);
            }
        });
        McpCallerContext op = TestCallers.at(ID, AccessLevel.OWNER);

        JsonObject okCall = new JsonObject();
        okCall.addProperty("command", "/bp edit set stone");
        JsonObject okOut = server.callTool("command.validate", okCall, op);
        assertTrue(okOut.get("valid").getAsBoolean());
        assertTrue(McpToolServer.structuredResult("command.validate", okOut).get("ok").getAsBoolean());

        JsonObject badCall = new JsonObject();
        badCall.addProperty("command", "bp edit bogus");
        JsonObject badOut = server.callTool("command.validate", badCall, op);
        assertFalse(badOut.get("valid").getAsBoolean());
        assertEquals(8, badOut.get("position").getAsInt());
        assertEquals("set", badOut.getAsJsonArray("expected").get(0).getAsString());
        assertEquals("/bp edit set stone", badOut.get("example").getAsString());
        assertFalse(McpToolServer.structuredResult("command.validate", badOut).get("ok").getAsBoolean());

        JsonObject plan = new JsonObject();
        JsonObject origin = new JsonObject();
        origin.addProperty("x", 10);
        origin.addProperty("y", 64);
        origin.addProperty("z", 20);
        plan.add("origin", origin);
        JsonObject vars = new JsonObject();
        vars.addProperty("mat", "stone");
        vars.addProperty("h", "$calc($oy - 60)");
        plan.add("vars", vars);
        com.google.gson.JsonArray steps = new com.google.gson.JsonArray();
        steps.add("/bp generate cuboid $mat 5 $h 5 at=$origin");
        steps.add("/bp edit bogus $missing");
        plan.add("steps", steps);

        // the formula layer lives in core and registers itself at start-up: here it is a stand-in that knows this one
        CommandValidation.setFormula(expression -> {
            assertEquals("(64.0) - 60", expression);
            return 4;
        });
        JsonObject planCall = new JsonObject();
        planCall.add("plan", plan);
        JsonObject planOut;
        try {
            planOut = server.callTool("command.validate", planCall, op);
        } finally {
            CommandValidation.setFormula(null);
        }
        assertFalse(planOut.get("valid").getAsBoolean());
        assertTrue(planOut.getAsJsonArray("steps").get(0).getAsJsonObject().get("valid").getAsBoolean());
        assertEquals("/bp generate cuboid stone 5 4 5 at=10,64,20",
            planOut.getAsJsonArray("steps").get(0).getAsJsonObject().get("resolvedCommand").getAsString());
        assertFalse(planOut.getAsJsonArray("steps").get(1).getAsJsonObject().get("valid").getAsBoolean());
        assertEquals(0, ran.size(), "validation never runs commands");
    }

    private static String refusal(org.junit.jupiter.api.function.Executable call) {
        return assertThrows(McpToolServer.McpToolException.class, call).getErrorCode();
    }

    private static JsonObject block(int x) {
        JsonObject args = new JsonObject();
        args.add("min", pos(x, 64, 0));
        args.add("max", pos(x, 64, 0));
        args.addProperty("block", "stone");
        return args;
    }

    @Test
    public void whatEachLevelMayWriteAlone() {
        // the owner has selected x 0..9
        McpWorldAccess selected = new InMemoryMcpWorldAccess() {
            @Override
            public boolean reaches(McpCallerContext caller, BlockPos3i pos) {
                return pos.getX() >= 0 && pos.getX() < 10;
            }
        };
        McpToolServer srv = new McpToolServer(services, selected, config);
        assertEquals("PERMISSION_DENIED", refusal(() -> srv.callTool("edit.propose", block(1), caller(AccessLevel.LOOK))));
        assertEquals("PENDING", srv.callTool("edit.propose", block(1), caller(AccessLevel.PROPOSE)).get("status").getAsString());
        assertEquals("APPROVED", srv.callTool("edit.propose", block(1), caller(AccessLevel.SELECTION)).get("status").getAsString());
        assertEquals("PENDING", srv.callTool("edit.propose", block(10), caller(AccessLevel.SELECTION)).get("status").getAsString());
        assertEquals("APPROVED", srv.callTool("edit.propose", block(10), caller(AccessLevel.OWNER)).get("status").getAsString());
        assertEquals("PERMISSION_DENIED", refusal(() -> srv.callTool("history.undo", new JsonObject(), caller(AccessLevel.LOOK))));
        srv.callTool("selection.get", new JsonObject(), caller(AccessLevel.LOOK));
    }

    @Test
    public void aCommandWaitsForTheOwnerUnlessTheLevelLetsItRun() {
        CommandSpec set = new CommandSpec(
                new CommandMeta("bp edit set", Collections.<String>emptyList(), "", "", "/bp edit set <pattern>"),
                Collections.singletonList(new ArgumentSpec("pattern", ArgType.STRING, true, null)),
                Collections.<dev.buildpali.api.command.model.SuggestionProvider>emptyList());
        server.exposeCommands(Collections.singletonList(set));
        List<String> ran = new ArrayList<>();
        server.setCommandLineRunner((caller, line, approved) -> {
            ran.add(line + " approved=" + approved);
            return new McpCommandLineRunner.Result(1, Collections.<String>emptyList());
        });
        JsonObject call = new JsonObject();
        call.addProperty("name", "bp edit set");
        JsonObject a = new JsonObject();
        a.addProperty("pattern", "stone");
        call.add("arguments", a);

        assertEquals("PERMISSION_DENIED", refusal(() -> server.callTool("command.run", call, caller(AccessLevel.LOOK))));
        JsonObject held = server.callTool("command.run", call, fullCaller);
        assertEquals("PENDING", held.get("status").getAsString());
        assertEquals("bp edit set stone", held.get("command").getAsString());
        assertTrue(ran.isEmpty(), "nothing ran before the owner said yes");

        JsonObject apply = new JsonObject();
        apply.addProperty("proposalId", held.get("proposalId").getAsString());
        assertEquals("APPROVAL_REQUIRED", refusal(() -> server.callTool("edit.apply", apply, fullCaller)));
        assertTrue(server.getProposalStore().approve(held.get("proposalId").getAsString()));
        assertEquals(1, server.callTool("edit.apply", apply, fullCaller).get("exitCode").getAsInt());
        assertEquals("INVALID_STATE", refusal(() -> server.callTool("edit.apply", apply, fullCaller)), "it runs once");
        assertEquals(Collections.singletonList("bp edit set stone approved=true"), ran);

        server.callTool("command.run", call, caller(AccessLevel.SELECTION));
        assertEquals("bp edit set stone approved=false", ran.get(1), "alone it keeps to the selection");
    }

    @Test
    public void onlyKnownLookingCommandsCountAsLooking() {
        for (String line : new String[]{"/bp selection expand 3", "bp system info", "bp history list", "bp help edit"}) {
            assertTrue(AccessLevel.LOOK.runsAlone(line), line);
        }
        for (String line : new String[]{"bp edit set stone", "bp near fill stone 5", "setblock 1 2 3 stone", "bp history undo",
                "bp history rollback Steve", "bp system job confirm", "bp", "", "execute run bp selection clear"}) {
            assertFalse(AccessLevel.PROPOSE.runsAlone(line), line);
        }
        assertTrue(AccessLevel.SELECTION.runsAlone("bp edit set stone"));
        assertFalse(AccessLevel.SELECTION.runsAlone("bp history undo 2"));
        for (String line : new String[]{"bp near fill stone 5", "bp history rollback Steve", "setblock 1 2 3 stone", "bp entity remove"}) {
            assertFalse(AccessLevel.SELECTION.runsAlone(line), line);
        }
    }

    @Test
    public void nothingWorksWhileTheOwnerIsAway() {
        McpCallerContext orphan = new McpCallerContext(ID, "Steve.x", "owner", AccessLevel.OWNER, node -> true, () -> "Steve is not in the game");
        assertEquals("PERMISSION_DENIED", refusal(() -> server.callTool("region.read", block(0), orphan)));
        assertEquals("PERMISSION_DENIED", refusal(() -> server.callTool("edit.propose", block(0), orphan)));
    }

    @Test
    public void aProgramSettlesOnlyItsOwnProposalsAndLeavesAFewWaiting() {
        String id = server.callTool("edit.propose", block(0), fullCaller).get("proposalId").getAsString();
        JsonObject args = new JsonObject();
        args.addProperty("proposalId", id);
        assertEquals("PERMISSION_DENIED",
                refusal(() -> server.callTool("edit.discard", args, TestCallers.at("another", AccessLevel.OWNER))));
        for (int i = 1; i < McpProposalStore.MAX_WAITING; i++) server.callTool("edit.propose", block(i), fullCaller);
        assertEquals("LIMIT_EXCEEDED", refusal(() -> server.callTool("edit.propose", block(0), fullCaller)));
        server.callTool("edit.discard", args, fullCaller);
        server.callTool("edit.propose", block(0), fullCaller);
    }

    @Test
    public void whatWaitsForEditsDoesNotHoldTheWorldsThread() {
        boolean[] held = {false};
        List<Boolean> undoHeld = new ArrayList<>();
        McpToolServer waiting = new McpToolServer(services, new InMemoryMcpWorldAccess() {
            @Override
            public <T> T onWorldThread(Supplier<T> work) {
                held[0] = true;
                try {
                    return work.get();
                } finally {
                    held[0] = false;
                }
            }

            @Override
            public List<ChangeSet> undo(McpCallerContext caller, int times, HistoryService history) {
                undoHeld.add(held[0]);
                return super.undo(caller, times, history);
            }
        }, config);
        waiting.callTool("history.undo", new JsonObject(), alone);
        // the undo's own job needs that thread: held, the whole server stood still until the wait gave up
        assertEquals(Collections.singletonList(false), undoHeld);
    }

    @Test
    public void configRejectsNonLoopbackAndHttpTransportRequiresBearerToken() throws IOException {
        assertThrows(IllegalArgumentException.class, () -> McpServerConfig.builder().bindAddress("0.0.0.0").build());

        try (McpHttpServer httpServer = new McpHttpServer(config, server, key -> "the-key".equals(key) ? fullCaller : null)) {
            httpServer.start();
            URL url = new URL(httpServer.getEndpointUrl());

            // Missing token -> 401
            HttpURLConnection unauth = (HttpURLConnection) url.openConnection();
            unauth.setRequestMethod("POST");
            unauth.setDoOutput(true);
            try (OutputStream os = unauth.getOutputStream()) {
                os.write("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}".getBytes(StandardCharsets.UTF_8));
            }
            assertEquals(401, unauth.getResponseCode());

            // a wrong key -> 401
            HttpURLConnection wrong = (HttpURLConnection) url.openConnection();
            wrong.setRequestMethod("POST");
            wrong.setRequestProperty("Authorization", "Bearer another");
            wrong.setDoOutput(true);
            try (OutputStream os = wrong.getOutputStream()) {
                os.write("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}".getBytes(StandardCharsets.UTF_8));
            }
            assertEquals(401, wrong.getResponseCode());

            // Valid Bearer token -> 200 JSON-RPC result + trace recorded
            HttpURLConnection auth = (HttpURLConnection) url.openConnection();
            auth.setRequestMethod("POST");
            auth.setRequestProperty("Authorization", "Bearer the-key");
            auth.setRequestProperty("Content-Type", "application/json");
            auth.setDoOutput(true);
            String rpcBody = "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"selection.get\",\"arguments\":{}}}";
            try (OutputStream os = auth.getOutputStream()) {
                os.write(rpcBody.getBytes(StandardCharsets.UTF_8));
            }
            assertEquals(200, auth.getResponseCode());
            String respBody = readAll(auth.getInputStream());
            JsonObject rpcResp = JsonParser.parseString(respBody).getAsJsonObject();
            assertEquals(2, rpcResp.get("id").getAsInt());
            assertTrue(rpcResp.has("result"));

            List<String> traces = Files.readAllLines(config.getTraceFile(), StandardCharsets.UTF_8);
            assertFalse(traces.isEmpty(), "Expected opt-in trace entry on disk");
            assertTrue(traces.get(0).contains("selection.get"));
        }
    }

    private static JsonObject pos(int x, int y, int z) {
        JsonObject o = new JsonObject();
        o.addProperty("x", x);
        o.addProperty("y", y);
        o.addProperty("z", z);
        return o;
    }

    private static JsonObject change(int x, int y, int z, String block) {
        JsonObject o = pos(x, y, z);
        o.addProperty("block", block);
        return o;
    }

    private static String readAll(InputStream is) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[1024];
        int n;
        while ((n = is.read(buf)) >= 0) {
            baos.write(buf, 0, n);
        }
        return new String(baos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static final class InMemoryCoreServices implements CoreServices {
        private final Map<String, SelectionAccess> selections = new LinkedHashMap<>();
        private final Map<String, ClipboardAccess> clipboards = new LinkedHashMap<>();
        private final InMemoryHistoryService historyService = new InMemoryHistoryService();
        private final InMemoryCommandRegistry commandRegistry = new InMemoryCommandRegistry();

        @Override
        public SelectionAccess getSelection(String playerId) {
            return selections.computeIfAbsent(playerId, k -> new InMemorySelectionAccess());
        }

        @Override
        public ClipboardAccess getClipboard(String playerId) {
            return clipboards.computeIfAbsent(playerId, k -> new InMemoryClipboardAccess());
        }

        @Override public HistoryService getHistoryService() { return historyService; }
        @Override public BatchQueue createBatchQueue(WorldAccess worldAccess) { return null; }
        @Override public CommandRegistry getCommandRegistry() { return commandRegistry; }
        @Override public BrushRegistry getBrushRegistry() { return null; }
        @Override public Scheduler getScheduler() { return null; }
        @Override public ConfigAccess getConfig() { return null; }
        @Override public ShapeRegistry getShapeRegistry() { return null; }
    }

    private static final class InMemorySelectionAccess implements SelectionAccess {
        private BlockPos3i pos1;
        private BlockPos3i pos2;

        @Override public BlockPos3i getPos1() { return pos1; }
        @Override public BlockPos3i getPos2() { return pos2; }
        @Override public void setPos1(BlockPos3i pos) { this.pos1 = pos; }
        @Override public void setPos2(BlockPos3i pos) { this.pos2 = pos; }
        @Override public boolean isComplete() { return pos1 != null && pos2 != null; }
        @Override
        public BlockPos3i getMin() {
            if (!isComplete()) return null;
            return BlockPos3i.of(
                    Math.min(pos1.getX(), pos2.getX()),
                    Math.min(pos1.getY(), pos2.getY()),
                    Math.min(pos1.getZ(), pos2.getZ()));
        }
        @Override
        public BlockPos3i getMax() {
            if (!isComplete()) return null;
            return BlockPos3i.of(
                    Math.max(pos1.getX(), pos2.getX()),
                    Math.max(pos1.getY(), pos2.getY()),
                    Math.max(pos1.getZ(), pos2.getZ()));
        }
        @Override public void clear() { pos1 = null; pos2 = null; }
    }

    private static final class InMemoryClipboardAccess implements ClipboardAccess {
        private Map<BlockPos3i, String> data = Collections.emptyMap();
        private BlockPos3i origin = BlockPos3i.ORIGIN;

        @Override public Map<BlockPos3i, String> getData() { return data; }
        @Override public BlockPos3i getOrigin() { return origin; }
        @Override
        public int setData(Map<BlockPos3i, String> data, BlockPos3i origin) {
            this.data = new LinkedHashMap<>(data);
            this.origin = origin;
            return this.data.size();
        }
        @Override public int getSize() { return data.size(); }
        @Override public void rotate(int angleDegrees) {}
        @Override public void flip(String axis) {}
        @Override public void clear() { data = Collections.emptyMap(); }
        @Override public Clipboard toClipboard() { return null; }
        @Override public void fromClipboard(Clipboard clipboard) {}
    }

    private static final class InMemoryHistoryService implements HistoryService {
        private final Map<String, Deque<ChangeSet>> undoStacks = new LinkedHashMap<>();
        private final Map<String, Deque<ChangeSet>> redoStacks = new LinkedHashMap<>();

        @Override
        public void record(String sourceId, ChangeSet changeSet) {
            undoStacks.computeIfAbsent(sourceId, k -> new ArrayDeque<>()).push(changeSet);
            redoStacks.computeIfAbsent(sourceId, k -> new ArrayDeque<>()).clear();
        }

        @Override
        public int undo(String sourceId, int times, WorldAccess world) {
            Deque<ChangeSet> stack = undoStacks.get(sourceId);
            if (stack == null) return 0;
            int count = 0;
            while (count < times && !stack.isEmpty()) {
                ChangeSet cs = stack.pop();
                cs.revert(world);
                redoStacks.computeIfAbsent(sourceId, k -> new ArrayDeque<>()).push(cs);
                count++;
            }
            return count;
        }

        @Override
        public int redo(String sourceId, int times, WorldAccess world) {
            Deque<ChangeSet> stack = redoStacks.get(sourceId);
            if (stack == null) return 0;
            int count = 0;
            while (count < times && !stack.isEmpty()) {
                ChangeSet cs = stack.pop();
                cs.apply(world);
                undoStacks.computeIfAbsent(sourceId, k -> new ArrayDeque<>()).push(cs);
                count++;
            }
            return count;
        }

        @Override
        public void clearHistory(String sourceId) {
            undoStacks.remove(sourceId);
            redoStacks.remove(sourceId);
        }

        @Override
        public List<ChangeSet> undoList(String sourceId, int max) {
            Deque<ChangeSet> stack = undoStacks.get(sourceId);
            if (stack == null) return Collections.emptyList();
            List<ChangeSet> list = new ArrayList<>();
            for (ChangeSet cs : stack) {
                list.add(cs);
                if (list.size() >= max) break;
            }
            return list;
        }

        @Override
        public Set<String> sources() {
            return new LinkedHashSet<>(undoStacks.keySet());
        }
    }

    private static final class InMemoryCommandRegistry implements CommandRegistry {
        private final Map<String, CommandSpec> specs = new LinkedHashMap<>();
        private final Map<String, CommandHandler> handlers = new LinkedHashMap<>();

        @Override
        public void register(CommandSpec spec, CommandHandler handler) {
            String name = spec.getMeta().getName();
            specs.put(name, spec);
            if (handler != null) handlers.put(name, handler);
        }

        @Override public CommandSpec getCommand(String name) { return specs.get(name); }
        @Override public CommandHandler getHandler(String name) { return handlers.get(name); }
        @Override public boolean hasCommand(String name) { return specs.containsKey(name); }
        @Override public void unregister(String name) { specs.remove(name); handlers.remove(name); }
    }

    private static final class DummyChangeSet implements ChangeSet {
        private final String id = EditIds.next();

        @Override public String getId() { return id; }

        private final String sourceId;
        private final String description;

        private DummyChangeSet(String sourceId, String description) {
            this.sourceId = sourceId;
            this.description = description;
        }

        @Override public int size() { return 1; }
        @Override public void apply(WorldAccess world) {}
        @Override public void revert(WorldAccess world) {}
        @Override public long getTimestampMillis() { return 0L; }
        @Override public String getDescription() { return description; }
        @Override public String getSourceId() { return sourceId; }
    }
}
