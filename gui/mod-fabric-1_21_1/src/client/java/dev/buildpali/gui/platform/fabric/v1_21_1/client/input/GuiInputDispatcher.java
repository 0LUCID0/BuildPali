package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ItemPropertiesPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.menu.MenuBarClickHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuClickHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import net.minecraft.item.ItemStack;
import net.minecraft.client.MinecraftClient;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.integration.CommandBuilder;

/**
 * GUI 입력 디스패처
 * 책임: 모든 입력 이벤트(마우스, 키보드)를 적절한 핸들러로 라우팅만 담당
 */
public class GuiInputDispatcher {

    private final MinecraftClient client;
    private final GuiStateManager stateManager;
    private final CameraController cameraController;
    private final dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager tabStateManager;

    public GuiInputDispatcher(MinecraftClient client, GuiStateManager stateManager,
                              dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager tabStateManager,
                              dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.PanelLayoutManager panelLayoutManager) {
        this.client = client;
        this.stateManager = stateManager;
        this.cameraController = new CameraController(stateManager);
        this.tabStateManager = tabStateManager;
    }

    /**
     * 마우스 클릭 이벤트 라우팅
     */
    public boolean handleMouseClick(double mouseX, double mouseY, int button,
                                   java.util.List<TabManager> tabManagers) {
        stateManager.lastMouseX = mouseX;
        stateManager.lastMouseY = mouseY;

        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer.shouldIgnoreClick()) {
            return true;
        }

        // 1. 속성 패널 클릭
        if (handlePropertiesPanelClick(mouseX, mouseY, tabManagers)) return true;

        // 1-b. 월드 에디터 패널 클릭 (SHAPE/SELECTION/CLIPBOARD/HISTORY/TERRAIN/IO/AI/SETTINGS)
        if (button == 0) {
            if (PanelClickHandler.handleWorldEditorPanelClicks(mouseX, mouseY,
                tabManagers.toArray(new TabManager[0]),
                this::setAllTabManagersFocused)) return true;
        }

        // 2. 기능 블록 패널 클릭
        if (FunctionalBlocksPanel.isCloseButtonClicked(mouseX, mouseY)) {
            FunctionalBlocksPanel.hide();
            return true;
        }
        if (FunctionalBlocksPanel.handleClick(mouseX, mouseY)) return true;

        // 3. 컨텍스트 메뉴 클릭
        if (ContextMenuClickHandler.handleContextMenuClick(mouseX, mouseY, client, this::openPropertiesTab))
            return true;

        // 4. 버튼 클릭
        if (button == 0) {
            // 컨텍스트 메뉴 클릭 처리 (최우선)
            if (dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer.isVisible()) {
                if (!dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer.shouldIgnoreClick()) {
                    int menuItem = dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer.getClickedMenuItem(mouseX, mouseY);
                    if (menuItem >= 0) {
                        handleContextMenuClick(menuItem);
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer.hide();
                        return true;
                    }
                    // 메뉴 밖 클릭 시 닫기
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer.hide();
                }
                return true;
            }

            // 메뉴 바
            if (MenuBarClickHandler.handleMenuClick(mouseX, mouseY, client.textRenderer,
                stateManager, this::handleMenuItemClick)) return true;


            // 기능성 블록 버튼
            if (client.currentScreen != null &&
                PanelClickHandler.handleFunctionalBlockButtonClick(mouseX, mouseY,
                tabManagers.get(1), client.currentScreen.width, client.currentScreen.height)) return true;

            // 손 바꾸기 버튼
            if (PanelClickHandler.handleHandSwapButtonClick(mouseX, mouseY, tabManagers.toArray(new TabManager[0])))
                return true;

            // 크리에이티브 패널 (모든 탭 매니저 전달)
            TabManager leftTabManager = tabManagers.size() > 0 ? tabManagers.get(0) : null;
            TabManager rightTabManager = tabManagers.size() > 3 ? tabManagers.get(3) : null;
            TabManager leftTopTabManager = tabManagers.size() > 1 ? tabManagers.get(1) : null;
            TabManager leftBottomTabManager = tabManagers.size() > 2 ? tabManagers.get(2) : null;
            TabManager rightTopTabManager = tabManagers.size() > 4 ? tabManagers.get(4) : null;
            TabManager rightBottomTabManager = tabManagers.size() > 5 ? tabManagers.get(5) : null;

            // 좌측 크리에이티브 패널 체크
            if (CreativePanelClickHandler.handleCreativeItemClick(mouseX, mouseY, button,
                leftTabManager, null, client.textRenderer, this::setAllTabManagersFocused)) return true;
            if (CreativePanelClickHandler.handleCreativeItemClick(mouseX, mouseY, button,
                leftTopTabManager, null, client.textRenderer, this::setAllTabManagersFocused)) return true;
            if (CreativePanelClickHandler.handleCreativeItemClick(mouseX, mouseY, button,
                leftBottomTabManager, null, client.textRenderer, this::setAllTabManagersFocused)) return true;

            // 우측 크리에이티브 패널 체크
            if (CreativePanelClickHandler.handleCreativeItemClick(mouseX, mouseY, button,
                null, rightTabManager, client.textRenderer, this::setAllTabManagersFocused)) return true;
            if (CreativePanelClickHandler.handleCreativeItemClick(mouseX, mouseY, button,
                null, rightTopTabManager, client.textRenderer, this::setAllTabManagersFocused)) return true;
            if (CreativePanelClickHandler.handleCreativeItemClick(mouseX, mouseY, button,
                null, rightBottomTabManager, client.textRenderer, this::setAllTabManagersFocused)) return true;

            // 탭 클릭
            if (handleTabClicks(mouseX, mouseY, tabManagers)) return true;

            // 마네킹 드래그 시작
            if (handleMannequinDragStart(mouseX, mouseY, tabManagers)) return true;

            // 스크롤바 클릭 처리
            if (tabManagers != null) {
                for (TabManager manager : tabManagers) {
                    if (manager != null) {
                        DockablePanel panel = manager.getActivePanel();
                        if (panel != null && panel.handleScrollbarClick(mouseX, mouseY)) {
                            return true;
                        }
                    }
                }
            }

            // 인벤토리 슬롯 클릭
            if (InventoryPanelClickHandler.handleInventorySlotClicks(mouseX, mouseY, false,
                tabManagers.toArray(new TabManager[0]), client, stateManager,
                () -> MouseCursorManager.lockMouse(client, stateManager),
                this::setAllTabManagersFocused)) return true;

            // 패널 포커싱
            handlePanelFocusing(mouseX, mouseY, tabManagers);

            // ═══ AXIOM 스타일 도구 처리 ═══
            // 패널 영역 외부의 중앙 뷰포트를 좌클릭했을 때 활성 도구를 실행한다.
            if (handleActiveToolClick(mouseX, mouseY)) return true;

        } else if (button == 1) {
            // 좌클릭 드래그 중 우클릭 시 취소
            if (stateManager.dragStartSlotForSplit != -1 && stateManager.dragButton == 0) {
                cancelDragSplit();
                return true;
            }

            // 컨텍스트 메뉴가 열려있으면 닫기
            if (dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer.isVisible()) {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer.hide();
                return true;
            }

            // Ctrl+우클릭: 포커싱 + 컨텍스트 메뉴 표시
            if (net.minecraft.client.gui.screen.Screen.hasControlDown()) {
                int slot = getInventorySlotUnderMouse(mouseX, mouseY, tabManagers);
                if (slot != -1) {
                    // 1. 슬롯 포커싱
                    InventoryClickHandler.setFocusedSlot(slot);

                    // 2. 컨텍스트 메뉴 표시
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer.show(
                        (int) mouseX, (int) mouseY, slot);
                    return true;
                }
            }

            if (InventoryPanelClickHandler.handleInventorySlotClicks(mouseX, mouseY, true,
                tabManagers.toArray(new TabManager[0]), client, stateManager,
                () -> MouseCursorManager.lockMouse(client, stateManager),
                this::setAllTabManagersFocused)) return true;
        } else if (button == 2) {
            if (InventoryPanelClickHandler.handleInventoryWheelClick(mouseX, mouseY,
                tabManagers.toArray(new TabManager[0]), client, stateManager)) return true;
        }

        // 중앙 뷰포트 클릭 시 아이템 버리기 (커서에 아이템이 있을 때)
        if (client != null && client.currentScreen != null && !stateManager.dragState.isEmpty() && button == 0) {
            int centerX = GuiLayoutConstants.LEFT_PANEL_WIDTH;
            int centerY = GuiLayoutConstants.TOOLBAR_HEIGHT;
            int centerWidth = client.currentScreen.width - GuiLayoutConstants.LEFT_PANEL_WIDTH - GuiLayoutConstants.RIGHT_PANEL_WIDTH;
            int centerHeight = client.currentScreen.height - GuiLayoutConstants.TOOLBAR_HEIGHT;

            if (isInCenterArea(mouseX, mouseY, centerX, centerY, centerWidth, centerHeight)) {
                if (client.player != null) {
                    ItemStack toDrop = stateManager.dragState.getStack().copy();
                    client.player.dropItem(toDrop, true);
                    stateManager.dragState.clear();
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * 마우스 드래그 이벤트 라우팅
     */
    public boolean handleMouseDrag(double mouseX, double mouseY, int button,
                                   java.util.List<TabManager> tabManagers) {
        // 탭 드래그 처리
        if (stateManager.isDraggingTab && stateManager.draggedTabManager != null) {
            int sw = client.getWindow().getScaledWidth();
            int sh = client.getWindow().getScaledHeight();
            TabDragHandler dragHandler = new TabDragHandler(stateManager, sw, sh,
                GuiLayoutConstants.TOOLBAR_HEIGHT, GuiLayoutConstants.TAB_BAR_HEIGHT,
                GuiLayoutConstants.LEFT_PANEL_WIDTH, GuiLayoutConstants.RIGHT_PANEL_WIDTH);
            dragHandler.updateDraggedTabPosition(mouseX, mouseY);
            return true;
        }

        // 월드에디터 텍스트 필드 드래그 선택(IO 파일명)
        if (tabManagers != null) {
            for (TabManager manager : tabManagers) {
                if (manager == null) continue;
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.handleWorldEditorMouseDrag(mouseX, mouseY, button)) {
                    return true;
                }
            }
        }

        // 마네킹 드래그 처리
        if (stateManager.isDraggingMannequin) {
            double deltaX = mouseX - stateManager.lastDragMouseX;
            stateManager.playerMannequinYaw -= (float)(deltaX * 0.5f); // 마우스 이동에 따라 회전 (방향 반대로 수정)
            stateManager.lastDragMouseX = mouseX;
            return true;
        }

        if (client == null || client.currentScreen == null) {
            return false;
        }

        int centerX = GuiLayoutConstants.LEFT_PANEL_WIDTH;
        int centerY = GuiLayoutConstants.TOOLBAR_HEIGHT;
        int centerWidth = client.currentScreen.width - GuiLayoutConstants.LEFT_PANEL_WIDTH - GuiLayoutConstants.RIGHT_PANEL_WIDTH;
        int centerHeight = client.currentScreen.height - GuiLayoutConstants.TOOLBAR_HEIGHT;

        if (handleInventoryDragSplit(mouseX, mouseY, button, tabManagers)) {
            return true;
        }

        // 스크롤바 드래그 처리
        if (tabManagers != null) {
            for (TabManager manager : tabManagers) {
                if (manager != null) {
                    DockablePanel panel = manager.getActivePanel();
                    if (panel != null) {
                        panel.handleScrollbarDrag(mouseX, mouseY);
                    }
                }
            }
        }

        if (isInCenterArea(mouseX, mouseY, centerX, centerY, centerWidth, centerHeight)) {
            boolean altDown = net.minecraft.client.gui.screen.Screen.hasAltDown();
            boolean isToolActive = EditorState.get().shapePreviewActive && "shape".equals(EditorState.get().activeTool);
            if (altDown || button == 1 || button == 2 || !isToolActive) {
                double dx = mouseX - stateManager.lastMouseX;
                double dy = mouseY - stateManager.lastMouseY;

                if (button == 0) {
                    cameraController.handleRotation(client, mouseX, mouseY);
                } else if (button == 2) {
                    cameraController.handlePan(client, dx, dy);
                } else if (button == 1) {
                    cameraController.handleDolly(client, -dy);
                }

                stateManager.lastMouseX = mouseX;
                stateManager.lastMouseY = mouseY;
                return true;
            }
        }

        return false;
    }

    /**
     * 마우스 스크롤 이벤트 라우팅
     */
    public boolean handleMouseScroll(double mouseX, double mouseY, double vertical,
                                    int centerX, int centerY, int centerWidth, int centerHeight,
                                    java.util.List<TabManager> tabManagers) {
        // 1. ItemPropertiesPanel 스크롤 처리 (최우선)
        if (ItemPropertiesPanel.isVisible()) {
            if (ItemPropertiesPanel.handleScroll(mouseX, mouseY, vertical)) {
                return true;
            }
        }

        // 2. 개수 선택 모드에서 스크롤
        if (stateManager.isSelectingCount) {
            adjustSelectedCount(vertical);
            return true;
        }

        // 3. 핫바 위에서 스크롤: 활성 슬롯 변경 (패널 스크롤보다 우선!)
        // 용도: 플레이어가 사용할 아이템을 빠르게 전환
        if (client != null && client.player != null && tabManagers != null) {
            for (TabManager manager : tabManagers) {
                if (manager != null) {
                    DockablePanel panel = manager.getActivePanel();
                    if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY) {
                        // SlotPositionCalculator를 사용하여 핫바 영역 계산 (중앙 정렬 반영)
                        int[] firstSlotPos = dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.SlotPositionCalculator.getSlotScreenPosition(0, panel);
                        int[] lastSlotPos = dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.SlotPositionCalculator.getSlotScreenPosition(8, panel);

                        if (firstSlotPos != null && lastSlotPos != null) {
                            int SLOT_SIZE = 18;
                            int hotbarStartX = firstSlotPos[0];
                            int hotbarStartY = firstSlotPos[1];
                            int hotbarEndY = hotbarStartY + SLOT_SIZE;
                            int hotbarEndX = lastSlotPos[0] + SLOT_SIZE;

                            // 핫바 영역 위에서만 스크롤 처리
                            if (mouseY >= hotbarStartY && mouseY < hotbarEndY &&
                                mouseX >= hotbarStartX && mouseX < hotbarEndX) {
                                // 핫바 스크롤: 활성 슬롯 변경
                                int currentSlot = client.player.getInventory().selectedSlot;
                                int newSlot = currentSlot - (vertical > 0 ? 1 : -1);
                                newSlot = ((newSlot % 9) + 9) % 9; // 0-8 범위로 정규화
                                client.player.getInventory().selectedSlot = newSlot;
                                return true;
                            }
                        }
                    }
                }
            }
        }

        // 4. 줌 처리 (중앙 영역에서 - 패널 스크롤보다 우선!)
        if (isInCenterArea(mouseX, mouseY, centerX, centerY, centerWidth, centerHeight)) {
            cameraController.handleDolly(client, -vertical);
            return true;
        }

        // 5. 도킹 패널 스크롤 처리 (Shift 키로 가로 스크롤 전환)
        // 핫바와 줌보다 낮은 우선순위로 이동
        if (tabManagers != null) {
            boolean isShiftPressed = net.minecraft.client.gui.screen.Screen.hasShiftDown();
            for (TabManager manager : tabManagers) {
                if (manager != null) {
                    DockablePanel panel = manager.getActivePanel();
                    if (panel != null && panel.isMouseOver(mouseX, mouseY)) {
                        // Shift 누르면 가로 스크롤, 아니면 세로 스크롤
                        if (panel.handleScroll(mouseX, mouseY, vertical, isShiftPressed)) {
                            return true;
                        }
                      }
                  }
              }
          }

        return false;
    }

    /**
     * 마우스 해제 이벤트 라우팅
     */
    public boolean handleMouseRelease(double mouseX, double mouseY, int button,
                                      java.util.List<TabManager> tabManagers) {
        // 탭 드래그 해제 처리
        if (stateManager.isDraggingTab && button == 0) {
            int sw = client.getWindow().getScaledWidth();
            int sh = client.getWindow().getScaledHeight();
            TabDragHandler dragHandler = new TabDragHandler(stateManager, sw, sh,
                GuiLayoutConstants.TOOLBAR_HEIGHT, GuiLayoutConstants.TAB_BAR_HEIGHT,
                GuiLayoutConstants.LEFT_PANEL_WIDTH, GuiLayoutConstants.RIGHT_PANEL_WIDTH);
            dragHandler.endTabDrag(
                tabStateManager.getTabManager("left"),
                tabStateManager.getTabManager("leftTop"),
                tabStateManager.getTabManager("leftBottom"),
                tabStateManager.getTabManager("right"),
                tabStateManager.getTabManager("rightTop"),
                tabStateManager.getTabManager("rightBottom"),
                mouseX, mouseY
            );
            return true;
        }

        // 월드에디터 텍스트 드래그 선택 종료
        if (tabManagers != null) {
            for (TabManager manager : tabManagers) {
                if (manager == null) continue;
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.isWorldEditorPanel()) {
                    panel.handleWorldEditorMouseDrag(mouseX, mouseY, -1);
                }
            }
        }

        // 스크롤바 드래그 종료
        if (tabManagers != null) {
            for (TabManager manager : tabManagers) {
                if (manager != null) {
                    DockablePanel panel = manager.getActivePanel();
                    if (panel != null) {
                        panel.handleScrollbarRelease();
                    }
                }
            }
        }

        // 마네킹 드래그 종료
        if (stateManager.isDraggingMannequin && button == 0) {
            stateManager.isDraggingMannequin = false;
            MouseCursorManager.unlockMouse(client, stateManager);
            return true;
        }

        if (stateManager.isSelectingCount && button == 1) {
            applySelectedCount();
        }

        if (stateManager.dragStartSlotForSplit != -1) {
            applyDragSplit();
        }

        cameraController.disableNoClip(client);
        MouseCursorManager.unlockMouse(client, stateManager);
        return false;
    }

    /**
     * 키 입력 이벤트 라우팅
     *
     * 숫자 키(1-9)의 두 가지 용도:
     * 1. 슬롯이 포커싱된 경우 (lastFocusedSlot >= 0):
     *    해당 포커싱된 슬롯과 핫바 슬롯을 스왑
     * 2. 포커싱된 슬롯 없는 경우:
     *    해당 핫바 슬롯을 활성 슬롯으로 선택
     *
     * Q 키: 아이템 버리기 (포커싱된 슬롯 기준)
     * - Q: 포커싱된 슬롯의 아이템 1개 버리기
     * - Ctrl+Q: 포커싱된 슬롯의 아이템 전체 스택 버리기
     * - 포커싱 없으면: 메인핸드 아이템 버리기
     */
    public boolean handleKeyPress(int keyCode, int scanCode, int modifiers) {
        // 크리에이티브 검색 키 입력 처리
        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PanelContentRenderer.isCreativeSearchActive()) {
            if (keyCode == 259) { // Backspace
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PanelContentRenderer.handleCreativeSearchInput("\b");
                return true;
            } else if (keyCode == 256) { // ESC
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PanelContentRenderer.clearCreativeSearch();
                return true;
            } else if (keyCode == 257 || keyCode == 335) { // Enter / Numpad Enter
                return true;
            }
            // 일반 문자 키 및 숫자 키 등이 게임 핫키를 트리거하지 않도록 소비
            if (keyCode >= 32 && keyCode <= 255) {
                return true;
            }
        }

        // ESC (keyCode 256) — 활성 도구 비활성화
        if (keyCode == 256) {
            EditorState state =
                EditorState.get();
            if (state.shapePreviewActive || !"".equals(state.activeTool)) {
                state.deactivateShapeTool();
                return true;
            }
        }

        // 속성 패널 키 입력 우선 처리
        if (ItemPropertiesPanel.handleKeyPress(keyCode, scanCode)) {
            return true;
        }

        // 월드 에디터 텍스트 입력 필드 (AI 프롬프트 / IO 파일명)
        DockablePanel focusedEditorPanel = getFocusedWorldEditorPanel();
        if (focusedEditorPanel != null && focusedEditorPanel.handleWorldEditorKeyPress(keyCode, scanCode, modifiers)) {
            return true;
        }

        // Ctrl+X, C, V 단축키 (포커싱된 슬롯 대상)
        if (net.minecraft.client.gui.screen.Screen.hasControlDown() && client != null && client.player != null) {
            int focusedSlot = InventoryClickHandler.getFocusedSlot();

            if (focusedSlot >= 0) {
                ItemStack slotStack = client.player.getInventory().getStack(focusedSlot);

                // Ctrl+X (88): 잘라내기
                if (keyCode == 88) {
                    if (!slotStack.isEmpty()) {
                        stateManager.dragState.set(slotStack.copy());
                        client.player.getInventory().setStack(focusedSlot, ItemStack.EMPTY);
                    }
                    return true;
                }

                // Ctrl+C (67): 복사
                if (keyCode == 67) {
                    if (!slotStack.isEmpty()) {
                        ItemStack copied = slotStack.copy();
                        copied.setCount(copied.getMaxCount());
                        stateManager.dragState.set(copied);
                    }
                    return true;
                }

                // Ctrl+V (86): 붙여넣기
                if (keyCode == 86) {
                    if (!stateManager.dragState.isEmpty()) {
                        ItemStack toPaste = stateManager.dragState.getStack().copy();
                        client.player.getInventory().setStack(focusedSlot, toPaste);
                    }
                    return true;
                }
            }
        }

        // ESC 키 (256): 드래그 분배 취소
        if (keyCode == 256) {
            if (stateManager.dragStartSlotForSplit != -1) {
                // 드래그 중이면 취소
                cancelDragSplit();
                return true;
            }
        }

        // Q 키 (81): 아이템 버리기 (포커싱 기준)
        if (keyCode == 81 && client != null && client.player != null) {
            // 포커싱된 슬롯 우선, 없으면 메인핸드
            int focusedSlot = InventoryClickHandler.getFocusedSlot();
            int targetSlot = focusedSlot >= 0
                ? focusedSlot
                : client.player.getInventory().selectedSlot;

            ItemStack targetStack = client.player.getInventory().getStack(targetSlot);

            if (!targetStack.isEmpty()) {
                boolean dropAll = net.minecraft.client.gui.screen.Screen.hasControlDown();

                if (dropAll) {
                    // Ctrl+Q: 전체 스택 버리기
                    client.player.dropItem(targetStack, true);
                    client.player.getInventory().setStack(targetSlot, ItemStack.EMPTY);
                } else {
                    // Q: 1개만 버리기
                    ItemStack toDrop = targetStack.copy();
                    toDrop.setCount(1);
                    client.player.dropItem(toDrop, true);
                    targetStack.decrement(1);
                    if (targetStack.isEmpty()) {
                        client.player.getInventory().setStack(targetSlot, ItemStack.EMPTY);
                    }
                }
                return true;
            }
        }

        // 핫바 슬롯 선택 (1-9 키)
        if (client != null && client.player != null) {
            // 키코드로 슬롯 계산 (1=키49, 2=키50, ..., 9=키57)
            // 또는 숫자패드 (NUM1=키97 등)
            int hotbarSlot = -1;

            if (keyCode >= 49 && keyCode <= 57) {
                // 일반 숫자 키 (1-9)
                hotbarSlot = keyCode - 49; // 0-8
            } else if (keyCode >= 97 && keyCode <= 105) {
                // 숫자패드 (1-9)
                hotbarSlot = keyCode - 97; // 0-8
            }

            if (hotbarSlot >= 0 && hotbarSlot <= 8) {
                // 슬롯이 포커싱되어 있으면 스왑
                int focusedSlot = InventoryClickHandler.getFocusedSlot();
                if (focusedSlot >= 0) {
                    // 포커싱된 슬롯과 핫바 스왑
                    swapInventoryWithHotbar(focusedSlot, hotbarSlot);

                    // 포커싱된 슬롯이 핫바가 아닌 경우에만 핫바 선택 변경
                    if (focusedSlot < 0 || focusedSlot > 8) {
                        client.player.getInventory().selectedSlot = hotbarSlot;
                    }
                    // 핫바끼리 스왑한 경우 핫바 선택 유지

                    return true;
                } else {
                    // 포커싱 없으면 핫바 활성 슬롯 선택
                    client.player.getInventory().selectedSlot = hotbarSlot;
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * 인벤토리 슬롯과 핫바 슬롯을 스왑
     */
    private void swapInventoryWithHotbar(int inventorySlot, int hotbarSlot) {
        if (client == null || client.player == null) return;

        ItemStack inventoryStack = client.player.getInventory().getStack(inventorySlot);
        ItemStack hotbarStack = client.player.getInventory().getStack(hotbarSlot);

        // 스왑 수행
        ItemStack temp = inventoryStack.copy();
        client.player.getInventory().setStack(inventorySlot, hotbarStack.copy());
        client.player.getInventory().setStack(hotbarSlot, temp);

        // 현재 핫바 슬롯으로 자동 전환
        client.player.getInventory().selectedSlot = hotbarSlot;

        // 포커싱 상태 초기화
        InventoryClickHandler.clearFocus();
    }

    /**
     * 문자 입력 이벤트 라우팅
     */
    public boolean handleCharType(char chr, int modifiers) {
        // 크리에이티브 검색박스 타이핑 입력
        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PanelContentRenderer.isCreativeSearchActive()) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PanelContentRenderer.handleCreativeSearchInput(String.valueOf(chr));
            return true;
        }

        // 속성 패널 문자 입력 (현재 포커스된 패널)
        if (ItemPropertiesPanel.handleCharTyped(chr, modifiers)) {
            return true;
        }

        DockablePanel focusedEditorPanel = getFocusedWorldEditorPanel();
        if (focusedEditorPanel != null && focusedEditorPanel.handleWorldEditorCharTyped(chr)) {
            return true;
        }
        return false;
    }

    /**
     * 핫바 슬롯 클릭 처리 (활성 슬롯 선택)
     *
     * 용도: 플레이어가 사용할 아이템을 선택 (노란색 테두리 표시)
     * 저장 위치: client.player.getInventory().selectedSlot
     * 트리거: 일반 클릭 (Ctrl 없이)
     *
     * 제약: 포커싱된 슬롯이 있으면 핫바 선택 금지
     *
     * 참고: Ctrl+클릭은 포커싱(강조)이며 별개의 기능임
     */
    private boolean handleHotbarSlotClick(double mouseX, double mouseY, java.util.List<TabManager> tabManagers) {
        if (client == null || client.player == null) return false;

        // 포커싱된 슬롯이 있으면 핫바 클릭 불가
        if (InventoryClickHandler.getFocusedSlot() >= 0) {
            return false;
        }

        // 인벤토리 패널에서 핫바 찾기
        for (TabManager manager : tabManagers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY) {
                    int inventoryStartX = panel.x + 10;
                    int SLOT_SIZE = 18;
                    int hotbarY = panel.y + 98 + 12;

                    // 9개 핫바 슬롯 확인
                    for (int i = 0; i < 9; i++) {
                        int slotX = inventoryStartX + (i * (SLOT_SIZE + 4));
                        if (mouseX >= slotX && mouseX < slotX + SLOT_SIZE &&
                            mouseY >= hotbarY && mouseY < hotbarY + SLOT_SIZE) {
                            // 활성 슬롯으로 선택
                            client.player.getInventory().selectedSlot = i;
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    // ===== Private Helper Methods =====

    /**
     * 컨텍스트 메뉴 클릭 처리
     *
     * 메뉴 항목:
     * 0: 잘라내기 - 아이템을 커서로 이동
     * 1: 복사 - 아이템 복제 (크리에이티브)
     * 2: 붙여넣기 - 커서 아이템을 슬롯에 복사
     * 3: 복제 - 슬롯 아이템을 최대 스택으로 복제
     * 4: 버리기 - 슬롯 아이템을 월드에 드롭 (Q키와 동일)
     * 5: 제거 - 슬롯 아이템 완전 삭제 (복구 불가)
     * 6: 속성 - 속성 패널 열기
     */
    private void handleContextMenuClick(int menuItem) {
        if (client == null || client.player == null) return;

        int targetSlot = dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer.getTargetSlot();
        if (targetSlot < 0) return;

        ItemStack slotStack = client.player.getInventory().getStack(targetSlot);

        switch (menuItem) {
            case 0: // 잘라내기
                if (!slotStack.isEmpty()) {
                    stateManager.dragState.set(slotStack.copy());
                    client.player.getInventory().setStack(targetSlot, ItemStack.EMPTY);
                }
                break;

            case 1: // 복사
                if (!slotStack.isEmpty()) {
                    ItemStack copied = slotStack.copy();
                    copied.setCount(copied.getMaxCount());
                    stateManager.dragState.set(copied);
                }
                break;

            case 2: // 붙여넣기
                if (!stateManager.dragState.isEmpty()) {
                    ItemStack toPaste = stateManager.dragState.getStack().copy();
                    client.player.getInventory().setStack(targetSlot, toPaste);
                }
                break;

            case 3: // 복제
                if (!slotStack.isEmpty()) {
                    ItemStack duplicated = slotStack.copy();
                    duplicated.setCount(duplicated.getMaxCount());
                    stateManager.dragState.set(duplicated);
                }
                break;

            case 4: // 버리기 (월드에 드롭)
                if (!slotStack.isEmpty()) {
                    client.player.dropItem(slotStack, true);
                    client.player.getInventory().setStack(targetSlot, ItemStack.EMPTY);
                }
                break;

            case 5: // 제거 (완전 삭제)
                client.player.getInventory().setStack(targetSlot, ItemStack.EMPTY);
                // 제거 후에는 더 이상 처리하지 않음
                return;

            case 6: // 속성
                // ========== 속성 패널 열기 (도구 방식: 도킹 패널에 맞춤) ==========
                ItemStack currentStack = client.player.getInventory().getStack(targetSlot);

                // 속성 패널(PROPERTIES) 찾기
                DockablePanel propertiesPanel = findPropertiesPanel();
                if (propertiesPanel != null) {
                    // 도킹 패널 위치/크기에 맞춤 (도구 방식)
                    ItemPropertiesPanel.showWithSize(
                        propertiesPanel.x, propertiesPanel.y,
                        propertiesPanel.width, propertiesPanel.height,
                        currentStack, targetSlot);
                } else {
                    // 속성 패널을 찾지 못하면 화면 중앙에 표시 (폴백)
                    int panelX = (client.currentScreen.width - 400) / 2;
                    int panelY = (client.currentScreen.height - 600) / 2;
                    ItemPropertiesPanel.show(panelX, panelY, currentStack, targetSlot);
                }

                // 슬롯 포커싱
                InventoryClickHandler.setFocusedSlot(targetSlot);
                break;
        }
    }

    private boolean handlePropertiesPanelClick(double mouseX, double mouseY, java.util.List<TabManager> tabManagers) {
        for (TabManager manager : tabManagers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.PROPERTIES &&
                    panel.isMouseOver(mouseX, mouseY)) {
                    return panel.handlePropertiesClick(mouseX, mouseY);
                }
            }
        }
        return false;
    }

    /**
     * 속성 패널(PROPERTIES 타입) 찾기
     */
    private DockablePanel findPropertiesPanel() {
        java.util.List<TabManager> managers = java.util.Arrays.asList(
            tabStateManager.getTabManager("left"),
            tabStateManager.getTabManager("leftTop"),
            tabStateManager.getTabManager("leftBottom"),
            tabStateManager.getTabManager("right"),
            tabStateManager.getTabManager("rightTop"),
            tabStateManager.getTabManager("rightBottom")
        );

        for (TabManager manager : managers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.PROPERTIES) {
                    return panel;
                }
            }
        }
        return null;
    }

    private void openPropertiesTab(net.minecraft.item.ItemStack stack, int slot) {
        TabManager manager = tabStateManager.getTabManager("rightBottom");
        if (manager == null) return;

        DockablePanel panel = getOrCreatePanel(manager, DockablePanel.PanelType.PROPERTIES,
            "속성", GuiLayoutConstants.DOCK_RIGHT_BOTTOM);
        if (panel != null) {
            panel.setPropertiesItem(stack, slot);
        }
    }

    private void handleMenuItemClick(int menuIndex, int itemIndex) {
        if (client == null || client.currentScreen == null) return;

        int screenWidth = client.currentScreen.width;
        int screenHeight = client.currentScreen.height;
        int panelStartY = GuiLayoutConstants.TOOLBAR_HEIGHT + GuiLayoutConstants.TAB_BAR_HEIGHT;
        int panelHeight = screenHeight - panelStartY;

        if (menuIndex == 0) {
            // 도구
            switch (itemIndex) {
                case 0 -> togglePanel("rightBottom", DockablePanel.PanelType.PROPERTIES, "속성", GuiLayoutConstants.DOCK_RIGHT_BOTTOM,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelHeight / 2, screenWidth, panelStartY + panelHeight / 2);
                case 1 -> togglePanel("rightTop", DockablePanel.PanelType.NBT_EDITOR, "NBT", GuiLayoutConstants.DOCK_RIGHT_TOP,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelHeight / 2, screenWidth, panelStartY);
                case 2 -> togglePanel("rightTop", DockablePanel.PanelType.RECIPE_VIEWER, "레시피", GuiLayoutConstants.DOCK_RIGHT_TOP,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelHeight / 2, screenWidth, panelStartY);
                case 3 -> togglePanel("rightTop", DockablePanel.PanelType.ENTITY_MANAGER, "엔티티", GuiLayoutConstants.DOCK_RIGHT_TOP,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelHeight / 2, screenWidth, panelStartY);
                case 4 -> togglePanel("rightTop", DockablePanel.PanelType.MONITORING, "모니터링", GuiLayoutConstants.DOCK_RIGHT_TOP,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelHeight / 2, screenWidth, panelStartY);
                default -> {
                }
            }
        } else if (menuIndex == 1) {
            // 크리에이티브 도구 (8가지)
            switch (itemIndex) {
                case 0 -> togglePanel("leftBottom", DockablePanel.PanelType.BLOCK_HISTORY, "블록 히스토리", GuiLayoutConstants.DOCK_LEFT,
                    GuiLayoutConstants.LEFT_PANEL_WIDTH, panelHeight / 2, 0, panelStartY + panelHeight / 2);
                case 1 -> togglePanel("rightBottom", DockablePanel.PanelType.BLOCK_STATE_INSPECTOR, "블록 상태 검사기", GuiLayoutConstants.DOCK_RIGHT_BOTTOM,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelHeight / 2, screenWidth, panelStartY + panelHeight / 2);
                case 2 -> togglePanel("rightBottom", DockablePanel.PanelType.BLOCK_VIEWPORT_3D, "3D 뷰포트", GuiLayoutConstants.DOCK_RIGHT_BOTTOM,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelHeight / 2, screenWidth, panelStartY + panelHeight / 2);
                case 3 -> togglePanel("leftBottom", DockablePanel.PanelType.GRADIENT_BUILDER, "그라디언트 빌더", GuiLayoutConstants.DOCK_LEFT,
                    GuiLayoutConstants.LEFT_PANEL_WIDTH, panelHeight / 2, 0, panelStartY + panelHeight / 2);
                case 4 -> togglePanel("leftBottom", DockablePanel.PanelType.PALETTE_MANAGER, "팔레트 관리", GuiLayoutConstants.DOCK_LEFT,
                    GuiLayoutConstants.LEFT_PANEL_WIDTH, panelHeight / 2, 0, panelStartY + panelHeight / 2);
                case 5 -> togglePanel("rightBottom", DockablePanel.PanelType.COLOR_FILTER, "색상 필터", GuiLayoutConstants.DOCK_RIGHT_BOTTOM,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelHeight / 2, screenWidth, panelStartY + panelHeight / 2);
                case 6 -> togglePanel("leftBottom", DockablePanel.PanelType.CUSTOM_COLLECTION, "커스텀 컬렉션", GuiLayoutConstants.DOCK_LEFT,
                    GuiLayoutConstants.LEFT_PANEL_WIDTH, panelHeight / 2, 0, panelStartY + panelHeight / 2);
                case 7 -> togglePanel("rightBottom", DockablePanel.PanelType.PROPERTY_FILTER, "속성 필터", GuiLayoutConstants.DOCK_RIGHT_BOTTOM,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelHeight / 2, screenWidth, panelStartY + panelHeight / 2);
                default -> {
                }
            }
        } else if (menuIndex == 2) {
            // 창
            switch (itemIndex) {
                case 0 -> togglePanel("rightTop", DockablePanel.PanelType.INVENTORY, "인벤토리", GuiLayoutConstants.DOCK_RIGHT_TOP,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelHeight, screenWidth, panelStartY);
                case 1 -> togglePanel("left", DockablePanel.PanelType.CREATIVE, "크리에이티브", GuiLayoutConstants.DOCK_LEFT,
                    GuiLayoutConstants.LEFT_PANEL_WIDTH, panelHeight, 0, panelStartY);
                case 2 -> FunctionalBlocksPanel.show(screenWidth / 2 - 125, screenHeight / 2 - 200);
                default -> {
                }
            }
        } else if (menuIndex == 3) {
            // 설정
            if (itemIndex == 2) {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager.toggleTheme();
            }
        }
    }

    private void setAllTabManagersFocused(boolean focused) {
        if (tabStateManager != null) {
            tabStateManager.setAllTabManagersFocused(focused);
        }
    }

    /**
     * 현재 포커스된 월드 에디터 패널을 반환한다.
     */
    private DockablePanel getFocusedWorldEditorPanel() {
        if (tabStateManager == null) return null;
        String[] order = {"left", "leftTop", "leftBottom", "right", "rightTop", "rightBottom"};
        for (String key : order) {
            TabManager manager = tabStateManager.getTabManager(key);
            if (manager == null || !manager.isFocused()) continue;
            DockablePanel panel = manager.getActivePanel();
            if (panel != null && panel.isWorldEditorPanel()) {
                return panel;
            }
        }
        return null;
    }

    private DockablePanel getOrCreatePanel(TabManager manager, DockablePanel.PanelType type,
                                           String title, int dockMode) {
        for (TabManager.Tab tab : manager.getTabs()) {
            if (tab.panel != null && tab.panel.panelType == type) {
                return tab.panel;
            }
        }

        if (client == null || client.currentScreen == null) return null;
        int screenWidth = client.currentScreen.width;
        int screenHeight = client.currentScreen.height;
        int panelStartY = GuiLayoutConstants.TOOLBAR_HEIGHT + GuiLayoutConstants.TAB_BAR_HEIGHT;
        int panelHeight = screenHeight - panelStartY;
        int panelWidth = dockMode == GuiLayoutConstants.DOCK_LEFT
            ? GuiLayoutConstants.LEFT_PANEL_WIDTH
            : GuiLayoutConstants.RIGHT_PANEL_WIDTH;
        int x = dockMode == GuiLayoutConstants.DOCK_LEFT ? 0 : screenWidth - panelWidth;
        int y = dockMode == GuiLayoutConstants.DOCK_RIGHT_BOTTOM ? panelStartY + panelHeight / 2 : panelStartY;
        int height = dockMode == GuiLayoutConstants.DOCK_RIGHT_BOTTOM ? panelHeight / 2 : panelHeight;

        DockablePanel panel = new DockablePanel(panelWidth, height, x, y, dockMode, type);
        manager.addTab(title, panel, true);
        manager.setActiveTab(manager.getTabs().size() - 1);
        return panel;
    }

    private void togglePanel(String managerKey, DockablePanel.PanelType type, String title,
                             int dockMode, int width, int height, int screenWidth, int panelStartY) {
        TabManager manager = tabStateManager.getTabManager(managerKey);
        if (manager == null) return;

        int existingIndex = -1;
        for (int i = 0; i < manager.getTabs().size(); i++) {
            TabManager.Tab tab = manager.getTabs().get(i);
            if (tab.panel != null && tab.panel.panelType == type) {
                existingIndex = i;
                break;
            }
        }

        if (existingIndex != -1) {
            manager.closeTab(existingIndex);
            return;
        }

        int x = dockMode == GuiLayoutConstants.DOCK_LEFT ? 0 : screenWidth - width;
        int y = panelStartY;
        DockablePanel panel = new DockablePanel(width, height, x, y, dockMode, type);
        manager.addTab(title, panel, true);
        manager.setActiveTab(manager.getTabs().size() - 1);
    }

    private boolean handleTabClicks(double mouseX, double mouseY, java.util.List<TabManager> tabManagers) {
        if (tabManagers.size() < 6) return false;
        int width = client.currentScreen.width;
        int height = client.currentScreen.height;
        return MouseClickHandler.handleTabClick(mouseX, mouseY,
            tabManagers.get(0), tabManagers.get(3),
            tabManagers.get(1), tabManagers.get(2),
            tabManagers.get(4), tabManagers.get(5),
            GuiLayoutConstants.TOOLBAR_HEIGHT, GuiLayoutConstants.TAB_BAR_HEIGHT,
            GuiLayoutConstants.LEFT_PANEL_WIDTH, GuiLayoutConstants.RIGHT_PANEL_WIDTH,
            width, height, stateManager);
    }

    private boolean handleMannequinDragStart(double mouseX, double mouseY,
                                             java.util.List<TabManager> tabManagers) {
        for (TabManager manager : tabManagers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY) {
                    if (MouseClickHandler.handleMannequinClick(panel, mouseX, mouseY, stateManager,
                        () -> MouseCursorManager.lockMouse(client, stateManager))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void handlePanelFocusing(double mouseX, double mouseY, java.util.List<TabManager> tabManagers) {
        setAllTabManagersFocused(false);
        for (TabManager manager : tabManagers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.isMouseOver(mouseX, mouseY)) {
                    manager.setFocused(true);
                    break;
                }
            }
        }
    }


    private int getInventorySlotUnderMouse(double mouseX, double mouseY, java.util.List<TabManager> tabManagers) {
        for (TabManager manager : tabManagers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY) {
                    int slot = panel.getClickedSlot(mouseX, mouseY);
                    if (slot != -1) {
                        return slot;
                    }
                }
            }
        }
        return -1;
    }

    private boolean handleInventoryDragSplit(double mouseX, double mouseY, int button,
                                             java.util.List<TabManager> tabManagers) {
        if (button != 0 && button != 1) {
            return false;
        }

        if (stateManager.dragState.isEmpty()) {
            return false;
        }

        // 드래그 시작 전: 슬롯을 찾아야 함
        if (stateManager.dragStartSlotForSplit == -1) {
            int slot = getInventorySlotUnderMouse(mouseX, mouseY, tabManagers);
            if (slot == -1 || slot == 41) {
                return false; // 드래그 시작할 슬롯이 없으면 종료
            }

            // 드래그 시작
            stateManager.dragStartSlotForSplit = slot;
            stateManager.dragEndSlotForPreview = slot;
            stateManager.dragButton = button; // 버튼 저장 (0=좌클릭, 1=우클릭)
            stateManager.dragBackupStack = stateManager.dragState.getStack().copy();
            stateManager.dragOriginalSlots.clear();
            if (client != null && client.player != null) {
                stateManager.dragOriginalSlots.put(slot, client.player.getInventory().getStack(slot).copy());
            }
            return true;
        }

        // 드래그 중: 계속 진행
        if (client != null && client.player != null) {
            int slot = getInventorySlotUnderMouse(mouseX, mouseY, tabManagers);

            // 슬롯이 유효하면 (범위 내)
            if (slot != -1 && slot != 41) {
                // 새로운 슬롯을 방문한 경우
                if (slot != stateManager.dragEndSlotForPreview) {
                    stateManager.dragEndSlotForPreview = slot;

                    // 이미 방문하지 않은 슬롯이면 기록
                    if (!stateManager.dragOriginalSlots.containsKey(slot)) {
                        stateManager.dragOriginalSlots.put(slot, client.player.getInventory().getStack(slot).copy());
                    }
                }
            }

            // 실시간 분배: 현재까지 방문한 슬롯들에 아이템 분배
            applyDragSplitRealtime();
            return true;
        }

        return false;
    }

    /**
     * 드래그 중 실시간으로 아이템 분배
     *
     * 마인크래프트 표준:
     * - 좌클릭 드래그 (button 0): 아이템을 슬롯들에 균등하게 분배
     * - 우클릭 드래그 (button 1): 각 슬롯에 1개씩 배치
     */
    private void applyDragSplitRealtime() {
        if (client == null || client.player == null) return;
        if (stateManager.dragBackupStack.isEmpty()) return;

        java.util.List<Integer> collectedSlots = new java.util.ArrayList<>(stateManager.dragOriginalSlots.keySet());
        if (collectedSlots.isEmpty()) return;

        int totalItems = stateManager.dragBackupStack.getCount();
        int maxStackSize = stateManager.dragBackupStack.getMaxCount();

        // 우클릭 드래그 (button == 1): 각 슬롯에 1개씩
        if (stateManager.dragButton == 1) {
            int placedCount = 0;
            java.util.Set<Integer> visitedSlots = new java.util.HashSet<>();

            for (int slot : collectedSlots) {
                if (placedCount >= totalItems) break;
                if (visitedSlots.contains(slot)) {
                    continue;
                }
                visitedSlots.add(slot);

                ItemStack original = stateManager.dragOriginalSlots.get(slot);
                if (original == null) continue;

                // 원본 상태에서 계산: original + 1개
                if (original.isEmpty()) {
                    // 빈 슬롯 -> 1개 배치
                    ItemStack placed = stateManager.dragBackupStack.copy();
                    placed.setCount(1);
                    client.player.getInventory().setStack(slot, placed);
                    placedCount++;
                } else if (ItemStack.areItemsAndComponentsEqual(original, stateManager.dragBackupStack)) {
                    // 같은 아이템 -> original.count + 1 (단, max까지)
                    int newCount = Math.min(original.getCount() + 1, original.getMaxCount());
                    if (newCount > original.getCount()) {
                        // 실제로 1개를 더할 수 있으면
                        ItemStack newStack = stateManager.dragBackupStack.copy();
                        newStack.setCount(newCount);
                        client.player.getInventory().setStack(slot, newStack);
                        placedCount++;
                    } else {
                        // 이미 가득 찬 슬롯은 원본 유지
                        client.player.getInventory().setStack(slot, original.copy());
                    }
                } else {
                    // 다른 아이템이면 원본 유지
                    client.player.getInventory().setStack(slot, original.copy());
                }
            }

            int remaining = totalItems - placedCount;
            if (remaining > 0) {
                ItemStack drag = stateManager.dragBackupStack.copy();
                drag.setCount(remaining);
                stateManager.dragState.set(drag);
            } else {
                stateManager.dragState.clear();
            }
            return;
        }

        // 좌클릭 드래그 (button == 0): 동적 균등 분배
        // 마인크래프트의 정확한 알고리즘:
        // itemsPerSlot = floor(totalItems / slotCount) : 각 슬롯에 분배되는 개수
        // remainingItems = totalItems mod slotCount : 커서에 남는 개수
        // totalItems: 드래그 시작 시 커서의 총 개수
        // slotCount: 방문한 고유 슬롯 개수

        int slotCount = collectedSlots.size();           // 방문한 슬롯 개수
        int itemsPerSlot = totalItems / slotCount;      // 각 슬롯에 분배할 개수
        int remainingItems = totalItems % slotCount;     // 커서에 남을 개수

        // 최대 스택 크기 초과 체크
        int totalPlaced = 0;
        java.util.Set<Integer> visitedSlots = new java.util.HashSet<>();


        for (int i = 0; i < collectedSlots.size(); i++) {
            int slot = collectedSlots.get(i);

            // 이미 처리한 슬롯은 건너뛰기
            if (visitedSlots.contains(slot)) {
                continue;
            }
            visitedSlots.add(slot); // 슬롯 방문 기록

            ItemStack original = stateManager.dragOriginalSlots.get(slot);
            if (original == null) continue;

            // 이 슬롯에 배치할 개수
            // 마지막 슬롯에 나머지까지 추가
            int itemsToPlace = itemsPerSlot + (i == collectedSlots.size() - 1 ? remainingItems : 0);

            // 원본 슬롯이 비어있는 경우
            if (original.isEmpty()) {
                // 새로운 스택 생성
                int actualCount = Math.min(itemsToPlace, maxStackSize);
                if (actualCount > 0) {
                    ItemStack placed = stateManager.dragBackupStack.copy();
                    placed.setCount(actualCount);
                    client.player.getInventory().setStack(slot, placed);
                    totalPlaced += actualCount;
                }
            }
            // 원본과 같은 아이템인 경우
            else if (ItemStack.areItemsAndComponentsEqual(original, stateManager.dragBackupStack)) {
                // 기존 개수 + 분배 개수
                int newCount = original.getCount() + itemsToPlace;
                int cappedCount = Math.min(newCount, maxStackSize);
                int actualPlaced = cappedCount - original.getCount();

                ItemStack newStack = stateManager.dragBackupStack.copy();
                newStack.setCount(cappedCount);
                client.player.getInventory().setStack(slot, newStack);
                totalPlaced += actualPlaced;
            }
            // 다른 아이템이면 건너뛰기 (원본 유지)
        }

        // 커서의 남은 아이템 계산
        int cursorRemaining = totalItems - totalPlaced;
        if (cursorRemaining > 0) {
            ItemStack drag = stateManager.dragBackupStack.copy();
            drag.setCount(cursorRemaining);
            stateManager.dragState.set(drag);
        } else {
            stateManager.dragState.clear();
        }
    }

    private void applyDragSplit() {
        // 실시간 분배는 이미 진행 중이었으므로, 마우스 릴리즈 시 상태만 정리
        stateManager.resetDragState();
    }

    private void adjustSelectedCount(double wheelDelta) {
        if (client == null || client.player == null || stateManager.dragStartSlot < 0) return;
        ItemStack sourceStack = client.player.getInventory().getStack(stateManager.dragStartSlot);
        if (sourceStack.isEmpty()) return;
        int maxCount = sourceStack.getCount();
        int delta = wheelDelta > 0 ? 1 : -1;
        stateManager.selectedCount = Math.max(1, Math.min(maxCount, stateManager.selectedCount + delta));
    }

    private void applySelectedCount() {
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

    private boolean isInCenterArea(double mouseX, double mouseY, int centerX, int centerY,
                                   int centerWidth, int centerHeight) {
        return mouseX >= centerX && mouseX < centerX + centerWidth &&
               mouseY >= centerY && mouseY < centerY + centerHeight;
    }

    /**
     * AXIOM 스타일 활성 도구 처리.
     * 패널 외부 중앙 뷰포트 좌클릭 시 활성 도구를 실행한다.
     *
     * <ul>
     *   <li>shape 도구: 크로스헤어가 가리키는 블록 위치에 도형 배치</li>
     * </ul>
     */
    private boolean handleActiveToolClick(double mouseX, double mouseY) {
        EditorState state =
            EditorState.get();

        if (!state.shapePreviewActive || !"shape".equals(state.activeTool)) return false;
        if (client == null || client.currentScreen == null) return false;

        // 중앙 뷰포트 영역인지 확인 (패널이 없는 중간 영역)
        int centerX = GuiLayoutConstants.LEFT_PANEL_WIDTH;
        int centerY = GuiLayoutConstants.TOOLBAR_HEIGHT;
        int centerWidth  = client.currentScreen.width  - GuiLayoutConstants.LEFT_PANEL_WIDTH - GuiLayoutConstants.RIGHT_PANEL_WIDTH;
        int centerHeight = client.currentScreen.height - GuiLayoutConstants.TOOLBAR_HEIGHT;
        if (!isInCenterArea(mouseX, mouseY, centerX, centerY, centerWidth, centerHeight)) return false;

        // 크로스헤어 타겟 블록 위치 읽기
        net.minecraft.util.hit.HitResult hit = client.crosshairTarget;
        if (!(hit instanceof net.minecraft.util.hit.BlockHitResult bhr)) return false;
        if (bhr.getType() == net.minecraft.util.hit.HitResult.Type.MISS) return false;

        net.minecraft.util.math.BlockPos pos = bhr.getBlockPos();

        // 도형 명령 전송 — 클릭된 블록 위치를 중심으로
        CommandBuilder.placeShapeAtPos(
            state.shapePreviewType,
            state.shapePreviewMaterial,
            state.shapePreviewRadius,
            state.shapePreviewHeight,
            pos.getX(), pos.getY(), pos.getZ()
        );

        return true; // 클릭 소비
    }

    /**
     * 드래그 분배 취소 (ESC 키 또는 우클릭)
     */
    private void cancelDragSplit() {
        if (stateManager.dragStartSlotForSplit != -1 && client != null && client.player != null) {
            // 원본 슬롯 상태로 복원
            for (java.util.Map.Entry<Integer, ItemStack> entry : stateManager.dragOriginalSlots.entrySet()) {
                client.player.getInventory().setStack(entry.getKey(), entry.getValue().copy());
            }
            // 커서에 원래 아이템 복원
            stateManager.dragState.set(stateManager.dragBackupStack.copy());
            // 드래그 상태 초기화
            resetDragState();
        }
    }

    private void resetDragState() {
        stateManager.dragStartSlotForSplit = -1;
        stateManager.dragEndSlotForPreview = -1;
        stateManager.dragButton = -1;
        stateManager.dragBackupStack = ItemStack.EMPTY;
        stateManager.dragOriginalSlots.clear();
    }

    /**
     * 속성 패널에 포커싱된 아이템 정보 전달
     */
    public static void updatePropertiesPanelWithFocusedItem(java.util.List<TabManager> tabManagers,
                                                      int slotIndex, ItemStack itemStack) {
        if (tabManagers == null || itemStack == null || itemStack.isEmpty()) {
            return;
        }

        // 모든 탭 매니저에서 속성 패널 찾기
        for (TabManager manager : tabManagers) {
            if (manager == null) continue;

            // 활성 패널 확인
            DockablePanel activePanel = manager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.PROPERTIES) {
                activePanel.setPropertiesItem(itemStack, slotIndex);
            }

            // 모든 탭 확인 (비활성 탭도 업데이트)
            for (TabManager.Tab tab : manager.getTabs()) {
                if (tab.panel != null && tab.panel.panelType == DockablePanel.PanelType.PROPERTIES) {
                    tab.panel.setPropertiesItem(itemStack, slotIndex);
                }
            }
        }
    }

    public CameraController getCameraController() {
        return this.cameraController;
    }
}


