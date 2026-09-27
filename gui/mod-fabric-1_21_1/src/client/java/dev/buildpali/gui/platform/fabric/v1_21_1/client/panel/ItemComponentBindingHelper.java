package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ComponentEditor.ComponentField;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ComponentEditor.FieldType;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.component.ComponentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.UnbreakableComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * 아이템의 DataComponent 로딩 및 저장 바인딩 헬퍼.
 */
@Environment(EnvType.CLIENT)
public final class ItemComponentBindingHelper {
    private static final Logger LOGGER = LoggerFactory.getLogger("item-component-binding");

    private ItemComponentBindingHelper() {}

    public static void loadFromItem(ItemStack itemStack, List<ComponentField> fields) {
        fields.clear();
        if (itemStack.isEmpty()) {
            return;
        }

        // 이름 (Custom Name)
        if (itemStack.contains(DataComponentTypes.CUSTOM_NAME)) {
            Text customName = itemStack.get(DataComponentTypes.CUSTOM_NAME);
            ComponentField field = new ComponentField(Text.translatable("gui.component_editor.name").getString(),
                customName != null ? customName.getString() : "",
                FieldType.TEXT, DataComponentTypes.CUSTOM_NAME);
            fields.add(field);
        } else {
            ComponentField field = new ComponentField(Text.translatable("gui.component_editor.name").getString(), "",
                FieldType.TEXT, DataComponentTypes.CUSTOM_NAME);
            fields.add(field);
        }

        // 개수 (Max Stack Size)
        if (itemStack.contains(DataComponentTypes.MAX_STACK_SIZE)) {
            Integer maxStack = itemStack.get(DataComponentTypes.MAX_STACK_SIZE);
            ComponentField field = new ComponentField(Text.translatable("gui.component_editor.max_stack").getString(),
                maxStack != null ? String.valueOf(maxStack) : "64",
                FieldType.NUMBER, DataComponentTypes.MAX_STACK_SIZE);
            fields.add(field);
        }

        // 내구도 (Max Damage)
        if (itemStack.contains(DataComponentTypes.MAX_DAMAGE)) {
            Integer maxDamage = itemStack.get(DataComponentTypes.MAX_DAMAGE);
            ComponentField field = new ComponentField(Text.translatable("gui.component_editor.max_durability").getString(),
                maxDamage != null ? String.valueOf(maxDamage) : "0",
                FieldType.NUMBER, DataComponentTypes.MAX_DAMAGE);
            fields.add(field);
        }

        // 손상도 (Damage)
        if (itemStack.contains(DataComponentTypes.DAMAGE)) {
            Integer damage = itemStack.get(DataComponentTypes.DAMAGE);
            ComponentField field = new ComponentField(Text.translatable("gui.component_editor.durability").getString(),
                damage != null ? String.valueOf(damage) : "0",
                FieldType.NUMBER, DataComponentTypes.DAMAGE);
            fields.add(field);
        }

        // 수리 비용 (Repair Cost)
        if (itemStack.contains(DataComponentTypes.REPAIR_COST)) {
            Integer repairCost = itemStack.get(DataComponentTypes.REPAIR_COST);
            ComponentField field = new ComponentField(Text.translatable("gui.component_editor.repair_cost").getString(),
                repairCost != null ? String.valueOf(repairCost) : "0",
                FieldType.NUMBER, DataComponentTypes.REPAIR_COST);
            fields.add(field);
        }

        // 파괴 불가능 (Unbreakable)
        boolean isUnbreakable = itemStack.contains(DataComponentTypes.UNBREAKABLE);
        ComponentField unbreakableField = new ComponentField(Text.translatable("gui.component_editor.unbreakable").getString(),
            isUnbreakable ? "true" : "false",
            FieldType.BOOLEAN, DataComponentTypes.UNBREAKABLE);
        fields.add(unbreakableField);

        // 반짝임 (Enchantment Glint Override)
        boolean hasGlint = itemStack.contains(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE);
        ComponentField glintField = new ComponentField(Text.translatable("gui.component_editor.glint").getString(),
            hasGlint ? "true" : "false",
            FieldType.BOOLEAN, DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE);
        fields.add(glintField);

        // 희귀도 (Rarity)
        String rarity = "COMMON";
        if (itemStack.contains(DataComponentTypes.RARITY)) {
            var rarityComponent = itemStack.get(DataComponentTypes.RARITY);
            if (rarityComponent != null) {
                rarity = rarityComponent.name();
            }
        }
        ComponentField rarityField = new ComponentField(Text.translatable("gui.component_editor.rarity").getString(), rarity,
            FieldType.COMBO, DataComponentTypes.RARITY);
        rarityField.options.add("COMMON");
        rarityField.options.add("UNCOMMON");
        rarityField.options.add("RARE");
        rarityField.options.add("EPIC");
        fields.add(rarityField);

        LOGGER.info("Loaded {} component fields from item", fields.size());
    }

    public static void applyToItem(ItemStack itemStack, List<ComponentField> fields) {
        if (itemStack.isEmpty()) {
            return;
        }

        for (ComponentField field : fields) {
            try {
                applyFieldToItem(itemStack, field);
            } catch (Exception e) {
                LOGGER.error("Failed to apply field {}: {}", field.name, e.getMessage());
            }
        }

        LOGGER.info("Applied {} component changes to item", fields.size());
    }

    @SuppressWarnings("unchecked")
    private static void applyFieldToItem(ItemStack itemStack, ComponentField field) {
        if (field.componentType == DataComponentTypes.CUSTOM_NAME) {
            if (!field.value.isEmpty()) {
                itemStack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(field.value));
            } else {
                itemStack.remove(DataComponentTypes.CUSTOM_NAME);
            }
        } else if (field.componentType == DataComponentTypes.MAX_STACK_SIZE) {
            try {
                int value = Integer.parseInt(field.value);
                itemStack.set((ComponentType<Integer>) field.componentType, value);
            } catch (NumberFormatException ignored) {}
        } else if (field.componentType == DataComponentTypes.MAX_DAMAGE) {
            try {
                int value = Integer.parseInt(field.value);
                itemStack.set((ComponentType<Integer>) field.componentType, value);
            } catch (NumberFormatException ignored) {}
        } else if (field.componentType == DataComponentTypes.DAMAGE) {
            try {
                int value = Integer.parseInt(field.value);
                itemStack.set((ComponentType<Integer>) field.componentType, value);
            } catch (NumberFormatException ignored) {}
        } else if (field.componentType == DataComponentTypes.REPAIR_COST) {
            try {
                int value = Integer.parseInt(field.value);
                itemStack.set((ComponentType<Integer>) field.componentType, value);
            } catch (NumberFormatException ignored) {}
        } else if (field.componentType == DataComponentTypes.UNBREAKABLE) {
            if ("true".equalsIgnoreCase(field.value)) {
                itemStack.set(DataComponentTypes.UNBREAKABLE, new UnbreakableComponent(false));
            } else {
                itemStack.remove(DataComponentTypes.UNBREAKABLE);
            }
        }
    }
}
