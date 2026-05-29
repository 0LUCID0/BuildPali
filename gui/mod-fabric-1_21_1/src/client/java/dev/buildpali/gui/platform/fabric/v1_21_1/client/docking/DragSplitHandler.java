package dev.buildpali.gui.platform.fabric.v1_21_1.client.docking;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import net.minecraft.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 아이템 분할 드래그 처리
 */
public class DragSplitHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-drag-split");

    private final GuiStateManager guiStateManager;

    public DragSplitHandler(GuiStateManager guiStateManager) {
        this.guiStateManager = guiStateManager;
    }

    /**
     * 분할 드래그 시작
     */
    public void startDragSplit(int currentSlot, ItemStack dragStack, ItemStack clipboard) {
        guiStateManager.dragStartSlotForSplit = currentSlot;
        guiStateManager.dragEndSlotForPreview = currentSlot;
        guiStateManager.dragBackupSlots.clear();
        guiStateManager.dragOriginalSlots.clear();

        if (!dragStack.isEmpty()) {
            guiStateManager.dragBackupStack = dragStack.copy();
        } else {
            if (!clipboard.isEmpty()) {
                guiStateManager.dragBackupStack = clipboard.copy();
                guiStateManager.dragState.set(clipboard.copy());
            }
        }
    }

    /**
     * 드래그 위치 업데이트
     */
    public void updateDragPosition(int currentSlot) {
        if (guiStateManager.dragStartSlotForSplit == -1) {
            return;
        }

        if (currentSlot != guiStateManager.dragEndSlotForPreview &&
            !guiStateManager.dragBackupStack.isEmpty()) {
            guiStateManager.dragEndSlotForPreview = currentSlot;
        }
    }

    /**
     * 드래그 종료
     */
    public void endDragSplit() {
        guiStateManager.dragBackupStack = ItemStack.EMPTY;
        guiStateManager.dragBackupSlots.clear();
        guiStateManager.dragOriginalSlots.clear();
        guiStateManager.dragStartSlotForSplit = -1;
        guiStateManager.dragEndSlotForPreview = -1;
    }

    /**
     * 드래그 중인지 확인
     */
    public boolean isDragging() {
        return guiStateManager.dragStartSlotForSplit != -1;
    }
}

