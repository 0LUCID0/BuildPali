package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;

/**
 * GUI 상태 관리 - 모든 GUI 상태를 중앙에서 관리
 */
@Environment(EnvType.CLIENT)
public class GuiStateManager {
    // 카메라/줌
    public float zoom = 1.0f;
    public double lastMouseX = 0;
    public double lastMouseY = 0;
    public boolean isNoClip = false;

    // 인벤토리 드래그 상태
    public final InventoryClickHandler.DraggedItemState dragState = new InventoryClickHandler.DraggedItemState();

    // 개수 선택 드래그
    public int dragStartX = 0;
    public int dragStartSlot = -1;
    public int selectedCount = 0;
    public boolean isSelectingCount = false;

    // 아이템 분할 드래그
    public int dragStartSlotForSplit = -1;
    public int dragEndSlotForPreview = -1;
    public ItemStack dragBackupStack = ItemStack.EMPTY;
    public java.util.Map<Integer, ItemStack> dragBackupSlots = new java.util.HashMap<>();
    public java.util.Map<Integer, ItemStack> dragOriginalSlots = new java.util.HashMap<>();

    // 우클릭 드래그
    public int rightDragStartSlot = -1;
    public int lastRightDragSlot = -1;
    public java.util.Set<Integer> rightDragVisitedSlots = new java.util.HashSet<>();

    // 더블클릭 감지
    public long lastClickSlotTime = 0;
    public int lastClickSlotIndex = -1;

    // 마네킹
    public float playerMannequinYaw = 0.0f;
    public boolean isDraggingMannequin = false;
    public double lastDragMouseX = 0;

    // 마우스 고정
    public boolean isMouseLocked = false;

    // 탭 드래그
    public boolean isDraggingTab = false;
    public TabManager draggedTabManager = null;
    public int draggedTabIndex = -1;

    // 메뉴
    public int openedMenuIndex = -1;

    // 포커싱
    public int lastFocusedSlot = -1;
    public ItemStack lastFocusedItem = ItemStack.EMPTY;

    /**
     * 드래그 상태 초기화
     */
    public void resetDragState() {
        dragBackupStack = ItemStack.EMPTY;
        dragBackupSlots.clear();
        dragOriginalSlots.clear();
        dragStartSlotForSplit = -1;
        dragEndSlotForPreview = -1;
    }

    /**
     * 우클릭 드래그 초기화
     */
    public void resetRightDragState() {
        rightDragStartSlot = -1;
        lastRightDragSlot = -1;
        rightDragVisitedSlots.clear();
    }

    /**
     * 개수 선택 초기화
     */
    public void resetCountSelection() {
        isSelectingCount = false;
        dragStartSlot = -1;
        selectedCount = 0;
    }

    /**
     * 모든 드래그 상태 초기화
     */
    public void resetAllDragStates() {
        resetDragState();
        resetRightDragState();
        resetCountSelection();
        isDraggingTab = false;
        draggedTabManager = null;
        draggedTabIndex = -1;
        isDraggingMannequin = false;
    }
}

