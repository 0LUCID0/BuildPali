package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

/**
 * 아이템 개수 선택 모드 핸들러 (CountSelectionHandler)
 * 책임: 마우스 휠 스크롤을 통한 아이템 개수 조절 및 분할 스택 적용 전담
 */
public final class CountSelectionHandler {

    private final MinecraftClient client;
    private final GuiStateManager stateManager;

    public CountSelectionHandler(MinecraftClient client, GuiStateManager stateManager) {
        this.client = client;
        this.stateManager = stateManager;
    }

    public void adjustSelectedCount(double wheelDelta) {
        if (client == null || client.player == null || stateManager.dragStartSlot < 0) return;
        ItemStack sourceStack = client.player.getInventory().getStack(stateManager.dragStartSlot);
        if (sourceStack.isEmpty()) return;
        int maxCount = sourceStack.getCount();
        int delta = wheelDelta > 0 ? 1 : -1;
        stateManager.selectedCount = Math.max(1, Math.min(maxCount, stateManager.selectedCount + delta));
    }

    public void applySelectedCount() {
        if (client == null || client.player == null || stateManager.dragStartSlot < 0) {
            stateManager.resetCountSelection();
            return;
        }

        ItemStack sourceStack = client.player.getInventory().getStack(stateManager.dragStartSlot);
        if (sourceStack.isEmpty()) {
            stateManager.resetCountSelection();
            return;
        }

        if (stateManager.dragState.isEmpty()) {
            int count = Math.min(stateManager.selectedCount, sourceStack.getCount());
            ItemStack picked = sourceStack.split(count);
            stateManager.dragState.set(picked);
        }

        stateManager.resetCountSelection();
    }
}
