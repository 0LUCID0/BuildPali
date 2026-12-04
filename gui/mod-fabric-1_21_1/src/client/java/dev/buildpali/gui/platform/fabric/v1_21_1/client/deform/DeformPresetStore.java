package dev.buildpali.gui.platform.fabric.v1_21_1.client.deform;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 사용자 맞춤형 기하 변형 수식 프리셋 저장소 ({@code config/buildpali/presets/user_deform.json}).
 *
 * <p>GUI_SCREEN_SPEC 설계 원칙 2에 따라 제작자가 미리 넣어 둔 프리셋은 일절 제공하지 않으며,
 * 사용자가 직접 저장하거나 프리셋 팩으로 가져온 수식만 표시합니다.</p>
 */
public final class DeformPresetStore {

    public record Preset(String id, String name, String xExpr, String yExpr, String zExpr) {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final List<Preset> USER_PRESETS = new ArrayList<>();
    private static boolean loaded = false;

    private DeformPresetStore() {}

    private static Path presetsDir() {
        try {
            return FabricLoader.getInstance().getConfigDir().resolve("buildpali").resolve("presets");
        } catch (Throwable t) {
            return Path.of("config", "buildpali", "presets");
        }
    }

    private static Path userDeformFile() {
        return presetsDir().resolve("user_deform.json");
    }

    private static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        USER_PRESETS.clear();
        Path dir = presetsDir();
        if (!Files.isDirectory(dir)) return;
        try (var stream = Files.newDirectoryStream(dir, "*.json")) {
            for (Path file : stream) {
                if ("preset_state.json".equals(file.getFileName().toString())) continue;
                try {
                    String raw = Files.readString(file, StandardCharsets.UTF_8);
                    JsonElement parsed = JsonParser.parseString(raw);
                    if (!parsed.isJsonObject()) continue;
                    JsonObject root = parsed.getAsJsonObject();
                    if (!root.has("deform") || !root.get("deform").isJsonObject()) continue;
                    for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("deform").entrySet()) {
                        if (!e.getValue().isJsonObject()) continue;
                        JsonObject d = e.getValue().getAsJsonObject();
                        String x = d.has("x") ? d.get("x").getAsString() : "x";
                        String y = d.has("y") ? d.get("y").getAsString() : "y";
                        String z = d.has("z") ? d.get("z").getAsString() : "z";
                        USER_PRESETS.add(new Preset(file.getFileName() + ":" + e.getKey(), e.getKey(), x, y, z));
                    }
                } catch (Exception ignored) {
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void saveUserDeformFile() {
        try {
            Path file = userDeformFile();
            Files.createDirectories(file.getParent());
            JsonObject root = new JsonObject();
            root.addProperty("buildpali_presets", 1);
            root.addProperty("name", "user_deform");
            JsonObject deform = new JsonObject();
            for (Preset p : USER_PRESETS) {
                JsonObject item = new JsonObject();
                item.addProperty("x", p.xExpr());
                item.addProperty("y", p.yExpr());
                item.addProperty("z", p.zExpr());
                deform.add(p.name(), item);
            }
            root.add("deform", deform);
            Files.writeString(file, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    public static synchronized List<Preset> getPresets() {
        ensureLoaded();
        return Collections.unmodifiableList(new ArrayList<>(USER_PRESETS));
    }

    public static synchronized Preset savePreset(String name, String x, String y, String z) {
        ensureLoaded();
        String cleanName = (name != null && !name.isBlank()) ? name.trim() : GuiText.tr("gui.deform_studio.user_preset", USER_PRESETS.size() + 1).getString();
        String cleanX = (x != null && !x.isBlank()) ? x.trim() : "x";
        String cleanY = (y != null && !y.isBlank()) ? y.trim() : "y";
        String cleanZ = (z != null && !z.isBlank()) ? z.trim() : "z";

        Preset preset = new Preset(UUID.randomUUID().toString(), cleanName, cleanX, cleanY, cleanZ);
        USER_PRESETS.removeIf(p -> p.name().equalsIgnoreCase(cleanName));
        USER_PRESETS.add(preset);
        saveUserDeformFile();
        return preset;
    }

    public static synchronized boolean deletePreset(String id) {
        ensureLoaded();
        boolean removed = USER_PRESETS.removeIf(p -> p.id().equals(id));
        if (removed) saveUserDeformFile();
        return removed;
    }

    public static synchronized int count() {
        ensureLoaded();
        return USER_PRESETS.size();
    }
}
