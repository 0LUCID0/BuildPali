package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import dev.buildpali.core.platform.fabric.v1_21_1.command.KnownBuilders;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import java.io.IOException;
import java.util.UUID;
import java.util.function.Predicate;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.ai.logic.mcp.AccessKeys;
import dev.buildpali.ai.logic.mcp.AccessLevel;
import dev.buildpali.ai.logic.mcp.EditProposal;
import dev.buildpali.ai.logic.mcp.McpCallerContext;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.AiMcpHandler;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins the in-game MCP service: HTTP lifecycle, propose/approve/apply and reject, /bp mcp subcommands, tracing, and ghost previews. */
class FabricMcpServiceTest {

    @TempDir
    Path tempDir;

    private static final UUID STEVE = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000002");

    /** A service whose owners are in the game and have every right (no server runs here). */
    private FabricMcpService service(FabricMcpGhostBridge ghosts) {
        return new FabricMcpService(tempDir, ghosts, new InMemoryCoreServices()) {
            @Override
            boolean askOwner(AccessKeys.Entry e, Predicate<ServerPlayerEntity> question) {
                return true;
            }
        };
    }

    private static McpCallerContext steves(FabricMcpService service, AccessLevel level) throws Exception {
        return service.caller(service.addKey(STEVE, "Steve", "p" + service.keysOf(STEVE).size(), level).key);
    }

    @Test
    void aKeyWorksUntilItIsRemovedAndCarriesTheLevelOfNow() throws Exception {
        FabricMcpService service = service(new FabricMcpGhostBridge());
        AccessKeys.Created made = service.addKey(STEVE, "Steve", "claude", AccessLevel.PROPOSE);
        assertEquals(STEVE.toString(), service.caller(made.key).getOwnerId());
        assertEquals(KnownBuilders.Reach.NOWHERE, KnownBuilders.known(made.entry.id()).reach());
        assertEquals("Steve.claude", KnownBuilders.known(made.entry.id()).name());

        service.setLevel(made.entry, AccessLevel.SELECTION);
        assertEquals(AccessLevel.SELECTION, service.caller(made.key).getLevel());
        assertEquals(KnownBuilders.Reach.OWNERS_SELECTION, KnownBuilders.known(made.entry.id()).reach());

        assertNull(service.keyOf(ALEX, "claude"), "another player's program is not theirs to change");
        service.removeKey(service.keyOf(STEVE, "claude"));
        assertNull(service.caller(made.key));
        assertNull(KnownBuilders.known(made.entry.id()));
    }

    @Test
    void anUnreadableKeyFileLetsNobodyInAndIsNotOverwritten() throws Exception {
        Path file = tempDir.resolve("buildpali/mcp/keys.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "[{\"id\":");
        FabricMcpService service = service(new FabricMcpGhostBridge());
        assertThrows(IOException.class, () -> service.addKey(STEVE, "Steve", "claude", AccessLevel.PROPOSE));
        assertThrows(IOException.class, () -> service.start(0));
        assertFalse(service.isRunning());
        assertEquals("[{\"id\":", Files.readString(file));
    }

    @Test
    void onlyTheOwnerSeesAndDecidesOnAProposal() throws Exception {
        FabricMcpService service = service(new FabricMcpGhostBridge());
        JsonObject args = new JsonObject();
        args.add("min", pos(5, 70, 5));
        args.add("max", pos(5, 70, 5));
        args.addProperty("block", "minecraft:oak_planks");
        String id = service.getToolServer().callTool("edit.propose", args, steves(service, AccessLevel.PROPOSE))
            .get("proposalId").getAsString();
        assertTrue(service.listProposals(ALEX).isEmpty());
        assertEquals(FabricMcpService.ProposalActionResult.Outcome.NOT_FOUND, service.applyProposal(ALEX, id).getOutcome());
        assertEquals(FabricMcpService.ProposalActionResult.Outcome.NOT_FOUND, service.discardProposal(ALEX, id).getOutcome());
        assertEquals(FabricMcpService.ProposalActionResult.Outcome.NOT_FOUND, service.applyProposal(null, id).getOutcome());
        assertEquals("minecraft:air", service.getWorldAccess().getBlockId(BlockPos3i.of(5, 70, 5)));
        assertEquals(FabricMcpService.ProposalActionResult.Outcome.SUCCESS, service.applyProposal(STEVE, id).getOutcome());
        assertEquals("minecraft:oak_planks", service.getWorldAccess().getBlockId(BlockPos3i.of(5, 70, 5)));
    }

    @Test
    void httpServerLifecycleProposesApprovesAppliesAndStops() throws Exception {
        FabricMcpService service = service(new FabricMcpGhostBridge());
        assertFalse(service.isRunning());
        service.getWorldAccess().setBlockId(BlockPos3i.of(1, 64, 1), "minecraft:dirt");

        int port = service.start(0);
        try {
            assertTrue(service.isRunning());
            assertTrue(port > 0);
            assertTrue(service.getEndpointUrl().startsWith("http://127.0.0.1:" + port + "/mcp"));
            String key = service.addKey(STEVE, "Steve", "claude", AccessLevel.PROPOSE).key;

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

            JsonObject resp = postRpc(service.getEndpointUrl(), key, proposeReq);
            JsonObject structured = resp.getAsJsonObject("result").getAsJsonObject("structuredContent");
            String proposalId = structured.get("proposalId").getAsString();
            assertEquals("PENDING", structured.get("status").getAsString());
            assertEquals(2, structured.get("changeCount").getAsInt());

            // World remains untouched while PENDING
            assertEquals("minecraft:dirt", service.getWorldAccess().getBlockId(BlockPos3i.of(1, 64, 1)));
            assertEquals("minecraft:air", service.getWorldAccess().getBlockId(BlockPos3i.of(2, 64, 1)));

            // 2. Approve and apply through FabricMcpService (mirrors /bp ai mcp approve + apply)
            List<EditProposal> listed = service.listProposals(STEVE);
            assertEquals(1, listed.size());
            assertEquals(proposalId, listed.get(0).getProposalId());

            FabricMcpService.ProposalActionResult approved = service.approveProposal(STEVE, proposalId);
            assertEquals(FabricMcpService.ProposalActionResult.Outcome.SUCCESS, approved.getOutcome());
            assertEquals(EditProposal.Status.APPROVED, service.getProposal(STEVE, proposalId).getStatus());

            FabricMcpService.ProposalActionResult applied = service.applyProposal(STEVE, proposalId);
            assertEquals(FabricMcpService.ProposalActionResult.Outcome.SUCCESS, applied.getOutcome());
            assertEquals(2, applied.getChangeCount());
            assertEquals(EditProposal.Status.APPLIED, service.getProposal(STEVE, proposalId).getStatus());
            assertEquals("minecraft:stone_bricks", service.getWorldAccess().getBlockId(BlockPos3i.of(1, 64, 1)));
            assertEquals("minecraft:stone_bricks", service.getWorldAccess().getBlockId(BlockPos3i.of(2, 64, 1)));

            // Re-applying already applied proposal returns INVALID_STATE
            FabricMcpService.ProposalActionResult secondApply = service.applyProposal(STEVE, proposalId);
            assertEquals(FabricMcpService.ProposalActionResult.Outcome.INVALID_STATE, secondApply.getOutcome());
        } finally {
            assertTrue(service.stop());
            assertFalse(service.isRunning());
            assertFalse(service.stop());
        }
    }

    @Test
    void rejectTransitionsPendingProposalAndKeepsWorldClean() throws Exception {
        FabricMcpService service = service(new FabricMcpGhostBridge());
        JsonObject args = new JsonObject();
        args.add("min", pos(5, 70, 5));
        args.add("max", pos(5, 70, 5));
        args.addProperty("block", "minecraft:oak_planks");
        JsonObject created = service.getToolServer().callTool(
                "edit.propose",
                args,
                steves(service, AccessLevel.PROPOSE));
        String proposalId = created.get("proposalId").getAsString();

        FabricMcpService.ProposalActionResult rejected = service.discardProposal(STEVE, proposalId);
        assertEquals(FabricMcpService.ProposalActionResult.Outcome.SUCCESS, rejected.getOutcome());
        assertEquals(EditProposal.Status.DISCARDED, service.getProposal(STEVE, proposalId).getStatus());
        assertEquals("minecraft:air", service.getWorldAccess().getBlockId(BlockPos3i.of(5, 70, 5)));
    }

    @Test
    void attachesAllMcpSubcommandsToBrigadierTree() throws Exception {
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
        assertNotNull(mcp.getChild("key").getChild("add").getChild("name").getChild("level"));
        assertNotNull(mcp.getChild("key").getChild("level").getChild("name").getChild("level"));
        assertNotNull(mcp.getChild("key").getChild("remove").getChild("name"));
        assertNotNull(mcp.getChild("undo").getChild("name").getChild("times"));
        assertNotNull(mcp.getChild("approve").getChild("id"));
        assertNotNull(mcp.getChild("apply").getChild("id"));
        assertNotNull(mcp.getChild("reject").getChild("id"));
        assertNotNull(mcp.getChild("trace"));
        assertNotNull(mcp.getChild("trace").getChild("on"));
        assertNotNull(mcp.getChild("trace").getChild("off"));
    }

    @Test
    void traceOptInTogglesRecordingAndReadsLocalEntries() throws Exception {
        FabricMcpService service = service(new FabricMcpGhostBridge());
        assertFalse(service.isTraceEnabled());
        assertEquals(0, service.getTraceEntryCount());

        service.setTraceEnabled(true);
        assertTrue(service.isTraceEnabled());

        JsonObject args = new JsonObject();
        args.add("pos1", pos(0, 64, 0));
        args.add("pos2", pos(1, 64, 1));
        service.getToolServer().callTool("selection.set", args, steves(service, AccessLevel.PROPOSE));
        assertEquals(1, service.getTraceEntryCount());

        service.setTraceEnabled(false);
        service.getToolServer().callTool("selection.get", new JsonObject(), steves(service, AccessLevel.PROPOSE));
        assertEquals(1, service.getTraceEntryCount(), "disabled trace must not append new entries");
    }

    @Test
    void ghostBridgeTracksProposalPreviewLifecycleAndRespectsBlockCap() throws Exception {
        List<String> events = new ArrayList<>();
        FabricMcpGhostBridge spy = new FabricMcpGhostBridge() {
            @Override
            public boolean sendProposalPreview(MinecraftServer server, EditProposal proposal) {
                events.add("preview:" + proposal.getProposalId() + ":" + proposal.getStatus().name());
                return true;
            }

            @Override
            public boolean clearProposalPreview(MinecraftServer server, String playerId) {
                events.add("clear:" + playerId);
                return true;
            }
        };

        FabricMcpService service = service(spy);
        JsonObject args = new JsonObject();
        args.add("min", pos(0, 64, 0));
        args.add("max", pos(2, 64, 0));
        args.addProperty("block", "minecraft:gold_block");

        JsonObject created = service.getToolServer().callTool(
                "edit.propose", args, steves(service, AccessLevel.PROPOSE));
        String propId = created.get("proposalId").getAsString();

        // Conversion to ghost map caps cleanly and preserves coordinates
        EditProposal proposal = service.getProposal(STEVE, propId);
        Map<BlockPos, Integer> fullMap = FabricMcpGhostBridge.toGhostBlockMap(proposal, 16);
        assertEquals(3, fullMap.size());
        assertTrue(fullMap.containsKey(new BlockPos(0, 64, 0)));
        assertTrue(fullMap.containsKey(new BlockPos(2, 64, 0)));
        assertEquals(2, FabricMcpGhostBridge.toGhostBlockMap(proposal, 2).size());

        service.approveProposal(STEVE, propId);
        service.applyProposal(STEVE, propId);

        assertEquals(List.of(
                "preview:" + propId + ":PENDING",
                "preview:" + propId + ":APPROVED",
                "clear:" + STEVE), events);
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
