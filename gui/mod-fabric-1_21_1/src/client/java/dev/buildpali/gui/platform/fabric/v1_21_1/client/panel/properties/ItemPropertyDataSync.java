package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.UnbreakableComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * 아이템 속성 데이터 동기화 관리자 (ItemPropertyDataSync)
 * 책임: Minecraft 1.21.1 DataComponentTypes 및 NBT 직렬화/역직렬화, 변경사항 유효성 반영, 해시 기반 외부 변경 감지 전담
 */
public final class ItemPropertyDataSync {

    private ItemPropertyDataSync() {}

    /**
     * 아이템의 컴포넌트 데이터를 에디터 입력 버퍼로 로드
     */
    public static void reloadItemData(ItemStack item, ItemPropertyInputEditor editor) {
        if (editor == null) return;

        if (item == null || item.isEmpty()) {
            editor.setCountInput("0");
            editor.setDamageInput("0");
            editor.setDisplayNameInput("");
            editor.getLoreInputs().clear();
            editor.setNbtInput("");
            editor.setUnbreakableInput(false);
            return;
        }

        editor.setCountInput(String.valueOf(item.getCount()));
        editor.setDamageInput(String.valueOf(item.getDamage()));

        var customName = item.getComponents().get(DataComponentTypes.CUSTOM_NAME);
        editor.setDisplayNameInput(customName != null ? customName.getString() : "");

        editor.getLoreInputs().clear();
        var loreComponent = item.getComponents().get(DataComponentTypes.LORE);
        if (loreComponent != null) {
            for (Text line : loreComponent.lines()) {
                editor.getLoreInputs().add(line.getString());
            }
        }

        NbtComponent nbtComponent = item.getComponents().get(DataComponentTypes.CUSTOM_DATA);
        editor.setNbtInput(nbtComponent != null ? nbtComponent.copyNbt().toString() : "");

        editor.setUnbreakableInput(item.getComponents().getOrDefault(DataComponentTypes.UNBREAKABLE,
            new UnbreakableComponent(false)).showInTooltip());
    }

    /**
     * 에디터의 변경사항을 대상 ItemStack에 검증 후 반영
     */
    public static void applyChanges(ItemStack currentItem, ItemPropertyInputEditor editor) {
        if (currentItem == null || currentItem.isEmpty() || editor == null) return;

        // 1. 개수 적용
        if (ItemPropertyValidator.validateCount(editor.getCountInput(), currentItem)) {
            try {
                currentItem.setCount(Integer.parseInt(editor.getCountInput()));
            } catch (NumberFormatException ignored) {}
        } else {
            editor.setCountInput(String.valueOf(currentItem.getCount()));
        }

        // 2. 내구도 적용
        if (currentItem.isDamageable() && ItemPropertyValidator.validateDurability(editor.getDamageInput(), currentItem)) {
            try {
                int newDurability = Integer.parseInt(editor.getDamageInput());
                int maxDamage = currentItem.getMaxDamage();
                currentItem.setDamage(maxDamage - newDurability);
            } catch (NumberFormatException ignored) {}
        } else if (currentItem.isDamageable()) {
            editor.setDamageInput(String.valueOf(currentItem.getMaxDamage() - currentItem.getDamage()));
        }

        // 3. 커스텀 이름 적용
        if (ItemPropertyValidator.validateDisplayName(editor.getDisplayNameInput())) {
            if (!editor.getDisplayNameInput().isEmpty()) {
                currentItem.set(DataComponentTypes.CUSTOM_NAME, Text.literal(editor.getDisplayNameInput()));
            } else {
                currentItem.remove(DataComponentTypes.CUSTOM_NAME);
            }
        } else {
            var customName = currentItem.getComponents().get(DataComponentTypes.CUSTOM_NAME);
            editor.setDisplayNameInput(customName != null ? customName.getString() : "");
        }

        // 4. Lore 적용
        if (ItemPropertyValidator.validateLore(editor.getLoreInputs())) {
            if (!editor.getLoreInputs().isEmpty()) {
                List<Text> loreLines = new ArrayList<>();
                for (String loreLine : editor.getLoreInputs()) {
                    if (loreLine != null && !loreLine.isEmpty()) {
                        loreLines.add(Text.literal(loreLine));
                    }
                }
                if (!loreLines.isEmpty()) {
                    currentItem.set(DataComponentTypes.LORE, new LoreComponent(loreLines));
                } else {
                    currentItem.remove(DataComponentTypes.LORE);
                }
            } else {
                currentItem.remove(DataComponentTypes.LORE);
            }
        } else {
            editor.getLoreInputs().clear();
            var loreComponent = currentItem.getComponents().get(DataComponentTypes.LORE);
            if (loreComponent != null) {
                for (Text line : loreComponent.lines()) {
                    editor.getLoreInputs().add(line.getString());
                }
            }
        }

        // 5. Unbreakable 적용
        if (editor.isUnbreakableInput()) {
            currentItem.set(DataComponentTypes.UNBREAKABLE, new UnbreakableComponent(true));
        } else {
            currentItem.remove(DataComponentTypes.UNBREAKABLE);
        }

        // 6. Custom NBT 적용
        if (ItemPropertyValidator.validateNbt(editor.getNbtInput())) {
            if (!editor.getNbtInput().isEmpty() && !editor.getNbtInput().equals("{}")) {
                try {
                    NbtCompound nbt = StringNbtReader.parse(editor.getNbtInput());
                    currentItem.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
                } catch (Exception ignored) {}
            }
        } else {
            NbtComponent nbtComponent = currentItem.getComponents().get(DataComponentTypes.CUSTOM_DATA);
            editor.setNbtInput(nbtComponent != null ? nbtComponent.copyNbt().toString() : "");
        }
    }

    /**
     * 외부 변경 감지를 위한 아이템 고유 해시 계산
     */
    public static int computeItemHash(ItemStack item) {
        if (item == null || item.isEmpty()) return 0;

        int hash = 17;
        hash = hash * 31 + item.getItem().hashCode();
        hash = hash * 31 + item.getCount();
        hash = hash * 31 + item.getDamage();

        var components = item.getComponents();

        var customName = components.get(DataComponentTypes.CUSTOM_NAME);
        if (customName != null) {
            hash = hash * 31 + customName.getString().hashCode();
        }

        var lore = components.get(DataComponentTypes.LORE);
        if (lore != null) {
            for (Text line : lore.lines()) {
                hash = hash * 31 + line.getString().hashCode();
            }
        }

        var unbreakable = components.get(DataComponentTypes.UNBREAKABLE);
        if (unbreakable != null) {
            hash = hash * 31 + Boolean.hashCode(unbreakable.showInTooltip());
        }

        var customNbt = components.get(DataComponentTypes.CUSTOM_DATA);
        if (customNbt != null) {
            hash = hash * 31 + customNbt.copyNbt().toString().hashCode();
        }

        var enchantments = item.getEnchantments();
        if (!enchantments.isEmpty()) {
            hash = hash * 31 + enchantments.hashCode();
        }

        return hash;
    }
}
