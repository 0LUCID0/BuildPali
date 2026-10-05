package dev.buildpali.gui.platform.fabric.v1_21_1.client.input.inventory;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 인벤토리 Shift+클릭 빠른 이동(Quick Move) 전담 처리기.
 * 방어구 장착/교환, 핫바 ↔ 메인 인벤토리, 왼손 슬롯 이동 로직을 캡슐화합니다.
 */
@Environment(EnvType.CLIENT)
public final class InventoryQuickMoveHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-inventory-quickmove");

    private InventoryQuickMoveHandler() {}

    /**
     * 방어구 타입별 슬롯 매핑
     * 슬롯 36: 부팅 (FEET)
     * 슬롯 37: 레그 (LEGS)
     * 슬롯 38: 체스트 (CHEST)
     * 슬롯 39: 헬멧 (HEAD)
     * 슬롯 40: 왼손 (OFF_HAND)
     */
    public static int getArmorSlotForItem(ItemStack itemStack) {
        if (itemStack == null || !(itemStack.getItem() instanceof ArmorItem armorItem)) {
            return -1;
        }

        switch (armorItem.getSlotType()) {
            case HEAD:
                return 39; // 헬멧
            case CHEST:
                return 38; // 체스트
            case LEGS:
                return 37; // 레그
            case FEET:
                return 36; // 부팅
            default:
                return -1;
        }
    }

    /**
     * Shift+클릭으로 빠른이동
     * 우선순위: 1. 방어구 입기 → 2. 빈 슬롯/병합 (슬롯 번호순)
     */
    public static void handleQuickMove(PlayerEntity player, int slotIndex) {
        if (player == null) return;
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (slotStack.isEmpty()) return;

        // 방어구는 최우선으로 입기 시도
        if (slotStack.getItem() instanceof ArmorItem) {
            if (moveToArmorSlots(player, slotIndex, slotStack)) {
                LOGGER.debug("Quick moved armor to armor slot");
                return;
            }
        }

        // 방어구 입기 실패하면 다른 처리
        if (slotIndex < 9) {
            // 핫바 → 인벤토리로 이동
            if (!moveToInventoryWithMerge(player, slotIndex, slotStack)) {
                moveToOffhandSlot(player, slotIndex, slotStack);
            }
            LOGGER.debug("Quick moved item from hotbar");
        } else if (slotIndex < 36) {
            // 인벤토리 → 핫바로 이동
            if (!moveToHotbarWithMerge(player, slotIndex, slotStack)) {
                moveToOffhandSlot(player, slotIndex, slotStack);
            }
            LOGGER.debug("Quick moved item from inventory");
        } else {
            // 방어구 (슬롯 36-39) & 왼손 (슬롯 40) → 인벤토리로
            if (slotIndex >= 36 && slotIndex < 40) {
                if (slotStack.getItem() instanceof ArmorItem) {
                    moveToInventory(player, slotIndex, slotStack);
                    LOGGER.debug("Quick moved armor to inventory");
                } else {
                    LOGGER.debug("Cannot move non-armor item from armor slot {}", slotIndex);
                }
            } else if (slotIndex == 40) {
                moveToInventory(player, slotIndex, slotStack);
                LOGGER.debug("Quick moved offhand item to inventory");
            }
        }
    }

    private static boolean moveToInventoryWithMerge(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        int remaining = slotStack.getCount();
        for (int i = 9; i < 36 && remaining > 0; i++) {
            ItemStack invSlot = player.getInventory().getStack(i);
            if (ItemStack.areItemsAndComponentsEqual(invSlot, slotStack)) {
                int spaceLeft = invSlot.getMaxCount() - invSlot.getCount();
                if (spaceLeft > 0) {
                    int toMove = Math.min(spaceLeft, remaining);
                    invSlot.increment(toMove);
                    remaining -= toMove;
                }
            }
        }

        for (int i = 9; i < 36 && remaining > 0; i++) {
            ItemStack invSlot = player.getInventory().getStack(i);
            if (invSlot.isEmpty()) {
                int toMove = Math.min(remaining, slotStack.getMaxCount());
                ItemStack moved = slotStack.copy();
                moved.setCount(toMove);
                player.getInventory().setStack(i, moved);
                remaining -= toMove;
            }
        }

        if (remaining == 0) {
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            return true;
        }

        slotStack.setCount(remaining);
        return false;
    }

    private static boolean moveToHotbarWithMerge(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        int remaining = slotStack.getCount();
        for (int i = 0; i < 9 && remaining > 0; i++) {
            ItemStack hotbarSlot = player.getInventory().getStack(i);
            if (ItemStack.areItemsAndComponentsEqual(hotbarSlot, slotStack)) {
                int spaceLeft = hotbarSlot.getMaxCount() - hotbarSlot.getCount();
                if (spaceLeft > 0) {
                    int toMove = Math.min(spaceLeft, remaining);
                    hotbarSlot.increment(toMove);
                    remaining -= toMove;
                }
            }
        }

        for (int i = 0; i < 9 && remaining > 0; i++) {
            ItemStack hotbarSlot = player.getInventory().getStack(i);
            if (hotbarSlot.isEmpty()) {
                int toMove = Math.min(remaining, slotStack.getMaxCount());
                ItemStack moved = slotStack.copy();
                moved.setCount(toMove);
                player.getInventory().setStack(i, moved);
                remaining -= toMove;
            }
        }

        if (remaining == 0) {
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            return true;
        }

        slotStack.setCount(remaining);
        return false;
    }

    private static boolean moveToArmorSlots(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        if (!(slotStack.getItem() instanceof ArmorItem)) {
            return false;
        }

        int armorSlot = getArmorSlotForItem(slotStack);
        if (armorSlot == -1) {
            return false;
        }

        ItemStack targetSlot = player.getInventory().getStack(armorSlot);

        if (!targetSlot.isEmpty() && ItemStack.areItemsAndComponentsEqual(targetSlot, slotStack)) {
            if (slotStack.getCount() < slotStack.getMaxCount()) {
                ItemStack temp = targetSlot.copy();
                player.getInventory().setStack(armorSlot, slotStack.copy());
                player.getInventory().setStack(slotIndex, temp);
                LOGGER.debug("Swapped {} in armor slot {}", slotStack.getItem(), armorSlot);
                return true;
            } else {
                moveToInventory(player, armorSlot, targetSlot);
                player.getInventory().setStack(armorSlot, slotStack.copy());
                player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
                LOGGER.debug("Unequipped {} from armor slot {}", targetSlot.getItem(), armorSlot);
                return true;
            }
        }

        if (targetSlot.isEmpty()) {
            player.getInventory().setStack(armorSlot, slotStack.copy());
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            LOGGER.debug("Equipped {} to armor slot {}", slotStack.getItem(), armorSlot);
            return true;
        } else {
            ItemStack temp = targetSlot.copy();
            player.getInventory().setStack(armorSlot, slotStack.copy());
            player.getInventory().setStack(slotIndex, temp);
            LOGGER.debug("Swapped {} in armor slot {}", slotStack.getItem(), armorSlot);
            return true;
        }
    }

    private static void moveToOffhandSlot(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        ItemStack offhandSlot = player.getInventory().getStack(40);
        if (offhandSlot.isEmpty()) {
            player.getInventory().setStack(40, slotStack.copy());
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            LOGGER.debug("Moved {} to offhand slot", slotStack.getItem());
        } else if (ItemStack.areItemsAndComponentsEqual(offhandSlot, slotStack)) {
            int spaceLeft = offhandSlot.getMaxCount() - offhandSlot.getCount();
            if (spaceLeft > 0) {
                int toMove = Math.min(spaceLeft, slotStack.getCount());
                offhandSlot.increment(toMove);
                slotStack.decrement(toMove);
                if (slotStack.isEmpty()) {
                    player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
                }
                LOGGER.debug("Merged {} to offhand slot", slotStack.getItem());
            }
        }
    }

    private static void moveToInventory(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        for (int i = 9; i < 36; i++) {
            ItemStack invSlot = player.getInventory().getStack(i);
            if (invSlot.isEmpty()) {
                player.getInventory().setStack(i, slotStack.copy());
                player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
                return;
            }
        }
    }
}
