package dev.buildpali.gui.platform.fabric.v1_21_1.client.i18n;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

import java.util.HashMap;
import java.util.Map;

/**
 * GUI 텍스트 국제화 시스템
 * 하드코딩된 텍스트를 키로 관리하여 다국어 지원 및 유지보수 용이성 향상
 */
@Environment(EnvType.CLIENT)
public class GuiText {
    private static final Map<String, String> translations = new HashMap<>();

    static {
        // 속성 패널
        translations.put("properties.title", "§l아이템 속성 편집");
        translations.put("properties.title.empty", "§l빈 슬롯 (AIR)");
        translations.put("properties.section.basic", "§6=== 기본 정보 ===");
        translations.put("properties.section.display", "§6=== 표시 정보 ===");
        translations.put("properties.section.enchant", "§6=== 인챈트 ===");
        translations.put("properties.section.nbt", "§6=== NBT 데이터 ===");

        translations.put("properties.field.count", "§e개수:");
        translations.put("properties.field.durability", "§e내구도:");
        translations.put("properties.field.display_name", "§e커스텀 이름:");
        translations.put("properties.field.lore", "§e설명 (Lore):");
        translations.put("properties.field.unbreakable", "§e파괴 불가:");
        translations.put("properties.field.nbt", "§eCustom NBT:");

        translations.put("properties.button.apply", "§l모든 변경사항 적용");
        translations.put("properties.button.add_lore", "+ Lore 추가");
        translations.put("properties.toggle.on", "켜짐");
        translations.put("properties.toggle.off", "꺼짐");
        translations.put("properties.empty.slot", "§7이 슬롯은 비어있습니다.");
        translations.put("properties.empty.enchant", "  없음");

        // 크리에이티브 패널
        translations.put("creative.title", "크리에이티브");
        translations.put("creative.search.placeholder", "검색...");
        translations.put("creative.category.all", "전체");

        // 인벤토리 패널
        translations.put("inventory.title", "인벤토리");
        translations.put("inventory.hotbar", "핫바");

        // 버튼 및 공통
        translations.put("common.close", "X");
        translations.put("common.button.confirm", "확인");
        translations.put("common.button.cancel", "취소");

        // 도킹 시스템
        translations.put("dock.mode.left", "좌측");
        translations.put("dock.mode.right", "우측");
        translations.put("dock.mode.floating", "플로팅");
        translations.put("dock.mode.split", "분할");
    }

    /**
     * 번역 키를 통해 텍스트 가져오기
     */
    public static String get(String key) {
        return translations.getOrDefault(key, key);
    }

    /**
     * 포맷된 텍스트 가져오기
     */
    public static String format(String key, Object... args) {
        String template = get(key);
        return String.format(template, args);
    }
}

