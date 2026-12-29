package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;

/**
 * Harness cases for outside programs over MCP in the real game: a proposal's ghost, apply and reject, and what each
 * level of a key lets the program do.
 */
public final class McpCases {

    private static final int TEST_PORT = 25589;
    private static final String PROGRAM = "harness";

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
        addLevels(CASES);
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
                    runCommand("ai mcp key remove " + PROGRAM);   // left by a run that stopped halfway
                    runCommand("ai mcp start " + TEST_PORT);
                });
                stepUntil(4, 100, McpCases::isMcpServerListening);
                step(4, () -> {
                    try {
                        token = addKey("propose");
                        if (token == null || token.isBlank()) {
                            errorNote = "no key";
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
                    runCommand("ai mcp key remove " + PROGRAM);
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
            return running && port == TEST_PORT;
        } catch (Exception e) {
            return false;
        }
    }

    /** Lets the test's program in (the key is shown only in chat, so the case asks the service for it). */
    private static String addKey(String level) throws Exception {
        Class<?> aiMod = Class.forName("dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod");
        Object runtime = aiMod.getMethod("getRuntime").invoke(null);
        Object svc = runtime.getClass().getMethod("getMcpService").invoke(runtime);
        Class<?> levels = Class.forName("dev.buildpali.ai.logic.mcp.AccessLevel");
        Object made = svc.getClass().getMethod("addKey", java.util.UUID.class, String.class, String.class, levels)
            .invoke(svc, MC.player.getUuid(), MC.player.getGameProfile().getName(), PROGRAM, levels.getMethod("of", String.class).invoke(null, level));
        return made == null ? null : (String) made.getClass().getField("key").get(made);
    }

    private static JsonObject xyz(BlockPos pos) {
        JsonObject p = new JsonObject();
        p.addProperty("x", pos.getX());
        p.addProperty("y", pos.getY());
        p.addProperty("z", pos.getZ());
        return p;
    }

    private static JsonObject oneBlock(BlockPos pos, String blockId, String desc) {
        JsonObject args = new JsonObject();
        args.add("min", xyz(pos));
        args.add("max", xyz(pos));
        args.addProperty("block", blockId);
        args.addProperty("description", desc);
        return args;
    }

    private static String proposeSingleBlock(BlockPos pos, String blockId, String desc) throws Exception {
        return call("edit.propose", oneBlock(pos, blockId, desc)).getAsJsonObject("result")
            .getAsJsonObject("structuredContent").get("proposalId").getAsString();
    }

    /** The whole JSON-RPC answer to a tool call with the case's key. */
    private static JsonObject call(String tool, JsonObject args) throws Exception {
        JsonObject req = new JsonObject();
        req.addProperty("jsonrpc", "2.0");
        req.addProperty("id", 1);
        req.addProperty("method", "tools/call");
        JsonObject params = new JsonObject();
        params.addProperty("name", tool);
        params.add("arguments", args);
        req.add("params", params);

        HttpURLConnection conn = (HttpURLConnection) URI.create("http://127.0.0.1:" + TEST_PORT + "/mcp")
            .toURL().openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setConnectTimeout(3000);
        conn.setReadTimeout(20_000);   // an edit is answered once it is done
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setRequestProperty("Authorization", "Bearer " + token);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(req.toString().getBytes(StandardCharsets.UTF_8));
        }
        if (conn.getResponseCode() != 200) throw new IllegalStateException("HTTP " + conn.getResponseCode());
        try (InputStream is = conn.getInputStream()) {
            return JsonParser.parseString(new String(is.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        } finally {
            conn.disconnect();
        }
    }

    // ----- what each level lets a program do in the real game -----

    private static final StringBuilder seen = new StringBuilder();
    private static final List<String> problems = new java.util.ArrayList<>();

    private static void check(String label, Object got, Object want) {
        seen.append(' ').append(label).append('=').append(got);
        if (!want.equals(got)) problems.add(label + " is " + got + ", not " + want);
    }

    private static String errorOf(JsonObject answer) {
        return answer.has("error") ? answer.getAsJsonObject("error").getAsJsonObject("data").get("errorCode").getAsString() : "none";
    }

    private static JsonObject setLine(String pattern) {
        JsonObject args = new JsonObject();
        args.addProperty("name", "bp edit set");
        JsonObject given = new JsonObject();
        given.addProperty("pattern", pattern);
        args.add("arguments", given);
        return args;
    }

    private interface Calls {
        void run() throws Exception;
    }

    private static void calls(Calls work) {
        try {
            work.run();
        } catch (Exception e) {
            problems.add("a call threw " + e);
        }
    }

    private static String at(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }

    private static void addLevels(List<Case> CASES) {
        CASES.add(new Case("mcp.levels", 455,
            () -> { },
            () -> {
                BlockPos r = regionMin(455);
                BlockPos lo = r.add(2, 30, 2), mine = r.add(5, 32, 5), beyond = r.add(6, 30, 2), hi = r.add(9, 32, 5);
                String[] was = {"", ""};
                String[] held = {null};
                begin();
                step(2, () -> {
                    problems.clear();
                    seen.setLength(0);
                    was[0] = blockIdAt(lo);
                    was[1] = blockIdAt(beyond);
                    PermissionCases.hook();
                    PermissionCases.ANSWERS.clear();
                    runCommand("ai mcp key remove " + PROGRAM);
                    runCommand("ai mcp start " + TEST_PORT);
                    runCommand("selection pos1 " + at(lo));   // what the owner opens: x 2..5
                    runCommand("selection pos2 " + at(mine));
                });
                stepUntil(4, 100, McpCases::isMcpServerListening);
                step(4, () -> calls(() -> {
                    token = addKey("selection");
                    JsonObject box = new JsonObject();        // the program's own selection reaches further: x 2..9
                    box.add("pos1", xyz(lo));
                    box.add("pos2", xyz(hi));
                    check("select", errorOf(call("selection.set", box)), "none");
                    check("set", errorOf(call("command.run", setLine("gold_block"))), "none");
                    check("inside", blockIdAt(mine), "minecraft:gold_block");
                    check("beyond", blockIdAt(beyond), was[1]);
                    check("owners_selection", onServer(s -> String.valueOf(
                        BuildPaliCoreFabricMod.getPlayerSelection(MC.player.getUuidAsString()).getMax().getX() - r.getX()), "?"), "5");
                    runCommand("ai mcp undo " + PROGRAM);
                }));
                stepUntil(3, 100, () -> was[0].equals(blockIdAt(lo)));
                step(4, () -> calls(() -> {
                    check("owner_undoes", blockIdAt(lo), was[0]);
                    JsonObject answer = call("edit.propose", oneBlock(beyond, "minecraft:diamond_block", "outside"))
                        .getAsJsonObject("result").getAsJsonObject("structuredContent");
                    check("outside_waits", answer.get("status").getAsString(), "PENDING");
                    held[0] = answer.get("proposalId").getAsString();
                    runCommand("ai mcp apply " + held[0]);
                }));
                stepUntil(3, 100, () -> "minecraft:diamond_block".equals(blockIdAt(beyond)));
                step(4, () -> calls(() -> {
                    check("approved_outside", blockIdAt(beyond), "minecraft:diamond_block");
                    check("own_undo_outside", errorOf(call("history.undo", new JsonObject())), "PERMISSION_DENIED");
                    check("still_there", blockIdAt(beyond), "minecraft:diamond_block");
                    runCommand("ai mcp undo " + PROGRAM);
                }));
                stepUntil(3, 100, () -> was[1].equals(blockIdAt(beyond)));
                step(4, () -> calls(() -> {
                    check("owner_undoes_outside", blockIdAt(beyond), was[1]);
                    runCommand("ai mcp key level " + PROGRAM + " look");
                }));
                step(6, () -> calls(() -> {
                    check("look_only", errorOf(call("edit.propose", oneBlock(lo, "stone", "no"))), "PERMISSION_DENIED");
                    check("look_command", errorOf(call("command.run", setLine("stone"))), "PERMISSION_DENIED");
                    check("look_reads", errorOf(call("region.read", oneBlock(lo, "stone", "read"))), "none");
                    runCommand("ai mcp key level " + PROGRAM + " owner");
                }));
                step(6, () -> calls(() -> {
                    check("owner_level", errorOf(call("command.run", setLine("gold_block"))), "none");
                    check("everywhere", blockIdAt(hi), "minecraft:gold_block");
                    check("server_command", call("command.run", serverLine()).toString().contains("may not run")
                        || errorOf(call("command.run", serverLine())).equals("INVALID_PARAMS")
                        || errorOf(call("command.run", serverLine())).equals("UNKNOWN_COMMAND"), true);
                    call("history.undo", new JsonObject());
                    // land the owner may not build on: the program with all the owner's rights may not either
                    PermissionCases.ANSWERS.put("buildpali.bypass.protection", net.fabricmc.fabric.api.util.TriState.FALSE);
                    PermissionCases.allowed("buildpali.bypass.protection", 4);
                    wasOn = BuildPaliCoreFabricMod.getConfig().isLandProtection();
                    BuildPaliCoreFabricMod.getConfig().setLandProtection(true);
                    MC.getServer().submitAndJoin(() -> eu.pb4.common.protection.api.CommonProtection.register(LandProtectionCases.CLAIMS,
                        new LandProtectionCases.Claim(new net.minecraft.util.math.Box(r.getX() + 6, r.getY(), r.getZ(),
                            r.getX() + 32, r.getY() + 40, r.getZ() + 32))));
                    call("command.run", setLine("gold_block"));
                    check("owners_land", blockIdAt(mine), "minecraft:gold_block");
                    check("claimed_land", blockIdAt(beyond), was[1]);
                    call("history.undo", new JsonObject());
                    leaveClaim();
                    // the owner loses the right: so does the program, at the next call
                    PermissionCases.ANSWERS.put("buildpali.edit", net.fabricmc.fabric.api.util.TriState.FALSE);
                    PermissionCases.allowed("buildpali.edit", 2);
                    call("command.run", setLine("emerald_block"));
                    check("right_lost", blockIdAt(lo), was[0]);
                    check("right_lost_propose", errorOf(call("edit.propose", oneBlock(lo, "stone", "no"))), "PERMISSION_DENIED");
                }));
                step(3, McpCases::leaveLevels);
            },
            () -> { },
            MouseCases::run,
            () -> {
                if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("buildpali-ai")) return "SOFT the AI mod is not in this run";
                leaveLevels();
                String steps = MouseCases.seen.toString();
                if (steps.contains("threw")) problems.add("a step threw:" + steps);
                if (!seen.toString().contains("right_lost_propose=")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen;
            }, 0));
    }

    private static JsonObject serverLine() {
        JsonObject args = new JsonObject();
        args.addProperty("name", "bp system reload");
        return args;
    }

    /** The run folder's own setting, once the case has changed it. */
    private static Boolean wasOn;

    private static void leaveClaim() {
        if (wasOn != null) BuildPaliCoreFabricMod.getConfig().setLandProtection(wasOn);
        wasOn = null;
        PermissionCases.ANSWERS.remove("buildpali.bypass.protection");
        PermissionCases.allowed("buildpali.bypass.protection", 4);
        MC.getServer().submitAndJoin(() -> eu.pb4.common.protection.api.CommonProtection.remove(LandProtectionCases.CLAIMS));
    }

    private static void leaveLevels() {
        leaveClaim();
        PermissionCases.ANSWERS.clear();
        PermissionCases.allowed("buildpali.edit", 2);
        runCommand("ai mcp key remove " + PROGRAM);
        runCommand("ai mcp stop");
    }
}
