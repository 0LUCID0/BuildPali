package dev.buildpali.gui.platform.fabric.v1_21_1.client.inventory;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.EnchantmentScreenHandler;
import net.minecraft.screen.ScreenHandlerContext;
import net.minecraft.util.math.random.Random;

import java.util.List;
import java.util.stream.Stream;

/**
 * Enchanting table screen that offers enchantments for a chosen bookshelf power (0-15), used by the functional
 * blocks panel.
 */
public class CustomEnchantmentScreenHandler extends EnchantmentScreenHandler {
    private final int customPower;
    private final PlayerEntity owner;

    public CustomEnchantmentScreenHandler(int syncId, PlayerInventory playerInventory, ScreenHandlerContext context, int customPower) {
        super(syncId, playerInventory, context);
        this.customPower = Math.max(0, Math.min(15, customPower));
        this.owner = playerInventory.player;
    }

    @Override
    public void onContentChanged(Inventory inventory) {
        ItemStack stack = inventory.getStack(0);
        Random random = Random.create();

        if (stack.isEmpty()) {
            for (int i = 0; i < 3; i++) {
                this.enchantmentPower[i] = 0;
                this.enchantmentId[i] = -1;
                this.enchantmentLevel[i] = -1;
            }
            super.sendContentUpdates();
            return;
        }

        int enchantPower = this.customPower;
        Registry<Enchantment> registry;
        try {
            registry = owner.getRegistryManager().get(RegistryKeys.ENCHANTMENT);
        } catch (Exception ignored) {
            registry = null;
        }

        for (int i = 0; i < 3; i++) {
            this.enchantmentPower[i] = EnchantmentHelper.calculateRequiredExperienceLevel(random, i, enchantPower, stack);
            this.enchantmentId[i] = -1;
            this.enchantmentLevel[i] = -1;
            if (this.enchantmentPower[i] < i + 1) {
                this.enchantmentPower[i] = 0;
            }
        }

        for (int i = 0; i < 3; i++) {
            if (this.enchantmentPower[i] > 0 && registry != null) {
                Stream<RegistryEntry<Enchantment>> entries =
                    registry.streamEntries().map(entry -> (RegistryEntry<Enchantment>) entry);
                List<EnchantmentLevelEntry> list = EnchantmentHelper.getPossibleEntries(
                    this.enchantmentPower[i],
                    stack,
                    entries
                );
                if (!list.isEmpty()) {
                    EnchantmentLevelEntry entry = list.get(random.nextInt(list.size()));
                    RegistryEntry<Enchantment> enchantmentEntry = entry.enchantment;
                    this.enchantmentId[i] = registry.getRawId(enchantmentEntry.value());
                    this.enchantmentLevel[i] = entry.level;
                }
            }
        }

        super.sendContentUpdates();
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return true;
    }
}
