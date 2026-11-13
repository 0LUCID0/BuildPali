package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.docking.DockingSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InventoryClickHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.item.ItemStack;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * GUI 상태 관리 - 모든 GUI 상태를 중앙에서 관리
 */
@Environment(EnvType.CLIENT)
public class GuiStateManager {
    // 도킹 시스템
    public final DockingSystem dockingSystem = new DockingSystem();
    // 카메라/줌
    public float zoom = 1.0f;
    public double lastMouseX = 0;
    public double lastMouseY = 0;
    public boolean isNoClip = false;
    public boolean isViewportFocused = false;
    public boolean wasFlyingBeforeNoClip = false;
    public double lastRawMouseX = 0;
    public double lastRawMouseY = 0;

    // 카메라 상태 저장 (GUI 닫을 때 복원용)
    public int savedCameraPerspective = 0; // 0=1인칭, 1=3인칭 뒤, 2=3인칭 앞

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
    public int dragButton = -1; // 0=좌클릭(균등분배), 1=우클릭(1개씩)
    public ItemStack dragBackupStack = ItemStack.EMPTY;
    public Map<Integer, ItemStack> dragBackupSlots = new HashMap<>();
    public Map<Integer, ItemStack> dragOriginalSlots = new LinkedHashMap<>();

    // 우클릭 드래그
    public int rightDragStartSlot = -1;
    public int lastRightDragSlot = -1;

    // 더블클릭 감지
    // 더블클릭 감지
    public long lastClickSlotTime = 0;
    public int lastClickSlotIndex = -1;
    public boolean isDoubleClickJustDetected = false; // 더블클릭 직후 드래그 방지

    // 마네킹
    public float playerMannequinYaw = 180.0f; // 초기값: 플레이어가 앞을 보도록
    public float playerMannequinPitch = 0.0f; // 고개 위아래 움직임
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

    // 참고:
    // - 핫바 선택 (selectedSlot): client.player.getInventory().selectedSlot에 저장
    //   용도: 플레이어가 사용할 아이템 선택 (1-9 키, 클릭, 스크롤)
    //   시각: 노란색 테두리
    // - 슬롯 포커싱: InventoryClickHandler.getFocusedSlot()에서 관리
    //   용도: 일반 클릭, Ctrl+클릭 모두 통일된 포커싱
    //   시각: 파란색 테두리

    /**
     * 드래그 상태 초기화
     */
    public void resetDragState() {
        dragBackupStack = ItemStack.EMPTY;
        dragBackupSlots.clear();
        dragOriginalSlots.clear();
        dragStartSlotForSplit = -1;
        dragEndSlotForPreview = -1;
        dragButton = -1;
    }

    /**
     * 우클릭 드래그 초기화
     */
    public void resetRightDragState() {
        rightDragStartSlot = -1;
        lastRightDragSlot = -1;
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
