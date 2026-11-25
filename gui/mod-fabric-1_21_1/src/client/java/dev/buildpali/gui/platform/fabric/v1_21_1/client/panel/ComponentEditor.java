package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.component.ComponentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.component.type.UnbreakableComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;

/**
 * 컴포넌트 편집기 - 아이템의 컴포넌트 데이터를 편집합니다
 */
@Environment(EnvType.CLIENT)
public class ComponentEditor {
    private static final Logger LOGGER = LoggerFactory.getLogger("component-editor");

    private final List<ComponentField> fields = new ArrayList<>();
    private ComponentField focusedField = null;
    private int scrollOffset = 0;
    private int panelHeight = 200;  // 현재 패널 높이 추적

    public static class ComponentField {
        public String name;
        public String value;
        public FieldType type;
        public List<String> options; // 콤보박스용 옵션 리스트
        public int x, y, width, height;
        public boolean isFocused = false;
        public int cursorPos = 0;
        public ComponentType<?> componentType;

        public ComponentField(String name, String value, FieldType type, ComponentType<?> componentType) {
            this.name = name;
            this.value = value;
            this.type = type;
            this.componentType = componentType;
            this.options = new ArrayList<>();
        }

        public boolean isMouseOver(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    public enum FieldType {
        TEXT,       // 일반 텍스트
        NUMBER,     // 숫자
        BOOLEAN,    // true/false 토글
        COMBO,      // 콤보박스 (선택)
        COLOR       // 색상
    }

    /**
     * 아이템으로부터 편집 가능한 필드 생성
     */
    public void loadFromItem(ItemStack itemStack) {
        ItemComponentBindingHelper.loadFromItem(itemStack, fields);
    }

    /**
     * 편집기 렌더링
     */
    public void render(DrawContext context, int panelX, int panelY, int panelWidth, int panelHeight,
                      TextRenderer textRenderer, double mouseX, double mouseY) {
        // 패널 높이 저장
        this.panelHeight = panelHeight;

        int startY = panelY + 15;
        int currentY = startY - scrollOffset;
        int fieldHeight = 22;
        int padding = 5;
        int labelWidth = 80;

        // 제목
        context.drawTextWithShadow(textRenderer, Text.translatable("gui.component_editor.title").getString(),
            panelX, panelY, EditorStyle.get(EditorStyle.Token.TEXT));

        int labelCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        // 필드 렌더링
        for (ComponentField field : fields) {
            if (currentY + fieldHeight < panelY || currentY > panelY + panelHeight) {
                currentY += fieldHeight + padding;
                continue;
            }

            // 레이블
            context.drawTextWithShadow(textRenderer, field.name + ":", panelX, currentY + 6, labelCol);

            // 필드 위치 업데이트
            field.x = panelX + labelWidth;
            field.y = currentY;
            field.width = panelWidth - labelWidth - 10;
            field.height = fieldHeight - 2;

            // 필드 타입에 따라 다르게 렌더링
            switch (field.type) {
                case TEXT:
                case NUMBER:
                    renderTextField(context, textRenderer, field, mouseX, mouseY);
                    break;
                case BOOLEAN:
                    renderBooleanField(context, textRenderer, field, mouseX, mouseY);
                    break;
                case COMBO:
                    renderComboField(context, textRenderer, field, mouseX, mouseY);
                    break;
            }

            currentY += fieldHeight + padding;
        }

        // 전체 컨텐츠 높이 계산
        int totalContentHeight = fields.size() * (fieldHeight + padding) + 20;

        // 스크롤 가이드
        if (totalContentHeight > panelHeight) {
            GuiIconResources.draw(context, GuiIconResources.ARROW_DOWN,
                panelX + panelWidth - 18, panelY + panelHeight - 18, labelCol);
        }
        if (scrollOffset > 0) {
            GuiIconResources.draw(context, GuiIconResources.ARROW_UP,
                panelX + panelWidth - 18, panelY + 10, labelCol);
        }
    }

    private void renderTextField(DrawContext context, TextRenderer textRenderer,
                                 ComponentField field, double mouseX, double mouseY) {
        boolean isHovered = field.isMouseOver(mouseX, mouseY);

        // 배경
        int bgColor = field.isFocused
            ? EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED)
            : (isHovered ? EditorStyle.get(EditorStyle.Token.BUTTON) : EditorStyle.get(EditorStyle.Token.SECTION_BG));
        context.fill(field.x, field.y, field.x + field.width, field.y + field.height, bgColor);

        // 테두리
        int borderColor = field.isFocused ? EditorStyle.get(EditorStyle.Token.ACCENT) : EditorStyle.get(EditorStyle.Token.BORDER);
        context.fill(field.x, field.y, field.x + field.width, field.y + 1, borderColor);
        context.fill(field.x, field.y + field.height - 1, field.x + field.width, field.y + field.height, borderColor);
        context.fill(field.x, field.y, field.x + 1, field.y + field.height, borderColor);
        context.fill(field.x + field.width - 1, field.y, field.x + field.width, field.y + field.height, borderColor);

        // 텍스트
        String displayText = field.value;
        int textX = field.x + 5;
        int textY = field.y + 6;

        // 텍스트가 너무 길면 자르기
        int maxWidth = field.width - 10;
        while (textRenderer.getWidth(displayText) > maxWidth && displayText.length() > 0) {
            displayText = displayText.substring(0, displayText.length() - 1);
        }

        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        context.drawTextWithShadow(textRenderer, displayText, textX, textY, textCol);

        // 커서 렌더링 (포커스된 경우)
        if (field.isFocused) {
            String beforeCursor = field.value.substring(0, Math.min(field.cursorPos, field.value.length()));
            int cursorX = textX + textRenderer.getWidth(beforeCursor);
            context.fill(cursorX, textY - 1, cursorX + 1, textY + 9, textCol);
        }
    }

    private void renderBooleanField(DrawContext context, TextRenderer textRenderer,
                                    ComponentField field, double mouseX, double mouseY) {
        boolean isHovered = field.isMouseOver(mouseX, mouseY);
        boolean value = "true".equalsIgnoreCase(field.value);

        // 토글 버튼
        int toggleWidth = 40;
        int toggleHeight = field.height;

        if (isHovered) {
            context.fill(field.x, field.y, field.x + toggleWidth, field.y + toggleHeight,
                EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED));
        }
        LeverComponent.drawSwitch(context, field.x + (toggleWidth - LeverComponent.SWITCH_W) / 2,
            field.y + (toggleHeight - LeverComponent.SWITCH_H) / 2, value, value ? 1f : 0f);

        field.width = toggleWidth;
    }

    private void renderComboField(DrawContext context, TextRenderer textRenderer,
                                  ComponentField field, double mouseX, double mouseY) {
        boolean isHovered = field.isMouseOver(mouseX, mouseY);
        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        int accentCol = EditorStyle.get(EditorStyle.Token.ACCENT);

        // 배경
        int bgColor = isHovered ? EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED) : EditorStyle.get(EditorStyle.Token.SECTION_BG);
        context.fill(field.x, field.y, field.x + field.width, field.y + field.height, bgColor);

        // 테두리
        int borderColor = field.isFocused ? accentCol : EditorStyle.get(EditorStyle.Token.BORDER);
        context.fill(field.x, field.y, field.x + field.width, field.y + 1, borderColor);
        context.fill(field.x, field.y + field.height - 1, field.x + field.width, field.y + field.height, borderColor);
        context.fill(field.x, field.y, field.x + 1, field.y + field.height, borderColor);
        context.fill(field.x + field.width - 1, field.y, field.x + field.width, field.y + field.height, borderColor);

        // 현재 값
        String displayText = field.value;
        int textX = field.x + 5;
        int textY = field.y + 6;
        context.drawTextWithShadow(textRenderer, displayText, textX, textY, textCol);

        // 드롭다운 화살표
        GuiIconResources.drawCentered(context, field.isFocused ? GuiIconResources.ARROW_UP : GuiIconResources.ARROW_DOWN,
            field.x + field.width - 18, field.y, 18, field.height, mutedCol);

        // 드롭다운 메뉴 (포커스된 경우)
        if (field.isFocused && !field.options.isEmpty()) {
            int menuY = field.y + field.height;
            int menuHeight = Math.min(field.options.size() * 18, 100);

            // 메뉴 배경
            context.fill(field.x, menuY, field.x + field.width, menuY + menuHeight, EditorStyle.get(EditorStyle.Token.POPUP_BG));
            context.fill(field.x, menuY, field.x + field.width, menuY + 1, accentCol);

            // 옵션들
            int optionY = menuY + 2;
            for (String option : field.options) {
                boolean optionHovered = mouseX >= field.x && mouseX < field.x + field.width &&
                                       mouseY >= optionY && mouseY < optionY + 16;

                if (optionHovered) {
                    context.fill(field.x + 2, optionY, field.x + field.width - 2, optionY + 16,
                        EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED));
                }

                int optionColor = option.equals(field.value) ? accentCol : textCol;
                context.drawTextWithShadow(textRenderer, option, field.x + 5, optionY + 4, optionColor);

                optionY += 18;
                if (optionY > menuY + menuHeight) break;
            }
        }
    }

    /**
     * 마우스 클릭 처리
     */
    public boolean handleClick(double mouseX, double mouseY) {
        for (ComponentField field : fields) {
            if (field.isMouseOver(mouseX, mouseY)) {
                // 이전 포커스 해제
                if (focusedField != null) {
                    focusedField.isFocused = false;
                }

                // 새 포커스 설정
                field.isFocused = !field.isFocused;
                focusedField = field.isFocused ? field : null;

                // Boolean 필드는 클릭 시 토글
                if (field.type == FieldType.BOOLEAN) {
                    field.value = "true".equalsIgnoreCase(field.value) ? "false" : "true";
                    field.isFocused = false;
                    focusedField = null;
                    LOGGER.debug("Toggled boolean field {}: {}", field.name, field.value);
                }

                // Combo 필드 드롭다운에서 옵션 선택
                if (field.type == FieldType.COMBO && field.isFocused) {
                    int menuY = field.y + field.height + 2;
                    int optionIndex = (int)((mouseY - menuY) / 18);
                    if (optionIndex >= 0 && optionIndex < field.options.size()) {
                        field.value = field.options.get(optionIndex);
                        field.isFocused = false;
                        focusedField = null;
                        LOGGER.debug("Selected combo option {}: {}", field.name, field.value);
                    }
                }

                return true;
            }
        }

        // 필드 외부 클릭 시 포커스 해제
        if (focusedField != null) {
            focusedField.isFocused = false;
            focusedField = null;
        }

        return false;
    }

    /**
     * 키 입력 처리
     */
    public boolean handleKeyPress(int keyCode, int scanCode, char character) {
        if (focusedField == null) {
            return false;
        }

        // 텍스트/숫자 필드만 키 입력 처리
        if (focusedField.type != FieldType.TEXT && focusedField.type != FieldType.NUMBER) {
            return false;
        }

        // Backspace
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (focusedField.cursorPos > 0 && !focusedField.value.isEmpty()) {
                String before = focusedField.value.substring(0, focusedField.cursorPos - 1);
                String after = focusedField.value.substring(focusedField.cursorPos);
                focusedField.value = before + after;
                focusedField.cursorPos--;
                LOGGER.trace("Backspace in field {}", focusedField.name);
            }
            return true;
        }

        // Delete
        if (keyCode == GLFW.GLFW_KEY_DELETE) {
            if (focusedField.cursorPos < focusedField.value.length()) {
                String before = focusedField.value.substring(0, focusedField.cursorPos);
                String after = focusedField.value.substring(focusedField.cursorPos + 1);
                focusedField.value = before + after;
            }
            return true;
        }

        // Left Arrow
        if (keyCode == GLFW.GLFW_KEY_LEFT) {
            if (focusedField.cursorPos > 0) {
                focusedField.cursorPos--;
            }
            return true;
        }

        // Right Arrow
        if (keyCode == GLFW.GLFW_KEY_RIGHT) {
            if (focusedField.cursorPos < focusedField.value.length()) {
                focusedField.cursorPos++;
            }
            return true;
        }

        // Home
        if (keyCode == GLFW.GLFW_KEY_HOME) {
            focusedField.cursorPos = 0;
            return true;
        }

        // End
        if (keyCode == GLFW.GLFW_KEY_END) {
            focusedField.cursorPos = focusedField.value.length();
            return true;
        }

        // 문자 입력
        if (character != 0 && !Character.isISOControl(character)) {
            // 숫자 필드는 숫자와 마이너스만 허용
            if (focusedField.type == FieldType.NUMBER) {
                if (!Character.isDigit(character) && character != '-') {
                    return true;
                }
            }

            String before = focusedField.value.substring(0, focusedField.cursorPos);
            String after = focusedField.value.substring(focusedField.cursorPos);
            focusedField.value = before + character + after;
            focusedField.cursorPos++;
            LOGGER.trace("Input character '{}' in field {}", character, focusedField.name);
            return true;
        }

        return false;
    }

    /**
     * 스크롤 처리
     */
    public boolean handleScroll(double amount) {
        // 전체 컨텐츠 높이 계산 (필드 높이: 22px, 패딩: 5px, 헤더: 20px)
        int fieldHeight = 22;
        int padding = 5;
        int headerHeight = 20;
        int totalContentHeight = fields.size() * (fieldHeight + padding) + headerHeight;

        // 스크롤 가능한 최대 범위
        int maxScroll = Math.max(0, totalContentHeight - panelHeight);

        // 스크롤 오프셋 업데이트 (휠 한 번에 20px 이동)
        scrollOffset -= (int)(amount * 20);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

        return maxScroll > 0;  // 스크롤이 가능하면 true 반환
    }

    /**
     * 편집된 값들을 아이템에 적용
     */
    public void applyToItem(ItemStack itemStack) {
        ItemComponentBindingHelper.applyToItem(itemStack, fields);
    }

    public List<ComponentField> getFields() {
        return fields;
    }

    public ComponentField getFocusedField() {
        return focusedField;
    }

    public void clearFocus() {
        if (focusedField != null) {
            focusedField.isFocused = false;
            focusedField = null;
        }
    }
}

