package dev.buildpali.gui.platform.fabric.v1_21_1.client.inventory;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * GUI 내부와 외부의 인벤토리 변경을 동기화하는 매니저
 * - GUI에서 변경된 인벤토리를 추적
 * - 외부에서 변경된 인벤토리를 감지
 * - 양쪽 변경사항을 동기화
 */
public class InventorySyncManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-inventory-sync");

    // 마지막으로 동기화된 인벤토리 상태 (변경 감지용)
    private static final Map<Integer, ItemStack> lastSyncedState = new HashMap<>();
    private static PlayerEntity lastSyncedPlayer = null;

    /**
     * 인벤토리 초기 상태 저장
     */
    public static void initializeSync(PlayerEntity player) {
        if (player == null) return;

        lastSyncedPlayer = player;
        lastSyncedState.clear();

        // 현재 인벤토리 전체 저장
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack stack = player.getInventory().getStack(i);
            lastSyncedState.put(i, stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
        }

        LOGGER.debug("Inventory sync initialized for player {}", player.getName().getString());
    }


    /**
     * 드래그 작업 후 전체 인벤토리를 동기화
     */
    public static void syncAfterDrag(PlayerEntity player) {
        if (player == null) return;

        // 현재 인벤토리 상태와 비교
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack currentStack = player.getInventory().getStack(i);
            ItemStack lastStack = lastSyncedState.getOrDefault(i, ItemStack.EMPTY);

            // 변경이 있으면 업데이트
            if (!ItemStack.areEqual(currentStack, lastStack)) {
                if (currentStack.isEmpty()) {
                    lastSyncedState.put(i, ItemStack.EMPTY);
                } else {
                    lastSyncedState.put(i, currentStack.copy());
                }

                LOGGER.debug("Synced slot {}: {}", i, currentStack.isEmpty() ? "EMPTY" : currentStack.getItem());
            }
        }

        LOGGER.debug("Inventory synced after drag operation");
    }

    /**
     * 외부에서 인벤토리가 변경되었는지 감지
     * GUI가 표시되는 동안 주기적으로 호출
     */
    public static void checkForExternalChanges(PlayerEntity player) {
        if (player == null || lastSyncedPlayer == null) return;
        if (!player.equals(lastSyncedPlayer)) return;

        boolean changed = false;

        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack currentStack = player.getInventory().getStack(i);
            ItemStack lastStack = lastSyncedState.getOrDefault(i, ItemStack.EMPTY);

            if (!ItemStack.areEqual(currentStack, lastStack)) {
                LOGGER.trace("External change detected at slot {}: {} -> {}", i,
                           lastStack.isEmpty() ? "EMPTY" : lastStack.getItem(),
                           currentStack.isEmpty() ? "EMPTY" : currentStack.getItem());

                // 마지막 상태 업데이트
                if (currentStack.isEmpty()) {
                    lastSyncedState.put(i, ItemStack.EMPTY);
                } else {
                    lastSyncedState.put(i, currentStack.copy());
                }

                changed = true;
            }
        }

        if (changed) {
            LOGGER.debug("External inventory changes detected and synced");
        }
    }
}

