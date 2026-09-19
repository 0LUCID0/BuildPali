package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushManager;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.logic.brush.ErosionBrush;
import dev.buildpali.core.logic.brush.FlattenBrush;
import dev.buildpali.core.logic.brush.PaintBrush;
import dev.buildpali.core.logic.brush.ScatterBrush;
import dev.buildpali.core.logic.brush.SplatterBrush;
import dev.buildpali.core.logic.brush.FillBrush;
import dev.buildpali.core.logic.brush.CylinderBrush;
import dev.buildpali.core.logic.brush.SnowBrush;
import dev.buildpali.core.logic.brush.GravityBrush;
import dev.buildpali.core.logic.brush.NoiseBrush;
import dev.buildpali.core.logic.brush.LayerBrush;
import dev.buildpali.core.logic.brush.PatternSphereBrush;
import dev.buildpali.core.logic.brush.RaiseBrush;
import dev.buildpali.core.logic.brush.SmoothBrush;
import dev.buildpali.core.logic.brush.SphereBrush;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.shape.CylinderShape;
import dev.buildpali.core.logic.shape.DomeShape;
import dev.buildpali.core.logic.shape.EllipsoidShape;
import dev.buildpali.core.logic.shape.PyramidShape;
import dev.buildpali.core.logic.shape.SphereShape;
import dev.buildpali.core.logic.shape.TorusShape;
import dev.buildpali.core.logic.shape.CuboidShape;
import dev.buildpali.core.logic.shape.CircleShape;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushApplyExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBiomeGhostHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.network.EditorActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.core.logic.brush.BlendBrush;
import dev.buildpali.core.logic.brush.CatenaryBrush;
import dev.buildpali.core.logic.brush.DeformBrush;
import dev.buildpali.core.logic.brush.DrawBrush;
import dev.buildpali.core.logic.brush.FluidBrush;
import dev.buildpali.core.logic.brush.HeightmapBrush;
import dev.buildpali.core.logic.brush.ImageBrush;
import dev.buildpali.core.logic.brush.MeltBrush;
import dev.buildpali.core.logic.brush.MorphBrush;
import dev.buildpali.core.logic.brush.RecursiveBrush;
import dev.buildpali.core.logic.brush.RoughenBrush;
import dev.buildpali.core.logic.brush.ScriptBrush;
import dev.buildpali.core.logic.brush.ShatterBrush;
import dev.buildpali.core.logic.brush.SnowSmoothBrush;
import dev.buildpali.core.logic.brush.StencilBrush;
import dev.buildpali.core.logic.brush.SurfaceBrush;
import dev.buildpali.core.logic.brush.SurfaceSplineBrush;
import dev.buildpali.core.logic.brush.WeldBrush;
import dev.buildpali.core.logic.history.HistorySummary;
import dev.buildpali.core.logic.shape.BlockText;
import dev.buildpali.core.logic.shape.ConeShape;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.SchematicManagerState;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.CurveCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.FeatureBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.PullBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelLassoHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SelTransformHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.StructureBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SweepBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.io.BlueprintThumbnail;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import net.minecraft.text.Text;
import net.minecraft.util.math.Direction;

/**
 * Server-side handler for {@link EditorActionPayload} — the editor GUI's
 * interactive tools (AXIOM-style). Nothing here goes through the {@code /bp}
 * command parser; edits run against the engine directly and are recorded to
 * history (non-destructive).
 */
public final class ServerEditorActionHandler {

    private static final Logger LOGGER = Logger.getLogger(ServerEditorActionHandler.class.getName());
    private static final long MIN_INTERVAL_MS = 40L;
    /** Shape ids the editor can stamp; also gates the "h" hollow prefix. */
    private static final java.util.Set<String> SHAPE_KEYS = java.util.Set.of(
        "sphere", "dome", "cylinder", "cone", "pyramid", "ellipsoid", "torus", "cuboid", "circle");
    private static final Map<UUID, Long> LAST_MS = new ConcurrentHashMap<>();

    private ServerEditorActionHandler() {}

    /** Rules the world panel may change, and the values each accepts. */
    private static final java.util.Map<String, java.util.function.Predicate<String>> WORLD_RULES = java.util.Map.of(
        "doDaylightCycle", v -> v.equals("true") || v.equals("false"),
        "doWeatherCycle", v -> v.equals("true") || v.equals("false"),
        "doFireTick", v -> v.equals("true") || v.equals("false"),
        "doMobSpawning", v -> v.equals("true") || v.equals("false"),
        "randomTickSpeed", v -> v.matches("\\d{1,4}"),
        "doTileDrops", v -> v.equals("true") || v.equals("false"),
        "buildpaliDoBlockGravity", v -> v.equals("true") || v.equals("false"),
        "buildpaliDoTrampleFarmland", v -> v.equals("true") || v.equals("false"),
        "buildpaliPlayerInvulnerability", v -> v.equals("true") || v.equals("false"));

    /**
     * The world panel's buttons, as the vanilla commands run by the player (their permission
     * applies). Values come from the client, so only known forms get through: a tick count,
     * one of three weathers, an allowed rule with a value of its kind.
     */
    private static void handleWorld(ServerPlayerEntity player, String what, String value) {
        if ("rules".equals(what)) {
            sendWorldRules(player);
            return;
        }
        String v = value == null ? "" : value.trim();
        String cmd = switch (what) {
            case "time" -> v.matches("\\d{1,5}") ? "time set " + (Integer.parseInt(v) % 24000) : null;
            case "weather" -> (v.equals("clear") || v.equals("rain") || v.equals("thunder")) ? "weather " + v : null;
            case "rule" -> {
                int eq = v.indexOf('=');
                String name = eq > 0 ? v.substring(0, eq) : "", val = eq > 0 ? v.substring(eq + 1) : "";
                var ok = WORLD_RULES.get(name);
                yield ok != null && ok.test(val) ? "gamerule " + name + " " + val : null;
            }
            default -> null;
        };
        if (cmd == null) return;
        var server = player.getServer();
        if (server != null) server.getCommandManager().executeWithPrefix(player.getCommandSource(), "/" + cmd);
        // the levers show what the world has now, a refused change included
        if ("rule".equals(what)) sendWorldRules(player);
    }

    /** What the entity panel's filter takes (never a player): all | monsters | animals | items | displays. */
    private static boolean entityMatches(net.minecraft.entity.Entity e, String filter) {
        if (e instanceof net.minecraft.entity.player.PlayerEntity) return false;
        net.minecraft.entity.SpawnGroup group = e.getType().getSpawnGroup();
        return switch (filter) {
            case "monsters" -> group == net.minecraft.entity.SpawnGroup.MONSTER;
            case "animals" -> group == net.minecraft.entity.SpawnGroup.CREATURE
                || group == net.minecraft.entity.SpawnGroup.AMBIENT || group == net.minecraft.entity.SpawnGroup.AXOLOTLS
                || group == net.minecraft.entity.SpawnGroup.WATER_CREATURE || group == net.minecraft.entity.SpawnGroup.WATER_AMBIENT
                || group == net.minecraft.entity.SpawnGroup.UNDERGROUND_WATER_CREATURE;
            case "items" -> e instanceof net.minecraft.entity.ItemEntity;
            case "displays" -> e instanceof net.minecraft.entity.decoration.DisplayEntity;
            default -> true;
        };
    }

    /**
     * The entity panel. entity_count / entity_remove: the entities its filter (brushType) takes
     * within amount blocks of center (the aimed block), or in the selection when block is "sel";
     * removing takes them away without drops, as WorldEdit's butcher does. entity_summon: the
     * vanilla /summon of type brushType at center with block as its NBT, run by the player, so
     * their permission and vanilla's checks apply.
     */
    private static void handleEntity(ServerPlayerEntity player, String action, EditorActionPayload p) {
        var server = player.getServer();
        if (server == null) return;
        String kind = p.brushType() == null || p.brushType().isBlank() ? "all" : p.brushType().trim();
        BlockPos center = p.center() != null && !p.center().equals(BlockPos.ORIGIN) ? p.center() : player.getBlockPos();
        if ("entity_summon".equals(action)) {
            net.minecraft.util.Identifier typeId = net.minecraft.util.Identifier.tryParse(kind);
            if (typeId == null || !net.minecraft.registry.Registries.ENTITY_TYPE.containsId(typeId)
                    || !net.minecraft.registry.Registries.ENTITY_TYPE.get(typeId).isSummonable()) return;
            String nbt = p.block() == null ? "" : p.block().trim();
            if (!nbt.isEmpty()) {
                try {
                    net.minecraft.nbt.StringNbtReader.parse(nbt);
                } catch (Exception e) {
                    player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())), false);
                    return;
                }
            }
            server.getCommandManager().executeWithPrefix(player.getCommandSource(), String.format(java.util.Locale.ROOT,
                "/summon %s %d %d %d%s", typeId, center.getX(), center.getY(), center.getZ(), nbt.isEmpty() ? "" : " " + nbt));
            return;
        }
        if (!java.util.Set.of("all", "monsters", "animals", "items", "displays").contains(kind)) return;
        net.minecraft.util.math.Box box;
        java.util.function.Predicate<net.minecraft.entity.Entity> inside;
        boolean inSelection = "sel".equals(p.block());
        int radius = Math.max(1, Math.min(256, p.amount()));
        if (inSelection) {
            SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
            if (sel == null || !sel.isComplete()) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_selection"), false);
                return;
            }
            BlockPos3i mn = sel.getMin(), mx = sel.getMax();
            box = new net.minecraft.util.math.Box(mn.getX(), mn.getY(), mn.getZ(), mx.getX() + 1, mx.getY() + 1, mx.getZ() + 1);
            inside = e -> true;
        } else {
            net.minecraft.util.math.Vec3d c = net.minecraft.util.math.Vec3d.ofCenter(center);
            box = new net.minecraft.util.math.Box(center).expand(radius);
            inside = e -> e.squaredDistanceTo(c) <= (double) radius * radius;
        }
        java.util.List<net.minecraft.entity.Entity> found = ((ServerWorld) player.getWorld())
            .getOtherEntities(null, box, e -> inside.test(e) && entityMatches(e, kind));
        String filterName = BuildPaliCoreFabricMod.getLocalizedString("msg.entity.filter." + kind);
        String where = inSelection ? BuildPaliCoreFabricMod.getLocalizedString("msg.entity.where.sel")
            : BuildPaliCoreFabricMod.getLocalizedString("msg.entity.where.radius", "radius", String.valueOf(radius));
        if ("entity_remove".equals(action)) {
            for (var e : found) e.discard();
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.entity.removed", "count", String.valueOf(found.size()),
                "filter", filterName, "where", where), false);
            return;
        }
        // count: the total, then the kinds, most first
        java.util.Map<net.minecraft.entity.EntityType<?>, Integer> byType = new java.util.HashMap<>();
        for (var e : found) byType.merge(e.getType(), 1, Integer::sum);
        net.minecraft.text.MutableText out = BuildPaliCoreFabricMod.msg("msg.entity.count", "count", String.valueOf(found.size()),
            "filter", filterName, "where", where);
        byType.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(10).forEach(en -> out
            .append(Text.literal("\n §7" + en.getValue() + " × "))
            .append(Text.translatable(en.getKey().getTranslationKey()).formatted(net.minecraft.util.Formatting.WHITE)));
        player.sendMessage(out, false);
    }

    /** The clipboard history modal's rows (oldest first) and the slot that is the clipboard now. */
    private static void sendClipHistory(ServerPlayerEntity player) {
        String id = player.getUuidAsString();
        var slots = ClipboardHistory.list(id);
        var times = ClipboardHistory.times(id);
        java.time.format.DateTimeFormatter hms = java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss");
        java.util.List<String> rows = new java.util.ArrayList<>();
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
            LOGGER.log(Level.WARNING, "clipboard history send failed", e);
        }
    }

    /** The job monitor's rows and the server's tick time. */
    private static void sendJobs(ServerPlayerEntity player) {
        var queue = dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.getOrCreate(player.getUuidAsString());
        java.util.List<String> rows = new java.util.ArrayList<>();
        for (var j : queue.jobs()) {
            double seconds = Math.max(0.001, j.elapsedMs() / 1000.0);
            String name = j.name() == null ? "" : j.name().replace('\t', ' ');
            if (name.length() > 160) name = name.substring(0, 160);
            rows.add(j.number() + "\t" + name + "\t" + (int) Math.round(j.progress()) + "\t" + j.completed()
                + "\t" + j.total() + "\t" + j.paused() + "\t" + Math.round(j.completed() / seconds));
        }
        var server = player.getServer();
        int mspt = server == null ? 0 : Math.round(server.getAverageTickTime() * 100f);
        try {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                new SelectionCustomPayloads.JobsPayload(rows, queue.getQueuedCount(), mspt));
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "job list send failed", e);
        }
    }

    /** The world panel's rules as "name=value" (a rule this server lacks is left out). */
    private static void sendWorldRules(ServerPlayerEntity player) {
        var server = player.getServer();
        if (server == null) return;
        var rules = server.getGameRules();
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String name : new java.util.TreeSet<>(WORLD_RULES.keySet())) {
            try {
                String v = "randomTickSpeed".equals(name)
                    ? String.valueOf(rules.getInt(new net.minecraft.world.GameRules.Key<>(name, net.minecraft.world.GameRules.Category.UPDATES)))
                    : String.valueOf(rules.getBoolean(new net.minecraft.world.GameRules.Key<>(name, net.minecraft.world.GameRules.Category.MISC)));
                out.add(name + "=" + v);
            } catch (RuntimeException ignored) { }
        }
        try {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                new SelectionCustomPayloads.WorldRulesPayload(out));
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "world rules send failed", e);
        }
    }

    public static void handle(ServerPlayerEntity player, EditorActionPayload p) {
        if (player == null || p == null) return;
        try {
            String action = p.action() == null ? "" : p.action();

            // Whole-selection / clipboard operations: the GUI sends a semantic
            // packet (never a chat command); we run the matching /bp handler as
            // the player. The command's own permission node gates it.
            if ("op".equals(p.tool())) {
                // Ops that call an engine directly need the node of the command they stand in
                // for; the rest run a command, whose own node gates it.
                String node = directOpNode(action);
                if (node != null && !PermissionService.hasPermission(player.getCommandSource(), node, 2)) return;
                // In-place selection transforms driven by the rotate / extrude / flip gizmos.
                if ("rotate_sel".equals(action)) {
                    ClipboardEngine.rotateSelectionInPlace(player, p.amount());
                    return;
                }
                if ("extrude_sel".equals(action)) {
                    String dir = p.brushType() == null || p.brushType().isEmpty() ? "up" : p.brushType();
                    ClipboardEngine.extrude(player, dir, p.amount());
                    return;
                }
                if ("flip_sel".equals(action)) {
                    String axis = p.brushType() == null || p.brushType().isEmpty() ? "x" : p.brushType();
                    ClipboardEngine.flipSelectionInPlace(player, axis);
                    return;
                }
                // Paste at an explicit world position rather than at the player.
                // The blueprint browser and the viewport both need to drop a
                // clipboard where the cursor is, not where the player stands.
                if ("paste_at".equals(action)) {
                    BlockPos t = p.center() != null ? p.center() : BlockPos.ORIGIN;
                    ClipboardEngine.paste(player, BlockPos3i.of(t.getX(), t.getY(), t.getZ()), false);
                    return;
                }
                // A /bp command from the GUI, run as the player (the GUI never types in chat)
                if ("bp_command".equals(action)) {
                    String cmd = ((p.block() == null ? "" : p.block()) + (p.mask() == null ? "" : p.mask())).trim();
                    if (cmd.isEmpty() || cmd.indexOf('\n') >= 0 || cmd.indexOf('\r') >= 0) return;
                    var srv = player.getServer();
                    if (srv != null) srv.getCommandManager().executeWithPrefix(player.getCommandSource(), "/bp " + cmd);
                    return;
                }
                // Teleport (free camera 'T', saved views): the vanilla /tp as the player, so its
                // permission applies; only five plain numbers get through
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
                            String.format(java.util.Locale.ROOT, "/tp @s %.3f %.3f %.3f %.2f %.2f", x, y, z, yaw, pitch));
                    } catch (NumberFormatException ignored) { }
                    return;
                }
                // Entity panel: count, remove, summon
                if (action.startsWith("entity_")) {
                    handleEntity(player, action, p);
                    return;
                }
                // Clipboard history: after the queued edits, so a copy just issued is in it
                if ("cliphist_list".equals(action)) {
                    SessionEditRunner.inOrder(player, () -> {
                        sendClipHistory(player);
                        return null;
                    });
                    return;
                }
                // Job monitor: the player's jobs now (not after them: the list is about them)
                if ("job_list".equals(action)) {
                    sendJobs(player);
                    return;
                }
                // History timeline: what undo and redo would do, after the player's queued edits
                if ("history_list".equals(action)) {
                    SessionEditRunner.inOrder(player, () -> {
                        sendHistoryList(player);
                        return null;
                    });
                    return;
                }
                // Building capabilities: infinite reach (amount 1 = on), replace mode and angel
                // placement (the held block), tinker (brushType "sneak" flips the other states)
                if ("cap_reach".equals(action)) {
                    Capabilities.setInfiniteReach(player, p.amount() == 1);
                    return;
                }
                // No Clip / Phantom / No Updates: brushType names the flag, amount 1 = on
                if ("cap_flag".equals(action)) {
                    Capabilities.setFlag(player, p.brushType(), p.amount() == 1);
                    return;
                }
                if ("cap_replace".equals(action) || "cap_tinker".equals(action) || "cap_angel".equals(action)
                        || "cap_force".equals(action)) {
                    if (p.center() == null) return;
                    if (!"cap_angel".equals(action) && !player.canInteractWithBlockAt(p.center(), 1.0)) return;   // within reach
                    switch (action) {
                        case "cap_replace" -> Capabilities.replaceAt(player, p.center(), Direction.byName(p.brushType()));
                        case "cap_tinker" -> Capabilities.tinker(player, p.center(), "sneak".equals(p.brushType()));
                        case "cap_force" -> Capabilities.forceAt(player, p.center(), Direction.byName(p.brushType()));
                        default -> Capabilities.angelAt(player, p.center());
                    }
                    return;
                }
                // Display entities: place (kind in brushType, content in block), change or remove
                // (the entity's UUID in the mask field); radius = scale x100, amount = yaw
                if ("display_spawn".equals(action)) {
                    if (p.center() != null) DisplayEdits.spawn(player, p.center(), p.brushType(), p.block(),
                        Math.clamp(p.radius(), 5, 1600) / 100f, p.amount());
                    return;
                }
                if ("display_edit".equals(action) || "display_delete".equals(action)) {
                    java.util.UUID id;
                    try {
                        id = java.util.UUID.fromString(p.mask() == null ? "" : p.mask().trim());
                    } catch (IllegalArgumentException e) {
                        return;
                    }
                    if ("display_delete".equals(action)) DisplayEdits.delete(player, id);
                    else DisplayEdits.edit(player, id, p.block(), Math.clamp(p.radius(), 5, 1600) / 100f, p.amount());
                    return;
                }
                // Palette Replace (several from>to at once) and Distort Selection (noise warp)
                if ("palette_replace".equals(action)) {
                    SelectionWarps.paletteReplace(player, (p.block() == null ? "" : p.block()) + (p.mask() == null ? "" : p.mask()));
                    return;
                }
                if ("distort".equals(action)) {
                    SelectionWarps.distort(player, p.amount(), p.radius());
                    return;
                }
                if ("shatter".equals(action)) {
                    SelectionWarps.shatter(player, p.amount(), p.radius());
                    return;
                }
                // Clentaminator: terrain dressing sprayed around the clicked block
                if ("clentaminate".equals(action)) {
                    if (p.center() != null) Clentaminator.apply(player, p.brushType(), p.block(), p.radius(), p.amount(), p.center());
                    return;
                }
                // Autoshade: re-skin the selection's surface by how it faces the light
                if ("autoshade".equals(action)) {
                    AutoShade.apply(player, p.block(), p.brushType());
                    return;
                }
                // Freehand Select: a dab of the selection brush (amount 1 = a stroke's first)
                if ("sel_paint".equals(action)) {
                    if (p.center() != null) {
                        SelTransformHandler.paintSelection(player,
                            BlockPos3i.of(p.center().getX(), p.center().getY(), p.center().getZ()), p.radius(), p.amount() == 1);
                    }
                    return;
                }
                // Filter Selection: keep only the selected blocks matching a mask
                if ("sel_filter".equals(action)) {
                    SelTransformHandler
                        .filterSelection(player, p.block(), 500_000);
                    return;
                }
                // Lasso: the clicked columns as a polygon, extruded over a Y range, as the selection
                if ("lasso".equals(action)) {
                    String pts = (p.block() == null ? "" : p.block()) + (p.mask() == null ? "" : p.mask());
                    SelLassoHandler
                        .lassoFromEditor(player, pts, p.amount(), p.radius());
                    return;
                }
                // Path tool: a Catmull-Rom path through the clicked points ("x,y,z;..."),
                // pattern in the mask field, radius = thickness, amount = tension in percent
                if ("path".equals(action)) {
                    java.util.List<BlockPos3i> pts = new java.util.ArrayList<>();
                    for (String q : (p.block() == null ? "" : p.block()).split(";")) {
                        String[] c = q.trim().split(",");
                        if (c.length != 3) continue;
                        try {
                            pts.add(BlockPos3i.of(Integer.parseInt(c[0].trim()), Integer.parseInt(c[1].trim()), Integer.parseInt(c[2].trim())));
                        } catch (NumberFormatException ignored) { }
                    }
                    if (pts.size() >= 2 && pts.size() <= 32) {
                        CurveCommandHandler.buildPath(player, pts,
                            p.mask() == null || p.mask().isBlank() ? "stone" : p.mask().trim(),
                            Math.clamp(p.amount(), 0, 100) / 100.0, Math.clamp(p.radius(), 0, 8));
                    }
                    return;
                }
                // Modelling tool (Axiom's): a surface through the path points — type in brushType,
                // pattern in the mask field, radius = thickness
                if ("surface".equals(action)) {
                    java.util.List<BlockPos3i> pts = new java.util.ArrayList<>();
                    for (String q : (p.block() == null ? "" : p.block()).split(";")) {
                        String[] c = q.trim().split(",");
                        if (c.length != 3) continue;
                        try {
                            pts.add(BlockPos3i.of(Integer.parseInt(c[0].trim()), Integer.parseInt(c[1].trim()), Integer.parseInt(c[2].trim())));
                        } catch (NumberFormatException ignored) { }
                    }
                    if (pts.size() >= 3 && pts.size() <= 32) {
                        CurveCommandHandler.buildSurface(player, pts,
                            p.brushType() == null || p.brushType().isBlank() ? "smart" : p.brushType().trim(),
                            p.mask() == null || p.mask().isBlank() ? "stone" : p.mask().trim(), Math.clamp(p.radius(), 1, 8));
                    }
                    return;
                }
                // Text tool: the text in blocks, standing on a wall or lying on the floor
                if ("text".equals(action)) {
                    if (p.center() != null && !throttled(player)) placeText(player, p);
                    return;
                }
                // Symmetry: the mirror axes and where their planes cross; the editor's brush
                // and shape placements are repeated mirrored (off when no axis is given)
                if ("symmetry".equals(action)) {
                    BlockPos o = p.center() != null ? p.center() : player.getBlockPos();
                    SymmetryState.set(player.getUuid(), p.brushType(), BlockPos3i.of(o.getX(), o.getY(), o.getZ()));
                    return;
                }
                // The block panel: turn one state property of the aimed block, or set a
                // sign's text — single-block edits through a session, so they undo
                if ("state_flip".equals(action)) {
                    if (p.center() != null) BlockStateEdits.flip(player, p.center(), p.brushType());
                    return;
                }
                if ("sign_text".equals(action)) {
                    if (p.center() != null) BlockStateEdits.signText(player, p.center(), p.block());
                    return;
                }
                // Magic Select: the blocks of the clicked block's kind connected to it
                if ("magic_select".equals(action)) {
                    if (p.center() == null) return;
                    int max = p.amount() > 0 ? Math.min(p.amount(), 500_000) : 50_000;
                    SelTransformHandler.fuzzySelectAt(
                        player, BlockPos3i.of(p.center().getX(), p.center().getY(), p.center().getZ()), max);
                    return;
                }
                runOp(player, action, p);
                return;
            }

            // Builder tool (move/clone) grab start: push the current selection's real
            // block contents to the client so the drag preview shows actual block
            // textures at the drop offset instead of a bare wireframe (AXIOM-style).
            if ("builder".equals(p.tool()) && "snapshot".equals(action)) {
                if (!PermissionService.hasPermission(player.getCommandSource(), "buildpali.edit", 2)) return;
                try {
                    var sel = BuildPaliCoreFabricMod
                        .getPlayerSelection(player.getUuidAsString());
                    if (sel != null && sel.isComplete()) {
                        ShapeBiomeGhostHelper.sendSelectionGhostMap(player, (ServerWorld) player.getWorld(), sel, false);
                    }
                } catch (Exception ignored) { }
                return;
            }

            // World properties panel: time, weather, the rules builders freeze
            if ("world".equals(p.tool())) {
                handleWorld(player, action, p.block());
                return;
            }

            // Blueprint browser: push the schematic list, or load one into the
            // clipboard and hand the client its blocks for the paste preview.
            if ("schem".equals(p.tool())) {
                // lists, reads, writes and deletes files on the server: /bp schem's node
                if (!PermissionService.hasPermission(player.getCommandSource(), "buildpali.schem", 2)) return;
                handleSchem(player, action, p);
                return;
            }

            // Positional generation tools (viewport click/drag): biome column / tree
            if ("biome".equals(p.tool()) || "tree".equals(p.tool())) {
                if (throttled(player)) return;
                String blk = p.block() == null ? "" : p.block().trim();
                if (blk.isEmpty()) return;
                BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
                String cmd;
                if ("tree".equals(p.tool())) {
                    cmd = "gen tree " + blk + " " + c.getX() + " " + c.getY() + " " + c.getZ();
                } else {
                    // /bp gen generatebiome's <biome> arg is a bare word (no ':'), and
                    // ShapeBiomeGhostHelper re-adds the minecraft: namespace itself.
                    String biome = blk.startsWith("minecraft:") ? blk.substring("minecraft:".length()) : blk;
                    int rad = Math.clamp(p.radius(), 0, 32);
                    cmd = "gen generatebiome " + biome + " " + c.getX() + " " + c.getY() + " " + c.getZ() + " " + rad;
                }
                var srv = player.getServer();
                if (srv != null) srv.getCommandManager().executeWithPrefix(player.getCommandSource(), "/bp " + cmd);
                return;
            }

            if (!PermissionService.hasPermission(player.getCommandSource(), "buildpali.brush", 2)) return;
            switch (action) {
                case "stroke_begin" -> EditorStrokeSession.begin(player);
                case "stroke_end"   -> EditorStrokeSession.end(player);
                case "configure"    -> configure(player, p);
                case "sel_pos1"     -> setSel(player, p, 1);
                case "sel_pos2"     -> setSel(player, p, 2);
                case "apply"        -> {
                    if (throttled(player)) return;
                    if ("shape".equals(p.tool())) applyShape(player, p);
                    else applyBrush(player, p);
                }
                default -> { /* ignore */ }
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "editor action failed", e);
        }
    }

    /**
     * Blueprint browser actions. The GUI never types a schematic name blind:
     * it asks for the list, shows it, and loads a chosen entry straight into
     * the clipboard with a live paste preview.
     */
    private static void handleSchem(ServerPlayerEntity player, String action, EditorActionPayload p) {
        var mgr = SchematicManagerState.getSchematicManager();
        if (mgr == null) return;

        switch (action) {
            case "list" -> {
                java.util.List<String> entries = new java.util.ArrayList<>();
                try {
                    for (var info : mgr.list()) {
                        if (info == null || info.getName() == null) continue;
                        // "name size" — one round trip gives the panel both columns.
                        entries.add(info.getName() + " " + (info.getFormattedSize() == null ? "" : info.getFormattedSize()));
                    }
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "schem list failed", e);
                }
                try {
                    net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                        new SelectionCustomPayloads
                            .SchemListPayload(entries));
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "schem list send failed", e);
                }
            }
            case "load" -> {
                String name = p.block() == null ? "" : p.block().trim();
                if (name.isEmpty()) return;
                // The list sends "name size"; accept either form. Strip only a trailing size:
                // cutting at the first space made "my house.schem" (WorldEdit's folder) unloadable.
                name = name.replaceFirst("\\s+(\\d+(\\.\\d+)?(B|KB|MB)|\\?)$", "");
                // Names keep their extension: the manager resolves "house.bpschem" exactly
                // (stripping only .schem/.schematic made BuildPali's own blueprints unloadable).
                try {
                    var clipboard = mgr.load(name);
                    if (clipboard == null) return;
                    BuildPaliCoreFabricMod
                        .setPlayerClipboard(player.getUuidAsString(), clipboard);
                    ShapeBiomeGhostHelper.sendClipboardGhostMapFromClipboard(player, clipboard);
                    // the browser shows the picked blueprint as an isometric picture
                    net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                        new SelectionCustomPayloads.SchemThumbPayload(
                            name, 64, BlueprintThumbnail.render(clipboard, 64),
                            clipboard.getBlockCount() <= ShapeBiomeGhostHelper.MAX_GHOST_BLOCKS));
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "schem load failed: " + name, e);
                }
            }
            case "save" -> {
                String name = p.block() == null ? "" : p.block().trim();
                if (name.isEmpty()) return;
                try {
                    var clipboard = BuildPaliCoreFabricMod
                        .getPlayerClipboard(player.getUuidAsString());
                    if (clipboard == null) return;   // nothing copied yet
                    mgr.save(clipboard, name);
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "schem save failed: " + name, e);
                }
            }
            case "save_selection" -> {
                // The browser's "save": capture and write in one server step. Sending a
                // copy op and then a save raced — the copy runs on the work queue, so the
                // save could write whatever was on the clipboard before.
                String name = p.block() == null ? "" : p.block().trim();
                if (name.isEmpty()) return;
                var captured = ClipboardEngine.captureSelection(player);
                if (captured == null || captured.getBlockCount() == 0) return;
                try {
                    mgr.save(captured, name);
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "schem save failed: " + name, e);
                }
            }
            case "delete" -> {
                String name = p.block() == null ? "" : p.block().trim();
                if (name.isEmpty()) return;
                try {
                    mgr.delete(name);
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "schem delete failed: " + name, e);
                }
            }
            default -> { /* ignore */ }
        }
    }

    /** The permission node for an op that calls an engine instead of running a command, or null. */
    private static String directOpNode(String op) {
        return switch (op) {
            case "rotate_sel", "extrude_sel", "flip_sel", "state_flip", "sign_text", "autoshade",
                 "palette_replace", "distort", "shatter", "display_spawn", "display_edit", "display_delete",
                 "cap_reach", "cap_replace", "cap_angel", "cap_tinker", "cap_force", "cap_flag",
                 "entity_count", "entity_remove", "entity_summon" -> "buildpali.edit";
            case "clentaminate" -> "buildpali.brush";
            case "paste_at" -> "buildpali.clip";
            case "text" -> "buildpali.shape";
            case "path", "surface" -> "buildpali.gen";
            case "magic_select", "lasso", "sel_filter", "sel_paint" -> "buildpali.sel";
            case "history_list" -> "buildpali.history";
            case "cliphist_list" -> "buildpali.clip";
            default -> null;
        };
    }

    private static void runOp(ServerPlayerEntity player, String op, EditorActionPayload p) {
        String cmd = opCommand(op, p.block(), p.brushType(), p.mask(), p.amount());
        if (cmd == null) return;
        var server = player.getServer();
        if (server == null) return;
        server.getCommandManager().executeWithPrefix(player.getCommandSource(), "/bp " + cmd);
    }

    /**
     * The /bp command (without "/bp ") an editor op runs, or null when the op is unknown or
     * lacks what it needs. Public so the editor test harness can parse every one against
     * the command tree: "count" and "distr" pointed at /bp edit, which has neither.
     */
    public static String opCommand(String op, String blockArg, String dirArg, String maskArg, int amount) {
        String block = blockArg == null ? "" : blockArg.trim();
        String dir   = dirArg == null ? "" : dirArg.trim();
        String mask  = maskArg == null ? "" : maskArg.trim();
        int amt      = Math.max(1, amount);

        return switch (op) {
            case "set", "fill"    -> block.isEmpty() ? null : "edit set " + block;
            case "replace"        -> (block.isEmpty() || mask.isEmpty()) ? null : "edit replace " + mask + " " + block;
            case "walls"          -> block.isEmpty() ? null : "edit walls " + block;
            case "faces"          -> block.isEmpty() ? null : "edit faces " + block;
            case "overlay"        -> block.isEmpty() ? null : "edit overlay " + block;
            case "naturalize"     -> "edit naturalize";
            case "hollow"         -> "edit hollow " + amt;
            case "smooth"         -> "edit smooth " + amt;
            case "deform"         -> block.isEmpty() ? null : "edit deform " + block;
            case "stack"          -> "edit stack " + amt + " " + (dir.isEmpty() ? "up" : dir);
            case "move"           -> "edit move " + amt + " " + (dir.isEmpty() ? "up" : dir);
            case "clone"          -> "edit clone " + amt + " " + (dir.isEmpty() ? "up" : dir);
            case "count"          -> block.isEmpty() ? null : "util count " + block;
            case "distr"          -> "util distr";
            case "expand"         -> "sel expand " + amt + (dir.isEmpty() ? "" : " " + dir);
            case "contract"       -> "sel contract " + amt + (dir.isEmpty() ? "" : " " + dir);
            case "sel_shift"      -> "sel shift " + amt + (dir.isEmpty() ? "" : " " + dir);
            case "sel_clear"      -> "sel clear";
            case "sel_union"      -> "sel union";
            case "sel_intersect"  -> "sel intersect";
            case "sel_subtract"   -> "sel subtract";
            case "sel_mode"       -> dir.isEmpty() ? null : "sel mode " + dir;
            case "hpos1"          -> "sel hpos1";
            case "hpos2"          -> "sel hpos2";
            case "copy"           -> "clip copy";
            case "cut"            -> "clip cut";
            case "paste"          -> "clip paste";
            case "rotate"         -> "clip rotate " + amount;
            // amount = percent (200 = twice the size)
            case "clip_scale"     -> "clip scale " + String.format(java.util.Locale.ROOT, "%.2f", Math.max(25, Math.min(400, amt)) / 100.0);
            case "flip"           -> "clip flip " + (dir.isEmpty() ? "x" : dir);
            // the GUI's undo/redo sent "/bp history undo" as a chat command; packets now
            case "undo"           -> "history undo";
            case "redo"           -> "history redo";
            // the history view: back or forward to a row (block history only)
            case "undo_to"        -> "history block undo " + amt;
            case "redo_to"        -> "history block redo " + amt;
            case "physics"        -> "on".equals(dir) || "off".equals(dir) ? "util physics " + dir : null;
            default               -> null;
        };
    }

    private static void setSel(ServerPlayerEntity player, EditorActionPayload p, int which) {
        BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
        BlockPos3i pos = BlockPos3i.of(c.getX(), c.getY(), c.getZ());
        if (which == 1) {
            BuildPaliCoreFabricMod.setPlayerPos1(player.getUuidAsString(), pos);
        } else {
            BuildPaliCoreFabricMod.setPlayerPos2(player.getUuidAsString(), pos);
        }
    }

    private static boolean throttled(ServerPlayerEntity player) {
        long now = System.currentTimeMillis();
        Long last = LAST_MS.get(player.getUuid());
        if (last != null && now - last < MIN_INTERVAL_MS) return true;
        // only a dab that goes through restarts the wait: counting the dropped ones too, a drag
        // sending faster than MIN_INTERVAL_MS had every dab after its first dropped
        LAST_MS.put(player.getUuid(), now);
        return false;
    }

    private static void configure(ServerPlayerEntity player, EditorActionPayload p) {
        BrushManager mgr = BrushCommandExecutor.getBrushManager();
        if (mgr == null) return;
        BrushTool brush = makeBrush(p);
        if (brush == null && "script".equals(p.brushType())) {
            String b = p.block() == null ? "" : p.block();
            String why = ScriptBrush.check(b.indexOf('|') < 0 ? b : b.substring(b.indexOf('|') + 1));
            player.sendMessage(Text.literal("§cScript brush: " + (why != null ? why : "bad pattern")), true);
        }
        if (brush == null && "heightmap".equals(p.brushType())) {
            player.sendMessage(Text.literal("§cHeightmap brush: no image " + p.block().split("\\|")[0]
                + " in buildpali/heightmaps (png, jpg, bmp, gif)"), true);
        }
        if (brush == null && "deform".equals(p.brushType())) {
            player.sendMessage(Text.literal("§cDeform brush: not a deform (assign to x, y or z, e.g. y-=0.2): " + p.block()), true);
        }
        if (brush == null && "draw".equals(p.brushType())) {
            player.sendMessage(BuildPaliCoreFabricMod.msg(
                "msg.error", "message", "Draw brush: bad pattern " + p.block()), true);
        }
        if (brush != null) {
            brush.setMask(p.mask() == null || p.mask().isBlank() ? null : p.mask());
            mgr.bindBrush(player.getUuidAsString(), BrushCommandExecutor.GUI_BRUSH_ITEM, brush);
        }
    }

    private static BrushTool makeBrush(EditorActionPayload p) {
        int r = Math.clamp(p.radius(), 1, 32);
        int amt = Math.clamp(p.amount(), 1, 32);
        String block = p.block() == null || p.block().isBlank() ? "stone" : p.block();
        return switch (p.brushType() == null ? "sphere" : p.brushType()) {
            case "smooth"  -> new SmoothBrush(r);
            case "erosion" -> new ErosionBrush(r);
            case "raise"   -> new RaiseBrush(r, amt);
            case "lower"   -> new RaiseBrush(r, -amt);
            case "flatten" -> new FlattenBrush(r, amt);
            case "paint"   -> new PaintBrush(r, new FabricBlockImpl(block));
            // 아래는 core/logic 에 이미 구현돼 있던 브러시들을 인터랙티브 경로에 노출한 것.
            // amount 필드는 브러시별로 밀도(%)/깊이/높이로 해석된다.
            case "scatter"  -> new ScatterBrush(r, new FabricBlockImpl(block), Math.clamp(p.amount(), 1, 100) / 100.0);
            case "splatter" -> new SplatterBrush(r, new FabricBlockImpl(block), Math.clamp(p.amount(), 1, 100) / 100.0);
            case "fill"     -> new FillBrush(r, new FabricBlockImpl(block), Math.clamp(p.amount(), 1, 32));
            case "cyl"      -> new CylinderBrush(r, Math.clamp(p.amount(), 1, 64), new FabricBlockImpl(block), false);
            case "snow"     -> new SnowBrush(r);
            case "gravity"  -> new GravityBrush(r);
            case "noise"    -> new NoiseBrush(r);
            case "layer"    -> new LayerBrush(r, new FabricBlockImpl(block));
            // frays the seam between materials; takes its blocks from the world
            case "blend" -> new BlendBrush(r);
            // closes cracks and pits with the block around them
            case "weld" -> new WeldBrush(r);
            // Axiom's melt / roughen (block = "add:3:50": mode, min faces, ratio %) / fluid ball
            // (block = water, lava or drain) / freehand draw (block = the pattern)
            case "melt" -> new MeltBrush(r);
            case "roughen" -> RoughenBrush.fromSpec(r, block);
            case "fluid" -> FluidBrush.fromSpec(r, block);
            // FastAsyncWorldEdit's pull brush, and stencil (block = "pattern|image[|white]")
            case "pull" -> new PullBrush(r);
            case "stencil" -> {
                String[] sp = block.split("\\|");
                try {
                    yield new StencilBrush(r, PatternParser.parse(sp[0].trim(), ShapeBlockResolver::resolveBlock),
                        sp.length > 1 ? sp[1].trim() : "", Heightmaps.load(sp.length > 1 ? sp[1].trim() : ""),
                        sp.length > 2 && "white".equalsIgnoreCase(sp[2].trim()));
                } catch (Exception e) {
                    yield null;
                }
            }
            // FastAsyncWorldEdit's surface brush: block = the pattern
            case "surface" -> {
                try {
                    yield new SurfaceBrush(r, PatternParser.parse(block, ShapeBlockResolver::resolveBlock));
                } catch (Exception e) {
                    yield null;
                }
            }
            // FastAsyncWorldEdit's catenary brush: block = the pattern, amount = slack in % (120 = 1.2×
            // the distance), radius 1 = a one-block rope
            case "catenary" -> {
                try {
                    yield new CatenaryBrush(PatternParser.parse(block, ShapeBlockResolver::resolveBlock),
                        Math.clamp(p.amount(), 100, 1000) / 100.0, r - 1, false, false);
                } catch (Exception e) {
                    yield null;
                }
            }
            // FastAsyncWorldEdit's shatter brush: block = the crack pattern, amount = pieces
            case "shatter" -> {
                try {
                    yield new ShatterBrush(r, PatternParser.parse(block, ShapeBlockResolver::resolveBlock),
                        Math.clamp(p.amount(), 2, 64));
                } catch (Exception e) {
                    yield null;
                }
            }
            // FastAsyncWorldEdit's image brush: block = the picture's file name
            case "image" -> {
                try {
                    yield new ImageBrush(r, p.block(),
                        Heightmaps.loadArgb(p.block()));
                } catch (Exception e) {
                    yield null;
                }
            }
            // FastAsyncWorldEdit's sweep brush: the clipboard along the clicked curve
            case "sweep" -> new SweepBrush(-1);
            // FastAsyncWorldEdit's surfacespline brush: block = the pattern, radius 1 = a one-block path
            case "surfacespline" -> {
                try {
                    yield new SurfaceSplineBrush(PatternParser.parse(block, ShapeBlockResolver::resolveBlock),
                        r - 1, 0.5);
                } catch (Exception e) {
                    yield null;
                }
            }
            // FastAsyncWorldEdit's structure brush (block = the structure id) and recursive brush (block = the pattern)
            case "structure" -> new StructureBrush(r, p.block());
            case "recursive" -> {
                try {
                    yield new RecursiveBrush(r, PatternParser.parse(block, ShapeBlockResolver::resolveBlock));
                } catch (Exception e) {
                    yield null;
                }
            }
            // WorldEdit's heightmap brush: block = "image|raise|erase|flatten[|rotate]", amount = intensity
            case "heightmap" -> {
                String[] hp = block.split("\\|");
                try {
                    var mode = hp.length > 1 ? HeightmapBrush.Mode.valueOf(hp[1].trim().toUpperCase(java.util.Locale.ROOT))
                        : HeightmapBrush.Mode.RAISE;
                    yield new HeightmapBrush(r, hp[0].trim(),
                        Heightmaps.load(hp[0].trim()), Math.clamp(p.amount(), 1, 64),
                        mode, hp.length > 2 && "rotate".equalsIgnoreCase(hp[2].trim()));
                } catch (Exception e) {
                    yield null;
                }
            }
            // WorldEdit's deform brush: block = the x/y/z assignments ("y-=0.2")
            case "deform" -> {
                try {
                    yield new DeformBrush(r, p.block());
                } catch (IllegalArgumentException e) {
                    yield null;
                }
            }
            // WorldEdit's dilate brush, and morph (block = "erodeFaces:erodePasses:dilateFaces:dilatePasses")
            case "dilate" -> MorphBrush.dilate(r);
            case "morph" -> {
                int[] m = {2, 1, 5, 1};
                String[] parts = block.split(":");
                for (int i = 0; i < Math.min(4, parts.length); i++) {
                    try { m[i] = Integer.parseInt(parts[i].trim()); } catch (NumberFormatException ignored) {}
                }
                yield new MorphBrush(r, m[0], m[1], m[2], m[3]);
            }
            // WorldEdit's snowsmooth brush: amount = smoothing passes
            case "snowsmooth" -> new SnowSmoothBrush(r, Math.clamp(p.amount(), 1, 10), 1);
            // WorldEdit's feature / forest brush: block = the feature id, amount = density %
            case "feature" -> new FeatureBrush(
                r, p.block() == null || p.block().isBlank() ? "minecraft:oak" : p.block(), Math.clamp(p.amount(), 1, 100));
            case "draw" -> {
                try {
                    yield new DrawBrush(r, PatternParser.parse(block, ShapeBlockResolver::resolveBlock));
                } catch (Exception e) {
                    yield null;
                }
            }
            // the pattern, then after the first '|' the expression (it may use || itself)
            case "script" -> {
                int bar = block.indexOf('|');
                String pat = bar < 0 ? "stone" : block.substring(0, bar).trim();
                String expr = bar < 0 ? block : block.substring(bar + 1).trim();
                if (ScriptBrush.check(expr) != null) yield null;
                try {
                    yield new ScriptBrush(r,
                        PatternParser.parse(pat.isEmpty() ? "stone" : pat, ShapeBlockResolver::resolveBlock), expr);
                } catch (Exception e) {
                    yield null;
                }
            }
            case "pattern" -> {
                try {
                    yield new PatternSphereBrush(r, PatternParser.parse(block, ShapeBlockResolver::resolveBlock), false);
                } catch (Exception e) {
                    yield new SphereBrush(r, new FabricBlockImpl("stone"), false);
                }
            }
            // "replace" == sphere + mask (mask = the "from" block, set in configure())
            default        -> new SphereBrush(r, new FabricBlockImpl(block), false);
        };
    }

    private static void applyBrush(ServerPlayerEntity player, EditorActionPayload p) {
        BrushManager mgr = BrushCommandExecutor.getBrushManager();
        if (mgr == null) return;
        String playerId = player.getUuidAsString();
        BrushTool brush = mgr.getPlayerBrush(playerId, BrushCommandExecutor.GUI_BRUSH_ITEM);
        if (brush == null) return;
        BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
        // with symmetry on, the same dab at each mirror image (a stroke collapses them to one undo)
        for (SymmetryState.Center at : SymmetryState.centers(player.getUuid(), BlockPos3i.of(c.getX(), c.getY(), c.getZ()))) {
            BrushApplyExecutor.applyAt(player, brush, at.pos(), p.mask());
        }
    }

    private static void applyShape(ServerPlayerEntity player, EditorActionPayload p) {
        BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
        BlockPos3i pos = BlockPos3i.of(c.getX(), c.getY(), c.getZ());
        int r = Math.clamp(p.radius(), 1, 64);
        int h = Math.clamp(p.amount(), 1, 128);
        String block = p.block() == null || p.block().isBlank() ? "stone" : p.block();

        // "h" 접두사 = 속이 빈(hollow) 변형. 모든 도형이 hollow 플래그를 이미 지원한다.
        // 남은 이름이 실제 도형일 때만 접두사로 인정한다 ("hsphere" 는 되고, 앞으로
        // h 로 시작하는 도형 이름이 생겨도 오해석되지 않도록).
        String shapeType = p.brushType() == null ? "sphere" : p.brushType();
        boolean hollow = shapeType.length() > 1
                && shapeType.charAt(0) == 'h'
                && SHAPE_KEYS.contains(shapeType.substring(1));
        String base = hollow ? shapeType.substring(1) : shapeType;

        // one shape per mirror image when symmetry is on; a dome mirrored across Y opens down
        java.util.List<Shape> shapes = new java.util.ArrayList<>();
        for (SymmetryState.Center at : SymmetryState.centers(player.getUuid(), pos)) {
            shapes.add(shapeAt(base, r, h, hollow, at.pos(), at.flippedY()));
        }

        Pattern pattern;
        try {
            pattern = PatternParser.parse(block, ShapeBlockResolver::resolveBlock);
        } catch (IllegalArgumentException e) {
            return;
        }
        final Pattern fp = pattern;
        SessionEditRunner.apply(player, session -> {   // all images in one session: one undo
            for (Shape shape : shapes) shape.generatePositions().forEach(sp -> session.setBlockWithPattern(sp, fp));
        });
    }

    private static void sendHistoryList(ServerPlayerEntity player) {
        var history = CommandServices.getHistoryService();
        if (history == null) return;
        String id = player.getUuidAsString();
        java.util.List<ChangeSet> undo = history.undoList(id, 60);
        java.util.List<ChangeSet> redo = history.redoList(id, 60);
        java.time.format.DateTimeFormatter hms = java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss");
        java.util.List<String> rows = new java.util.ArrayList<>();
        for (var list : java.util.List.of(undo, redo)) {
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
            LOGGER.log(Level.WARNING, "history list send failed", e);
        }
    }

    /** Most blocks one text placement may write. */
    private static final int MAX_TEXT_BLOCKS = 250_000;

    /**
     * The text tool: {@code block} is the text ('\n' between lines), {@code mask} the pattern,
     * amount the scale (1-6), radius the depth (1-8), brushType "wall:&lt;facing&gt;" or
     * "floor:&lt;facing&gt;" with the reader's horizontal facing. Centred on the clicked block.
     */
    private static void placeText(ServerPlayerEntity player, EditorActionPayload p) {
        String text = p.block() == null ? "" : p.block();
        if (text.isBlank() || text.length() > 256) return;
        String pat = p.mask() == null || p.mask().isBlank() ? "stone" : p.mask().trim();
        int scale = Math.clamp(p.amount(), 1, 6);
        int depth = Math.clamp(p.radius(), 1, 8);
        String[] how = (p.brushType() == null ? "" : p.brushType()).split(":");
        boolean floor = "floor".equals(how[0]);
        Direction away = how.length > 1 ? Direction.byName(how[1]) : null;
        if (away == null || !away.getAxis().isHorizontal()) away = player.getHorizontalFacing();
        Direction right = away.rotateYClockwise();
        int widest = 0;
        for (String line : BlockText.lines(text)) {
            widest = Math.max(widest, BlockText.width(line));
        }
        int half = widest * scale / 2;
        BlockPos c = p.center();
        BlockPos3i origin = BlockPos3i.of(c.getX() - right.getOffsetX() * half, c.getY(), c.getZ() - right.getOffsetZ() * half);
        java.util.List<BlockPos3i> at = BlockText.positions(text, scale, depth, origin,
            right.getOffsetX(), right.getOffsetZ(), away.getOffsetX(), away.getOffsetZ(), floor);
        if (at.size() > MAX_TEXT_BLOCKS) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.text.too_big",
                "count", String.valueOf(at.size()), "max", String.valueOf(MAX_TEXT_BLOCKS)), false);
            return;
        }
        final Pattern pattern;
        try {
            pattern = PatternParser.parse(pat, ShapeBlockResolver::resolveBlock);
        } catch (IllegalArgumentException e) {
            return;
        }
        SessionEditRunner.apply(player, session -> at.forEach(sp -> session.setBlockWithPattern(sp, pattern)));
    }

    private static Shape shapeAt(String base, int r, int h, boolean hollow, BlockPos3i pos, boolean flippedY) {
        return switch (base) {
            case "dome"      -> new DomeShape(r, hollow, flippedY ? "down" : "up", pos);
            case "cylinder"  -> new CylinderShape(r, h, hollow, pos);
            case "cone"      -> new ConeShape(r, h, hollow, pos);
            case "pyramid"   -> new PyramidShape(r, r, hollow, pos);
            case "ellipsoid" -> new EllipsoidShape(r, r, r, hollow, pos);
            case "torus"     -> new TorusShape(r, Math.max(1, r / 3.0), hollow, pos);
            case "cuboid"    -> new CuboidShape(r * 2, h, r * 2, hollow, pos);
            case "circle"    -> new CircleShape(r, "y", hollow, pos);
            default          -> new SphereShape(r, hollow, pos);
        };
    }
}
