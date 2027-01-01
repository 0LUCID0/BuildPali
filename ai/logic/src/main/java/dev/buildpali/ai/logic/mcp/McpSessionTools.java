package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.buildpali.ai.logic.mcp.McpToolServer.McpToolException;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.spi.ClipboardAccess;
import dev.buildpali.api.spi.SelectionAccess;
import dev.buildpali.api.world.BlockPos3i;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.buildpali.ai.logic.mcp.McpToolJson.computeVolume;
import static dev.buildpali.ai.logic.mcp.McpToolJson.getBoolean;
import static dev.buildpali.ai.logic.mcp.McpToolJson.parsePos;
import static dev.buildpali.ai.logic.mcp.McpToolJson.posToJson;
import static dev.buildpali.ai.logic.mcp.McpToolJson.serializeProposal;
import static dev.buildpali.ai.logic.mcp.McpToolJson.serializeSelection;

/**
 * Implements MCP per-caller session tools for selection, clipboard copy/paste, and undo history.
 */
final class McpSessionTools {

    private McpSessionTools() {}

    static JsonObject handleSelectionGet(McpToolServer server, McpCallerContext caller) {
        return serializeSelection(requireSelection(server, caller));
    }

    static JsonObject handleSelectionSet(McpToolServer server, JsonObject args, McpCallerContext caller) {
        SelectionAccess selection = requireSelection(server, caller);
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

    static JsonObject handleClipboardCopy(McpToolServer server, JsonObject args, McpCallerContext caller) {
        McpWorldAccess world = server.world(caller);
        ClipboardAccess clipboard = server.coreServices().getClipboard(caller.getId());
        if (clipboard == null) {
            throw new McpToolException("SERVICE_UNAVAILABLE", "Clipboard service unavailable for player", -32000);
        }
        BlockPos3i[] bounds = resolveBounds(server, args, caller);
        BlockPos3i min = bounds[0];
        BlockPos3i max = bounds[1];
        long volume = computeVolume(min, max);
        if (volume > server.getConfig().getMaxRegionReadBlocks()) {
            throw new McpToolException(
                    "LIMIT_EXCEEDED",
                    "Copy volume " + volume + " exceeds maxRegionReadBlocks (" + server.getConfig().getMaxRegionReadBlocks() + ")",
                    -32004);
        }
        BlockPos3i origin = args.has("origin") && args.get("origin").isJsonObject()
                ? parsePos(args.getAsJsonObject("origin"), "origin")
                : min;

        Map<BlockPos3i, String> relative = new LinkedHashMap<BlockPos3i, String>();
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

    static JsonObject handleClipboardPaste(McpToolServer server, JsonObject args, McpCallerContext caller) {
        McpWorldAccess world = server.world(caller);
        ClipboardAccess clipboard = server.coreServices().getClipboard(caller.getId());
        if (clipboard == null || clipboard.isEmpty()) {
            throw new McpToolException("INVALID_STATE", "Clipboard is empty", -32005);
        }
        if (!args.has("at") || !args.get("at").isJsonObject()) {
            throw new McpToolException("INVALID_PARAMS", "clipboard.paste requires at {x,y,z}", -32602);
        }
        BlockPos3i anchor = parsePos(args.getAsJsonObject("at"), "at");
        Map<BlockPos3i, String> data = clipboard.getData();
        if (data.size() > server.getConfig().getMaxProposalBlocks()) {
            throw new McpToolException(
                    "LIMIT_EXCEEDED",
                    "Clipboard size " + data.size() + " exceeds maxProposalBlocks (" + server.getConfig().getMaxProposalBlocks() + ")",
                    -32004);
        }

        Map<BlockPos3i, String> proposed = new LinkedHashMap<BlockPos3i, String>();
        Map<BlockPos3i, String> previous = new LinkedHashMap<BlockPos3i, String>();
        for (Map.Entry<BlockPos3i, String> entry : data.entrySet()) {
            BlockPos3i worldPos = anchor.add(entry.getKey());
            previous.put(worldPos, InMemoryMcpWorldAccess.normalizeBlockId(world.getBlockId(worldPos)));
            proposed.put(worldPos, InMemoryMcpWorldAccess.normalizeBlockId(entry.getValue()));
        }

        String desc = args.has("description") ? args.get("description").getAsString() : "mcp clipboard paste";
        return serializeProposal(server.hold(caller, world, null, desc, proposed, previous));
    }

    static JsonObject handleHistoryList(McpToolServer server, JsonObject args, McpCallerContext caller) {
        HistoryService history = server.coreServices().getHistoryService();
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

    static JsonObject handleHistoryUndo(McpToolServer server, JsonObject args, McpCallerContext caller) {
        HistoryService history = server.coreServices().getHistoryService();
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
        List<ChangeSet> undone = server.world(caller).undo(caller, times, history);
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

    static SelectionAccess requireSelection(McpToolServer server, McpCallerContext caller) {
        SelectionAccess selection = server.coreServices().getSelection(caller.getId());
        if (selection == null) {
            throw new McpToolException("SERVICE_UNAVAILABLE", "Selection service unavailable for player", -32000);
        }
        return selection;
    }

    static BlockPos3i[] resolveBounds(McpToolServer server, JsonObject args, McpCallerContext caller) {
        BlockPos3i p1;
        BlockPos3i p2;
        if (args.has("min") && args.has("max")
                && args.get("min").isJsonObject() && args.get("max").isJsonObject()) {
            p1 = parsePos(args.getAsJsonObject("min"), "min");
            p2 = parsePos(args.getAsJsonObject("max"), "max");
        } else {
            SelectionAccess selection = requireSelection(server, caller);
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
}
