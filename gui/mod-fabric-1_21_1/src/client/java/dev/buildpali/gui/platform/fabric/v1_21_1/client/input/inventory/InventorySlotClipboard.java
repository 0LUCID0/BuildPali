package dev.buildpali.gui.platform.fabric.v1_21_1.client.input.inventory;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 인벤토리 슬롯 클립보드(잘라내기, 복사, 붙여넣기, 복제, 삭제) 전담 처리기.
 */
@Environment(EnvType.CLIENT)
public final class InventorySlotClipboard {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-inventory-clipboard");
    private static ItemStack clipboard = ItemStack.EMPTY;

    private InventorySlotClipboard() {}

    public static ItemStack getClipboard() {
        return clipboard;
    }

    public static void cutItem(PlayerEntity player, int slotIndex) {
        if (player == null) return;
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (!slotStack.isEmpty()) {
            clipboard = slotStack.copy();
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            LOGGER.debug("Cut item: {} x{}", clipboard.getItem(), clipboard.getCount());
        }
    }

    public static void copyItem(PlayerEntity player, int slotIndex) {
        if (player == null) return;
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (!slotStack.isEmpty()) {
            clipboard = slotStack.copy();
            LOGGER.debug("Copied item: {} x{}", clipboard.getItem(), clipboard.getCount());
        }
    }

    public static void pasteItem(PlayerEntity player, int slotIndex) {
        if (player == null || clipboard.isEmpty()) return;

        ItemStack clipboardCopy = clipboard.copy();
        int remainingItems = clipboardCopy.getCount();

        // 1. 대상 슬롯에 붙여넣기
        ItemStack targetStack = player.getInventory().getStack(slotIndex);
        if (targetStack.isEmpty()) {
            int maxCount = clipboardCopy.getMaxCount();
            int toPlace = Math.min(remainingItems, maxCount);
            ItemStack stack = clipboard.copy();
            stack.setCount(toPlace);
            player.getInventory().setStack(slotIndex, stack);
            remainingItems -= toPlace;
            LOGGER.debug("Pasted item to slot {}: {} x{}", slotIndex, clipboard.getItem(), toPlace);
        } else if (ItemStack.areItemsAndComponentsEqual(targetStack, clipboard)) {
            int spaceLeft = targetStack.getMaxCount() - targetStack.getCount();
            int toAdd = Math.min(spaceLeft, remainingItems);
            targetStack.increment(toAdd);
            remainingItems -= toAdd;
            LOGGER.debug("Added {} items to slot {}", toAdd, slotIndex);
        } else {
            LOGGER.debug("Cannot paste: different item in slot {}", slotIndex);
            return;
        }

        // 2. 남은 아이템을 빈 슬롯이나 같은 아이템 슬롯에 배치
        for (int i = 0; i < 41 && remainingItems > 0; i++) {
            if (i == slotIndex) continue;

            ItemStack slot = player.getInventory().getStack(i);
            if (slot.isEmpty()) {
                int maxCount = clipboard.getMaxCount();
                int toPlace = Math.min(remainingItems, maxCount);
                ItemStack stack = clipboard.copy();
                stack.setCount(toPlace);
                player.getInventory().setStack(i, stack);
                remainingItems -= toPlace;
                LOGGER.debug("Pasted overflow to slot {}: {} x{}", i, clipboard.getItem(), toPlace);
            } else if (ItemStack.areItemsAndComponentsEqual(slot, clipboard)) {
                int spaceLeft = slot.getMaxCount() - slot.getCount();
                if (spaceLeft > 0) {
                    int toAdd = Math.min(spaceLeft, remainingItems);
                    slot.increment(toAdd);
                    remainingItems -= toAdd;
                    LOGGER.debug("Added {} items to slot {}", toAdd, i);
                }
            }
        }

        // 3. 남은 아이템이 있으면 버리기
        if (remainingItems > 0) {
            ItemStack dropped = clipboard.copy();
            dropped.setCount(remainingItems);
            player.dropItem(dropped, true);
            LOGGER.debug("Dropped {} items (no space): {} x{}", remainingItems, clipboard.getItem(), remainingItems);
        } else {
            LOGGER.debug("Successfully pasted all {} items", clipboard.getCount());
        }
    }

    public static void duplicateItem(PlayerEntity player, int slotIndex) {
        if (player == null) return;
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (slotStack.isEmpty()) return;

        for (int i = 0; i < 41; i++) {
            if (i == slotIndex) continue;
            ItemStack targetSlot = player.getInventory().getStack(i);
            if (targetSlot.isEmpty()) {
                ItemStack duplicated = slotStack.copy();
                player.getInventory().setStack(i, duplicated);
                LOGGER.debug("Duplicated item to slot {}: {} x{}", i, duplicated.getItem(), duplicated.getCount());
                return;
            }
        }
    }

    public static void deleteItem(PlayerEntity player, int slotIndex) {
        if (player == null) return;
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (!slotStack.isEmpty()) {
            LOGGER.debug("Deleted item: {} x{}", slotStack.getItem(), slotStack.getCount());
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
        }
    }
}
