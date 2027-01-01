package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.buildpali.ai.logic.mcp.McpToolServer.McpToolException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.LinkedHashMap;
import java.util.Map;

import static dev.buildpali.ai.logic.mcp.McpToolJson.computeVolume;
import static dev.buildpali.ai.logic.mcp.McpToolJson.getBoolean;
import static dev.buildpali.ai.logic.mcp.McpToolJson.intMapToJson;
import static dev.buildpali.ai.logic.mcp.McpToolJson.parsePos;
import static dev.buildpali.ai.logic.mcp.McpToolJson.posToJson;
import static dev.buildpali.ai.logic.mcp.McpToolJson.requireString;
import static dev.buildpali.ai.logic.mcp.McpToolJson.serializeProposal;

/**
 * Implements MCP region inspection ({@code region.read}, {@code region.inspect}) and edit proposal lifecycle tools.
 */
final class McpRegionEditTools {

    private McpRegionEditTools() {}

    static JsonObject handleRegionRead(McpToolServer server, JsonObject args, McpCallerContext caller) {
        McpWorldAccess world = server.world(caller);
        BlockPos3i[] bounds = McpSessionTools.resolveBounds(server, args, caller);
        BlockPos3i min = bounds[0];
        BlockPos3i max = bounds[1];
        long volume = computeVolume(min, max);
        if (volume > server.getConfig().getMaxRegionReadBlocks()) {
            throw new McpToolException(
                    "LIMIT_EXCEEDED",
                    "Region volume " + volume + " exceeds maxRegionReadBlocks (" + server.getConfig().getMaxRegionReadBlocks() + ")",
                    -32004);
        }

        boolean includeBlocks = getBoolean(args, "includeBlocks", true);
        Map<String, Integer> paletteIndex = new LinkedHashMap<String, Integer>();
        Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
        JsonArray palette = new JsonArray();
        JsonArray blockIndices = new JsonArray();
        int nonAir = 0;

        String[] ids = world.readBlockIds(min, max);
        for (int i = 0; i < ids.length; i++) {
            String id = InMemoryMcpWorldAccess.normalizeBlockId(ids[i]);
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

    static JsonObject handleRegionInspect(McpToolServer server, JsonObject args, McpCallerContext caller) {
        McpWorldAccess world = server.world(caller);
        BlockPos3i[] bounds = McpSessionTools.resolveBounds(server, args, caller);
        BlockPos3i min = bounds[0];
        BlockPos3i max = bounds[1];
        long volume = computeVolume(min, max);
        if (volume > server.getConfig().getMaxRegionReadBlocks()) {
            throw new McpToolException(
                    "LIMIT_EXCEEDED",
                    "Region volume " + volume + " exceeds maxRegionReadBlocks (" + server.getConfig().getMaxRegionReadBlocks() + ")",
                    -32004);
        }

        // Single padded snapshot so 6-neighbor support checks never hop back to the server thread per block.
        int padMinX = min.getX() - 1, padMaxX = max.getX() + 1;
        int padMinY = min.getY() - 1, padMaxY = max.getY() + 1;
        int padMinZ = min.getZ() - 1, padMaxZ = max.getZ() + 1;
        int padLenX = padMaxX - padMinX + 1;
        int padLenZ = padMaxZ - padMinZ + 1;
        String[] padded = world.readBlockIds(
                BlockPos3i.of(padMinX, padMinY, padMinZ),
                BlockPos3i.of(padMaxX, padMaxY, padMaxZ));

        Map<String, Integer> distribution = new LinkedHashMap<String, Integer>();
        int nonAir = 0;
        Integer minSolidY = null;
        Integer maxSolidY = null;
        int unsupported = 0;
        int minWorldY = world.getMinY();

        for (int y = min.getY(); y <= max.getY(); y++) {
            int py = y - padMinY;
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                int pz = z - padMinZ;
                for (int x = min.getX(); x <= max.getX(); x++) {
                    int px = x - padMinX;
                    int idx = (py * padLenZ + pz) * padLenX + px;
                    String id = InMemoryMcpWorldAccess.normalizeBlockId(padded[idx]);
                    distribution.put(id, distribution.containsKey(id) ? distribution.get(id) + 1 : 1);
                    if (!Block.isAirId(id)) {
                        nonAir++;
                        if (minSolidY == null || y < minSolidY) minSolidY = y;
                        if (maxSolidY == null || y > maxSolidY) maxSolidY = y;
                        if (y > minWorldY && !hasAdjacentSupport(padded, px, py, pz, padLenX, padLenZ)) {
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

    private static boolean hasAdjacentSupport(String[] padded, int px, int py, int pz, int lenX, int lenZ) {
        int plane = lenX * lenZ;
        int center = (py * lenZ + pz) * lenX + px;
        return !Block.isAirId(padded[center - plane])
                || !Block.isAirId(padded[center + 1])
                || !Block.isAirId(padded[center - 1])
                || !Block.isAirId(padded[center + lenX])
                || !Block.isAirId(padded[center - lenX])
                || !Block.isAirId(padded[center + plane]);
    }

    static JsonObject handleEditPropose(McpToolServer server, JsonObject args, McpCallerContext caller) {
        McpWorldAccess world = server.world(caller);
        Map<BlockPos3i, String> proposed = new LinkedHashMap<BlockPos3i, String>();
        Map<BlockPos3i, String> previous = new LinkedHashMap<BlockPos3i, String>();
        String description = args.has("description") ? args.get("description").getAsString() : "mcp edit";

        if (args.has("changes") && args.get("changes").isJsonArray()) {
            JsonArray changes = args.getAsJsonArray("changes");
            if (changes.size() > server.getConfig().getMaxProposalBlocks()) {
                throw new McpToolException(
                        "LIMIT_EXCEEDED",
                        "Proposed change count " + changes.size() + " exceeds maxProposalBlocks (" + server.getConfig().getMaxProposalBlocks() + ")",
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
            BlockPos3i[] bounds = McpSessionTools.resolveBounds(server, args, caller);
            long volume = computeVolume(bounds[0], bounds[1]);
            if (volume > server.getConfig().getMaxProposalBlocks()) {
                throw new McpToolException(
                        "LIMIT_EXCEEDED",
                        "Proposed fill volume " + volume + " exceeds maxProposalBlocks (" + server.getConfig().getMaxProposalBlocks() + ")",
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

        return serializeProposal(server.hold(caller, world, null, description, proposed, previous));
    }

    static JsonObject handleEditApply(McpToolServer server, JsonObject args, McpCallerContext caller) {
        String proposalId = requireString(args, "proposalId");
        EditProposal proposal = requireOwnedProposal(server, proposalId, caller);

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

        McpWorldAccess world = server.world(caller);
        if (!world.getWorldName().equals(proposal.getWorldName())) {
            throw new McpToolException("INVALID_STATE", "The proposal is for " + proposal.getWorldName()
                    + ", and your owner is in " + world.getWorldName(), -32005);
        }
        if (proposal.getCommandLine() != null) {
            McpCommandLineRunner runner = server.commandLineRunner();
            if (runner == null) throw new McpToolException("SERVICE_UNAVAILABLE", "No game runs commands now", -32000);
            server.getProposalStore().markApplied(proposalId);   // first: a command must not run twice
            JsonObject ran = McpCommandTools.commandResult(proposal.getCommandLine(), runner.run(caller, proposal.getCommandLine(), true));
            ran.addProperty("proposalId", proposalId);
            return ran;
        }

        server.getProposalStore().markApplied(proposalId);
        String editId = world.write(caller, proposal, proposal.isOwnerApproved(), server.coreServices().getHistoryService());

        JsonObject out = serializeProposal(proposal);
        out.addProperty("appliedBlocks", proposal.getChangeCount());
        if (editId != null) out.addProperty("editId", editId);
        return out;
    }

    static JsonObject handleEditDiscard(McpToolServer server, JsonObject args, McpCallerContext caller) {
        String proposalId = requireString(args, "proposalId");
        EditProposal proposal = requireOwnedProposal(server, proposalId, caller);
        if (!server.getProposalStore().discard(proposalId)) {
            throw new McpToolException(
                    "INVALID_STATE",
                    "Cannot discard proposal in status " + proposal.getStatus(),
                    -32005);
        }
        return serializeProposal(proposal);
    }

    private static EditProposal requireOwnedProposal(McpToolServer server, String proposalId, McpCallerContext caller) {
        EditProposal proposal = server.getProposalStore().get(proposalId);
        if (proposal == null) {
            throw new McpToolException("NOT_FOUND", "Unknown proposalId: " + proposalId, -32602);
        }
        if (!proposal.getCaller().getId().equals(caller.getId())) {
            throw new McpToolException("PERMISSION_DENIED", "Proposal belongs to another program", -32003);
        }
        return proposal;
    }
}
