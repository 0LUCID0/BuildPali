package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.StringNbtReader;

import java.util.List;

/**
 * 아이템 속성 유효성 검증기 (ItemPropertyValidator)
 * 책임: 개수, 내구도, 이름, Lore, NBT 데이터의 형식 및 제약조건 검증 전담
 */
public final class ItemPropertyValidator {

    private ItemPropertyValidator() {}

    public static boolean validateCount(String input, ItemStack item) {
        if (input == null || input.isEmpty() || item == null) return false;
        try {
            int count = Integer.parseInt(input);
            return count > 0 && count <= item.getMaxCount();
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean validateDurability(String input, ItemStack item) {
        if (input == null || input.isEmpty() || item == null) return false;
        if (!item.isDamageable()) return false;
        try {
            int durability = Integer.parseInt(input);
            int maxDamage = item.getMaxDamage();
            return durability >= 0 && durability <= maxDamage;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean validateDisplayName(String input) {
        return input != null && input.length() <= 100;
    }

    public static boolean validateLore(List<String> loreLines) {
        if (loreLines == null || loreLines.size() > 20) return false;
        for (String line : loreLines) {
            if (line != null && line.length() > 100) return false;
        }
        return true;
    }

    public static boolean validateNbt(String input) {
        if (input == null || input.isEmpty() || input.equals("{}")) return true;
        try {
            StringNbtReader.parse(input);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
