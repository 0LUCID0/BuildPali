package dev.buildpali.gui.platform.fabric.v1_21_1.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.ModuleAvailabilityRegistry;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.io.IOException;

/**
 * Handles two-way synchronization of editor settings with AI and Core backend configuration files
 * and schedules runtime reload packets in single-player sessions.
 */
public final class EditorBackendSyncManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("BuildPali-BackendSync");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final Path CORE_CONFIG_PATH = Paths.get("config", "buildpali-core.json");
    public static final Path EDITOR_CONFIG_PATH = Paths.get("config", "buildpali-editor-settings.json");
    public static final Path AI_CONFIG_PATH = Paths.get("config", "buildpali", "ai", "config.json");

    public static final String[] PROVIDER_URLS = {
        "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
        "https://api.anthropic.com/v1/chat/completions",
        "https://api.openai.com/v1/chat/completions",
    };
    public static final String[] PROVIDER_MODELS = {"gemini-3.8-flash", "claude-sonnet-5", "gpt-5.6-terra"};

    private static volatile boolean coreDirty;
    private static volatile boolean aiDirty;

    private EditorBackendSyncManager() {}

    public static String readAiApiKey() {
        try (Reader r = Files.newBufferedReader(AI_CONFIG_PATH, StandardCharsets.UTF_8)) {
            JsonObject o = GSON.fromJson(r, JsonObject.class);
            return o != null && o.has("openAiApiKey") && !o.get("openAiApiKey").isJsonNull()
                    ? o.get("openAiApiKey").getAsString()
                    : "";
        } catch (Exception e) {
            return "";
        }
    }

    public static String oldEditorFileKey() {
        try (Reader r = Files.newBufferedReader(EDITOR_CONFIG_PATH, StandardCharsets.UTF_8)) {
            JsonObject o = GSON.fromJson(r, JsonObject.class);
            JsonObject s = o != null && o.has("settings") ? o.getAsJsonObject("settings") : null;
            String k = s != null && s.has("aiApiKey") && !s.get("aiApiKey").isJsonNull()
                    ? s.get("aiApiKey").getAsString()
                    : "";
            return k.isBlank() || k.startsWith("sk-...") ? null : k;
        } catch (Exception e) {
            return null;
        }
    }

    public static String localEndpoint(String url) {
        String u = url == null ? "" : url.trim();
        if (u.isEmpty()) return "http://localhost:11434/api/chat";
        try {
            URI uri = URI.create(u);
            String path = uri.getPath();
            if (path == null || path.isEmpty() || path.equals("/")) {
                String base = u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
                return base + (uri.getPort() == 1234 ? "/v1/chat/completions" : "/api/chat");
            }
        } catch (IllegalArgumentException ignored) {
            // not a URL: left for the AI module to report
        }
        return u;
    }

    public static void syncWithAiBackend(EditorSettingsState state) {
        if (state == null) return;
        try {
            JsonObject obj = new JsonObject();
            if (Files.exists(AI_CONFIG_PATH)) {
                try (Reader r = Files.newBufferedReader(AI_CONFIG_PATH, StandardCharsets.UTF_8)) {
                    JsonObject existing = GSON.fromJson(r, JsonObject.class);
                    if (existing != null) obj = existing;
                }
            }
            state.useLocalLlm = state.selectedAiModel == 3;
            obj.addProperty("useLocalLlm", state.useLocalLlm);
            obj.addProperty("localLlmUrl", localEndpoint(state.localLlmUrl));
            obj.addProperty("localLlmModel", state.localLlmModel != null ? state.localLlmModel : "qwen2.5-coder:7b");
            if (state.aiApiKey != null && !state.aiApiKey.isBlank() && !state.aiApiKey.startsWith("sk-...")) {
                obj.addProperty("openAiApiKey", state.aiApiKey.trim());
            }
            if (state.aiModel != null && !state.aiModel.isBlank()) obj.addProperty("model", state.aiModel.trim());
            obj.addProperty("temperature", state.aiTemperature);
            obj.addProperty("maxTokens", state.aiMaxTokens);
            obj.addProperty("autoExecute", state.aiAutoExecute);
            obj.addProperty("enableChainOfThought", state.aiEnableChainOfThought);
            obj.addProperty("enableFewShot", state.aiEnableFewShot);
            obj.addProperty("baseUrl", state.aiBaseUrl != null ? state.aiBaseUrl : "https://api.openai.com/v1/chat/completions");
            obj.addProperty("localModelsCacheTtlSeconds", state.localModelsCacheTtlSeconds);

            if (writeIfChanged(AI_CONFIG_PATH, obj)) aiDirty = true;
            LOGGER.debug("Synchronized AI settings to {}", AI_CONFIG_PATH);
        } catch (Throwable t) {
            LOGGER.debug("Could not sync AI settings: {}", t.getMessage());
        }
    }

    public static void syncWithCoreBackend(EditorSettingsState state) {
        if (state == null) return;
        try {
            JsonObject obj = new JsonObject();
            if (Files.exists(CORE_CONFIG_PATH)) {
                try (Reader r = Files.newBufferedReader(CORE_CONFIG_PATH, StandardCharsets.UTF_8)) {
                    JsonObject existing = GSON.fromJson(r, JsonObject.class);
                    if (existing != null) obj = existing;
                }
            }
            obj.addProperty("wandItemId", state.wandItemId != null ? state.wandItemId : "minecraft:wooden_axe");
            obj.addProperty("navWandItemId", state.navWandItemId != null ? state.navWandItemId : "minecraft:compass");
            obj.addProperty("rayTraceDistance", state.rayTraceDistance);
            obj.addProperty("includeFluids", state.includeFluids);
            obj.addProperty("tickTimeBudgetMs", state.tickTimeBudgetMs);
            obj.addProperty("historyMaxSize", state.historyMaxSize);
            obj.addProperty("historyMaxUndoCount", state.historyMaxUndoCount);
            obj.addProperty("clipboardMaxBlocks", state.clipboardMaxBlocks);
            obj.addProperty("maxSelectionVolume", state.maxSelectionVolume);

            String[] policies = {"WARN_AND_FALLBACK", "STRICT_FAIL", "SILENT_FALLBACK"};
            int pIdx = Math.clamp(state.unknownMappingPolicy, 0, 2);
            obj.addProperty("unknownMappingPolicy", policies[pIdx]);
            obj.addProperty("unknownMappingFallback", state.unknownMappingFallback != null ? state.unknownMappingFallback : "minecraft:air");

            String[] modes = {"HYBRID", "MEMORY", "DISK"};
            int mIdx = Math.clamp(state.historyPersistenceMode, 0, 2);
            obj.addProperty("historyPersistenceMode", modes[mIdx]);

            if (writeIfChanged(CORE_CONFIG_PATH, obj)) coreDirty = true;
            LOGGER.debug("Synchronized Core settings to {}", CORE_CONFIG_PATH);
        } catch (Throwable t) {
            LOGGER.debug("Could not sync Core settings: {}", t.getMessage());
        }
    }

    public static void applyPendingReloads() {
        if (!coreDirty && !aiDirty) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || !mc.isIntegratedServerRunning() || mc.player == null) return;
        boolean core = coreDirty;
        boolean ai = aiDirty;
        coreDirty = false;
        aiDirty = false;
        mc.execute(() -> {
            if (core) GuiEditorPackets.bpCommand("sys reload");
            if (ai && ModuleAvailabilityRegistry.isAiLoaded()) {
                GuiEditorPackets.bpCommand("ai reload");
            }
        });
    }

    public static boolean writeIfChanged(Path path, JsonObject obj) throws IOException {
        String json = GSON.toJson(obj);
        if (Files.exists(path) && json.equals(Files.readString(path, StandardCharsets.UTF_8))) return false;
        if (path.getParent() != null) Files.createDirectories(path.getParent());
        Files.writeString(path, json, StandardCharsets.UTF_8);
        return true;
    }
}
