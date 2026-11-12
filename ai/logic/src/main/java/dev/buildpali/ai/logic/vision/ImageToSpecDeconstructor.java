package dev.buildpali.ai.logic.vision;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.ai.logic.analysis.BlockVariantDeriver;
import dev.buildpali.ai.logic.pipeline.artifacts.ArchitecturalStyleSpec;

import java.util.List;
import java.util.Objects;

/**
 * Translates structured visual traits extracted by a Vision-Language Model (VLM)
 * from a photograph or concept sketch into an immutable {@link ArchitecturalStyleSpec}.
 * <p>
 * 하드코딩 0 원칙: 스타일 이름("hanok", "gothic" 등)으로 임의의 블록 조합을 추정하지 않고,
 * VLM이 직접 추출한 블록 ID(JSON 또는 명시 팔레트)만을 변환·유도합니다.
 * </p>
 */
public final class ImageToSpecDeconstructor {

    private ImageToSpecDeconstructor() {}

    /**
     * VLM이 출력한 JSON 명세를 {@link ArchitecturalStyleSpec}으로 역직렬화합니다.
     * 필요한 블록 필드가 비어 있으면 임의의 기본 블록으로 채우지 않고 {@link IllegalArgumentException}을 던집니다.
     */
    public static ArchitecturalStyleSpec fromJson(String vlmJson) {
        if (vlmJson == null || vlmJson.trim().isEmpty()) {
            throw new IllegalArgumentException("VLM JSON specification must not be blank.");
        }
        JsonObject obj = JsonParser.parseString(vlmJson).getAsJsonObject();
        String themeName = rawStr(obj, "themeName", "VLM Extracted Architecture");
        String foundation = requireStr(obj, "foundationBlock");
        String wallPrimary = requireStr(obj, "wallPrimaryBlock");
        String wallAccent = blockStr(obj, "wallAccentBlock", wallPrimary);
        String roofPrimary = requireStr(obj, "roofPrimaryBlock");
        String roofStair = blockStr(obj, "roofStairBlock",
                fallbackDerived(roofPrimary, BlockVariantDeriver.Shape.STAIRS, roofPrimary));
        String pillar = blockStr(obj, "pillarBlock",
                fallbackDerived(wallAccent, BlockVariantDeriver.Shape.PILLAR, wallAccent));
        String window = blockStr(obj, "windowBlock", "minecraft:glass_pane");
        int floorH = obj.has("floorHeight") ? obj.get("floorHeight").getAsInt() : 4;
        int cadence = obj.has("windowCadence") ? obj.get("windowCadence").getAsInt() : 3;
        String roofStyle = rawStr(obj, "roofPitchStyle", "custom");

        return new ArchitecturalStyleSpec(
                themeName, foundation, wallPrimary, wallAccent,
                roofPrimary, roofStair, pillar, window,
                floorH, cadence, roofStyle
        );
    }

    /**
     * VLM 또는 사용자가 추출한 팔레트 목록([기단, 주벽체, 보조벽체, 지붕, 창호])으로부터 사양을 조립합니다.
     * 누락된 형태 변형(계단, 기둥)만 {@link BlockVariantDeriver} 명명 규칙으로 파생합니다.
     */
    public static ArchitecturalStyleSpec fromPalette(String themeName, List<String> palette,
                                                     String roofStyle, int floorHeight, int windowCadence) {
        if (palette == null || palette.size() < 2) {
            throw new IllegalArgumentException("At least foundation and wallPrimary blocks are required in palette.");
        }
        String foundation = normalizeId(palette.get(0));
        String wallPrimary = normalizeId(palette.get(1));
        String wallAccent = palette.size() > 2 ? normalizeId(palette.get(2)) : wallPrimary;
        String roofPrimary = palette.size() > 3 ? normalizeId(palette.get(3)) : wallAccent;
        String window = palette.size() > 4 ? normalizeId(palette.get(4)) : "minecraft:glass_pane";

        String roofStair = fallbackDerived(roofPrimary, BlockVariantDeriver.Shape.STAIRS, roofPrimary);
        String pillar = fallbackDerived(wallAccent, BlockVariantDeriver.Shape.PILLAR, foundation);

        return new ArchitecturalStyleSpec(
                themeName != null ? themeName : "VLM Extracted Architecture",
                foundation, wallPrimary, wallAccent,
                roofPrimary, roofStair, pillar, window,
                floorHeight, windowCadence,
                roofStyle != null ? roofStyle : "custom"
        );
    }

    private static String requireStr(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            throw new IllegalArgumentException("Missing required VLM field: " + key);
        }
        String val = obj.get(key).getAsString().trim();
        if (val.isEmpty()) {
            throw new IllegalArgumentException("Blank VLM field: " + key);
        }
        return normalizeId(val);
    }

    private static String rawStr(JsonObject obj, String key, String fallback) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return fallback;
        }
        String val = obj.get(key).getAsString().trim();
        return val.isEmpty() ? fallback : val;
    }

    private static String blockStr(JsonObject obj, String key, String fallback) {
        String val = rawStr(obj, key, null);
        return val == null ? fallback : normalizeId(val);
    }

    private static String normalizeId(String id) {
        String s = Objects.requireNonNull(id).trim();
        return s.contains(":") ? s : "minecraft:" + s;
    }

    private static String fallbackDerived(String source, BlockVariantDeriver.Shape shape, String fallback) {
        String derived = BlockVariantDeriver.derive(source, shape);
        return derived != null ? derived : fallback;
    }
}
