package dev.buildpali.core.logic.preset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON serializer/deserializer for {@link PresetPack}. Supports:
 * <ul>
 *   <li>Unified v1 format: {@code {"buildpali_presets": 1, "name": "...", ...}}</li>
 *   <li>Alias export format ({@code /bp system alias export}): {@code {"buildpali_aliases": 1, "aliases": {...}}}</li>
 *   <li>Flat string-map alias file ({@code {"name": "command"}})</li>
 * </ul>
 */
public final class PresetPackCodec {

    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Gson COMPACT = new GsonBuilder().disableHtmlEscaping().create();

    private PresetPackCodec() {}

    public static String encode(PresetPack pack) {
        return PRETTY.toJson(toJsonObject(pack));
    }

    public static String encodeCompact(PresetPack pack) {
        return COMPACT.toJson(toJsonObject(pack));
    }

    public static JsonObject toJsonObject(PresetPack pack) {
        JsonObject root = new JsonObject();
        root.addProperty("buildpali_presets", pack.getFormatVersion());
        root.addProperty("name", pack.getName());
        if (pack.getDescription() != null && !pack.getDescription().isEmpty()) {
            root.addProperty("description", pack.getDescription());
        }
        root.add("patterns", PRETTY.toJsonTree(pack.getPatterns()));
        root.add("masks", PRETTY.toJsonTree(pack.getMasks()));
        root.add("deform", PRETTY.toJsonTree(pack.getDeform()));
        root.add("poses", PRETTY.toJsonTree(pack.getPoses()));
        root.add("tools", PRETTY.toJsonTree(pack.getTools()));
        root.add("aliases", PRETTY.toJsonTree(pack.getAliases()));
        if (!pack.getWords().isEmpty()) root.add("words", PRETTY.toJsonTree(pack.getWords()));
        if (!pack.isRootCommands()) root.addProperty("root_commands", false);
        if (!pack.getOffWithMod().isEmpty()) root.addProperty("off_with_mod", pack.getOffWithMod());
        root.add("macros", PRETTY.toJsonTree(pack.getMacros()));
        return root;
    }

    public static PresetPack decode(String json, String fallbackName) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            JsonElement parsed = new JsonParser().parse(json);
            if (!parsed.isJsonObject()) return null;
            JsonObject root = parsed.getAsJsonObject();

            String fallback = fallbackName != null ? fallbackName : "imported";
            if (root.has("buildpali_presets")) {
                PresetPack pack = new PresetPack(
                    stringOr(root, "name", fallback),
                    stringOr(root, "description", ""));
                if (root.get("buildpali_presets").isJsonPrimitive()) {
                    pack.setFormatVersion(root.get("buildpali_presets").getAsInt());
                }
                pack.setPatterns(readStringMap(root, "patterns"));
                pack.setMasks(readStringMap(root, "masks"));
                pack.setDeform(readNestedStringMap(root, "deform"));
                pack.setPoses(readNestedStringMap(root, "poses"));
                pack.setTools(readNestedStringMap(root, "tools"));
                pack.setAliases(readStringMap(root, "aliases"));
                pack.setWords(readStringMap(root, "words"));
                pack.setMacros(readStringListMap(root, "macros"));
                if (root.has("root_commands") && root.get("root_commands").isJsonPrimitive()) {
                    pack.setRootCommands(root.get("root_commands").getAsBoolean());
                }
                pack.setOffWithMod(stringOr(root, "off_with_mod", ""));
                return pack;
            }

            if (root.has("buildpali_aliases") && root.has("aliases")) {
                PresetPack pack = new PresetPack(stringOr(root, "name", fallback), "");
                pack.setAliases(readStringMap(root, "aliases"));
                return pack;
            }

            // Flat legacy alias map (all primitive string values)
            Map<String, String> flat = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                if (e.getValue() == null || !e.getValue().isJsonPrimitive() || !e.getValue().getAsJsonPrimitive().isString()) {
                    return null;
                }
                flat.put(e.getKey(), e.getValue().getAsString());
            }
            if (flat.isEmpty()) return null;
            PresetPack pack = new PresetPack(fallback, "");
            pack.setAliases(flat);
            return pack;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String stringOr(JsonObject obj, String key, String def) {
        JsonElement el = obj.get(key);
        if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
            String s = el.getAsString().trim();
            return s.isEmpty() ? def : s;
        }
        return def;
    }

    private static Map<String, String> readStringMap(JsonObject root, String key) {
        Map<String, String> out = new LinkedHashMap<>();
        JsonElement el = root.get(key);
        if (el == null || !el.isJsonObject()) return out;
        for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
            if (e.getValue() != null && e.getValue().isJsonPrimitive()) {
                out.put(e.getKey(), e.getValue().getAsString());
            }
        }
        return out;
    }

    private static Map<String, Map<String, String>> readNestedStringMap(JsonObject root, String key) {
        Map<String, Map<String, String>> out = new LinkedHashMap<>();
        JsonElement el = root.get(key);
        if (el == null || !el.isJsonObject()) return out;
        for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
            if (e.getValue() == null || !e.getValue().isJsonObject()) continue;
            Map<String, String> nested = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> ne : e.getValue().getAsJsonObject().entrySet()) {
                if (ne.getValue() != null && ne.getValue().isJsonPrimitive()) {
                    nested.put(ne.getKey(), ne.getValue().getAsString());
                }
            }
            out.put(e.getKey(), nested);
        }
        return out;
    }

    private static Map<String, List<String>> readStringListMap(JsonObject root, String key) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        JsonElement el = root.get(key);
        if (el == null || !el.isJsonObject()) return out;
        for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
            if (e.getValue() == null || !e.getValue().isJsonArray()) continue;
            JsonArray arr = e.getValue().getAsJsonArray();
            List<String> list = new ArrayList<>(arr.size());
            for (JsonElement item : arr) {
                if (item != null && item.isJsonPrimitive()) {
                    list.add(item.getAsString());
                }
            }
            out.put(e.getKey(), list);
        }
        return out;
    }
}
