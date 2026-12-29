package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.ai.logic.mcp.EditProposal;
import dev.buildpali.ai.logic.mcp.McpCallerContext;
import dev.buildpali.ai.logic.mcp.McpTokenManager;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiMcpHandler;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins the in-game MCP service: HTTP lifecycle, propose/approve/apply and reject, /bp mcp subcommands, tracing, and ghost previews. */
class FabricMcpServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void httpServerLifecycleProposesApprovesAppliesAndStops() throws Exception {
        FabricMcpService service = new FabricMcpService(tempDir, new FabricMcpGhostBridge(), new InMemoryCoreServices());
        assertFalse(service.isRunning());
        service.getWorldAccess().setBlockId(BlockPos3i.of(1, 64, 1), "minecraft:dirt");

        int port = service.start(0);
        try {
            assertTrue(service.isRunning());
            assertTrue(port > 0);
            assertTrue(service.getEndpointUrl().startsWith("http://127.0.0.1:" + port + "/mcp"));
            assertTrue(Files.exists(service.getTokenFile()));

            McpTokenManager tokenManager = McpTokenManager.loadOrCreate(service.getTokenFile());

            // 1. Call edit.propose via authenticated HTTP JSON-RPC
            JsonObject proposeReq = new JsonObject();
            proposeReq.addProperty("jsonrpc", "2.0");
            proposeReq.addProperty("id", 1);
            proposeReq.addProperty("method", "tools/call");
            JsonObject params = new JsonObject();
            params.addProperty("name", "edit.propose");
            JsonObject args = new JsonObject();
            args.add("min", pos(1, 64, 1));
            args.add("max", pos(2, 64, 1));
            args.addProperty("block", "minecraft:stone_bricks");
            args.addProperty("description", "Place stone bricks");
            params.add("arguments", args);
            proposeReq.add("params", params);

            JsonObject resp = postRpc(service.getEndpointUrl(), tokenManager.getToken(), proposeReq);
            JsonObject structured = resp.getAsJsonObject("result").getAsJsonObject("structuredContent");
            String proposalId = structured.get("proposalId").getAsString();
            assertEquals("PENDING", structured.get("status").getAsString());
            assertEquals(2, structured.get("changeCount").getAsInt());

            // World remains untouched while PENDING
            assertEquals("minecraft:dirt", service.getWorldAccess().getBlockId(BlockPos3i.of(1, 64, 1)));
            assertEquals("minecraft:air", service.getWorldAccess().getBlockId(BlockPos3i.of(2, 64, 1)));

            // 2. Approve and apply through FabricMcpService (mirrors /bp ai mcp approve + apply)
            List<EditProposal> listed = service.listProposals();
            assertEquals(1, listed.size());
            assertEquals(proposalId, listed.get(0).getProposalId());

            FabricMcpService.ProposalActionResult approved = service.approveProposal(proposalId);
            assertEquals(FabricMcpService.ProposalActionResult.Outcome.SUCCESS, approved.getOutcome());
            assertEquals(EditProposal.Status.APPROVED, service.getProposal(proposalId).getStatus());

            FabricMcpService.ProposalActionResult applied = service.applyProposal(proposalId);
            assertEquals(FabricMcpService.ProposalActionResult.Outcome.SUCCESS, applied.getOutcome());
            assertEquals(2, applied.getChangeCount());
            assertEquals(EditProposal.Status.APPLIED, service.getProposal(proposalId).getStatus());
            assertEquals("minecraft:stone_bricks", service.getWorldAccess().getBlockId(BlockPos3i.of(1, 64, 1)));
            assertEquals("minecraft:stone_bricks", service.getWorldAccess().getBlockId(BlockPos3i.of(2, 64, 1)));

            // Re-applying already applied proposal returns INVALID_STATE
            FabricMcpService.ProposalActionResult secondApply = service.applyProposal(proposalId);
            assertEquals(FabricMcpService.ProposalActionResult.Outcome.INVALID_STATE, secondApply.getOutcome());
        } finally {
            assertTrue(service.stop());
            assertFalse(service.isRunning());
            assertFalse(service.stop());
        }
    }

    @Test
    void rejectTransitionsPendingProposalAndKeepsWorldClean() {
        FabricMcpService service = new FabricMcpService(tempDir, new FabricMcpGhostBridge(), new InMemoryCoreServices());
        JsonObject args = new JsonObject();
        args.add("min", pos(5, 70, 5));
        args.add("max", pos(5, 70, 5));
        args.addProperty("block", "minecraft:oak_planks");
        JsonObject created = service.getToolServer().callTool(
                "edit.propose",
                args,
                dev.buildpali.ai.logic.mcp.McpCallerContext.operator("player-1", "sess-1"));
        String proposalId = created.get("proposalId").getAsString();

        FabricMcpService.ProposalActionResult rejected = service.discardProposal(proposalId);
        assertEquals(FabricMcpService.ProposalActionResult.Outcome.SUCCESS, rejected.getOutcome());
        assertEquals(EditProposal.Status.DISCARDED, service.getProposal(proposalId).getStatus());
        assertEquals("minecraft:air", service.getWorldAccess().getBlockId(BlockPos3i.of(5, 70, 5)));
    }

    @Test
    void attachesAllMcpSubcommandsToBrigadierTree() {
        CommandDispatcher<ServerCommandSource> dispatcher = new CommandDispatcher<>();
        LiteralArgumentBuilder<ServerCommandSource> ai = CommandManager.literal("ai");
        AiMcpHandler.attach(ai);
        dispatcher.register(CommandManager.literal("bp").then(ai));

        CommandNode<ServerCommandSource> mcp = dispatcher.getRoot().getChild("bp").getChild("ai").getChild("mcp");
        assertNotNull(mcp);
        assertNotNull(mcp.getChild("status"));
        assertNotNull(mcp.getChild("start"));
        assertNotNull(mcp.getChild("start").getChild("port"));
        assertNotNull(mcp.getChild("stop"));
        assertNotNull(mcp.getChild("proposals"));
        assertNotNull(mcp.getChild("approve").getChild("id"));
        assertNotNull(mcp.getChild("apply").getChild("id"));
        assertNotNull(mcp.getChild("reject").getChild("id"));
        assertNotNull(mcp.getChild("trace"));
        assertNotNull(mcp.getChild("trace").getChild("on"));
        assertNotNull(mcp.getChild("trace").getChild("off"));
    }

    @Test
    void traceOptInTogglesRecordingAndReadsLocalEntries() {
        FabricMcpService service = new FabricMcpService(tempDir, new FabricMcpGhostBridge(), new InMemoryCoreServices());
        assertFalse(service.isTraceEnabled());
        assertEquals(0, service.getTraceEntryCount());

        service.setTraceEnabled(true);
        assertTrue(service.isTraceEnabled());

        JsonObject args = new JsonObject();
        args.add("pos1", pos(0, 64, 0));
        args.add("pos2", pos(1, 64, 1));
        service.getToolServer().callTool("selection.set", args, McpCallerContext.operator("p1", "s1"));
        assertEquals(1, service.getTraceEntryCount());

        service.setTraceEnabled(false);
        service.getToolServer().callTool("selection.get", new JsonObject(), McpCallerContext.operator("p1", "s1"));
        assertEquals(1, service.getTraceEntryCount(), "disabled trace must not append new entries");
    }

    @Test
    void ghostBridgeTracksProposalPreviewLifecycleAndRespectsBlockCap() {
        List<String> events = new ArrayList<>();
        FabricMcpGhostBridge spy = new FabricMcpGhostBridge() {
            @Override
            public boolean sendProposalPreview(ServerWorld world, EditProposal proposal) {
                events.add("preview:" + proposal.getProposalId() + ":" + proposal.getStatus().name());
                return true;
            }

            @Override
            public boolean clearProposalPreview(ServerWorld world, String playerId) {
                events.add("clear:" + playerId);
                return true;
            }
        };

        FabricMcpService service = new FabricMcpService(tempDir, spy, new InMemoryCoreServices());
        JsonObject args = new JsonObject();
        args.add("min", pos(0, 64, 0));
        args.add("max", pos(2, 64, 0));
        args.addProperty("block", "minecraft:gold_block");

        JsonObject created = service.getToolServer().callTool(
                "edit.propose", args, McpCallerContext.operator("player-ghost", "sess-ghost"));
        String propId = created.get("proposalId").getAsString();

        // Conversion to ghost map caps cleanly and preserves coordinates
        EditProposal proposal = service.getProposal(propId);
        Map<BlockPos, Integer> fullMap = FabricMcpGhostBridge.toGhostBlockMap(proposal, 16);
        assertEquals(3, fullMap.size());
        assertTrue(fullMap.containsKey(new BlockPos(0, 64, 0)));
        assertTrue(fullMap.containsKey(new BlockPos(2, 64, 0)));
        assertEquals(2, FabricMcpGhostBridge.toGhostBlockMap(proposal, 2).size());

        service.approveProposal(propId);
        service.applyProposal(propId);

        assertEquals(List.of(
                "preview:" + propId + ":PENDING",
                "preview:" + propId + ":APPROVED",
                "clear:player-ghost"), events);
    }

    private static JsonObject pos(int x, int y, int z) {
        JsonObject obj = new JsonObject();
        obj.addProperty("x", x);
        obj.addProperty("y", y);
        obj.addProperty("z", z);
        return obj;
    }

    private static JsonObject postRpc(String endpointUrl, String token, JsonObject body) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) URI.create(endpointUrl).toURL().openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(payload);
        }
        assertEquals(200, conn.getResponseCode());
        try (InputStream is = conn.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[1024];
            int n;
            while ((n = is.read(buf)) >= 0) {
                out.write(buf, 0, n);
            }
            String text = new String(out.toByteArray(), StandardCharsets.UTF_8);
            return JsonParser.parseString(text).getAsJsonObject();
        } finally {
            conn.disconnect();
        }
    }
}
