package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.buildpali.ai.logic.command.CommandAstValidator;
import dev.buildpali.api.command.model.ArgumentSpec;
import dev.buildpali.api.command.model.CommandContext;
import dev.buildpali.api.command.model.CommandMeta;
import dev.buildpali.api.command.model.CommandRegistry;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.command.spi.CommandHandler;
import dev.buildpali.api.command.syntax.CommandValidation;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.identity.Player;
import dev.buildpali.api.spi.ClipboardAccess;
import dev.buildpali.api.spi.CoreServices;
import dev.buildpali.api.spi.SelectionAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Answers MCP JSON-RPC tool calls from outside AI clients with BuildPali selection, region, edit and history tools.
 *
 * <p>Pure-Java 8 adapter over {@link CoreServices} and {@link McpWorldAccess}.
 *
 * <p>Parts: JSON-RPC entry (handleJsonRpc, callTool, dispatch) · region read/inspect · edit propose/apply/discard ·
 * clipboard, history and command tools · argument parsing and JSON helpers
 *
 * <p>Enforces the owner's /bp permission nodes, the caller's {@link AccessLevel}, bounded region reads, and proposals
 * for what the level does not allow alone.</p>
 */
public final class McpToolServer {

    public static final String SERVER_NAME = "buildpali-mcp";
    public static final String SERVER_VERSION = "0.1.0";
    public static final String MCP_PROTOCOL_VERSION = "2025-03-26";

    private final CoreServices coreServices;
    private final McpWorldAccess worldAccess;
    private final McpServerConfig config;
    private final McpProposalStore proposalStore;
    private final McpTraceRecorder traceRecorder;
    private final Map<String, CommandSpec> exposedCommands = new LinkedHashMap<>();
    /** Runs exposed /bp commands through the game's parser; null where no game runs (the registry path stays). */
    private volatile McpCommandLineRunner commandLineRunner;

    public McpToolServer(CoreServices coreServices, McpWorldAccess worldAccess, McpServerConfig config) {
        this(coreServices, worldAccess, config, new McpProposalStore(),
                new McpTraceRecorder(config.isTraceOptIn(), config.getTraceFile()),
                Collections.<CommandSpec>emptyList());
    }

    public McpToolServer(
            CoreServices coreServices,
            McpWorldAccess worldAccess,
            McpServerConfig config,
            McpProposalStore proposalStore,
            McpTraceRecorder traceRecorder,
            Collection<CommandSpec> initialCommandSpecs) {
        this.coreServices = Objects.requireNonNull(coreServices, "coreServices");
        this.worldAccess = Objects.requireNonNull(worldAccess, "worldAccess");
        this.config = Objects.requireNonNull(config, "config");
        this.proposalStore = Objects.requireNonNull(proposalStore, "proposalStore");
        this.traceRecorder = Objects.requireNonNull(traceRecorder, "traceRecorder");
        if (initialCommandSpecs != null) {
            exposeCommands(initialCommandSpecs);
        }
    }

    public void exposeCommands(Collection<CommandSpec> specs) {
        if (specs == null) {
            return;
        }
        for (CommandSpec spec : specs) {
            if (spec != null && spec.getMeta() != null && spec.getMeta().getName() != null) {
                exposedCommands.put(spec.getMeta().getName(), spec);
            }
        }
    }

    /** Sets the runner command.run uses for the exposed /bp commands (the platform calls this once a server runs). */
    public void setCommandLineRunner(McpCommandLineRunner runner) {
        this.commandLineRunner = runner;
    }

    public McpProposalStore getProposalStore() {
        return proposalStore;
    }

    public McpServerConfig getConfig() {
        return config;
    }

    public McpTraceRecorder getTraceRecorder() {
        return traceRecorder;
    }

    /**
     * Handles an incoming JSON-RPC 2.0 MCP request.
     */
    public JsonObject handleJsonRpc(JsonObject request, McpCallerContext caller) {
        JsonObject response = new JsonObject();
        response.addProperty("jsonrpc", "2.0");
        if (request != null && request.has("id")) {
            response.add("id", request.get("id"));
        }

        if (request == null || !request.has("method") || !request.get("method").isJsonPrimitive()) {
            response.add("error", jsonRpcError(-32600, "INVALID_REQUEST", "Missing JSON-RPC method"));
            return response;
        }

        String method = request.get("method").getAsString();
        JsonObject params = request.has("params") && request.get("params").isJsonObject()
                ? request.getAsJsonObject("params")
                : new JsonObject();

        try {
            if ("initialize".equals(method)) {
                response.add("result", buildInitializeResult());
                return response;
            }
            if ("tools/list".equals(method)) {
                JsonObject listResult = new JsonObject();
                listResult.addProperty("schemaVersion", McpSchemaGenerator.SCHEMA_VERSION);
                listResult.add("tools", McpSchemaGenerator.generateV1ToolsSchema().getAsJsonArray("tools"));
                response.add("result", listResult);
                return response;
            }
            if ("tools/call".equals(method)) {
                if (caller == null) {
                    response.add("error", jsonRpcError(-32003, "PERMISSION_DENIED", "Caller context required"));
                    return response;
                }
                if (!params.has("name") || !params.get("name").isJsonPrimitive()) {
                    response.add("error", jsonRpcError(-32602, "INVALID_PARAMS", "Missing tools/call params.name"));
                    return response;
                }
                String toolName = params.get("name").getAsString();
                JsonObject args = params.has("arguments") && params.get("arguments").isJsonObject()
                        ? params.getAsJsonObject("arguments")
                        : new JsonObject();
                JsonObject toolResult = callTool(toolName, args, caller);

                JsonObject callWrapper = new JsonObject();
                JsonArray content = new JsonArray();
                JsonObject textItem = new JsonObject();
                textItem.addProperty("type", "text");
                textItem.addProperty("text", toolResult.toString());
                content.add(textItem);
                callWrapper.add("content", content);
                callWrapper.add("structuredContent", toolResult);
                callWrapper.addProperty("isError", false);
                response.add("result", callWrapper);
                return response;
            }

            response.add("error", jsonRpcError(-32601, "METHOD_NOT_FOUND", "Unknown MCP method: " + method));
            return response;
        } catch (McpToolException ex) {
            response.add("error", jsonRpcError(ex.getJsonRpcCode(), ex.getErrorCode(), ex.getMessage()));
            return response;
        }
    }

    /**
     * Executes a single v1 MCP tool call with permission, bounds, and approval enforcement.
     */
    public JsonObject callTool(String toolName, JsonObject args, McpCallerContext caller) {
        Objects.requireNonNull(caller, "caller");
        JsonObject safeArgs = args != null ? args : new JsonObject();
        String outcome = "error";
        String resolution = "none";

        try {
            String refusal = caller.refusal();
            if (refusal != null) throw new McpToolException("PERMISSION_DENIED", refusal, -32003);
            // these two wait for edits to end, so they must not hold the world's thread
            boolean waits = "command.run".equals(toolName) || "edit.apply".equals(toolName);
            JsonObject result = waits ? dispatchTool(toolName, safeArgs, caller)
                    : worldAccess.onWorldThread(() -> dispatchTool(toolName, safeArgs, caller));
            JsonObject structured = structuredResult(toolName, result);
            result.add("result", structured);
            outcome = structured.get("ok").getAsBoolean() ? "ok" : "fail";
            if ("edit.apply".equals(toolName)) {
                resolution = "approved";
            } else if ("edit.discard".equals(toolName)) {
                resolution = "rejected";
            } else if ("history.undo".equals(toolName)) {
                resolution = "undo";
            } else if (result.has("proposalId")) {
                resolution = "proposed";
            }
            traceRecorder.record(
                    caller.getId(),
                    toolName + ":" + summarizeArgs(safeArgs),
                    world(caller).getWorldName(),
                    toolName,
                    outcome,
                    resolution,
                    structured);
            return result;
        } catch (McpToolException ex) {
            outcome = "error:" + ex.getErrorCode();
            traceRecorder.record(
                    caller.getId(),
                    toolName + ":" + summarizeArgs(safeArgs),
                    worldName(caller),
                    toolName,
                    outcome,
                    resolution,
                    null);
            throw ex;
        }
    }

    /**
     * The machine-readable result every tool call carries and the trace keeps: whether it worked, the edit it made,
     * how many blocks changed, and the edits an undo reverted. A command that returned 0 or less failed even
     * though nothing threw. Error key and position are filled by the checker that comes later.
     */
    static JsonObject structuredResult(String toolName, JsonObject result) {
        JsonObject out = new JsonObject();
        boolean ok = !(result.has("exitCode") && result.get("exitCode").getAsInt() <= 0)
            && !("command.validate".equals(toolName) && result.has("valid") && !result.get("valid").getAsBoolean());
        out.addProperty("ok", ok);
        if (result.has("editId")) {
            out.add("editId", result.get("editId"));
        }
        if (result.has("appliedBlocks")) {
            out.add("changedBlocks", result.get("appliedBlocks"));
        }
        if (result.has("undoneEditIds")) {
            out.add("undoneEditIds", result.get("undoneEditIds"));
        }
        return out;
    }

    private JsonObject dispatchTool(String toolName, JsonObject args, McpCallerContext caller) {
        switch (toolName) {
            case "selection.get":
                requirePermission(caller, "buildpali.selection");
                return handleSelectionGet(caller);
            case "selection.set":
                requirePermission(caller, "buildpali.selection");
                return handleSelectionSet(args, caller);
            case "region.read":
                requirePermission(caller, "buildpali.region.read");
                return handleRegionRead(args, caller);
            case "region.inspect":
                requirePermission(caller, "buildpali.region.read");
                return handleRegionInspect(args, caller);
            case "edit.propose":
                requirePermission(caller, "buildpali.edit");
                requireLevel(caller, AccessLevel.PROPOSE);
                return handleEditPropose(args, caller);
            case "edit.apply":
                requirePermission(caller, "buildpali.edit");
                requireLevel(caller, AccessLevel.PROPOSE);
                return handleEditApply(args, caller);
            case "edit.discard":
                requirePermission(caller, "buildpali.edit");
                requireLevel(caller, AccessLevel.PROPOSE);
                return handleEditDiscard(args, caller);
            case "clipboard.copy":
                requirePermission(caller, "buildpali.clipboard");
                return handleClipboardCopy(args, caller);
            case "clipboard.paste":
                requirePermission(caller, "buildpali.clipboard");
                requireLevel(caller, AccessLevel.PROPOSE);
                return handleClipboardPaste(args, caller);
            case "history.list":
                requirePermission(caller, "buildpali.history");
                return handleHistoryList(args, caller);
            case "history.undo":
                requirePermission(caller, "buildpali.history");
                requireLevel(caller, AccessLevel.SELECTION);
                return handleHistoryUndo(args, caller);
            case "command.list":
                requirePermission(caller, "buildpali.command");
                return handleCommandList();
            case "command.run":
                requirePermission(caller, "buildpali.command");
                return handleCommandRun(args, caller);
            case "command.validate":
                requirePermission(caller, "buildpali.command");
                return handleCommandValidate(args, caller);
            default:
                throw new McpToolException("UNKNOWN_TOOL", "Unknown MCP tool: " + toolName, -32601);
        }
    }

    private McpWorldAccess world(McpCallerContext caller) {
        return worldAccess.of(caller);
    }

    /** For the record of a failed call: the failure may be that there is no world for the caller. */
    private String worldName(McpCallerContext caller) {
        try {
            return caller.refusal() != null ? "" : world(caller).getWorldName();
        } catch (McpToolException e) {
            return "";
        }
    }

    private static void requireLevel(McpCallerContext caller, AccessLevel least) {
        if (caller.getLevel().compareTo(least) < 0) {
            throw new McpToolException("PERMISSION_DENIED", "Your owner lets you " + caller.getLevel().word()
                    + " only; this needs the level " + least.word(), -32003);
        }
    }

    /** Whether the caller's level lets it write all of these without asking. */
    private static boolean writesAlone(McpWorldAccess world, McpCallerContext caller, Collection<BlockPos3i> cells) {
        if (caller.getLevel() == AccessLevel.OWNER) return true;
        if (caller.getLevel() != AccessLevel.SELECTION) return false;
        for (BlockPos3i p : cells) if (!world.reaches(caller, p)) return false;
        return true;
    }

    private EditProposal hold(McpCallerContext caller, McpWorldAccess world, String commandLine, String description,
                              Map<BlockPos3i, String> proposed, Map<BlockPos3i, String> previous) {
        BlockPos3i[] box = proposed.isEmpty() ? new BlockPos3i[2] : computeMinMax(proposed.keySet());
        boolean alone = commandLine == null && writesAlone(world, caller, proposed.keySet());
        EditProposal held = proposalStore.create(
                caller, world.getWorldName(), commandLine, description, proposed, previous, box[0], box[1], alone);
        if (held == null) {
            throw new McpToolException("LIMIT_EXCEEDED", McpProposalStore.MAX_WAITING
                    + " proposals already wait for your owner; discard some or wait", -32004);
        }
        return held;
    }

    private JsonObject handleSelectionGet(McpCallerContext caller) {
        SelectionAccess selection = requireSelection(caller);
        return serializeSelection(selection);
    }

    private JsonObject handleSelectionSet(JsonObject args, McpCallerContext caller) {
        SelectionAccess selection = requireSelection(caller);
        if (getBoolean(args, "clear", false)) {
            selection.clear();
            return serializeSelection(selection);
        }
        boolean updated = false;
        if (args.has("pos1") && !args.get("pos1").isJsonNull()) {
            selection.setPos1(parsePos(args.getAsJsonObject("pos1"), "pos1"));
            updated = true;
        }
        if (args.has("pos2") && !args.get("pos2").isJsonNull()) {
            selection.setPos2(parsePos(args.getAsJsonObject("pos2"), "pos2"));
            updated = true;
        }
        if (!updated) {
            throw new McpToolException("INVALID_PARAMS", "selection.set requires pos1, pos2, or clear=true", -32602);
        }
        return serializeSelection(selection);
    }

    private JsonObject handleRegionRead(JsonObject args, McpCallerContext caller) {
        McpWorldAccess world = world(caller);
        BlockPos3i[] bounds = resolveBounds(args, caller);
        BlockPos3i min = bounds[0];
        BlockPos3i max = bounds[1];
        long volume = computeVolume(min, max);
        if (volume > config.getMaxRegionReadBlocks()) {
            throw new McpToolException(
                    "LIMIT_EXCEEDED",
                    "Region volume " + volume + " exceeds maxRegionReadBlocks (" + config.getMaxRegionReadBlocks() + ")",
                    -32004);
        }

        boolean includeBlocks = getBoolean(args, "includeBlocks", true);
        Map<String, Integer> paletteIndex = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        JsonArray palette = new JsonArray();
        JsonArray blockIndices = new JsonArray();
        int nonAir = 0;

        for (int y = min.getY(); y <= max.getY(); y++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                for (int x = min.getX(); x <= max.getX(); x++) {
                    String id = InMemoryMcpWorldAccess.normalizeBlockId(world.getBlockId(BlockPos3i.of(x, y, z)));
                    if (!Block.isAirId(id)) {
                        nonAir++;
                    }
                    counts.put(id, counts.containsKey(id) ? counts.get(id) + 1 : 1);
                    Integer idx = paletteIndex.get(id);
                    if (idx == null) {
                        idx = paletteIndex.size();
                        paletteIndex.put(id, idx);
                        palette.add(id);
                    }
                    if (includeBlocks) {
                        blockIndices.add(idx);
                    }
                }
            }
        }

        JsonObject out = new JsonObject();
        out.add("min", posToJson(min));
        out.add("max", posToJson(max));
        out.addProperty("width", max.getX() - min.getX() + 1);
        out.addProperty("height", max.getY() - min.getY() + 1);
        out.addProperty("length", max.getZ() - min.getZ() + 1);
        out.addProperty("volume", volume);
        out.addProperty("nonAirCount", nonAir);
        out.add("palette", palette);
        out.add("counts", intMapToJson(counts));
        if (includeBlocks) {
            out.add("blocks", blockIndices);
        }
        return out;
    }

    private JsonObject handleRegionInspect(JsonObject args, McpCallerContext caller) {
        McpWorldAccess world = world(caller);
        BlockPos3i[] bounds = resolveBounds(args, caller);
        BlockPos3i min = bounds[0];
        BlockPos3i max = bounds[1];
        long volume = computeVolume(min, max);
        if (volume > config.getMaxRegionReadBlocks()) {
            throw new McpToolException(
                    "LIMIT_EXCEEDED",
                    "Region volume " + volume + " exceeds maxRegionReadBlocks (" + config.getMaxRegionReadBlocks() + ")",
                    -32004);
        }

        Map<String, Integer> distribution = new LinkedHashMap<>();
        int nonAir = 0;
        Integer minSolidY = null;
        Integer maxSolidY = null;
        int unsupported = 0;

        for (int y = min.getY(); y <= max.getY(); y++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                for (int x = min.getX(); x <= max.getX(); x++) {
                    BlockPos3i pos = BlockPos3i.of(x, y, z);
                    String id = InMemoryMcpWorldAccess.normalizeBlockId(world.getBlockId(pos));
                    distribution.put(id, distribution.containsKey(id) ? distribution.get(id) + 1 : 1);
                    if (!Block.isAirId(id)) {
                        nonAir++;
                        if (minSolidY == null || y < minSolidY) minSolidY = y;
                        if (maxSolidY == null || y > maxSolidY) maxSolidY = y;
                        if (y > world.getMinY() && !hasAdjacentSupport(world, x, y, z)) {
                            unsupported++;
                        }
                    }
                }
            }
        }

        long air = volume - nonAir;
        JsonObject out = new JsonObject();
        out.add("min", posToJson(min));
        out.add("max", posToJson(max));
        out.addProperty("volume", volume);
        out.addProperty("nonAirBlocks", nonAir);
        out.addProperty("airBlocks", air);
        out.addProperty("nonAirRatio", volume > 0 ? ((double) nonAir / volume) : 0.0);
        out.addProperty("isolatedFloatingBlocks", unsupported);
        if (minSolidY != null) {
            out.addProperty("minSolidY", minSolidY);
            out.addProperty("maxSolidY", maxSolidY);
        }
        out.add("distribution", intMapToJson(distribution));
        return out;
    }

    private static boolean hasAdjacentSupport(McpWorldAccess world, int x, int y, int z) {
        BlockPos3i[] neighbors = new BlockPos3i[]{
                BlockPos3i.of(x, y - 1, z),
                BlockPos3i.of(x + 1, y, z),
                BlockPos3i.of(x - 1, y, z),
                BlockPos3i.of(x, y, z + 1),
                BlockPos3i.of(x, y, z - 1),
                BlockPos3i.of(x, y + 1, z)
        };
        for (BlockPos3i n : neighbors) {
            if (!Block.isAirId(world.getBlockId(n))) {
                return true;
            }
        }
        return false;
    }

    private JsonObject handleEditPropose(JsonObject args, McpCallerContext caller) {
        McpWorldAccess world = world(caller);
        Map<BlockPos3i, String> proposed = new LinkedHashMap<>();
        Map<BlockPos3i, String> previous = new LinkedHashMap<>();
        String description = args.has("description") ? args.get("description").getAsString() : "mcp edit";

        if (args.has("changes") && args.get("changes").isJsonArray()) {
            JsonArray changes = args.getAsJsonArray("changes");
            if (changes.size() > config.getMaxProposalBlocks()) {
                throw new McpToolException(
                        "LIMIT_EXCEEDED",
                        "Proposed change count " + changes.size() + " exceeds maxProposalBlocks (" + config.getMaxProposalBlocks() + ")",
                        -32004);
            }
            for (JsonElement elem : changes) {
                if (!elem.isJsonObject()) {
                    throw new McpToolException("INVALID_PARAMS", "Each entry in changes must be an object", -32602);
                }
                JsonObject item = elem.getAsJsonObject();
                BlockPos3i pos = parsePos(item, "changes[]");
                if (!item.has("block") || !item.get("block").isJsonPrimitive()) {
                    throw new McpToolException("INVALID_PARAMS", "Each change entry must specify block", -32602);
                }
                String targetBlock = InMemoryMcpWorldAccess.normalizeBlockId(item.get("block").getAsString());
                if (!previous.containsKey(pos)) {
                    previous.put(pos, InMemoryMcpWorldAccess.normalizeBlockId(world.getBlockId(pos)));
                }
                proposed.put(pos, targetBlock);
            }
        } else if (args.has("block") && args.get("block").isJsonPrimitive()) {
            BlockPos3i[] bounds = resolveBounds(args, caller);
            long volume = computeVolume(bounds[0], bounds[1]);
            if (volume > config.getMaxProposalBlocks()) {
                throw new McpToolException(
                        "LIMIT_EXCEEDED",
                        "Proposed fill volume " + volume + " exceeds maxProposalBlocks (" + config.getMaxProposalBlocks() + ")",
                        -32004);
            }
            String targetBlock = InMemoryMcpWorldAccess.normalizeBlockId(args.get("block").getAsString());
            String filterBlock = args.has("replaceOnlyBlock") && args.get("replaceOnlyBlock").isJsonPrimitive()
                    ? InMemoryMcpWorldAccess.normalizeBlockId(args.get("replaceOnlyBlock").getAsString())
                    : null;
            for (int y = bounds[0].getY(); y <= bounds[1].getY(); y++) {
                for (int z = bounds[0].getZ(); z <= bounds[1].getZ(); z++) {
                    for (int x = bounds[0].getX(); x <= bounds[1].getX(); x++) {
                        BlockPos3i pos = BlockPos3i.of(x, y, z);
                        String current = InMemoryMcpWorldAccess.normalizeBlockId(world.getBlockId(pos));
                        if (filterBlock == null || filterBlock.equals(current)) {
                            previous.put(pos, current);
                            proposed.put(pos, targetBlock);
                        }
                    }
                }
            }
        } else {
            throw new McpToolException("INVALID_PARAMS", "edit.propose requires either changes[] or block", -32602);
        }

        if (proposed.isEmpty()) {
            throw new McpToolException("INVALID_PARAMS", "Proposal contains no block changes", -32602);
        }

        return serializeProposal(hold(caller, world, null, description, proposed, previous));
    }

    private JsonObject handleEditApply(JsonObject args, McpCallerContext caller) {
        String proposalId = requireString(args, "proposalId");
        EditProposal proposal = requireOwnedProposal(proposalId, caller);

        if (proposal.getStatus() == EditProposal.Status.PENDING) {
            throw new McpToolException(
                    "APPROVAL_REQUIRED",
                    "Proposal " + proposalId + " must be approved before applying",
                    -32005);
        }
        if (proposal.getStatus() == EditProposal.Status.DISCARDED || proposal.getStatus() == EditProposal.Status.APPLIED) {
            throw new McpToolException(
                    "INVALID_STATE",
                    "Proposal " + proposalId + " is already " + proposal.getStatus(),
                    -32005);
        }

        McpWorldAccess world = world(caller);
        if (!world.getWorldName().equals(proposal.getWorldName())) {
            throw new McpToolException("INVALID_STATE", "The proposal is for " + proposal.getWorldName()
                    + ", and your owner is in " + world.getWorldName(), -32005);
        }
        if (proposal.getCommandLine() != null) {
            McpCommandLineRunner runner = this.commandLineRunner;
            if (runner == null) throw new McpToolException("SERVICE_UNAVAILABLE", "No game runs commands now", -32000);
            proposalStore.markApplied(proposalId);   // first: a command must not run twice
            JsonObject ran = commandResult(proposal.getCommandLine(), runner.run(caller, proposal.getCommandLine(), true));
            ran.addProperty("proposalId", proposalId);
            return ran;
        }

        proposalStore.markApplied(proposalId);
        String editId = world.write(caller, proposal, proposal.isOwnerApproved(), coreServices.getHistoryService());

        JsonObject out = serializeProposal(proposal);
        out.addProperty("appliedBlocks", proposal.getChangeCount());
        if (editId != null) out.addProperty("editId", editId);
        return out;
    }

    private JsonObject handleEditDiscard(JsonObject args, McpCallerContext caller) {
        String proposalId = requireString(args, "proposalId");
        EditProposal proposal = requireOwnedProposal(proposalId, caller);
        if (!proposalStore.discard(proposalId)) {
            throw new McpToolException(
                    "INVALID_STATE",
                    "Cannot discard proposal in status " + proposal.getStatus(),
                    -32005);
        }
        return serializeProposal(proposal);
    }

    private JsonObject handleClipboardCopy(JsonObject args, McpCallerContext caller) {
        McpWorldAccess world = world(caller);
        ClipboardAccess clipboard = coreServices.getClipboard(caller.getId());
        if (clipboard == null) {
            throw new McpToolException("SERVICE_UNAVAILABLE", "Clipboard service unavailable for player", -32000);
        }
        BlockPos3i[] bounds = resolveBounds(args, caller);
        BlockPos3i min = bounds[0];
        BlockPos3i max = bounds[1];
        long volume = computeVolume(min, max);
        if (volume > config.getMaxRegionReadBlocks()) {
            throw new McpToolException(
                    "LIMIT_EXCEEDED",
                    "Copy volume " + volume + " exceeds maxRegionReadBlocks (" + config.getMaxRegionReadBlocks() + ")",
                    -32004);
        }
        BlockPos3i origin = args.has("origin") && args.get("origin").isJsonObject()
                ? parsePos(args.getAsJsonObject("origin"), "origin")
                : min;

        Map<BlockPos3i, String> relative = new LinkedHashMap<>();
        for (int y = min.getY(); y <= max.getY(); y++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                for (int x = min.getX(); x <= max.getX(); x++) {
                    BlockPos3i worldPos = BlockPos3i.of(x, y, z);
                    BlockPos3i relPos = BlockPos3i.of(x - origin.getX(), y - origin.getY(), z - origin.getZ());
                    relative.put(relPos, InMemoryMcpWorldAccess.normalizeBlockId(world.getBlockId(worldPos)));
                }
            }
        }

        int stored = clipboard.setData(relative, origin);
        if (stored < 0) {
            throw new McpToolException("LIMIT_EXCEEDED", "Clipboard rejected region (size limit exceeded)", -32004);
        }
        JsonObject out = new JsonObject();
        out.addProperty("copiedBlocks", stored);
        out.add("origin", posToJson(origin));
        return out;
    }

    private JsonObject handleClipboardPaste(JsonObject args, McpCallerContext caller) {
        McpWorldAccess world = world(caller);
        ClipboardAccess clipboard = coreServices.getClipboard(caller.getId());
        if (clipboard == null || clipboard.isEmpty()) {
            throw new McpToolException("INVALID_STATE", "Clipboard is empty", -32005);
        }
        if (!args.has("at") || !args.get("at").isJsonObject()) {
            throw new McpToolException("INVALID_PARAMS", "clipboard.paste requires at {x,y,z}", -32602);
        }
        BlockPos3i anchor = parsePos(args.getAsJsonObject("at"), "at");
        Map<BlockPos3i, String> data = clipboard.getData();
        if (data.size() > config.getMaxProposalBlocks()) {
            throw new McpToolException(
                    "LIMIT_EXCEEDED",
                    "Clipboard size " + data.size() + " exceeds maxProposalBlocks (" + config.getMaxProposalBlocks() + ")",
                    -32004);
        }

        Map<BlockPos3i, String> proposed = new LinkedHashMap<>();
        Map<BlockPos3i, String> previous = new LinkedHashMap<>();
        for (Map.Entry<BlockPos3i, String> entry : data.entrySet()) {
            BlockPos3i worldPos = anchor.add(entry.getKey());
            previous.put(worldPos, InMemoryMcpWorldAccess.normalizeBlockId(world.getBlockId(worldPos)));
            proposed.put(worldPos, InMemoryMcpWorldAccess.normalizeBlockId(entry.getValue()));
        }

        String desc = args.has("description") ? args.get("description").getAsString() : "mcp clipboard paste";
        return serializeProposal(hold(caller, world, null, desc, proposed, previous));
    }

    private JsonObject handleHistoryList(JsonObject args, McpCallerContext caller) {
        HistoryService history = coreServices.getHistoryService();
        if (history == null) {
            throw new McpToolException("SERVICE_UNAVAILABLE", "HistoryService unavailable", -32000);
        }
        int max = args.has("max") ? Math.max(1, args.get("max").getAsInt()) : 20;
        String sourceId = caller.getId();
        List<ChangeSet> entries = history.undoList(sourceId, max);

        JsonArray arr = new JsonArray();
        for (ChangeSet cs : entries) {
            JsonObject item = new JsonObject();
            item.addProperty("sourceId", cs.getSourceId());
            item.addProperty("description", cs.getDescription());
            item.addProperty("size", cs.size());
            item.addProperty("timestampMillis", cs.getTimestampMillis());
            arr.add(item);
        }

        JsonObject out = new JsonObject();
        out.addProperty("sourceId", sourceId);
        out.add("entries", arr);
        return out;
    }

    private JsonObject handleHistoryUndo(JsonObject args, McpCallerContext caller) {
        HistoryService history = coreServices.getHistoryService();
        if (history == null) {
            throw new McpToolException("SERVICE_UNAVAILABLE", "HistoryService unavailable", -32000);
        }
        String expectedSource = caller.getId();
        if (args.has("sourceId") && !args.get("sourceId").isJsonNull()) {
            String requestedSource = args.get("sourceId").getAsString();
            if (!expectedSource.equals(requestedSource)) {
                throw new McpToolException(
                        "PERMISSION_DENIED",
                        "MCP history.undo only takes back your own edits, " + expectedSource + ", got: " + requestedSource,
                        -32003);
            }
        }
        int times = args.has("times") ? args.get("times").getAsInt() : 1;
        if (times < 1) {
            throw new McpToolException("INVALID_PARAMS", "times must be >= 1", -32602);
        }
        List<ChangeSet> undone = world(caller).undo(caller, times, history);
        JsonArray undoneIds = new JsonArray();
        for (ChangeSet cs : undone) {
            undoneIds.add(cs.getId());
        }
        JsonObject out = new JsonObject();
        out.addProperty("sourceId", expectedSource);
        out.addProperty("undoneCount", undone.size());
        out.add("undoneEditIds", undoneIds);
        return out;
    }

    private JsonObject handleCommandList() {
        List<CommandSpec> sorted = new ArrayList<>(exposedCommands.values());
        sorted.sort(Comparator.comparing(s -> s.getMeta().getName()));

        JsonArray commands = new JsonArray();
        for (CommandSpec spec : sorted) {
            commands.add(McpSchemaGenerator.toCommandToolSchema(spec));
        }

        JsonObject out = new JsonObject();
        out.add("commands", commands);
        return out;
    }

    private JsonObject handleCommandRun(JsonObject args, McpCallerContext caller) {
        McpCommandLineRunner runner = this.commandLineRunner;
        CommandSpec exposed = exposedCommands.get(requireString(args, "name"));
        if (runner != null && exposed != null && exposed.getMeta().getName().startsWith("bp ")) {
            JsonObject given = args.has("arguments") && args.get("arguments").isJsonObject()
                    ? args.getAsJsonObject("arguments") : new JsonObject();
            String line = commandLine(exposed, given);
            if (!runsAlone(runner, caller, line)) {
                requireLevel(caller, AccessLevel.PROPOSE);
                return serializeProposal(hold(caller, world(caller), line, "/" + line,
                        Collections.<BlockPos3i, String>emptyMap(), Collections.<BlockPos3i, String>emptyMap()));
            }
            return commandResult(line, runner.run(caller, line, false));
        }
        requireLevel(caller, AccessLevel.OWNER);   // nothing tells what these change
        CommandRegistry registry = coreServices.getCommandRegistry();
        if (registry == null) {
            throw new McpToolException("SERVICE_UNAVAILABLE", "CommandRegistry unavailable", -32000);
        }
        String name = requireString(args, "name");
        CommandSpec spec = registry.getCommand(name);
        CommandHandler handler = registry.getHandler(name);
        if (spec == null || handler == null) {
            throw new McpToolException("UNKNOWN_COMMAND", "Command not registered: " + name, -32602);
        }

        CommandMeta meta = spec.getMeta();
        if (meta != null && meta.permission() != null && !meta.permission().isEmpty()) {
            requirePermission(caller, meta.permission());
        }

        Map<String, Object> parsedArgs = new LinkedHashMap<>();
        JsonObject argObj = args.has("arguments") && args.get("arguments").isJsonObject()
                ? args.getAsJsonObject("arguments")
                : new JsonObject();
        for (Map.Entry<String, JsonElement> entry : argObj.entrySet()) {
            parsedArgs.put(entry.getKey(), jsonToJava(entry.getValue()));
        }

        if (spec.getArguments() != null) {
            for (ArgumentSpec argSpec : spec.getArguments()) {
                if (!parsedArgs.containsKey(argSpec.getName())) {
                    if (argSpec.isRequired()) {
                        throw new McpToolException(
                                "INVALID_PARAMS",
                                "Missing required command argument: " + argSpec.getName(),
                                -32602);
                    }
                    if (argSpec.getDefaultValue() != null) {
                        parsedArgs.put(argSpec.getName(), argSpec.getDefaultValue());
                    }
                }
            }
        }

        String rawCommand = args.has("rawCommand") && args.get("rawCommand").isJsonPrimitive()
                ? args.get("rawCommand").getAsString()
                : ("/" + name);
        final List<String> messages = new ArrayList<>();
        Player mcpPlayer = new McpCommandPlayer(caller, messages);
        CommandContext context = new CommandContext() {
            @Override public Player getPlayer() { return mcpPlayer; }
            @Override
            public <T> T getArgument(String argName, Class<T> type) {
                Object val = parsedArgs.get(argName);
                if (val == null) return null;
                if (type.isInstance(val)) return type.cast(val);
                if (type == Integer.class && val instanceof Number) return type.cast(((Number) val).intValue());
                if (type == Double.class && val instanceof Number) return type.cast(((Number) val).doubleValue());
                if (type == String.class) return type.cast(String.valueOf(val));
                return null;
            }
            @Override public Map<String, Object> getArguments() { return Collections.unmodifiableMap(parsedArgs); }
            @Override public String getRawCommand() { return rawCommand; }
            @Override public CommandSpec getCommandSpec() { return spec; }
        };

        int exitCode;
        try {
            exitCode = handler.execute(context);
        } catch (Exception e) {
            throw new McpToolException("COMMAND_FAILED", "Command execution failed: " + e.getMessage(), -32000);
        }

        JsonArray msgArr = new JsonArray();
        for (String m : messages) {
            msgArr.add(m);
        }
        JsonObject out = new JsonObject();
        out.addProperty("command", name);
        out.addProperty("exitCode", exitCode);
        out.add("messages", msgArr);
        return out;
    }

    private static boolean runsAlone(McpCommandLineRunner runner, McpCallerContext caller, String line) {
        if (caller.getLevel() == AccessLevel.OWNER) return true;
        for (String each : runner.lines(caller, line)) if (!caller.getLevel().runsAlone(each)) return false;
        return true;
    }

    private static JsonObject commandResult(String line, McpCommandLineRunner.Result r) {
        JsonArray msgArr = new JsonArray();
        for (String m : r.messages) msgArr.add(m);
        JsonObject out = new JsonObject();
        out.addProperty("command", line);
        out.addProperty("exitCode", r.exitCode);
        out.add("messages", msgArr);
        return out;
    }

    private JsonObject handleCommandValidate(JsonObject args, McpCallerContext caller) {
        if (args.has("plan") && args.get("plan").isJsonObject()) {
            JsonObject planObj = args.getAsJsonObject("plan");
            int[] origin = null;
            if (planObj.has("origin") && !planObj.get("origin").isJsonNull()) {
                BlockPos3i p = parsePos(planObj.getAsJsonObject("origin"), "origin");
                origin = new int[]{p.getX(), p.getY(), p.getZ()};
            }
            Map<String, String> vars = new LinkedHashMap<>();
            if (planObj.has("vars") && planObj.get("vars").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : planObj.getAsJsonObject("vars").entrySet()) {
                    if (e.getValue() != null && e.getValue().isJsonPrimitive()) {
                        vars.put(e.getKey(), e.getValue().getAsString());
                    }
                }
            }
            if (!planObj.has("steps") || !planObj.get("steps").isJsonArray()) {
                throw new McpToolException("INVALID_PARAMS", "plan.steps array is required", -32602);
            }
            List<String> steps = new ArrayList<>();
            for (JsonElement el : planObj.getAsJsonArray("steps")) {
                steps.add(el != null && el.isJsonPrimitive() ? el.getAsString() : "");
            }
            CommandValidation.PlanResult pr = CommandValidation.validatePlan(
                origin, vars, steps, line -> validateSingleLine(caller, line));
            JsonObject out = new JsonObject();
            out.addProperty("valid", pr.valid);
            JsonArray stepsArr = new JsonArray();
            for (CommandValidation.StepResult sr : pr.steps) {
                JsonObject item = validationToJson(sr.validation);
                item.addProperty("index", sr.index);
                item.addProperty("rawCommand", sr.rawCommand);
                item.addProperty("resolvedCommand", sr.resolvedCommand);
                stepsArr.add(item);
            }
            out.add("steps", stepsArr);
            JsonArray errArr = new JsonArray();
            for (String err : pr.errors) errArr.add(err);
            out.add("errors", errArr);
            return out;
        }

        if (args.has("command") && args.get("command").isJsonPrimitive()) {
            return validationToJson(validateSingleLine(caller, args.get("command").getAsString()));
        }
        if (args.has("name") && args.get("name").isJsonPrimitive()) {
            String cmdName = args.get("name").getAsString();
            CommandSpec exposed = exposedCommands.get(cmdName);
            JsonObject given = args.has("arguments") && args.get("arguments").isJsonObject()
                ? args.getAsJsonObject("arguments") : new JsonObject();
            if (exposed == null) {
                return validationToJson(CommandValidation.Result.fail(
                    cmdName, 0, "Unknown command: " + cmdName, Collections.<String>emptyList(), "/bp help"));
            }
            try {
                String line = commandLine(exposed, given);
                return validationToJson(validateSingleLine(caller, line));
            } catch (McpToolException e) {
                List<String> expectedArgs = new ArrayList<>();
                if (exposed.getArguments() != null) {
                    for (ArgumentSpec a : exposed.getArguments()) {
                        expectedArgs.add(a.getName() + ":" + a.getType());
                    }
                }
                return validationToJson(CommandValidation.Result.fail(
                    cmdName, 0, e.getMessage(), expectedArgs, "/" + exposed.getMeta().getName()));
            }
        }
        throw new McpToolException("INVALID_PARAMS", "Provide 'command', 'name', or 'plan'", -32602);
    }

    private CommandValidation.Result validateSingleLine(McpCallerContext caller, String line) {
        McpCommandLineRunner runner = this.commandLineRunner;
        if (runner != null) {
            return runner.validate(caller, line);
        }
        String clean = line == null ? "" : line.trim();
        if (clean.startsWith("/")) clean = clean.substring(1).trim();
        if (clean.isEmpty()) {
            return CommandValidation.Result.fail("", 0, "Empty command", Collections.<String>emptyList(), "/bp help");
        }
        CommandAstValidator.ValidationReport report = new CommandAstValidator().validate(clean, "1.21.1");
        if (report.isValid()) {
            return CommandValidation.Result.ok(clean);
        }
        String why = report.getErrors().isEmpty() ? "Invalid command" : report.getErrors().get(0);
        String suggestion = report.getSuggestedCommand() != null ? report.getSuggestedCommand() : "";
        return CommandValidation.Result.fail(clean, 0, why, Collections.<String>emptyList(), suggestion);
    }

    private static JsonObject validationToJson(CommandValidation.Result r) {
        JsonObject out = new JsonObject();
        out.addProperty("valid", r.valid);
        out.addProperty("command", r.command);
        out.addProperty("position", r.position);
        out.addProperty("message", r.message);
        JsonArray exp = new JsonArray();
        for (String s : r.expected) exp.add(s);
        out.add("expected", exp);
        out.addProperty("example", r.example);
        return out;
    }

    /**
     * The command line for an exposed /bp command: its path, then the given values in the order command.list lists
     * the arguments. A required argument left out, an unknown name, or a value after a left-out one is refused here;
     * everything else (types, ranges, permissions) is the game parser's to check.
     */
    static String commandLine(CommandSpec spec, JsonObject given) {
        List<ArgumentSpec> declared = spec.getArguments() == null ? Collections.<ArgumentSpec>emptyList() : spec.getArguments();
        Set<String> names = new HashSet<>();
        for (ArgumentSpec a : declared) names.add(a.getName());
        for (String key : given.keySet()) {
            if (!names.contains(key)) {
                throw new McpToolException("INVALID_PARAMS", "Unknown argument '" + key + "' for " + spec.getMeta().getName()
                        + "; it takes " + names, -32602);
            }
        }
        StringBuilder line = new StringBuilder(spec.getMeta().getName());
        String leftOut = null;
        for (ArgumentSpec a : declared) {
            JsonElement v = given.get(a.getName());
            if (v == null || v.isJsonNull()) {
                if (a.isRequired()) {
                    throw new McpToolException("INVALID_PARAMS", "Missing required command argument: " + a.getName(), -32602);
                }
                if (leftOut == null) leftOut = a.getName();
                continue;
            }
            if (leftOut != null) {
                throw new McpToolException("INVALID_PARAMS", "Give '" + leftOut + "' before '" + a.getName() + "'", -32602);
            }
            line.append(' ').append(argumentText(a.getName(), v));
        }
        return line.toString();
    }

    private static String argumentText(String name, JsonElement v) {
        if (!v.isJsonPrimitive()) {
            throw new McpToolException("INVALID_PARAMS", "Argument '" + name + "' must be a string, number or boolean", -32602);
        }
        com.google.gson.JsonPrimitive p = v.getAsJsonPrimitive();
        if (p.isNumber()) {
            java.math.BigDecimal d = p.getAsBigDecimal();
            return d.stripTrailingZeros().scale() <= 0 ? d.toBigInteger().toString() : d.stripTrailingZeros().toPlainString();
        }
        String text = p.getAsString().trim();
        if (text.isEmpty()) throw new McpToolException("INVALID_PARAMS", "Argument '" + name + "' is empty", -32602);
        return text;
    }

    private EditProposal requireOwnedProposal(String proposalId, McpCallerContext caller) {
        EditProposal proposal = proposalStore.get(proposalId);
        if (proposal == null) {
            throw new McpToolException("NOT_FOUND", "Unknown proposalId: " + proposalId, -32602);
        }
        if (!proposal.getCaller().getId().equals(caller.getId())) {
            throw new McpToolException("PERMISSION_DENIED", "Proposal belongs to another program", -32003);
        }
        return proposal;
    }

    private SelectionAccess requireSelection(McpCallerContext caller) {
        SelectionAccess selection = coreServices.getSelection(caller.getId());
        if (selection == null) {
            throw new McpToolException("SERVICE_UNAVAILABLE", "Selection service unavailable for player", -32000);
        }
        return selection;
    }

    private BlockPos3i[] resolveBounds(JsonObject args, McpCallerContext caller) {
        BlockPos3i p1;
        BlockPos3i p2;
        if (args.has("min") && args.has("max")
                && args.get("min").isJsonObject() && args.get("max").isJsonObject()) {
            p1 = parsePos(args.getAsJsonObject("min"), "min");
            p2 = parsePos(args.getAsJsonObject("max"), "max");
        } else {
            SelectionAccess selection = requireSelection(caller);
            if (!selection.isComplete()) {
                throw new McpToolException(
                        "INVALID_PARAMS",
                        "Either min/max arguments or a complete selection is required",
                        -32602);
            }
            p1 = selection.getMin();
            p2 = selection.getMax();
        }
        BlockPos3i min = BlockPos3i.of(
                Math.min(p1.getX(), p2.getX()),
                Math.min(p1.getY(), p2.getY()),
                Math.min(p1.getZ(), p2.getZ()));
        BlockPos3i max = BlockPos3i.of(
                Math.max(p1.getX(), p2.getX()),
                Math.max(p1.getY(), p2.getY()),
                Math.max(p1.getZ(), p2.getZ()));
        return new BlockPos3i[]{min, max};
    }

    private static BlockPos3i[] computeMinMax(Collection<BlockPos3i> positions) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos3i p : positions) {
            if (p.getX() < minX) minX = p.getX();
            if (p.getY() < minY) minY = p.getY();
            if (p.getZ() < minZ) minZ = p.getZ();
            if (p.getX() > maxX) maxX = p.getX();
            if (p.getY() > maxY) maxY = p.getY();
            if (p.getZ() > maxZ) maxZ = p.getZ();
        }
        return new BlockPos3i[]{BlockPos3i.of(minX, minY, minZ), BlockPos3i.of(maxX, maxY, maxZ)};
    }

    private static long computeVolume(BlockPos3i min, BlockPos3i max) {
        return (long) (max.getX() - min.getX() + 1)
                * (long) (max.getY() - min.getY() + 1)
                * (long) (max.getZ() - min.getZ() + 1);
    }

    private static void requirePermission(McpCallerContext caller, String node) {
        if (!caller.hasPermission(node)) {
            throw new McpToolException("PERMISSION_DENIED", "Caller lacks permission: " + node, -32003);
        }
    }

    private static BlockPos3i parsePos(JsonObject obj, String field) {
        if (obj == null || !obj.has("x") || !obj.has("y") || !obj.has("z")) {
            throw new McpToolException("INVALID_PARAMS", "Position " + field + " requires integer x, y, z", -32602);
        }
        try {
            return BlockPos3i.of(obj.get("x").getAsInt(), obj.get("y").getAsInt(), obj.get("z").getAsInt());
        } catch (RuntimeException e) {
            throw new McpToolException("INVALID_PARAMS", "Invalid coordinates in " + field, -32602);
        }
    }

    private static String requireString(JsonObject obj, String field) {
        if (!obj.has(field) || !obj.get(field).isJsonPrimitive()) {
            throw new McpToolException("INVALID_PARAMS", "Missing required string parameter: " + field, -32602);
        }
        String val = obj.get(field).getAsString();
        if (val.trim().isEmpty()) {
            throw new McpToolException("INVALID_PARAMS", "Parameter must not be blank: " + field, -32602);
        }
        return val;
    }

    private static boolean getBoolean(JsonObject obj, String field, boolean defaultVal) {
        if (obj.has(field) && obj.get(field).isJsonPrimitive()) {
            return obj.get(field).getAsBoolean();
        }
        return defaultVal;
    }

    private static JsonObject serializeSelection(SelectionAccess sel) {
        JsonObject out = new JsonObject();
        out.add("pos1", sel.getPos1() != null ? posToJson(sel.getPos1()) : null);
        out.add("pos2", sel.getPos2() != null ? posToJson(sel.getPos2()) : null);
        out.addProperty("complete", sel.isComplete());
        if (sel.isComplete()) {
            out.add("min", posToJson(sel.getMin()));
            out.add("max", posToJson(sel.getMax()));
        }
        out.addProperty("volume", sel.getVolume());
        return out;
    }

    private static JsonObject serializeProposal(EditProposal p) {
        JsonObject out = new JsonObject();
        out.addProperty("proposalId", p.getProposalId());
        out.addProperty("status", p.getStatus().name());
        out.addProperty("description", p.getDescription());
        out.addProperty("changeCount", p.getChangeCount());
        out.addProperty("historySourceId", p.getCaller().getId());
        if (p.getCommandLine() != null) {
            out.addProperty("command", p.getCommandLine());
            return out;
        }
        if (p.getMin() != null) out.add("min", posToJson(p.getMin()));
        if (p.getMax() != null) out.add("max", posToJson(p.getMax()));
        out.add("structureIntegrity", McpStructureIntegrityValidator.validate(p).toJson());
        return out;
    }

    private static JsonObject posToJson(BlockPos3i pos) {
        JsonObject obj = new JsonObject();
        obj.addProperty("x", pos.getX());
        obj.addProperty("y", pos.getY());
        obj.addProperty("z", pos.getZ());
        return obj;
    }

    private static JsonObject intMapToJson(Map<String, Integer> map) {
        JsonObject obj = new JsonObject();
        for (Map.Entry<String, Integer> entry : map.entrySet()) {
            obj.addProperty(entry.getKey(), entry.getValue());
        }
        return obj;
    }

    private static Object jsonToJava(JsonElement el) {
        if (el == null || el.isJsonNull()) return null;
        if (el.isJsonPrimitive()) {
            if (el.getAsJsonPrimitive().isBoolean()) return el.getAsBoolean();
            if (el.getAsJsonPrimitive().isNumber()) {
                Number n = el.getAsNumber();
                double d = n.doubleValue();
                if (d == Math.rint(d) && d >= Integer.MIN_VALUE && d <= Integer.MAX_VALUE) {
                    return n.intValue();
                }
                return d;
            }
            return el.getAsString();
        }
        return el.toString();
    }

    private static JsonObject buildInitializeResult() {
        JsonObject res = new JsonObject();
        res.addProperty("protocolVersion", MCP_PROTOCOL_VERSION);
        JsonObject serverInfo = new JsonObject();
        serverInfo.addProperty("name", SERVER_NAME);
        serverInfo.addProperty("version", SERVER_VERSION);
        serverInfo.addProperty("schemaVersion", McpSchemaGenerator.SCHEMA_VERSION);
        res.add("serverInfo", serverInfo);
        JsonObject capabilities = new JsonObject();
        capabilities.add("tools", new JsonObject());
        res.add("capabilities", capabilities);
        return res;
    }

    private static JsonObject jsonRpcError(int code, String errorCode, String message) {
        JsonObject err = new JsonObject();
        err.addProperty("code", code);
        err.addProperty("message", message);
        JsonObject data = new JsonObject();
        data.addProperty("errorCode", errorCode);
        err.add("data", data);
        return err;
    }

    private static String summarizeArgs(JsonObject args) {
        List<String> keys = new ArrayList<>(args.keySet());
        Collections.sort(keys);
        return keys.toString();
    }

    private static final class McpCommandPlayer implements Player {
        private final UUID uuid;
        private final McpCallerContext caller;
        private final List<String> messages;

        private McpCommandPlayer(McpCallerContext caller, List<String> messages) {
            this.caller = caller;
            this.messages = messages;
            UUID parsed;
            try {
                parsed = UUID.fromString(caller.getId());
            } catch (IllegalArgumentException e) {
                parsed = UUID.nameUUIDFromBytes(caller.getId().getBytes());
            }
            this.uuid = parsed;
        }

        @Override public UUID getUniqueId() { return uuid; }
        @Override public String getName() { return caller.getName(); }
        @Override public Vector3f getPosition() { return Vector3f.of(0f, 64f, 0f); }
        @Override public BlockPos3i getBlockPosition() { return BlockPos3i.of(0, 64, 0); }
        @Override public void sendMessage(String message) { messages.add(message); }
        @Override public boolean hasPermission(String permission) { return caller.hasPermission(permission); }
    }

    public static final class McpToolException extends RuntimeException {
        private final String errorCode;
        private final int jsonRpcCode;

        public McpToolException(String errorCode, String message, int jsonRpcCode) {
            super(message);
            this.errorCode = errorCode;
            this.jsonRpcCode = jsonRpcCode;
        }

        public String getErrorCode() {
            return errorCode;
        }

        public int getJsonRpcCode() {
            return jsonRpcCode;
        }
    }
}
