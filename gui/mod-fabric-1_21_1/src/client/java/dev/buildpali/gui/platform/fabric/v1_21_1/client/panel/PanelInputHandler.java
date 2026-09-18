package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.integration.CommandBuilder;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * 패널 마우스 및 키보드 입력 핸들러
 *
 * 책임:
 * - 월드 에디터 및 속성 편집기 패널 마우스 클릭 처리
 * - 월드 에디터 패널의 텍스트 박스 입력/수정 키 처리 (Ctrl+A, C, V, X 및 방향키/백스페이스)
 * - 인벤토리/마네킹 슬롯 클릭 좌표 해석 및 슬롯 인덱스 반환
 */
@Environment(EnvType.CLIENT)
public class PanelInputHandler {

    private static final int SLOT_SIZE = 18;

    private final DockablePanel panel;
    private final PanelScrollManager scrollManager;

    public PanelInputHandler(DockablePanel panel, PanelScrollManager scrollManager) {
        this.panel = panel;
        this.scrollManager = scrollManager;
    }

    /**
     * 속성 패널 마우스 클릭 처리
     */
    public boolean handlePropertiesClick(double mouseX, double mouseY) {
        if (panel.panelType != DockablePanel.PanelType.PROPERTIES) {
            return false;
        }

        if (ItemPropertiesPanel.isVisible()) {
            return ItemPropertiesPanel.handleClick(mouseX, mouseY);
        }

        return false;
    }

    /**
     * 월드 에디터 패널 클릭 처리
     */
    public boolean handleWorldEditorClick(double mouseX, double mouseY) {
        if (!panel.isWorldEditorPanel()) return false;
        if (!panel.isMouseOver(mouseX, mouseY)) return false;
        WorldEditorPanelState state = panel.getOrCreateWorldEditorState();
        return switch (panel.panelType) {
            case SHAPE     -> WorldEditorPanelRenderer.handleShapeClick(mouseX, mouseY, panel.x, panel.y, panel.width, state);
            case SELECTION -> WorldEditorPanelRenderer.handleSelectionClick(mouseX, mouseY, panel.x, panel.y, panel.width, state);
            case CLIPBOARD -> WorldEditorPanelRenderer.handleClipboardClick(mouseX, mouseY, panel.x, panel.y, panel.width, state);
            case HISTORY   -> WorldEditorPanelRenderer.handleHistoryClick(mouseX, mouseY, panel.x, panel.y, panel.width, state);
            case TERRAIN   -> WorldEditorPanelRenderer.handleTerrainClick(mouseX, mouseY, panel.x, panel.y, panel.width, state);
            case IO        -> WorldEditorPanelRenderer.handleIoClick(mouseX, mouseY, panel.x, panel.y, panel.width, state);
            case AI        -> WorldEditorPanelRenderer.handleAiClick(mouseX, mouseY, panel.x, panel.y, panel.width, state);
            case SETTINGS  -> WorldEditorPanelRenderer.handleSettingsClick(mouseX, mouseY, panel.x, panel.y, panel.width, state);
            case OBJECT    -> WorldEditorPanelRenderer.handleObjectClick(mouseX, mouseY, panel.x, panel.y, panel.width, state);
            default        -> false;
        };
    }

    /**
     * 월드 에디터 텍스트 입력용 키 처리
     */
    public boolean handleWorldEditorKeyPress(int keyCode, int scanCode, int modifiers) {
        if (!panel.isWorldEditorPanel()) return false;
        WorldEditorPanelState state = panel.getOrCreateWorldEditorState();
        boolean ctrl = Screen.hasControlDown();
        boolean shift = Screen.hasShiftDown();

        // ESC: 텍스트 포커스 해제
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (state.aiPromptFocused || state.ioFileNameFocused) {
                state.aiPromptFocused = false;
                state.ioFileNameFocused = false;
                state.ioMouseSelecting = false;
                return true;
            }
            return false;
        }

        // Ctrl+Enter: AI 즉시 실행
        if (panel.panelType == DockablePanel.PanelType.AI && ctrl && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            CommandBuilder.sendAiCommand(
                "",
                state.aiPrompt.isEmpty() ? "build" : state.aiPrompt);
            state.aiStatus = Text.translatable("gui.ai.section.processing").getString();
            return true;
        }

        // Ctrl+S: IO 저장
        if (panel.panelType == DockablePanel.PanelType.IO && ctrl && (keyCode == GLFW.GLFW_KEY_S)) {
            if (state.ioFileName != null && !state.ioFileName.isBlank()) {
                CommandBuilder.sendSchematicSaveCommand(state.ioFileName);
            }
            return true;
        }

        if (panel.panelType == DockablePanel.PanelType.IO && state.ioFileNameFocused) {
            return handleTextFieldKey(keyCode, true, state, ctrl, shift);
        }
        if (panel.panelType == DockablePanel.PanelType.AI && state.aiPromptFocused) {
            return handleTextFieldKey(keyCode, false, state, ctrl, shift);
        }
        return false;
    }

    /**
     * 월드 에디터 텍스트 입력용 문자 처리
     */
    public boolean handleWorldEditorCharTyped(char chr) {
        if (!panel.isWorldEditorPanel()) return false;
        if (chr < 32 || chr == 127) return false;

        WorldEditorPanelState state = panel.getOrCreateWorldEditorState();
        if (panel.panelType == DockablePanel.PanelType.IO && state.ioFileNameFocused) {
            String current = state.ioFileName == null ? "" : state.ioFileName;
            int cursor = Math.max(0, Math.min(state.ioCursorPos, current.length()));
            int selStart = Math.max(0, Math.min(state.ioSelectionStart, current.length()));
            int selEnd = Math.max(0, Math.min(state.ioSelectionEnd, current.length()));
            if (selStart > selEnd) {
                int t = selStart; selStart = selEnd; selEnd = t;
            }
            if (current.length() >= 96) return true;
            if (hasSelection(state.ioSelectionStart, state.ioSelectionEnd)) {
                current = current.substring(0, selStart) + current.substring(selEnd);
                cursor = selStart;
            }
            state.ioFileName = current.substring(0, cursor) + chr + current.substring(cursor);
            state.ioCursorPos = cursor + 1;
            state.ioSelectionStart = state.ioCursorPos;
            state.ioSelectionEnd = state.ioCursorPos;
            return true;
        }
        if (panel.panelType == DockablePanel.PanelType.AI && state.aiPromptFocused) {
            String current = state.aiPrompt == null ? "" : state.aiPrompt;
            int cursor = Math.max(0, Math.min(state.aiCursorPos, current.length()));
            int selStart = Math.max(0, Math.min(state.aiSelectionStart, current.length()));
            int selEnd = Math.max(0, Math.min(state.aiSelectionEnd, current.length()));
            if (selStart > selEnd) {
                int t = selStart; selStart = selEnd; selEnd = t;
            }
            if (current.length() >= 512) return true;
            if (hasSelection(state.aiSelectionStart, state.aiSelectionEnd)) {
                current = current.substring(0, selStart) + current.substring(selEnd);
                cursor = selStart;
            }
            state.aiPrompt = current.substring(0, cursor) + chr + current.substring(cursor);
            state.aiCursorPos = cursor + 1;
            state.aiSelectionStart = state.aiCursorPos;
            state.aiSelectionEnd = state.aiCursorPos;
            return true;
        }
        return false;
    }

    public boolean handleWorldEditorMouseDrag(double mouseX, double mouseY, int button) {
        if (!panel.isWorldEditorPanel() || panel.panelType != DockablePanel.PanelType.IO) return false;
        WorldEditorPanelState state = panel.getOrCreateWorldEditorState();
        if (button != 0) {
            state.ioMouseSelecting = false;
            return false;
        }
        if (!state.ioFileNameFocused || !state.ioMouseSelecting) return false;

        int fieldX = panel.x + WorldEditorPanelRenderer.PAD;
        int fieldY = getIoInputFieldY(state);
        int fieldW = panel.width - (WorldEditorPanelRenderer.PAD * 2);
        if (mouseY < fieldY || mouseY >= fieldY + WorldEditorPanelRenderer.BTN_H) {
            return false;
        }
        int clickOffset = (int) mouseX - (fieldX + 4);
        int estimated = Math.max(0, clickOffset / 6);
        int cursor = Math.max(0, Math.min(estimated, state.ioFileName.length()));
        state.ioCursorPos = cursor;
        state.ioSelectionEnd = cursor;
        return true;
    }

    private boolean handleTextFieldKey(int keyCode, boolean ioField, WorldEditorPanelState state, boolean ctrl, boolean shift) {
        String text = ioField ? (state.ioFileName == null ? "" : state.ioFileName)
                              : (state.aiPrompt == null ? "" : state.aiPrompt);
        int cursor = ioField ? state.ioCursorPos : state.aiCursorPos;
        int selStart = ioField ? state.ioSelectionStart : state.aiSelectionStart;
        int selEnd = ioField ? state.ioSelectionEnd : state.aiSelectionEnd;
        cursor = Math.max(0, Math.min(cursor, text.length()));

        if (ctrl && keyCode == GLFW.GLFW_KEY_A) { // Ctrl+A
            selStart = 0;
            selEnd = text.length();
            cursor = text.length();
            applyFieldState(ioField, state, text, cursor, selStart, selEnd);
            return true;
        }
        if (ctrl && keyCode == GLFW.GLFW_KEY_C) { // Ctrl+C
            String selected = extractSelection(text, selStart, selEnd);
            if (!selected.isEmpty() && MinecraftClient.getInstance() != null) {
                MinecraftClient.getInstance().keyboard.setClipboard(selected);
            }
            return true;
        }
        if (ctrl && keyCode == GLFW.GLFW_KEY_X) { // Ctrl+X
            String selected = extractSelection(text, selStart, selEnd);
            if (!selected.isEmpty() && MinecraftClient.getInstance() != null) {
                MinecraftClient.getInstance().keyboard.setClipboard(selected);
                text = removeSelection(text, selStart, selEnd);
                cursor = Math.min(Math.max(selStart, 0), text.length());
                selStart = cursor;
                selEnd = cursor;
                applyFieldState(ioField, state, text, cursor, selStart, selEnd);
            }
            return true;
        }
        if (ctrl && keyCode == GLFW.GLFW_KEY_V) { // Ctrl+V
            String clip = MinecraftClient.getInstance() == null ? "" : MinecraftClient.getInstance().keyboard.getClipboard();
            if (clip == null) clip = "";
            if (!ioField) {
                // AI는 멀티라인 허용
            } else {
                clip = clip.replace("\r", "").replace("\n", "");
            }
            if (!clip.isEmpty()) {
                if (hasSelection(selStart, selEnd)) {
                    text = removeSelection(text, selStart, selEnd);
                    cursor = Math.min(Math.max(selStart, 0), text.length());
                }
                int maxLen = ioField ? 96 : 512;
                int allowed = Math.max(0, maxLen - text.length());
                if (clip.length() > allowed) {
                    clip = clip.substring(0, allowed);
                }
                text = text.substring(0, cursor) + clip + text.substring(cursor);
                cursor += clip.length();
                selStart = cursor;
                selEnd = cursor;
                applyFieldState(ioField, state, text, cursor, selStart, selEnd);
            }
            return true;
        }

        boolean hadSelection = hasSelection(selStart, selEnd);
        int normSelStart = Math.min(selStart, selEnd);
        int normSelEnd = Math.max(selStart, selEnd);

        switch (keyCode) {
            case GLFW.GLFW_KEY_BACKSPACE:
                if (hadSelection) {
                    text = removeSelection(text, normSelStart, normSelEnd);
                    cursor = normSelStart;
                } else if (cursor > 0) {
                    text = text.substring(0, cursor - 1) + text.substring(cursor);
                    cursor--;
                }
                selStart = cursor;
                selEnd = cursor;
                break;
            case GLFW.GLFW_KEY_DELETE:
                if (hadSelection) {
                    text = removeSelection(text, normSelStart, normSelEnd);
                    cursor = normSelStart;
                } else if (cursor < text.length()) {
                    text = text.substring(0, cursor) + text.substring(cursor + 1);
                }
                selStart = cursor;
                selEnd = cursor;
                break;
            case GLFW.GLFW_KEY_LEFT:
                cursor = Math.max(0, cursor - 1);
                if (shift) {
                    if (!hadSelection) selStart = Math.min(text.length(), cursor + 1);
                    selEnd = cursor;
                } else {
                    selStart = cursor;
                    selEnd = cursor;
                }
                break;
            case GLFW.GLFW_KEY_RIGHT:
                cursor = Math.min(text.length(), cursor + 1);
                if (shift) {
                    if (!hadSelection) selStart = Math.max(0, cursor - 1);
                    selEnd = cursor;
                } else {
                    selStart = cursor;
                    selEnd = cursor;
                }
                break;
            case GLFW.GLFW_KEY_HOME:
                cursor = 0;
                if (shift) {
                    if (!hadSelection) selStart = text.length();
                    selEnd = cursor;
                } else {
                    selStart = cursor;
                    selEnd = cursor;
                }
                break;
            case GLFW.GLFW_KEY_END:
                cursor = text.length();
                if (shift) {
                    if (!hadSelection) selStart = 0;
                    selEnd = cursor;
                } else {
                    selStart = cursor;
                    selEnd = cursor;
                }
                break;
            case GLFW.GLFW_KEY_ENTER:
            case GLFW.GLFW_KEY_KP_ENTER:
                if (!ioField && text.length() < 512) {
                    if (hadSelection) {
                        text = removeSelection(text, normSelStart, normSelEnd);
                        cursor = normSelStart;
                    }
                    text = text.substring(0, cursor) + "\n" + text.substring(cursor);
                    cursor++;
                    selStart = cursor;
                    selEnd = cursor;
                }
                break;
            default:
                return false;
        }

        applyFieldState(ioField, state, text, cursor, selStart, selEnd);
        return true;
    }

    private void applyFieldState(boolean ioField, WorldEditorPanelState state, String text, int cursor, int selStart, int selEnd) {
        int safeCursor = Math.max(0, Math.min(cursor, text.length()));
        int safeSelStart = Math.max(0, Math.min(selStart, text.length()));
        int safeSelEnd = Math.max(0, Math.min(selEnd, text.length()));
        if (ioField) {
            state.ioFileName = text;
            state.ioCursorPos = safeCursor;
            state.ioSelectionStart = safeSelStart;
            state.ioSelectionEnd = safeSelEnd;
        } else {
            state.aiPrompt = text;
            state.aiCursorPos = safeCursor;
            state.aiSelectionStart = safeSelStart;
            state.aiSelectionEnd = safeSelEnd;
        }
    }

    private boolean hasSelection(int start, int end) {
        return start >= 0 && end >= 0 && start != end;
    }

    private String extractSelection(String text, int start, int end) {
        if (!hasSelection(start, end)) return "";
        int s = Math.max(0, Math.min(start, end));
        int e = Math.min(text.length(), Math.max(start, end));
        if (s >= e) return "";
        return text.substring(s, e);
    }

    private String removeSelection(String text, int start, int end) {
        int s = Math.max(0, Math.min(start, end));
        int e = Math.min(text.length(), Math.max(start, end));
        if (s >= e) return text;
        return text.substring(0, s) + text.substring(e);
    }

    private int getIoInputFieldY(WorldEditorPanelState state) {
        int y0 = panel.y - state.scrollY;
        y0 = y0 + (WorldEditorPanelRenderer.SEC_H + 2 + WorldEditorPanelRenderer.SEC_PAD) + (WorldEditorPanelRenderer.BTN_H + WorldEditorPanelRenderer.ROW_GAP) + WorldEditorPanelRenderer.SEC_PAD;
        y0 = y0 + (WorldEditorPanelRenderer.SEC_H + 2 + WorldEditorPanelRenderer.SEC_PAD);
        int listItemH = WorldEditorPanelRenderer.LABEL_H + 5;
        int listRows = Math.max(1, state.ioFileList.size());
        y0 = y0 + listRows * (listItemH + 1) + WorldEditorPanelRenderer.SEC_PAD;
        y0 = y0 + (WorldEditorPanelRenderer.SEC_H + 2 + WorldEditorPanelRenderer.SEC_PAD);
        return y0;
    }

    /**
     * 클릭된 인벤토리 슬롯 인덱스 반환
     */
    public int getClickedSlot(double mouseX, double mouseY) {
        if (panel.isCreativeBehavior() || (panel.panelType != DockablePanel.PanelType.INVENTORY && panel.panelType != DockablePanel.PanelType.CREATIVE)) {
            return -1;
        }

        if (mouseX < panel.x || mouseX >= panel.x + panel.width || mouseY < panel.y || mouseY >= panel.y + panel.height) {
            return -1;
        }

        int viewportY = panel.y;
        int contentY = panel.getSmartContentY(viewportY, DockablePanel.INVENTORY_CONTENT_HEIGHT, scrollManager.inventoryScrollY);

        int verticalOffset = contentY - viewportY;

        int contentStartY = panel.y + 5 + verticalOffset;
        int contentX = panel.x + 10 + 15;

        int adjustedStartY = contentStartY + 98;

        // 핫바 (0-8)
        int hotbarY = adjustedStartY + 12;
        for (int i = 0; i < 9; i++) {
            int slotX = contentX + (i * (SLOT_SIZE + 2));
            if (mouseX >= slotX - 1 && mouseX < slotX + SLOT_SIZE + 1 &&
                mouseY >= hotbarY - 1 && mouseY < hotbarY + SLOT_SIZE + 1) {
                return i;
            }
        }

        // 인벤토리 (9-35)
        int invY = hotbarY + SLOT_SIZE + 9;
        int invContentY = invY + 12;

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int slotIndex = 9 + row * 9 + col;
                int slotX = contentX + (col * (SLOT_SIZE + 2));
                int slotY = invContentY + (row * (SLOT_SIZE + 2));
                if (mouseX >= slotX - 1 && mouseX < slotX + SLOT_SIZE + 1 &&
                    mouseY >= slotY - 1 && mouseY < slotY + SLOT_SIZE + 1) {
                    return slotIndex;
                }
            }
        }

        // 마네킹 근처 슬롯 (방어구, 왼손, 삭제칸)
        return getMannequinSlotClicked(mouseX, mouseY);
    }

    private int getMannequinSlotClicked(double mouseX, double mouseY) {
        int viewportY = panel.y;
        int contentY = panel.getSmartContentY(viewportY, DockablePanel.INVENTORY_CONTENT_HEIGHT, scrollManager.inventoryScrollY);

        int verticalOffset = contentY - viewportY;

        int contentStartY = panel.y + 5 + verticalOffset;
        int contentX = panel.x + 10 + 15;

        int inventoryStartX = contentX;
        int hotbarCenterX = inventoryStartX + (4 * (SLOT_SIZE + 2)) + SLOT_SIZE / 2;
        int mannequinX = hotbarCenterX - 5;
        int mannequinY = contentStartY + 70;

        // 오른쪽 방어구 4개
        int rightArmorX = mannequinX + 45;
        int armorStartY = mannequinY - 55;
        for (int i = 0; i < 4; i++) {
            int slotIndex = 39 - i;
            int slotY = armorStartY + (i * (SLOT_SIZE + 3));
            if (mouseX >= rightArmorX - 1 && mouseX < rightArmorX + SLOT_SIZE + 1 &&
                mouseY >= slotY - 1 && mouseY < slotY + SLOT_SIZE + 1) {
                return slotIndex;
            }
        }

        // 왼손칸
        int leftOffhandX = mannequinX - 63;
        int offhandY = mannequinY - 25;
        if (mouseX >= leftOffhandX - 1 && mouseX < leftOffhandX + SLOT_SIZE + 1 &&
            mouseY >= offhandY - 1 && mouseY < offhandY + SLOT_SIZE + 1) {
            return 40;
        }

        // 삭제칸
        int deleteX = mannequinX - (SLOT_SIZE / 2);
        int deleteY = mannequinY + 15;
        if (mouseX >= deleteX - 1 && mouseX < deleteX + SLOT_SIZE + 1 &&
            mouseY >= deleteY - 1 && mouseY < deleteY + SLOT_SIZE + 1) {
            return 41;
        }

        return -1;
    }
}
