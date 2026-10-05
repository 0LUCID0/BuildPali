package dev.buildpali.gui.platform.fabric.v1_21_1.client.input.inventory;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 인벤토리 더블클릭 아이템 모으기 및 동일 아이템 병합 전담 처리기.
 */
@Environment(EnvType.CLIENT)
public final class InventoryCollectHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-inventory-collect");

    private InventoryCollectHandler() {}

    /**
     * 더블클릭으로 같은 아이템 모으기
     * sourceStack에 남은 공간이 있을 때만 다른 슬롯에서 모음
     */
    public static void handleCollectItems(PlayerEntity player, int slotIndex) {
        if (player == null) return;
        ItemStack sourceStack = player.getInventory().getStack(slotIndex);
        if (sourceStack.isEmpty()) return;

        int maxCount = sourceStack.getMaxCount();

        for (int i = 0; i < 41; i++) {
            if (i == slotIndex) continue;

            sourceStack = player.getInventory().getStack(slotIndex);
            if (sourceStack.getCount() >= maxCount) {
                break;
            }

            ItemStack otherStack = player.getInventory().getStack(i);
            if (otherStack.isEmpty() || !ItemStack.areItemsAndComponentsEqual(otherStack, sourceStack)) {
                continue;
            }

            int spaceLeft = maxCount - sourceStack.getCount();
            if (spaceLeft <= 0) break;

            int toMove = Math.min(spaceLeft, otherStack.getCount());
            if (toMove > 0) {
                sourceStack.increment(toMove);
                otherStack.decrement(toMove);

                player.getInventory().setStack(slotIndex, sourceStack);
                if (otherStack.isEmpty()) {
                    player.getInventory().setStack(i, ItemStack.EMPTY);
                } else {
                    player.getInventory().setStack(i, otherStack);
                }
            }
        }
    }

    /**
     * 더블클릭 아이템 모으기 (커서 기준, 특정 슬롯 제외)
     */
    public static void handleCollectItemsFromCursorExcept(PlayerEntity player, ItemStack cursorItem, int excludeSlot) {
        if (player == null || cursorItem.isEmpty()) return;

        int maxCount = cursorItem.getMaxCount();

        for (int i = 0; i < 41; i++) {
            if (i == excludeSlot) continue;

            if (cursorItem.getCount() >= maxCount) break;

            ItemStack slotStack = player.getInventory().getStack(i);
            if (slotStack.isEmpty() || !ItemStack.areItemsAndComponentsEqual(slotStack, cursorItem)) {
                continue;
            }

            int spaceLeft = maxCount - cursorItem.getCount();
            if (spaceLeft <= 0) break;

            int toMove = Math.min(spaceLeft, slotStack.getCount());
            if (toMove > 0) {
                cursorItem.increment(toMove);
                slotStack.decrement(toMove);

                if (slotStack.isEmpty()) {
                    player.getInventory().setStack(i, ItemStack.EMPTY);
                } else {
                    player.getInventory().setStack(i, slotStack);
                }
            }
        }
    }

    /**
     * 같은 아이템을 가진 슬롯들을 병합 (모으기 완성)
     */
    public static void consolidateSameItems(PlayerEntity player, ItemStack referenceItem, int prioritySlot) {
        if (player == null || referenceItem.isEmpty()) return;

        int maxCount = referenceItem.getMaxCount();

        // 1단계: 우선 슬롯을 먼저 최대로 채우기
        if (prioritySlot >= 0 && prioritySlot < 41) {
            ItemStack priorityStack = player.getInventory().getStack(prioritySlot);

            if (!priorityStack.isEmpty() &&
                ItemStack.areItemsAndComponentsEqual(priorityStack, referenceItem) &&
                priorityStack.getCount() < maxCount) {

                for (int sourceSlot = 0; sourceSlot < 41; sourceSlot++) {
                    if (sourceSlot == prioritySlot) continue;
                    if (priorityStack.getCount() >= maxCount) break;

                    ItemStack sourceStack = player.getInventory().getStack(sourceSlot);
                    if (sourceStack.isEmpty() ||
                        !ItemStack.areItemsAndComponentsEqual(sourceStack, referenceItem)) {
                        continue;
                    }

                    int spaceLeft = maxCount - priorityStack.getCount();
                    int toMove = Math.min(spaceLeft, sourceStack.getCount());

                    if (toMove > 0) {
                        priorityStack.increment(toMove);
                        sourceStack.decrement(toMove);

                        player.getInventory().setStack(prioritySlot, priorityStack);
                        if (sourceStack.isEmpty()) {
                            player.getInventory().setStack(sourceSlot, ItemStack.EMPTY);
                        } else {
                            player.getInventory().setStack(sourceSlot, sourceStack);
                        }
                    }
                }
            }
        }

        // 2단계: 나머지 슬롯들도 순서대로 병합
        for (int targetSlot = 0; targetSlot < 41; targetSlot++) {
            if (targetSlot == prioritySlot) continue;

            ItemStack targetStack = player.getInventory().getStack(targetSlot);
            if (targetStack.isEmpty() || !ItemStack.areItemsAndComponentsEqual(targetStack, referenceItem) || targetStack.getCount() >= maxCount) {
                continue;
            }

            for (int sourceSlot = targetSlot + 1; sourceSlot < 41; sourceSlot++) {
                if (sourceSlot == prioritySlot) continue;

                ItemStack sourceStack = player.getInventory().getStack(sourceSlot);
                if (sourceStack.isEmpty() || !ItemStack.areItemsAndComponentsEqual(sourceStack, referenceItem)) {
                    continue;
                }

                int spaceLeft = maxCount - targetStack.getCount();
                if (spaceLeft <= 0) break;

                int toMove = Math.min(spaceLeft, sourceStack.getCount());
                if (toMove > 0) {
                    targetStack.increment(toMove);
                    sourceStack.decrement(toMove);

                    player.getInventory().setStack(targetSlot, targetStack);
                    if (sourceStack.isEmpty()) {
                        player.getInventory().setStack(sourceSlot, ItemStack.EMPTY);
                    } else {
                        player.getInventory().setStack(sourceSlot, sourceStack);
                    }
                }
            }
        }

        LOGGER.debug("Consolidated same items with priority slot {}: {}", prioritySlot, referenceItem.getItem());
    }

    /**
     * 더블클릭 아이템 모으기 (커서 기준)
     */
    @Deprecated
    public static void handleCollectItemsFromCursor(PlayerEntity player, ItemStack cursorItem) {
        handleCollectItemsFromCursorExcept(player, cursorItem, -1);
    }
}
