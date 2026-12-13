package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfigLoader;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.server.command.ServerCommandSource;

import java.util.List;
import java.util.Map;

/**
 * {@code /bp system configuration [key] [value]} — BuildPali's settings, the ones in
 * {@code config/buildpali-core.json}: all of them, one, or one changed (saved to the file and
 * in use from the next edit, as after /bp system reload). {@code /bp system info} — WorldEdit's
 * /we version: the versions, memory, and the edits running on the server.
 */
public final class SysConfig {

    private static final Gson GSON = new Gson();

    private SysConfig() {}

    private static JsonObject current() {
        BuildPaliConfig config = BuildPaliCoreFabricMod.getConfig();
        return GSON.toJsonTree(config != null ? config : new BuildPaliConfig()).getAsJsonObject();
    }

    /** The settings a player can read and set: the file's plain values. */
    public static List<String> keys() {
        return current().entrySet().stream().filter(e -> e.getValue().isJsonPrimitive()).map(Map.Entry::getKey).sorted().toList();
    }

    public static int run(ServerCommandSource source, String key, String value) {
        JsonObject json = current();
        if (key == null) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.header", "file", "config/buildpali-core.json"), false);
            for (String k : keys()) {
                String v = json.get(k).getAsString();
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.config.entry", "key", k, "value", v), false);
            }
            return 1;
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
