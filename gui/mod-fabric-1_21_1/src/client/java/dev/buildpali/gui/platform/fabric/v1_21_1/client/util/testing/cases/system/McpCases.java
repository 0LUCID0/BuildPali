package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;

/**
 * End-to-end in-game MCP v1 server harness case:
 * starts {@code /bp ai mcp start}, stages an {@code edit.propose} via authenticated HTTP JSON-RPC,
 * verifies the S2C ghost preview arrives in {@link ClipboardGhostStore#getDragBlocks()}, applies it via
 * {@code /bp ai mcp apply}, verifies world write + ghost clear, stages a second proposal and rejects it,
 * then stops the MCP server and restores the block.
 */
public final class McpCases {

    private static final int TEST_PORT = 25589;

    private static BlockPos targetPos;
    private static BlockState originalState;
    private static String token;
    private static String propApplyId;
    private static String propRejectId;
    private static boolean ghostSeenBeforeApply;
    private static boolean worldUnchangedBeforeApply;
    private static String blockAfterApply;
    private static boolean ghostClearedAfterApply;
    private static boolean ghostSeenBeforeReject;
    private static String blockAfterReject;
    private static boolean ghostClearedAfterReject;
    private static String errorNote;

    private McpCases() {}

    public static void add(List<Case> CASES) {
        CASES.add(new Case("mcp.propose_ghost_apply_and_reject", 245,
            () -> {
                targetPos = null;
                originalState = null;
                token = null;
                propApplyId = null;
                propRejectId = null;
                ghostSeenBeforeApply = false;
                worldUnchangedBeforeApply = false;
                blockAfterApply = null;
                ghostClearedAfterApply = false;
                ghostSeenBeforeReject = false;
                blockAfterReject = null;
                ghostClearedAfterReject = false;
                errorNote = null;
                ClipboardGhostStore.setBlocks(java.util.Map.of(), false);
            },
            () -> {
                begin();
                step(2, () -> {
                    BlockPos base = MC.player != null ? MC.player.getBlockPos() : new BlockPos(0, 64, 0);
                    targetPos = base.add(3, 1, 0);
                    originalState = onServer(s -> s.getOverworld().getBlockState(targetPos), Blocks.AIR.getDefaultState());
                    onServer(s -> {
                        s.getOverworld().setBlockState(targetPos, Blocks.STONE.getDefaultState());
                        return null;
                    }, null);
                    runCommand("ai mcp start " + TEST_PORT);
                });
                stepUntil(4, 100, McpCases::isMcpServerListening);
                step(4, () -> {
                    try {
                        token = readMcpToken();
                        if (token == null || token.isBlank()) {
                            errorNote = "token file missing";
                            return;
                        }
                        propApplyId = proposeSingleBlock(targetPos, "minecraft:gold_block", "harness apply");
                    } catch (Exception e) {
                        errorNote = "propose1: " + e;
                    }
                });
                stepUntil(4, 100, () -> errorNote != null
                    || (targetPos != null && ClipboardGhostStore.getDragBlocks().containsKey(targetPos)));
                step(4, () -> {
                    ghostSeenBeforeApply = targetPos != null && ClipboardGhostStore.getDragBlocks().containsKey(targetPos);
                    String cur = blockIdAt(targetPos);
                    worldUnchangedBeforeApply = "minecraft:stone".equals(cur);
                    if (propApplyId != null) {
                        runCommand("ai mcp apply " + propApplyId);
                    }
                });
                stepUntil(4, 100, () -> errorNote != null
                    || ("minecraft:gold_block".equals(blockIdAt(targetPos)) && ClipboardGhostStore.getDragBlocks().isEmpty()));
                step(4, () -> {
                    blockAfterApply = blockIdAt(targetPos);
                    ghostClearedAfterApply = ClipboardGhostStore.getDragBlocks().isEmpty();
                    if (errorNote == null && token != null) {
                        try {
                            propRejectId = proposeSingleBlock(targetPos, "minecraft:diamond_block", "harness reject");
                        } catch (Exception e) {
                            errorNote = "propose2: " + e;
                        }
                    }
                });
                stepUntil(4, 100, () -> errorNote != null
                    || (targetPos != null && ClipboardGhostStore.getDragBlocks().containsKey(targetPos)));
                step(4, () -> {
                    ghostSeenBeforeReject = targetPos != null && ClipboardGhostStore.getDragBlocks().containsKey(targetPos);
                    if (propRejectId != null) {
                        runCommand("ai mcp reject " + propRejectId);
                    }
                });
                stepUntil(4, 100, () -> errorNote != null || ClipboardGhostStore.getDragBlocks().isEmpty());
                step(2, () -> {
                    blockAfterReject = blockIdAt(targetPos);
                    ghostClearedAfterReject = ClipboardGhostStore.getDragBlocks().isEmpty();
                    runCommand("ai mcp stop");
                    if (targetPos != null && originalState != null) {
                        onServer(s -> {
                            s.getOverworld().setBlockState(targetPos, originalState);
                            return null;
                        }, null);
                    }
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("buildpali-ai")) return "SOFT the AI mod is not in this run";
                boolean ok = errorNote == null
                    && propApplyId != null
                    && ghostSeenBeforeApply
                    && worldUnchangedBeforeApply
                    && "minecraft:gold_block".equals(blockAfterApply)
                    && ghostClearedAfterApply
                    && propRejectId != null
                    && ghostSeenBeforeReject
                    && "minecraft:gold_block".equals(blockAfterReject)
                    && ghostClearedAfterReject;
                return (ok ? "PASS " : "FAIL ") + String.format(Locale.ROOT,
                    "err=%s prop1=%s ghost1=%s preWorld=%s afterApply=%s cleared1=%s prop2=%s ghost2=%s afterReject=%s cleared2=%s",
                    errorNote, propApplyId, ghostSeenBeforeApply, worldUnchangedBeforeApply,
                    blockAfterApply, ghostClearedAfterApply, propRejectId, ghostSeenBeforeReject,
                    blockAfterReject, ghostClearedAfterReject);
            }, 0));
    }

    private static String blockIdAt(BlockPos pos) {
        if (pos == null) return "null";
        return onServer(s -> Registries.BLOCK.getId(s.getOverworld().getBlockState(pos).getBlock()).toString(), "err");
    }

    private static boolean isMcpServerListening() {
        try {
            Class<?> aiMod = Class.forName("dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod");
            Object runtime = aiMod.getMethod("getRuntime").invoke(null);
            if (runtime == null) return false;
            Object svc = runtime.getClass().getMethod("getMcpService").invoke(runtime);
            if (svc == null) return false;
            boolean running = Boolean.TRUE.equals(svc.getClass().getMethod("isRunning").invoke(svc));
            int port = (Integer) svc.getClass().getMethod("getPort").invoke(svc);
            String tok = readMcpToken();
            return running && port == TEST_PORT && tok != null && !tok.isBlank();
        } catch (Exception e) {
            return false;
        }
    }

    private static String readMcpToken() throws Exception {
        Class<?> aiMod = Class.forName("dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod");
        Object runtime = aiMod.getMethod("getRuntime").invoke(null);
        if (runtime == null) return null;
        Object svc = runtime.getClass().getMethod("getMcpService").invoke(runtime);
        if (svc == null) return null;
        Path tokenFile = (Path) svc.getClass().getMethod("getTokenFile").invoke(svc);
        return tokenFile != null && Files.exists(tokenFile)
            ? Files.readString(tokenFile, StandardCharsets.UTF_8).trim()
            : null;
    }

    private static String proposeSingleBlock(BlockPos pos, String blockId, String desc) throws Exception {
        JsonObject req = new JsonObject();
        req.addProperty("jsonrpc", "2.0");
        req.addProperty("id", 1);
        req.addProperty("method", "tools/call");
        JsonObject params = new JsonObject();
        params.addProperty("name", "edit.propose");
        JsonObject args = new JsonObject();
        JsonObject p = new JsonObject();
        p.addProperty("x", pos.getX());
        p.addProperty("y", pos.getY());
        p.addProperty("z", pos.getZ());
        args.add("min", p);
        args.add("max", p);
        args.addProperty("block", blockId);
        args.addProperty("description", desc);
        params.add("arguments", args);
        req.add("params", params);

        HttpURLConnection conn = (HttpURLConnection) URI.create("http://127.0.0.1:" + TEST_PORT + "/mcp")
            .toURL().openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setConnectTimeout(3000);
        conn.setReadTimeout(3000);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        byte[] payload = req.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(payload);
        }
        int code = conn.getResponseCode();
        if (code != 200) {
            throw new IllegalStateException("HTTP " + code);
        }
        try (InputStream is = conn.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[1024];
            int n;
            while ((n = is.read(buf)) >= 0) out.write(buf, 0, n);
            JsonObject resp = JsonParser.parseString(out.toString(StandardCharsets.UTF_8)).getAsJsonObject();
            return resp.getAsJsonObject("result").getAsJsonObject("structuredContent").get("proposalId").getAsString();
        } finally {
            conn.disconnect();
        }
    }
}

