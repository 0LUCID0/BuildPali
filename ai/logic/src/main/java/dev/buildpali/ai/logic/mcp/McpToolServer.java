package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.identity.Player;
import dev.buildpali.api.spi.CoreServices;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.Vector3f;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static dev.buildpali.ai.logic.mcp.McpToolJson.buildInitializeResult;
import static dev.buildpali.ai.logic.mcp.McpToolJson.computeMinMax;
import static dev.buildpali.ai.logic.mcp.McpToolJson.jsonRpcError;
import static dev.buildpali.ai.logic.mcp.McpToolJson.summarizeArgs;

/**
 * Answers MCP JSON-RPC 2.0 requests, enforcing caller permissions, access levels, trace recording, and tool dispatch.
 *
 * <p>Pure-Java 8 protocol router over {@link CoreServices} and {@link McpWorldAccess}; delegates domain tool work
 * to {@link McpRegionEditTools}, {@link McpSessionTools}, and {@link McpCommandTools}.</p>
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
    private final Map<String, CommandSpec> exposedCommands = new LinkedHashMap<String, CommandSpec>();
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

    CoreServices coreServices() {
        return coreServices;
    }

    McpCommandLineRunner commandLineRunner() {
        return commandLineRunner;
    }

    /** Handles an incoming JSON-RPC 2.0 MCP request. */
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

    /** Executes a single v1 MCP tool call with permission, bounds, and approval enforcement. */
    public JsonObject callTool(String toolName, JsonObject args, McpCallerContext caller) {
        Objects.requireNonNull(caller, "caller");
        JsonObject safeArgs = args != null ? args : new JsonObject();
        String outcome = "error";
        String resolution = "none";

        try {
            String refusal = caller.refusal();
            if (refusal != null) throw new McpToolException("PERMISSION_DENIED", refusal, -32003);
            // these wait for edits to end, which need the world's thread: holding it meanwhile, they would wait for ever
            boolean waits = "command.run".equals(toolName) || "edit.apply".equals(toolName) || "history.undo".equals(toolName);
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
                return McpSessionTools.handleSelectionGet(this, caller);
            case "selection.set":
                requirePermission(caller, "buildpali.selection");
                return McpSessionTools.handleSelectionSet(this, args, caller);
            case "region.read":
                requirePermission(caller, "buildpali.region.read");
                return McpRegionEditTools.handleRegionRead(this, args, caller);
            case "region.inspect":
                requirePermission(caller, "buildpali.region.read");
                return McpRegionEditTools.handleRegionInspect(this, args, caller);
            case "edit.propose":
                requirePermission(caller, "buildpali.edit");
                requireLevel(caller, AccessLevel.PROPOSE);
                return McpRegionEditTools.handleEditPropose(this, args, caller);
            case "edit.apply":
                requirePermission(caller, "buildpali.edit");
                requireLevel(caller, AccessLevel.PROPOSE);
                return McpRegionEditTools.handleEditApply(this, args, caller);
            case "edit.discard":
                requirePermission(caller, "buildpali.edit");
                requireLevel(caller, AccessLevel.PROPOSE);
                return McpRegionEditTools.handleEditDiscard(this, args, caller);
            case "clipboard.copy":
                requirePermission(caller, "buildpali.clipboard");
                return McpSessionTools.handleClipboardCopy(this, args, caller);
            case "clipboard.paste":
                requirePermission(caller, "buildpali.clipboard");
                requireLevel(caller, AccessLevel.PROPOSE);
                return McpSessionTools.handleClipboardPaste(this, args, caller);
            case "history.list":
                requirePermission(caller, "buildpali.history");
                return McpSessionTools.handleHistoryList(this, args, caller);
            case "history.undo":
                requirePermission(caller, "buildpali.history");
                requireLevel(caller, AccessLevel.SELECTION);
                return McpSessionTools.handleHistoryUndo(this, args, caller);
            case "command.list":
                requirePermission(caller, "buildpali.command");
                return McpCommandTools.handleCommandList(commandToolsHost());
            case "command.run":
                requirePermission(caller, "buildpali.command");
                return McpCommandTools.handleCommandRun(args, caller, commandToolsHost());
            case "command.validate":
                requirePermission(caller, "buildpali.command");
                return McpCommandTools.handleCommandValidate(args, caller, commandToolsHost());
            default:
                throw new McpToolException("UNKNOWN_TOOL", "Unknown MCP tool: " + toolName, -32601);
        }
    }

    McpWorldAccess world(McpCallerContext caller) {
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

    static void requireLevel(McpCallerContext caller, AccessLevel least) {
        if (caller.getLevel().compareTo(least) < 0) {
            throw new McpToolException("PERMISSION_DENIED", "Your owner lets you " + caller.getLevel().word()
                    + " only; this needs the level " + least.word(), -32003);
        }
    }

    static void requirePermission(McpCallerContext caller, String node) {
        if (!caller.hasPermission(node)) {
            throw new McpToolException("PERMISSION_DENIED", "Caller lacks permission: " + node, -32003);
        }
    }

    /** Whether the caller's level lets it write all of these without asking. */
    private static boolean writesAlone(McpWorldAccess world, McpCallerContext caller, Collection<BlockPos3i> cells) {
        if (caller.getLevel() == AccessLevel.OWNER) return true;
        if (caller.getLevel() != AccessLevel.SELECTION) return false;
        for (BlockPos3i p : cells) if (!world.reaches(caller, p)) return false;
        return true;
    }

    EditProposal hold(McpCallerContext caller, McpWorldAccess world, String commandLine, String description,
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

    private McpCommandTools.Host commandToolsHost() {
        return new McpCommandTools.Host() {
            @Override public CoreServices coreServices() { return coreServices; }
            @Override public Map<String, CommandSpec> exposedCommands() { return exposedCommands; }
            @Override public McpCommandLineRunner commandLineRunner() { return commandLineRunner; }
            @Override public McpWorldAccess world(McpCallerContext caller) { return McpToolServer.this.world(caller); }
            @Override public EditProposal holdCommandProposal(McpCallerContext caller, McpWorldAccess world, String line) {
                return hold(caller, world, line, "/" + line,
                    Collections.<BlockPos3i, String>emptyMap(), Collections.<BlockPos3i, String>emptyMap());
            }
            @Override public Player commandPlayer(McpCallerContext caller, List<String> messages) {
                return new McpCommandPlayer(caller, messages);
            }
            @Override public void requireLevel(McpCallerContext caller, AccessLevel least) {
                McpToolServer.requireLevel(caller, least);
            }
            @Override public void requirePermission(McpCallerContext caller, String node) {
                McpToolServer.requirePermission(caller, node);
            }
        };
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
