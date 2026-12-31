package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.buildpali.api.command.syntax.CommandValidation;
import dev.buildpali.api.spi.SelectionAccess;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Pure JSON serialization, argument parsing, and geometry helper routines for {@link McpToolServer}.
 */
final class McpToolJson {

    private McpToolJson() {}

    static BlockPos3i[] computeMinMax(Collection<BlockPos3i> positions) {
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

    static long computeVolume(BlockPos3i min, BlockPos3i max) {
        return (long) (max.getX() - min.getX() + 1)
                * (long) (max.getY() - min.getY() + 1)
                * (long) (max.getZ() - min.getZ() + 1);
    }

    static BlockPos3i parsePos(JsonObject obj, String field) {
        if (obj == null || !obj.has("x") || !obj.has("y") || !obj.has("z")) {
            throw new McpToolServer.McpToolException("INVALID_PARAMS", "Position " + field + " requires integer x, y, z", -32602);
        }
        try {
            return BlockPos3i.of(obj.get("x").getAsInt(), obj.get("y").getAsInt(), obj.get("z").getAsInt());
        } catch (RuntimeException e) {
            throw new McpToolServer.McpToolException("INVALID_PARAMS", "Invalid coordinates in " + field, -32602);
        }
    }

    static String requireString(JsonObject obj, String field) {
        if (!obj.has(field) || !obj.get(field).isJsonPrimitive()) {
            throw new McpToolServer.McpToolException("INVALID_PARAMS", "Missing required string parameter: " + field, -32602);
        }
        String val = obj.get(field).getAsString();
        if (val.trim().isEmpty()) {
            throw new McpToolServer.McpToolException("INVALID_PARAMS", "Parameter must not be blank: " + field, -32602);
        }
        return val;
    }

    static boolean getBoolean(JsonObject obj, String field, boolean defaultVal) {
        if (obj.has(field) && obj.get(field).isJsonPrimitive()) {
            return obj.get(field).getAsBoolean();
        }
        return defaultVal;
    }

    static JsonObject serializeSelection(SelectionAccess sel) {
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

    static JsonObject serializeProposal(EditProposal p) {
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

    static JsonObject posToJson(BlockPos3i pos) {
        JsonObject obj = new JsonObject();
        obj.addProperty("x", pos.getX());
        obj.addProperty("y", pos.getY());
        obj.addProperty("z", pos.getZ());
        return obj;
    }

    static JsonObject intMapToJson(Map<String, Integer> map) {
        JsonObject obj = new JsonObject();
        for (Map.Entry<String, Integer> entry : map.entrySet()) {
            obj.addProperty(entry.getKey(), entry.getValue());
        }
        return obj;
    }

    static Object jsonToJava(JsonElement el) {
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

    static JsonObject buildInitializeResult() {
        JsonObject res = new JsonObject();
        res.addProperty("protocolVersion", McpToolServer.MCP_PROTOCOL_VERSION);
        JsonObject serverInfo = new JsonObject();
        serverInfo.addProperty("name", McpToolServer.SERVER_NAME);
        serverInfo.addProperty("version", McpToolServer.SERVER_VERSION);
        serverInfo.addProperty("schemaVersion", McpSchemaGenerator.SCHEMA_VERSION);
        res.add("serverInfo", serverInfo);
        JsonObject capabilities = new JsonObject();
        capabilities.add("tools", new JsonObject());
        res.add("capabilities", capabilities);
        return res;
    }

    static JsonObject jsonRpcError(int code, String errorCode, String message) {
        JsonObject err = new JsonObject();
        err.addProperty("code", code);
        err.addProperty("message", message);
        JsonObject data = new JsonObject();
        data.addProperty("errorCode", errorCode);
        err.add("data", data);
        return err;
    }

    static String summarizeArgs(JsonObject args) {
        List<String> keys = new ArrayList<>(args.keySet());
        Collections.sort(keys);
        return keys.toString();
    }

    static JsonObject validationToJson(CommandValidation.Result r) {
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
}
