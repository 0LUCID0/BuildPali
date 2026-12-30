package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardHistory;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionWarps;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Capabilities;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.EditorOpLine;
import dev.buildpali.core.logic.history.HistorySummary;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelConnectedHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelLassoHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelMaskFilterHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelTransformHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.network.EditorActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.core.logic.edit.ConnectedSelector;
import dev.buildpali.core.platform.fabric.v1_21_1.command.JobEta;
import dev.buildpali.core.platform.fabric.v1_21_1.command.JobFootprint;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.world.GameRules;

/**
 * Carries out the GUI editor's operation actions (edits, rotations, world rules, schematics, selection points) as /bp work.
 *
 * Parts:
 * - Game-rule registry and validation (ruleKeys, ruleValueOk)
 * - Operation action routing (handleOp, runOp); the /bp lines are EditorOpLine's
 * - World rule, schematic, and selection handlers (handleWorld, handleSchem, setSel)
 * - Editor sync payload senders (sendClipHistory, sendJobs, sendWorldRules, sendHistoryList)
 */
final class EditorOpActionDispatcher {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-actions");

    /**
     * Every game rule the world has (vanilla's and BuildPali's own), by name, read from GameRules once: the world
     * panel shows and sets them all. Setting one runs /gamerule as the player, so it takes the game's own op level
     * (2); a player without it sees the rules and can't change them. The panel used to be held to nine rules.
     */
    private static volatile Map<String, GameRules.Key<?>> ruleKeys;
    /** The names of the number rules among them (the rest are on/off). */
    private static volatile Set<String> numberRules;

    private static Map<String, GameRules.Key<?>> ruleKeys() {
        Map<String, GameRules.Key<?>> keys = ruleKeys;
        if (keys != null) return keys;
        Map<String, GameRules.Key<?>> found = new TreeMap<>();
        Set<String> numbers = new HashSet<>();
        GameRules.accept(new GameRules.Visitor() {
            @Override
            public void visitBoolean(GameRules.Key<GameRules.BooleanRule> key,
                                     GameRules.Type<GameRules.BooleanRule> type) {
                found.put(key.getName(), key);
            }

            @Override
            public void visitInt(GameRules.Key<GameRules.IntRule> key,
                                 GameRules.Type<GameRules.IntRule> type) {
                found.put(key.getName(), key);
                numbers.add(key.getName());
            }
        });
        numberRules = Set.copyOf(numbers);
        return ruleKeys = Collections.unmodifiableMap(found);
    }

    /** A value the panel may set {@code rule} to: true/false for an on/off rule, a count for a number rule. */
    static boolean ruleValueOk(String rule, boolean number, String v) {
        if (!number) return v.equals("true") || v.equals("false");
        if (!v.matches("\\d{1,9}")) return false;
        return !"randomTickSpeed".equals(rule) || Integer.parseInt(v) <= 9999;   // more stalls the server
    }

    private EditorOpActionDispatcher() {}

    static void handleOp(ServerPlayerEntity player, EditorActionPayload p) {
        String action = p.action() == null ? "" : p.action();
        if ("bp_command".equals(action)) {
            String cmd = ((p.block() == null ? "" : p.block()) + (p.mask() == null ? "" : p.mask())).trim();
            if (cmd.isEmpty() || cmd.indexOf('\n') >= 0 || cmd.indexOf('\r') >= 0) return;
            var srv = player.getServer();
            if (srv != null) srv.getCommandManager().executeWithPrefix(player.getCommandSource(), "/bp " + cmd);
            return;
        }
        if ("teleport".equals(action)) {
            String[] n = (p.block() == null ? "" : p.block()).split(",");
            if (n.length != 5) return;
            try {
                double x = Double.parseDouble(n[0]), y = Double.parseDouble(n[1]), z = Double.parseDouble(n[2]);
                float yaw = Float.parseFloat(n[3]), pitch = Float.parseFloat(n[4]);
                if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                        || !Float.isFinite(yaw) || !Float.isFinite(pitch)) return;
                var srv = player.getServer();
                if (srv != null) srv.getCommandManager().executeWithPrefix(player.getCommandSource(),
                    String.format(Locale.ROOT, "/tp @s %.3f %.3f %.3f %.2f %.2f", x, y, z, yaw, pitch));
            } catch (NumberFormatException ignored) { }
            return;
        }
        if ("text".equals(action) && EditorBrushActionDispatcher.throttled(player)) return;
        // what is done here rather than as a /bp line must be in directOpNode; anything else is a line, which the
        // command tree checks (EditorOpLine), or nothing
        String node = directOpNode(action);
        if (node == null) {
            runOp(player, action, p);
            return;
        }
        if (!node.isEmpty() && !PermissionService.mayUse(player, node)) return;
        // these read the world where the packet says, now: only where it is loaded, so that no packet makes land
        if (READS_CENTER.contains(action) && (p.center() == null || !player.getServerWorld().isChunkLoaded(p.center()))) return;

        // only these three: the others (entity_xform, entity_dup, ...) name one entity and are handled further down
        if ("entity_count".equals(action) || "entity_remove".equals(action) || "entity_summon".equals(action)) {
            EditorEntityActionHandler.handleEntity(player, action, p);
            return;
        }
        if ("cliphist_list".equals(action)) {
            SessionEditRunner.inOrder(player, () -> {
                sendClipHistory(player);
                return null;
            });
            return;
        }
        if ("job_list".equals(action)) {
            sendJobs(player);
            return;
        }
        if ("history_list".equals(action)) {
            SessionEditRunner.inOrder(player, () -> {
                sendHistoryList(player);
                return null;
            });
            return;
        }
        if ("cap_reach".equals(action)) {
            Capabilities.setInfiniteReach(player, p.amount() == 1);
            return;
        }
        if ("cap_speed".equals(action)) {
            float mult = Math.clamp(p.amount() / 100f, 0.1f, 16.0f);
            player.getAbilities().setFlySpeed(0.05f * mult);
            player.getAbilities().setWalkSpeed(0.1f);
            player.sendAbilitiesUpdate();
            return;
        }
        if ("cap_flag".equals(action)) {
            Capabilities.setFlag(player, p.brushType(), p.amount() == 1);
            return;
        }
        if ("cap_replace".equals(action) || "cap_tinker".equals(action) || "cap_angel".equals(action)
                || "cap_force".equals(action)) {
            if (p.center() == null) return;
            if (!"cap_angel".equals(action) && !player.canInteractWithBlockAt(p.center(), 1.0)) return;
            switch (action) {
                case "cap_replace" -> Capabilities.replaceAt(player, p.center(), Direction.byName(p.brushType()));
                case "cap_tinker" -> Capabilities.tinker(player, p.center(), "sneak".equals(p.brushType()));
                case "cap_force" -> Capabilities.forceAt(player, p.center(), Direction.byName(p.brushType()));
                default -> Capabilities.angelAt(player, p.center());
            }
            return;
        }
        if ("display_spawn".equals(action)) {
            if (p.center() != null) inTurn(player, () -> DisplayEdits.spawn(player, p.center(), p.brushType(), p.block(),
                Math.clamp(p.radius(), 5, 1600) / 100f, p.amount(), p.mask()));
            return;
        }
        if ("display_edit".equals(action) || "display_delete".equals(action)
                || "entity_xform".equals(action) || "entity_dup".equals(action) || "entity_del".equals(action)
                || "entity_pose".equals(action) || "display_adv".equals(action)) {
            UUID id;
            try {
                id = UUID.fromString(p.mask() == null ? "" : p.mask().trim());
            } catch (IllegalArgumentException e) {
                return;
            }
            inTurn(player, () -> {
                switch (action) {
                    case "display_delete", "entity_del" -> DisplayEdits.delete(player, id, p.block());
                    case "display_edit" -> DisplayEdits.edit(player, id, p.block(), Math.clamp(p.radius(), 5, 1600) / 100f, p.amount());
                    case "entity_xform" -> DisplayEdits.transform(player, id, p.block());
                    case "entity_dup" -> DisplayEdits.duplicate(player, id, p.block());
                    case "entity_pose" -> DisplayEdits.applyArmorStandPose(player, id, p.block());
                    case "display_adv" -> DisplayEdits.editDisplayAdvanced(player, id, p.brushType(), p.block());
                    default -> { }
                }
            });
            return;
        }
        if ("palette_count".equals(action)) {
            SelectionWarps.paletteCount(player);
            return;
        }
        if ("sel_paint".equals(action)) {
            if (p.center() != null) {
                BlockPos3i at = BlockPos3i.of(p.center().getX(), p.center().getY(), p.center().getZ());
                String mode = p.brushType() == null ? "" : p.brushType();
                if (mode.equals("union") || mode.equals("subtract") || mode.equals("new") || mode.equals("intersect")) {
                    // the freehand tool's mode: each dab's sphere of blocks joins / leaves the selection; a stroke's
                    // first dab in "new" starts it over
                    List<BlockPos3i> dab = SelMaskFilterHandler.sphereBlocks(player, at, p.radius());
                    // intersect: the stroke is gathered as a new set (the selection before kept), and combined with it
                    // once, when the stroke ends (sel_combine) - each dab intersected the last and left almost nothing
                    String dabMode = mode;
                    if (mode.equals("intersect")) {
                        if (p.amount() == 1) dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionCombine.keepBase(player);
                        dabMode = p.amount() == 1 ? "new" : "union";
                    } else if (p.amount() != 1 && mode.equals("new")) {
                        dabMode = "union";
                    }
                    SelMaskFilterHandler.combineSelection(player, dab, dabMode, p.amount() == 1);
                } else {
                    SelTransformHandler.paintSelection(player, at, p.radius(), p.amount() == 1);
                }
            }
            return;
        }
        if ("sel_set".equals(action)) {   // the lasso: runs of blocks; amount 1 on the first packet of a set
            if (p.center() != null) {
                SelMaskFilterHandler.selectionFromRuns(player, BlockPos3i.of(p.center().getX(), p.center().getY(), p.center().getZ()),
                    (p.block() == null ? "" : p.block()) + (p.mask() == null ? "" : p.mask()), p.brushType(), p.amount() == 1);
            }
            return;
        }
        if ("sel_filter".equals(action)) {
            SelTransformHandler.filterSelection(player, p.block(), 500_000);
            return;
        }
        if ("lasso".equals(action)) {
            String pts = (p.block() == null ? "" : p.block()) + (p.mask() == null ? "" : p.mask());
            SelLassoHandler.lassoFromEditor(player, pts, p.amount(), p.radius());
            return;
        }
        if ("sel_base".equals(action)) {   // a box select in add/subtract/intersect began: keep the selection there is
            dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionCombine.keepBase(player);
            return;
        }
        if ("sel_combine".equals(action)) {   // ...and it ended: the new selection with the kept one
            dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionCombine.combine(player, p.brushType());
            return;
        }
        if ("magic_select".equals(action)) {
            if (p.center() == null) return;
            int max = p.amount() > 0 ? Math.min(p.amount(), 500_000) : 50_000;
            BlockPos3i at = BlockPos3i.of(p.center().getX(), p.center().getY(), p.center().getZ());
            // the editor's options in brushType: "any" (every non-air block joined, not only the clicked kind), "connect=corner"
            // (joined at an edge or corner too), and the mode "union" / "subtract" (else a new selection)
            String o = p.brushType() == null ? "" : p.brushType();
            if (o.isEmpty() || "sphere".equals(o)) {
                var plain = new ConnectedSelector.Options();
                plain.maxBlocks = max;
                SelTransformHandler.connectedSelectAt(player, at, plain);
            } else {
                // the options as words (ConnectedSelector.parse, the one reader the editor's preview uses too)
                var opts = SelConnectedHandler.readFrom(player.getServerWorld(),
                    ConnectedSelector.parse(o, new ConnectedSelector.Options()));
                opts.maxBlocks = max;
                var r = ConnectedSelector.select(at, opts);
                if (r.positions.isEmpty()) return;
                java.util.Set<String> words = new java.util.HashSet<>(java.util.Arrays.asList(o.split("\\|")));
                SelMaskFilterHandler.combineSelection(player, r.positions,
                    words.contains("intersect") ? "intersect" : words.contains("union") ? "union" : words.contains("subtract") ? "subtract" : "new", true);
                if (r.limitHit) player.sendMessage(BuildPaliCoreFabricMod.msg("msg.magic_select.limit", "max", max), true);
            }
        }
    }

    static void handleWorld(ServerPlayerEntity player, String what, String value) {
        if ("rules".equals(what)) {
            sendWorldRules(player);
            return;
        }
        String v = value == null ? "" : value.trim();
        String cmd = switch (what) {
            // the world's whole time, days included (the time dial winds through them; the day sets the moon's phase)
            case "time" -> v.matches("\\d{1,9}") ? "time set " + Integer.parseInt(v) : null;
            case "weather" -> (v.equals("clear") || v.equals("rain") || v.equals("thunder")) ? "weather " + v : null;
            case "rule" -> {
                int eq = v.indexOf('=');
                String name = eq > 0 ? v.substring(0, eq) : "", val = eq > 0 ? v.substring(eq + 1) : "";
                boolean known = ruleKeys().containsKey(name);
                yield known && ruleValueOk(name, numberRules.contains(name), val) ? "gamerule " + name + " " + val : null;
            }
            default -> null;
        };
        if (cmd == null) return;
        var server = player.getServer();
        if (server != null) server.getCommandManager().executeWithPrefix(player.getCommandSource(), "/" + cmd);
        if ("rule".equals(what)) sendWorldRules(player);
    }

    static void handleSchem(ServerPlayerEntity player, String action, EditorActionPayload p) {
        EditorSchemActionHandler.handleSchem(player, action, p);
    }

    static void setSel(ServerPlayerEntity player, EditorActionPayload p, int which) {
        BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
        BlockPos3i pos = BlockPos3i.of(c.getX(), c.getY(), c.getZ());
        if (which == 1) {
            BuildPaliCoreFabricMod.setPlayerPos1(player.getUuidAsString(), pos);
        } else {
            BuildPaliCoreFabricMod.setPlayerPos2(player.getUuidAsString(), pos);
        }
    }

    private static void sendClipHistory(ServerPlayerEntity player) {
        String id = player.getUuidAsString();
        var slots = ClipboardHistory.list(id);
        var times = ClipboardHistory.times(id);
        java.time.format.DateTimeFormatter hms = java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss");
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++) {
            var cb = slots.get(i);
            var b = cb.getBounds();
            int w = b == null ? 0 : b.getMax().getX() - b.getMin().getX() + 1;
            int h = b == null ? 0 : b.getMax().getY() - b.getMin().getY() + 1;
            int d = b == null ? 0 : b.getMax().getZ() - b.getMin().getZ() + 1;
            String when = i < times.size() ? java.time.LocalTime.ofInstant(java.time.Instant.ofEpochMilli(times.get(i)),
                java.time.ZoneId.systemDefault()).format(hms) : "";
            rows.add(when + "\t" + w + "\t" + h + "\t" + d + "\t" + cb.getBlockCount());
        }
        try {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                new SelectionCustomPayloads.ClipHistoryPayload(rows, ClipboardHistory.cursor(id)));
        } catch (Exception e) {
            LOGGER.warn("clipboard history send failed", e);
        }
    }

    private static void sendJobs(ServerPlayerEntity player) {
        var queue = PlayerWorkQueue.getOrCreate(player.getUuidAsString());
        List<String> rows = new ArrayList<>();
        var plan = JobEta.forPlayer(player.getUuidAsString());
        boolean first = true;
        for (var j : queue.jobs()) {
            double seconds = Math.max(0.001, j.elapsedMs() / 1000.0);
            String name = j.name() == null ? "" : j.name().replace('\t', ' ');
            if (name.length() > 160) name = name.substring(0, 160);
            long left = first && !j.paused() ? plan.runningLeftMs() : -1;
            first = false;
            rows.add(j.number() + "\t" + name + "\t" + (int) Math.round(j.progress()) + "\t" + j.completed()
                + "\t" + j.total() + "\t" + j.paused() + "\t" + Math.round(j.completed() / seconds) + "\t" + left);
        }
        List<String> queued = new ArrayList<>();
        for (var q : plan.queued()) {
            String label = q.label() == null ? "" : q.label().replace('\t', ' ');
            if (label.length() > 160) label = label.substring(0, 160);
            queued.add(label + "\t" + q.startsInMs() + "\t" + q.finishesInMs());
        }
        var server = player.getServer();
        int mspt = server == null ? 0 : Math.round(server.getAverageTickTime() * 100f);
        try {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                new SelectionCustomPayloads.JobsPayload(rows, queue.getQueuedCount(), mspt, queued));
        } catch (Exception e) {
            LOGGER.warn("job list send failed", e);
        }
    }

    private static void sendWorldRules(ServerPlayerEntity player) {
        var server = player.getServer();
        if (server == null) return;
        var rules = server.getGameRules();
        List<String> out = new ArrayList<>();
        for (var e : ruleKeys().entrySet()) {
            try {
                out.add(e.getKey() + "=" + rules.get(e.getValue()).serialize());
            } catch (RuntimeException ignored) { }
        }
        try {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                new SelectionCustomPayloads.WorldRulesPayload(out));
        } catch (Exception e) {
            LOGGER.warn("world rules send failed", e);
        }
    }

    private static void sendHistoryList(ServerPlayerEntity player) {
        var history = CommandServices.getHistoryService();
        if (history == null) return;
        String id = player.getUuidAsString();
        List<ChangeSet> undo = history.undoList(id, 60);
        List<ChangeSet> redo = history.redoList(id, 60);
        java.time.format.DateTimeFormatter hms = java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss");
        List<String> rows = new ArrayList<>();
        for (var list : List.of(undo, redo)) {
            for (var cs : list) {
                String when = java.time.LocalTime.ofInstant(java.time.Instant.ofEpochMilli(cs.getTimestampMillis()),
                    java.time.ZoneId.systemDefault()).format(hms);
                String what = HistorySummary.describe(cs);
                rows.add(when + "\t" + (what.length() > 200 ? what.substring(0, 200) : what));
            }
        }
        try {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                new SelectionCustomPayloads.HistoryListPayload(rows, undo.size()));
        } catch (Exception e) {
            LOGGER.warn("history list send failed", e);
        }
    }

    private static final Set<String> READS_CENTER = Set.of("magic_select", "sel_paint",
        "cap_replace", "cap_angel", "cap_tinker", "cap_force");

    /** The node an operation done here takes: "" for one that only shows the player their own; null for one not done here. */
    static String directOpNode(String op) {
        return switch (op) {
            case "palette_count", "display_spawn", "display_edit", "display_delete",
                 "entity_xform", "entity_dup", "entity_del", "entity_pose", "display_adv",
                 "cap_reach", "cap_speed", "cap_replace", "cap_angel", "cap_tinker", "cap_force", "cap_flag",
                 "entity_count", "entity_remove", "entity_summon" -> "buildpali.edit";
            case "magic_select", "lasso", "sel_filter", "sel_paint", "sel_set", "sel_base", "sel_combine" ->
                "buildpali.selection";
            case "job_list" -> "";
            case "history_list" -> "buildpali.history";
            case "cliphist_list" -> "buildpali.clipboard";
            default -> null;
        };
    }

    private static void runOp(ServerPlayerEntity player, String op, EditorActionPayload p) {
        BlockPos c = p.center();
        String cmd = EditorOpLine.of(op, p.block(), p.brushType(), p.mask(), p.amount(),
            "clentaminate".equals(op) ? Math.min(p.radius(), EditLimits.brushRadius()) : p.radius(),
            c == null ? null : BlockPos3i.of(c.getX(), c.getY(), c.getZ()));
        if (cmd == null) return;
        var server = player.getServer();
        if (server == null) return;
        Runnable run = () -> server.getCommandManager().executeWithPrefix(player.getCommandSource(), "/bp " + cmd);
        // "drag" in the mask slot (these ops have no mask): one step of a viewport drag, so no chat line per step
        if ("drag".equals(p.mask()) && ("expand".equals(op) || "contract".equals(op) || "sel_shift".equals(op))) {
            dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelTransformHandler.runQuietly(run);
        } else {
            run.run();
        }
    }

    /** An entity edit takes its place behind the player's earlier edits: an undo still waiting would take it back instead. */
    private static void inTurn(ServerPlayerEntity player, Runnable edit) {
        PlayerWorkQueue.getOrCreate(player.getUuidAsString()).runInTurn(player.getServer(), JobFootprint.NO_BLOCKS, "entity", () -> {
            edit.run();
            return 1;
        });
    }
}
