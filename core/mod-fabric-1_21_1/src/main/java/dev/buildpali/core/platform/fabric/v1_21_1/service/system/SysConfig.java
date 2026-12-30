package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.core.logic.command.OutputPolicy;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util.UtilPlayerConfigHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfigLoader;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Placement;
import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.command.CommandSource;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * {@code /bp system configuration [key] [value]} — server settings in {@code config/buildpali-core.json} and per-player session settings ({@code fast}, {@code physics}, {@code limit}, {@code timeout}, {@code placement}, {@code performance.*}, {@code output.*}), plus {@code /bp system info}.
 */
public final class SysConfig {

    private static final Gson GSON = new Gson();
    private static final int MAX_PLAYER_LIMIT = 20_000_000;
    private static final long MAX_TIMEOUT_MS = 3_600_000L;
    private static final List<String> PLAYER_KEYS = List.of(
        "fast", "limit", "output", "output.alias_expand", "output.coalesce",
        "output.error_hints", "output.progress", "output.result",
        "performance", "performance.all", "performance.entity_ai",
        "performance.lighting", "performance.neighbors", "performance.update",
        "performance.validation", "physics", "placement", "timeout"
    );

    private SysConfig() {}

    private static JsonObject current() {
        BuildPaliConfig config = BuildPaliCoreFabricMod.getConfig();
        return GSON.toJsonTree(config != null ? config : new BuildPaliConfig()).getAsJsonObject();
    }

    /** Every config key a player can read or change (config file primitives + player session keys). */
    public static List<String> keys() {
        return Stream.concat(
                current().entrySet().stream().filter(e -> e.getValue().isJsonPrimitive()).map(Map.Entry::getKey),
                PLAYER_KEYS.stream())
            .distinct()
            .sorted()
            .toList();
    }

    /** Context-aware value suggestions for {@code /bp system configuration <key> <value>}. */
    public static CompletableFuture<Suggestions> suggestValues(String key, SuggestionsBuilder builder) {
        if (key == null) return builder.buildFuture();
        String k = key.trim().toLowerCase(Locale.ROOT);
        switch (k) {
            case "fast", "physics" -> {
                return CommandSource.suggestMatching(List.of("on", "off", "toggle"), builder);
            }
            case "limit" -> {
                return CommandSource.suggestMatching(List.of("100000", "500000", "1000000", "unlimited"), builder);
            }
            case "timeout" -> {
                return CommandSource.suggestMatching(List.of("0", "1000", "5000", "30000"), builder);
            }
            case "placement" -> {
                return CommandSource.suggestMatching(List.of("toggle", "player", "pos1", "min", "max", "world"), builder);
            }
            case "performance.lighting" -> {
                return CommandSource.suggestMatching(List.of("on", "off", "delayed"), builder);
            }
            case "output" -> {
                return CommandSource.suggestMatching(List.of("reset"), builder);
            }
            case "output.alias_expand" -> {
                return CommandSource.suggestMatching(List.of("first", "always", "off"), builder);
            }
            case "output.result" -> {
                return CommandSource.suggestMatching(List.of("summary", "verbose", "off"), builder);
            }
            case "output.progress" -> {
                return CommandSource.suggestMatching(List.of("actionbar", "chat", "off"), builder);
            }
            case "output.coalesce", "output.error_hints" -> {
                return CommandSource.suggestMatching(List.of("on", "off", "toggle"), builder);
            }
            case "ticktimebudgetms" -> {
                return CommandSource.suggestMatching(List.of("10", "20", "30", "40", "45"), builder);
            }
            case "maxclientchunkspertick" -> {
                return CommandSource.suggestMatching(List.of("4", "8", "16", "32", "64"), builder);
            }
            case "maxclientbytespertick" -> {
                return CommandSource.suggestMatching(List.of("65536", "131072", "262144", "524288", "1048576"), builder);
            }
            case "historypersistencemode" -> {
                return CommandSource.suggestMatching(List.of("MEMORY", "HYBRID", "DISK"), builder);
            }
            case "historymaxinmemory" -> {
                return CommandSource.suggestMatching(List.of("2", "4", "8", "16"), builder);
            }
            case "historymaxmemorymb" -> {
                return CommandSource.suggestMatching(List.of("16", "32", "64", "128", "256"), builder);
            }
            default -> {
                if (k.startsWith("performance.")) {
                    return CommandSource.suggestMatching(List.of("on", "off"), builder);
                }
                JsonElement old = current().get(key);
                if (old != null && old.isJsonPrimitive() && old.getAsJsonPrimitive().isBoolean()) {
                    return CommandSource.suggestMatching(List.of("true", "false"), builder);
                }
                return builder.buildFuture();
            }
        }
    }

    public static int run(ServerCommandSource source, String key, String value) {
        JsonObject json = current();
        if (key == null) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.header", "file", "config/buildpali-core.json"), false);
            for (String k : json.entrySet().stream().filter(e -> e.getValue().isJsonPrimitive()).map(Map.Entry::getKey).sorted().toList()) {
                String v = json.get(k).getAsString();
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.entry", "key", k, "value", v), false);
            }
            ServerPlayerEntity player = source.getPlayer();
            if (player != null) {
                showPlayerSummary(source, player);
            }
            return 1;
        }
        String lower = key.trim().toLowerCase(Locale.ROOT);
        if (PLAYER_KEYS.contains(lower)) {
            return runPlayerKey(source, lower, value);
        }
        JsonElement old = json.get(key);
        if (old == null || !old.isJsonPrimitive()) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.sys.config.unknown", "key", key, "keys", String.join(", ", keys())));
            return 0;
        }
        if (value == null) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.entry", "key", key, "value", old.getAsString()), false);
            return 1;
        }
        if (!PermissionService.managesServer(source)) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.permission.config", "key", key, "node",
                PermissionService.serverNode(PermissionService.CONFIG_NODE)));
            return 0;
        }
        BuildPaliConfig fresh;
        try {
            JsonPrimitive was = old.getAsJsonPrimitive();
            String v = value.trim();
            if (was.isBoolean()) {
                if (!v.equalsIgnoreCase("true") && !v.equalsIgnoreCase("false")) throw new IllegalArgumentException("true or false");
                json.add(key, new JsonPrimitive(Boolean.parseBoolean(v)));
            } else if (was.isNumber()) {
                json.add(key, v.matches("-?\\d+") ? new JsonPrimitive(Long.parseLong(v)) : new JsonPrimitive(Double.parseDouble(v)));
            } else {
                json.add(key, new JsonPrimitive(v));
            }
            fresh = GSON.fromJson(json, BuildPaliConfig.class);
            fresh.setTickTimeBudgetMs(fresh.getTickTimeBudgetMs());
            fresh.setMaxClientChunksPerTick(fresh.getMaxClientChunksPerTick());
            fresh.setMaxClientBytesPerTick(fresh.getMaxClientBytesPerTick());
            fresh.setHistoryMaxInMemory(fresh.getHistoryMaxInMemory());
            fresh.setHistoryMaxMemoryMb(fresh.getHistoryMaxMemoryMb());
            fresh.setHistoryMaxDiskMb(fresh.getHistoryMaxDiskMb());
            fresh.setHistoryKeepDays(fresh.getHistoryKeepDays());
            JsonElement back = GSON.toJsonTree(fresh).getAsJsonObject().get(key);
            if (back == null || back.isJsonNull()) throw new IllegalArgumentException("not a value " + key + " takes");   // an enum's unknown name
        } catch (RuntimeException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.sys.config.invalid", "key", key, "value", value,
                "reason", e));
            return 0;
        }
        new BuildPaliConfigLoader(FabricLoader.getInstance().getConfigDir()).save(fresh);
        BuildPaliConfig now = BuildPaliCoreFabricMod.reloadConfig();
        PermissionSyncService.sendAll(source.getServer(), true);
        String shown = GSON.toJsonTree(now).getAsJsonObject().get(key).getAsString();
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.set", "key", key, "value", shown), false);
        return 1;
    }

    private static void showPlayerSummary(ServerCommandSource source, ServerPlayerEntity player) {
        String id = player.getUuidAsString();
        int limit = UtilPlayerConfigHandler.getPlayerLimit(id);
        long timeout = Placement.timeout(id);
        SideEffects.Settings perf = SideEffects.of(id);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.entry", "key", "fast", "value", String.valueOf(UtilPlayerConfigHandler.isFastMode(id))), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.entry", "key", "physics", "value", String.valueOf(PlacementPhysics.isEnabled(id))), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.entry", "key", "limit", "value", limit < 0 ? "unlimited" : String.valueOf(limit)), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.entry", "key", "timeout", "value", timeout + "ms"), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.entry", "key", "placement", "value", Placement.describe(player)), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.entry", "key", "performance", "value", perf.describe()), false);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.entry", "key", "output", "value", PlayerOutput.of(id).describe()), false);
    }

    private static int runPlayerKey(ServerCommandSource source, String key, String value) {
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        String id = player.getUuidAsString();
        return switch (key) {
            case "fast" -> handleFast(source, player, id, value);
            case "physics" -> handlePhysics(source, id, value);
            case "limit" -> handleLimit(source, player, id, value);
            case "timeout" -> handleTimeout(source, player, id, value);
            case "placement" -> handlePlacement(source, player, value);
            case "output" -> handleOutput(source, id, value);
            case "performance" -> handlePerformanceKey(source, player, id, value);
            default -> key.startsWith("output.")
                ? handleOutputField(source, id, key.substring("output.".length()), value)
                : handlePerformanceEffect(source, player, id, key.substring("performance.".length()), value);
        };
    }

    private static int handleFast(ServerCommandSource source, ServerPlayerEntity player, String id, String value) {
        if (value == null) {
            boolean now = UtilPlayerConfigHandler.isFastMode(id);
            player.sendMessage(BuildPaliCoreFabricMod.msg(now ? "msg.util.fast.on" : "msg.util.fast.off"), false);
            return 1;
        }
        Boolean next = parseOnOffToggle(value, UtilPlayerConfigHandler.isFastMode(id));
        if (next == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.sys.config.invalid", "key", "fast", "value", value, "reason", "on, off or toggle"));
            return 0;
        }
        UtilPlayerConfigHandler.setFastMode(id, next);
        player.sendMessage(BuildPaliCoreFabricMod.msg(next ? "msg.util.fast.on" : "msg.util.fast.off"), false);
        return 1;
    }

    private static int handlePhysics(ServerCommandSource source, String id, String value) {
        if (value == null) {
            boolean now = PlacementPhysics.isEnabled(id);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(now ? "msg.physics.on" : "msg.physics.off"), false);
            return 1;
        }
        Boolean next = parseOnOffToggle(value, PlacementPhysics.isEnabled(id));
        if (next == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.sys.config.invalid", "key", "physics", "value", value, "reason", "on, off or toggle"));
            return 0;
        }
        PlacementPhysics.setEnabled(id, next);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(next ? "msg.physics.on" : "msg.physics.off"), false);
        return 1;
    }

    private static int handleLimit(ServerCommandSource source, ServerPlayerEntity player, String id, String value) {
        if (value == null) {
            int limit = UtilPlayerConfigHandler.getPlayerLimit(id);
            player.sendMessage(limit < 0
                ? BuildPaliCoreFabricMod.msg("msg.util.limit.info.unlimited")
                : BuildPaliCoreFabricMod.msg("msg.util.limit.info.set", "limit", String.valueOf(limit)), false);
            return 1;
        }
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        if ("unlimited".equals(trimmed) || "-1".equals(trimmed)) {
            UtilPlayerConfigHandler.setPlayerLimit(id, -1);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.util.limit.cleared"), false);
            return 1;
        }
        try {
            int limit = Integer.parseInt(trimmed);
            if (limit < 1 || limit > MAX_PLAYER_LIMIT) {
                throw new IllegalArgumentException("1.." + MAX_PLAYER_LIMIT);
            }
            UtilPlayerConfigHandler.setPlayerLimit(id, limit);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.util.limit.applied", "limit", String.valueOf(limit)), false);
            return 1;
        } catch (RuntimeException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.sys.config.invalid", "key", "limit", "value", value, "reason", "1.." + MAX_PLAYER_LIMIT + " or unlimited"));
            return 0;
        }
    }

    private static int handleTimeout(ServerCommandSource source, ServerPlayerEntity player, String id, String value) {
        if (value != null) {
            try {
                long ms = Long.parseLong(value.trim());
                if (ms < 0 || ms > MAX_TIMEOUT_MS) throw new IllegalArgumentException("0.." + MAX_TIMEOUT_MS);
                Placement.setTimeout(id, ms);
            } catch (RuntimeException e) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.sys.config.invalid", "key", "timeout", "value", value, "reason", "0.." + MAX_TIMEOUT_MS));
                return 0;
            }
        }
        long now = Placement.timeout(id);
        player.sendMessage(BuildPaliCoreFabricMod.msg(now <= 0 ? "msg.util.timeout.none" : "msg.util.timeout",
            "ms", String.valueOf(now)), false);
        return 1;
    }

    private static int handlePlacement(ServerCommandSource source, ServerPlayerEntity player, String value) {
        if (value == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.util.placement", "placement", Placement.describe(player)), false);
            return 1;
        }
        String[] parts = value.trim().split("\\s+");
        if (parts.length == 1 && "toggle".equalsIgnoreCase(parts[0])) {
            Placement.toggle(player);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.util.placement", "placement", Placement.describe(player)), false);
            return 1;
        }
        if (parts.length != 1 && parts.length != 4) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.sys.config.invalid", "key", "placement", "value", value,
                "reason", "toggle or <player|pos1|min|max|world> [dx dy dz]"));
            return 0;
        }
        Placement.Type type = Placement.parse(parts[0]);
        if (type == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.util.placement.unknown", "type", parts[0]));
            return 0;
        }
        int dx = 0, dy = 0, dz = 0;
        if (parts.length == 4) {
            try {
                dx = Integer.parseInt(parts[1]);
                dy = Integer.parseInt(parts[2]);
                dz = Integer.parseInt(parts[3]);
            } catch (NumberFormatException e) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.sys.config.invalid", "key", "placement", "value", value, "reason", "integer dx dy dz"));
                return 0;
            }
        }
        Placement.set(player, type, dx, dy, dz);
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.util.placement", "placement", Placement.describe(player)), false);
        return 1;
    }

    private static int handlePerformanceKey(ServerCommandSource source, ServerPlayerEntity player, String id, String value) {
        if (value == null || value.trim().isEmpty()) {
            return perfBox(player, id);
        }
        String[] parts = value.trim().split("\\s+", 2);
        return handlePerformanceEffect(source, player, id, parts[0], parts.length > 1 ? parts[1] : null);
    }

    private static int handlePerformanceEffect(ServerCommandSource source, ServerPlayerEntity player, String id,
                                               String effectArg, String stateArg) {
        boolean all = "all".equalsIgnoreCase(effectArg);
        SideEffects.Effect effect = all ? null : SideEffects.Effect.parse(effectArg);
        if (!all && effect == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.perf.unknown", "effect", effectArg));
            return 0;
        }
        if (stateArg == null) {
            if (all) return perfBox(player, id);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.perf.get",
                "effect", effectName(effect), "state", stateName(SideEffects.of(id).get(effect))), false);
            return 1;
        }
        SideEffects.State state = SideEffects.State.parse(stateArg);
        if (state == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.perf.bad_state", "state", stateArg));
            return 0;
        }
        if (all) {
            SideEffects.setAll(id, state);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.perf.set_all", "state", stateName(state)), false);
            return 1;
        }
        if (state == SideEffects.State.DELAYED && !effect.canDelay) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.perf.no_delay", "effect", effectName(effect)));
            return 0;
        }
        if (SideEffects.of(id).get(effect) == state) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.perf.already",
                "effect", effectName(effect), "state", stateName(state)), false);
            return 1;
        }
        SideEffects.set(id, effect, state);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.perf.set",
            "effect", effectName(effect), "state", stateName(state)), false);
        return 1;
    }

    private static int perfBox(ServerPlayerEntity player, String id) {
        SideEffects.Settings now = SideEffects.of(id);
        MutableText box = BuildPaliCoreFabricMod.msg("msg.perf.title").formatted(Formatting.GOLD);
        for (SideEffects.Effect e : SideEffects.Effect.values()) {
            MutableText line = Text.literal("\n ");
            SideEffects.State[] shown = e.canDelay ? SideEffects.State.values()
                : new SideEffects.State[]{SideEffects.State.ON, SideEffects.State.OFF};
            for (SideEffects.State s : shown) {
                MutableText opt = Text.literal("[" + stateName(s) + "]");
                if (now.get(e) == s) {
                    opt.formatted(Formatting.GREEN, Formatting.BOLD)
                        .styled(st -> st.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                            BuildPaliCoreFabricMod.msg("msg.perf.current"))));
                } else {
                    opt.formatted(Formatting.GRAY)
                        .styled(st -> st.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                                "/bp system configuration performance." + e.id() + " " + s.id()))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                BuildPaliCoreFabricMod.msg("msg.perf.change_to", "state", stateName(s)))));
                }
                line.append(opt).append(" ");
            }
            line.append(Text.literal(effectName(e)).formatted(Formatting.WHITE))
                .append(Text.literal(" - ").formatted(Formatting.DARK_GRAY))
                .append(BuildPaliCoreFabricMod.msg("msg.perf.effect." + e.id() + ".desc").formatted(Formatting.GRAY));
            box.append(line);
        }
        player.sendMessage(box, false);
        return 1;
    }

    private static int handleOutput(ServerCommandSource source, String id, String value) {
        if (value == null || value.trim().isEmpty()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.entry", "key", "output",
                "value", PlayerOutput.of(id).describe()), false);
            return 1;
        }
        if ("reset".equalsIgnoreCase(value.trim())) {
            PlayerOutput.reset(id);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.output.reset"), false);
            return 1;
        }
        source.sendError(BuildPaliCoreFabricMod.msg("msg.sys.config.invalid", "key", "output", "value", value,
            "reason", "reset, or set output.alias_expand / output.result / output.coalesce / output.progress / output.error_hints"));
        return 0;
    }

    private static int handleOutputField(ServerCommandSource source, String id, String field, String value) {
        OutputPolicy cur = PlayerOutput.of(id);
        String key = "output." + field;
        if (value == null || value.trim().isEmpty()) {
            String shown = switch (field) {
                case "alias_expand" -> cur.aliasExpand().id();
                case "result" -> cur.result().id();
                case "coalesce" -> cur.coalesce() ? "on" : "off";
                case "progress" -> cur.progress().id();
                case "error_hints" -> cur.errorHints() ? "on" : "off";
                default -> "";
            };
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.entry", "key", key, "value", shown), false);
            return 1;
        }
        OutputPolicy next = null;
        String shown = null;
        String allowed = "";
        switch (field) {
            case "alias_expand" -> {
                allowed = "first, always, off";
                OutputPolicy.AliasExpand parsed = OutputPolicy.AliasExpand.parse(value);
                if (parsed != null) { next = cur.withAliasExpand(parsed); shown = parsed.id(); }
            }
            case "result" -> {
                allowed = "summary, verbose, off";
                OutputPolicy.ResultDetail parsed = OutputPolicy.ResultDetail.parse(value);
                if (parsed != null) { next = cur.withResult(parsed); shown = parsed.id(); }
            }
            case "progress" -> {
                allowed = "actionbar, chat, off";
                OutputPolicy.ProgressDisplay parsed = OutputPolicy.ProgressDisplay.parse(value);
                if (parsed != null) { next = cur.withProgress(parsed); shown = parsed.id(); }
            }
            case "coalesce" -> {
                allowed = "on, off, toggle";
                Boolean parsed = parseOnOffToggle(value, cur.coalesce());
                if (parsed != null) { next = cur.withCoalesce(parsed); shown = parsed ? "on" : "off"; }
            }
            case "error_hints" -> {
                allowed = "on, off, toggle";
                Boolean parsed = parseOnOffToggle(value, cur.errorHints());
                if (parsed != null) { next = cur.withErrorHints(parsed); shown = parsed ? "on" : "off"; }
            }
            default -> { }
        }
        if (next == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.sys.config.invalid", "key", key, "value", value, "reason", allowed));
            return 0;
        }
        PlayerOutput.set(id, next);
        final String valueShown = shown;
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.output.config.set", "key", key, "value", valueShown), false);
        return 1;
    }

    private static Boolean parseOnOffToggle(String raw, boolean current) {
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "toggle" -> !current;
            case "on", "true" -> Boolean.TRUE;
            case "off", "false" -> Boolean.FALSE;
            default -> null;
        };
    }

    private static String effectName(SideEffects.Effect e) {
        return BuildPaliCoreFabricMod.getLocalizedString("msg.perf.effect." + e.id());
    }

    private static String stateName(SideEffects.State s) {
        return BuildPaliCoreFabricMod.getLocalizedString("msg.perf.state." + s.id());
    }

    public static int info(ServerCommandSource source) {
        FabricLoader loader = FabricLoader.getInstance();
        Runtime rt = Runtime.getRuntime();
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.info",
            "version", version(loader, "buildpali-core"), "mc", version(loader, "minecraft"),
            "java", System.getProperty("java.version"),
            "used", String.valueOf((rt.totalMemory() - rt.freeMemory()) >> 20), "max", String.valueOf(rt.maxMemory() >> 20),
            "jobs", String.valueOf(PlayerWorkQueue.getServerActiveJobs().get())), false);
        return 1;
    }

    private static String version(FabricLoader loader, String modId) {
        return loader.getModContainer(modId).map(ModContainer::getMetadata).map(m -> m.getVersion().getFriendlyString()).orElse("-");
    }
}
