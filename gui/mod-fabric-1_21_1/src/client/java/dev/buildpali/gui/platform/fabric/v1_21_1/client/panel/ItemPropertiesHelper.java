package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.UnbreakableComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.text.Text;

@Environment(EnvType.CLIENT)
public final class ItemPropertiesHelper {

    public static String countInput = "";
    public static String damageInput = "";
    public static String displayNameInput = "";
    public static final List<String> loreInputs = new ArrayList<>();
    public static String nbtInput = "";
    public static boolean unbreakableInput = false;

    public static int lastItemHash = 0;

    private ItemPropertiesHelper() {}

    public static void reloadItemData(ItemStack item) {
        if (item.isEmpty()) {
            countInput = "0";
            damageInput = "0";
            displayNameInput = "";
            loreInputs.clear();
            nbtInput = "";
            unbreakableInput = false;
            return;
        }

        countInput = String.valueOf(item.getCount());
        damageInput = String.valueOf(item.getDamage());

        var customName = item.getComponents().get(DataComponentTypes.CUSTOM_NAME);
        if (customName != null) {
            displayNameInput = customName.getString();
        } else {
            displayNameInput = "";
        }

        loreInputs.clear();
        var loreComponent = item.getComponents().get(DataComponentTypes.LORE);
        if (loreComponent != null) {
            for (Text line : loreComponent.lines()) {
                loreInputs.add(line.getString());
            }
        }

        NbtComponent nbtComponent = item.getComponents().get(DataComponentTypes.CUSTOM_DATA);
        if (nbtComponent != null) {
            nbtInput = nbtComponent.copyNbt().toString();
        } else {
            nbtInput = "";
        }

        unbreakableInput = item.getComponents().getOrDefault(DataComponentTypes.UNBREAKABLE,
            new UnbreakableComponent(false)).showInTooltip();
    }

    public static int computeItemHash(ItemStack item) {
        if (item.isEmpty()) return 0;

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

    public static boolean checkForExternalChanges(int targetSlot) {
        if (targetSlot < 0 || targetSlot > 40) return false;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return false;

        ItemStack currentItem = client.player.getInventory().getStack(targetSlot);

        int currentHash = computeItemHash(currentItem);
        if (currentHash != lastItemHash) {
            lastItemHash = currentHash;
            reloadItemData(currentItem);
            return true;
        }
        return false;
    }

    public static void applyChanges(ItemStack currentItem, int targetSlot) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || targetSlot == -1 || currentItem.isEmpty()) return;

        if (validateCount(countInput, currentItem)) {
            try {
                int newCount = Integer.parseInt(countInput);
                currentItem.setCount(newCount);
            } catch (NumberFormatException ignored) {}
        } else {
            countInput = String.valueOf(currentItem.getCount());
        }

        if (currentItem.isDamageable() && validateDurability(damageInput, currentItem)) {
            try {
                int newDurability = Integer.parseInt(damageInput);
                int maxDamage = currentItem.getMaxDamage();
                currentItem.setDamage(maxDamage - newDurability);
            } catch (NumberFormatException ignored) {}
        } else if (currentItem.isDamageable()) {
            damageInput = String.valueOf(currentItem.getMaxDamage() - currentItem.getDamage());
        }

        if (validateDisplayName(displayNameInput)) {
            if (!displayNameInput.isEmpty()) {
                currentItem.set(DataComponentTypes.CUSTOM_NAME, Text.literal(displayNameInput));
            } else {
                currentItem.remove(DataComponentTypes.CUSTOM_NAME);
            }
        } else {
            var customName = currentItem.getComponents().get(DataComponentTypes.CUSTOM_NAME);
            displayNameInput = customName != null ? customName.getString() : "";
        }

        if (validateLore(loreInputs)) {
            if (!loreInputs.isEmpty()) {
                List<Text> loreLines = new ArrayList<>();
                for (String loreLine : loreInputs) {
                    if (!loreLine.isEmpty()) {
                        loreLines.add(Text.literal(loreLine));
                    }
                }
                if (!loreLines.isEmpty()) {
                    currentItem.set(DataComponentTypes.LORE,
                        new LoreComponent(loreLines));
                } else {
                    currentItem.remove(DataComponentTypes.LORE);
                }
            } else {
                currentItem.remove(DataComponentTypes.LORE);
            }
        } else {
            loreInputs.clear();
            var loreComponent = currentItem.getComponents().get(DataComponentTypes.LORE);
            if (loreComponent != null) {
                for (Text line : loreComponent.lines()) {
                    loreInputs.add(line.getString());
                }
            }
        }

        if (unbreakableInput) {
            currentItem.set(DataComponentTypes.UNBREAKABLE,
                new UnbreakableComponent(true));
        } else {
            currentItem.remove(DataComponentTypes.UNBREAKABLE);
        }

        if (validateNbt(nbtInput)) {
            if (!nbtInput.isEmpty() && !nbtInput.equals("{}")) {
                try {
                    NbtCompound nbt = StringNbtReader.parse(nbtInput);
                    currentItem.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
                } catch (Exception ignored) {}
            }
        } else {
            NbtComponent nbtComponent = currentItem.getComponents().get(DataComponentTypes.CUSTOM_DATA);
            nbtInput = nbtComponent != null ? nbtComponent.copyNbt().toString() : "";
        }

        client.player.getInventory().setStack(targetSlot, currentItem);
    }

    public static boolean validateCount(String input, ItemStack item) {
        if (input.isEmpty()) return false;
        try {
            int count = Integer.parseInt(input);
            return count > 0 && count <= item.getMaxCount();
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean validateDurability(String input, ItemStack item) {
        if (input.isEmpty()) return false;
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
        return input.length() <= 100;
    }

    public static boolean validateLore(List<String> loreLines) {
        if (loreLines.size() > 20) return false;
        for (String line : loreLines) {
            if (line.length() > 100) return false;
        }
        return true;
    }

    public static boolean validateNbt(String input) {
        if (input.isEmpty() || input.equals("{}")) return true;
        try {
            StringNbtReader.parse(input);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
