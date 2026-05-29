package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.text.Text;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.i18n.GuiText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.GuiColors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.PanelPositionHelper;
import java.util.ArrayList;
import java.util.List;

/**
 * 아이템 속성 패널 (전체 컴포넌트 편집 가능)
 * 아이템의 상세 정보를 표시하고 편집
 */
@Environment(EnvType.CLIENT)
public class ItemPropertiesPanel {
    // 패널 크기를 동적으로 설정 가능하도록 변경
    private static int PANEL_WIDTH = 300;  // 400 → 300으로 축소
    private static int PANEL_HEIGHT = 600; // 400 → 600으로 증가 (초기 스크롤 방지)

    private static boolean isVisible = false;
    private static ItemStack selectedItem = ItemStack.EMPTY;
    private static int panelX = 0;
    private static int panelY = 0;
    private static int targetSlot = -1;

    // 스크롤 관련
    private static int scrollOffsetY = 0;  // 세로 스크롤 (기존 scrollOffset)
    private static int scrollOffsetX = 0;  // 가로 스크롤 (신규)
    private static int maxScrollOffsetY = 0; // 세로 최대 스크롤
    private static int maxScrollOffsetX = 0; // 가로 최대 스크롤

    // 스크롤 바 드래그
    private static boolean isDraggingScrollBarY = false;  // 세로 스크롤 바 드래그
    private static boolean isDraggingScrollBarX = false;  // 가로 스크롤 바 드래그
    private static int scrollBarDragStartY = 0;
    private static int scrollBarDragStartX = 0;
    private static int scrollBarDragStartOffsetY = 0;
    private static int scrollBarDragStartOffsetX = 0;

    private static int lastItemHash = 0; // 외부 변경 감지용

    // 편집 필드
    private static String countInput = "";
    private static String damageInput = "";
    private static String displayNameInput = "";
    private static List<String> loreInputs = new ArrayList<>();
    private static String nbtInput = "";
    private static boolean unbreakableInput = false;

    // 편집 상태
    private static EditField currentEditField = EditField.NONE;
    private static int currentLoreIndex = -1;

    private enum EditField {
        NONE, COUNT, DAMAGE, DISPLAY_NAME, LORE, NBT
    }

    public static void show(int x, int y, ItemStack item, int slot) {
        // 기본 크기로 표시
        showWithSize(x, y, PANEL_WIDTH, PANEL_HEIGHT, item, slot);
    }

    public static void showWithSize(int x, int y, int width, int height, ItemStack item, int slot) {
        isVisible = true;
        panelX = x;
        panelY = y;

        // 도킹 패널이 전달한 크기 그대로 사용 (최소 크기만 보장)
        PANEL_WIDTH = Math.max(250, width);
        PANEL_HEIGHT = Math.max(300, height);

        selectedItem = item.copy();
        targetSlot = slot;
        scrollOffsetY = 0;

        // 공통 로직으로 위임 (빈 슬롯 / 일반 슬롯 모두 처리)
        reloadItemData(item);
        currentEditField = EditField.NONE;
        currentLoreIndex = -1;

        // 외부 변경 감지를 위한 해시값 저장 (빈 슬롯이면 0)
        lastItemHash = item.isEmpty() ? 0 : computeItemHash(item);
    }

    public static void hide() {
        isVisible = false;
        selectedItem = ItemStack.EMPTY;
        targetSlot = -1;
        currentEditField = EditField.NONE;
        currentLoreIndex = -1;
        loreInputs.clear();
    }

    /**
     * 패널 위치만 업데이트 (내용은 유지)
     */
    public static void updatePosition(int x, int y) {
        panelX = x;
        panelY = y;
    }

    /**
     * 패널 위치와 크기 업데이트 (내용은 유지)
     */
    public static void updatePositionAndSize(int x, int y, int width, int height) {
        panelX = x;
        panelY = y;
        // 도킹 패널이 전달한 크기 그대로 사용 (최소 크기만 보장)
        PANEL_WIDTH = Math.max(250, width);
        PANEL_HEIGHT = Math.max(300, height);
    }

    public static boolean isVisible() {
        return isVisible;
    }

    public static void render(DrawContext context, TextRenderer textRenderer) {
        if (!isVisible) return;

        // 외부 변경 감지
        checkForExternalChanges();

        // ========== 패널 배경 ==========
        context.fill(panelX, panelY, panelX + PANEL_WIDTH, panelY + PANEL_HEIGHT, GuiColors.BACKGROUND_DARK);
        context.fill(panelX, panelY, panelX + PANEL_WIDTH, panelY + PANEL_HEIGHT, GuiColors.BACKGROUND_BORDER);
        context.fill(panelX + 2, panelY + 2, panelX + PANEL_WIDTH - 2, panelY + PANEL_HEIGHT - 2, GuiColors.BACKGROUND_CONTENT);

        // ========== 브라우저 탭 스타일: 타이틀 바 렌더링 ==========
        String title = selectedItem.isEmpty() ? GuiText.get("properties.title.empty") : GuiText.get("properties.title");
        ViewportRenderer.renderTitleBar(context, textRenderer, panelX, panelY, PANEL_WIDTH, title, true);

        // ========== VIEWPORT (보이는 영역) 정의 - ViewportRenderer 사용 ==========
        ViewportRenderer.Viewport viewport = ViewportRenderer.beginViewport(
            context, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT, scrollOffsetX, scrollOffsetY);

        // 컨텐츠 시작 위치 (스크롤 적용)
        int contentX = viewport.contentX;
        int contentY = viewport.contentY;

        // === 컨텐츠 렌더링 ===
        int currentY = contentY;
        int baseX = contentX;

        // 아이템 아이콘
        int iconSize = 32;
        int iconX = PanelPositionHelper.centerX(baseX, viewport.width, iconSize);
        int iconY = currentY + 5;

        context.fill(iconX - 2, iconY - 2, iconX + iconSize + 2, iconY + iconSize + 2, GuiColors.PANEL_BACKGROUND);
        context.fill(iconX - 1, iconY - 1, iconX + iconSize + 1, iconY + iconSize + 1, GuiColors.PANEL_BORDER);

        if (!selectedItem.isEmpty()) {
            context.getMatrices().push();
            context.getMatrices().translate(iconX, iconY, 0);
            context.getMatrices().scale(2.0f, 2.0f, 1.0f);
            context.drawItem(selectedItem, 0, 0);
            context.drawItemInSlot(textRenderer, selectedItem, 0, 0);
            context.getMatrices().pop();
        } else {
            context.drawTextWithShadow(textRenderer, "AIR", iconX + 4, iconY + 12, 0x808080);
        }
        currentY += 50;

        int fieldX = baseX + 20;
        int fieldWidth = 250;
        int fieldHeight = 16;

        // === 기본 정보 ===
        context.drawTextWithShadow(textRenderer, "§6=== 기본 정보 ===", baseX + 10, currentY, 0xFFFFFF);
        currentY += 20;

        // 아이템 ID
        context.drawTextWithShadow(textRenderer, "§eID:", baseX + 10, currentY, 0xFFFFFF);
        currentY += 15;
        String itemId = selectedItem.isEmpty() ? "minecraft:air" : Registries.ITEM.getId(selectedItem.getItem()).toString();
        context.drawTextWithShadow(textRenderer, "  " + itemId, baseX + 15, currentY, 0xAAAAAA);
        currentY += 20;

        // 빈 슬롯이면 기본 정보만 표시하고 나머지는 표시 안함
        if (selectedItem.isEmpty()) {
            context.drawTextWithShadow(textRenderer, "§e타입:", baseX + 10, currentY, 0xFFFFFF);
            currentY += 15;
            context.drawTextWithShadow(textRenderer, "  AIR (빈 슬롯)", baseX + 15, currentY, 0xAAAAAA);
            currentY += 20;

            context.drawTextWithShadow(textRenderer, "§e개수:", baseX + 10, currentY, 0xFFFFFF);
            currentY += 15;
            context.drawTextWithShadow(textRenderer, "  0", baseX + 15, currentY, 0xAAAAAA);
            currentY += 20;

            context.drawTextWithShadow(textRenderer, "§7이 슬롯은 비어있습니다.", baseX + 10, currentY, 0x808080);

            // ========== SCISSOR 해제: 빈 슬롯일 때도 반드시 해제! ==========
            ViewportRenderer.endViewport(context);

            // 스크롤바 렌더링 (빈 슬롯이어도 표시) - ViewportRenderer 사용
            ViewportRenderer.renderVerticalScrollbar(context, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT, scrollOffsetY, 0);
            ViewportRenderer.renderHorizontalScrollbar(context, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT, scrollOffsetX, 0);

            return; // 나머지 렌더링 건너뜀
        }

        // 개수
        currentY = renderTextField(context, textRenderer, "§e개수:", countInput,
            EditField.COUNT, fieldX, currentY, fieldWidth, fieldHeight);
        context.drawTextWithShadow(textRenderer, "/ " + selectedItem.getMaxCount(),
            fieldX + fieldWidth + 5, currentY - 16, 0xAAAAAA);
        currentY += 5;

        // 내구도
        if (selectedItem.isDamageable()) {
            int maxDamage = selectedItem.getMaxDamage();
            currentY = renderTextField(context, textRenderer, "§e내구도:", damageInput,
                EditField.DAMAGE, fieldX, currentY, fieldWidth, fieldHeight);
            context.drawTextWithShadow(textRenderer, "/ " + maxDamage,
                fieldX + fieldWidth + 5, currentY - 16, 0xAAAAAA);
            currentY += 5;
        }

        // === 표시 정보 ===
        context.drawTextWithShadow(textRenderer, "§6=== 표시 정보 ===", baseX + 10, currentY, 0xFFFFFF);
        currentY += 20;

        // Display Name
        currentY = renderTextField(context, textRenderer, "§e커스텀 이름:", displayNameInput,
            EditField.DISPLAY_NAME, fieldX, currentY, fieldWidth, fieldHeight);
        currentY += 5;

        // Lore (설명)
        context.drawTextWithShadow(textRenderer, "§e설명 (Lore):", baseX + 10, currentY, 0xFFFFFF);
        currentY += 15;

        for (int i = 0; i < loreInputs.size(); i++) {
            boolean isEditing = (currentEditField == EditField.LORE && currentLoreIndex == i);
            context.fill(fieldX, currentY, fieldX + fieldWidth, currentY + fieldHeight,
                isEditing ? 0xFF3E3E3E : 0xFF2C2C2C);
            context.fill(fieldX + 1, currentY + 1, fieldX + fieldWidth - 1, currentY + fieldHeight - 1, 0xFF1C1C1C);
            String displayText = loreInputs.get(i) + (isEditing ? "_" : "");
            context.drawTextWithShadow(textRenderer, displayText, fieldX + 5, currentY + 4, 0xFFFF55);

            // 삭제 버튼
            int deleteX = fieldX + fieldWidth + 5;
            context.fill(deleteX, currentY, deleteX + 15, currentY + fieldHeight, 0xFFFF0000);
            context.drawTextWithShadow(textRenderer, "-", deleteX + 5, currentY + 4, 0xFFFFFF);

            currentY += 18;
        }

        // Lore 추가 버튼
        int addLoreX = fieldX;
        context.fill(addLoreX, currentY, addLoreX + 80, currentY + 16, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "+ Lore 추가", addLoreX + 5, currentY + 4, 0xFFFFFF);
        currentY += 20;

        // Unbreakable
        context.drawTextWithShadow(textRenderer, "§e파괴 불가:", baseX + 10, currentY, 0xFFFFFF);
        currentY += 15; // 라벨 아래로 이동
        int checkboxX = fieldX;
        context.fill(checkboxX, currentY, checkboxX + 14, currentY + 14, 0xFF3E3E3E);
        if (unbreakableInput) {
            context.fill(checkboxX + 2, currentY + 2, checkboxX + 12, currentY + 12, 0xFF2D7D46);
        }
        context.drawTextWithShadow(textRenderer, unbreakableInput ? "켜짐" : "꺼짐",
            checkboxX + 20, currentY + 2, unbreakableInput ? 0x55FF55 : 0xAAAAAA);
        currentY += 20;

        // === 인챈트 ===
        context.drawTextWithShadow(textRenderer, "§6=== 인챈트 ===", baseX + 10, currentY, 0xFFFFFF);
        currentY += 20;

        var enchantments = selectedItem.getEnchantments();
        if (!enchantments.isEmpty()) {
            for (var entry : enchantments.getEnchantments()) {
                RegistryEntry<Enchantment> enchantment = entry;
                int level = enchantments.getLevel(enchantment);
                String name = enchantment.getIdAsString();
                context.drawTextWithShadow(textRenderer, "  " + name + " " + level,
                    baseX + 15, currentY, 0xFFAA00);
                currentY += 15;
            }
        } else {
            context.drawTextWithShadow(textRenderer, "  없음", baseX + 15, currentY, 0xAAAAAA);
            currentY += 15;
        }
        currentY += 5;

        // === NBT 데이터 ===
        context.drawTextWithShadow(textRenderer, "§6=== NBT 데이터 ===", baseX + 10, currentY, 0xFFFFFF);
        currentY += 20;

        currentY = renderTextField(context, textRenderer, "§eCustom NBT:", nbtInput,
            EditField.NBT, fieldX, currentY, fieldWidth, fieldHeight * 3);
        currentY += 5;

        // === 적용 버튼 ===
        int buttonX = baseX + 20;
        int buttonY = currentY;
        int buttonWidth = 120;
        int buttonHeight = 25;
        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.fill(buttonX + 1, buttonY + 1, buttonX + buttonWidth - 1, buttonY + buttonHeight - 1, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l모든 변경사항 적용", buttonX + 10, buttonY + 8, 0xFFFFFF);

        // ========== SCISSOR 해제: 컨텐츠 렌더링 종료 ==========
        ViewportRenderer.endViewport(context);

        // ========== 컨텐츠 크기 계산 및 스크롤 업데이트 ==========
        int totalContentHeight = (buttonY + buttonHeight) - contentY; // 전체 컨텐츠 높이
        int totalContentWidth = 290; // 필드(250) + 삭제버튼(15) + 여유(25)

        maxScrollOffsetY = Math.max(0, totalContentHeight - viewport.height);
        maxScrollOffsetX = Math.max(0, totalContentWidth - viewport.width);

        scrollOffsetY = Math.max(0, Math.min(scrollOffsetY, maxScrollOffsetY));
        scrollOffsetX = Math.max(0, Math.min(scrollOffsetX, maxScrollOffsetX));

        // ========== 스크롤바 렌더링 (Viewport 밖, Scissor 해제 후) - ViewportRenderer 사용 ==========
        ViewportRenderer.renderVerticalScrollbar(context, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT, scrollOffsetY, maxScrollOffsetY);
        ViewportRenderer.renderHorizontalScrollbar(context, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT, scrollOffsetX, maxScrollOffsetX);
    }

    private static int renderTextField(DrawContext context, TextRenderer textRenderer,
                                       String label, String value, EditField field,
                                       int fieldX, int currentY, int fieldWidth, int fieldHeight) {
        context.drawTextWithShadow(textRenderer, label, fieldX - 10, currentY, 0xFFFFFF);
        currentY += 15;

        boolean isEditing = (currentEditField == field);
        context.fill(fieldX, currentY, fieldX + fieldWidth, currentY + fieldHeight,
            isEditing ? 0xFF3E3E3E : 0xFF2C2C2C);
        context.fill(fieldX + 1, currentY + 1, fieldX + fieldWidth - 1, currentY + fieldHeight - 1, 0xFF1C1C1C);

        String displayText = value + (isEditing ? "_" : "");
        context.drawTextWithShadow(textRenderer, displayText, fieldX + 5, currentY + 4, 0xFFFFFF);

        return currentY + fieldHeight + 15;
    }

    /**
     * 닫기 버튼 클릭 확인
     */
    public static boolean isCloseButtonClicked(double mouseX, double mouseY) {
        if (!isVisible) return false;
        return ViewportRenderer.isCloseButtonClicked(mouseX, mouseY, panelX, panelY, PANEL_WIDTH);
    }

    /**
     * 입력 필드 클릭 확인
     */
    public static boolean handleClick(double mouseX, double mouseY) {
        if (!isVisible) return false;

        // 닫기 버튼 (고정 영역)
        if (isCloseButtonClicked(mouseX, mouseY)) {
            hide();
            return true;
        }

        // 세로 스크롤바 클릭 처리 - ViewportRenderer 사용
        int newScrollY = ViewportRenderer.handleVerticalScrollbarClick(
            mouseX, mouseY, panelX, panelY + ViewportRenderer.TITLE_HEIGHT, PANEL_WIDTH,
            PANEL_HEIGHT - ViewportRenderer.TITLE_HEIGHT, scrollOffsetY, maxScrollOffsetY);
        if (newScrollY >= 0) {
            // 스크롤바 클릭됨
            isDraggingScrollBarY = true;
            scrollBarDragStartY = (int)mouseY;
            scrollBarDragStartOffsetY = scrollOffsetY;
            scrollOffsetY = newScrollY;
            return true;
        }

        // 가로 스크롤바 클릭 처리 - ViewportRenderer 사용
        int newScrollX = ViewportRenderer.handleHorizontalScrollbarClick(
            mouseX, mouseY, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT, scrollOffsetX, maxScrollOffsetX);
        if (newScrollX >= 0) {
            // 스크롤바 클릭됨
            isDraggingScrollBarX = true;
            scrollBarDragStartX = (int)mouseX;
            scrollBarDragStartOffsetX = scrollOffsetX;
            scrollOffsetX = newScrollX;
            return true;
        }

        // 스크롤 영역 내 클릭만 처리
        int scrollAreaY = panelY + ViewportRenderer.TITLE_HEIGHT;
        int scrollAreaHeight = PANEL_HEIGHT - 75 - 30; // 렌더링과 동일

        if (mouseY < scrollAreaY || mouseY >= scrollAreaY + scrollAreaHeight) {
            return false; // 스크롤 영역 밖 클릭 무시
        }

        // scrollOffsetX를 고려한 baseX 사용 (렌더링과 동일)
        int baseX = panelX - scrollOffsetX;
        int fieldX = baseX + 20;
        int fieldWidth = 250;
        int fieldHeight = 16;
        int currentY = scrollAreaY - scrollOffsetY;


        // 기본 정보 섹션
        currentY += 20; // "=== 기본 정보 ===" 헤더
        currentY += 15; // "ID:" 라벨
        currentY += 20; // ID 값 + 여백

        // 개수 필드 - renderTextField와 정확히 동일하게
        // renderTextField: label(+15) → field → return currentY + fieldHeight + 15
        if (isInField(mouseX, mouseY, fieldX, currentY + 15, fieldWidth, fieldHeight)) {
            currentEditField = EditField.COUNT;
            return true;
        }
        currentY += 15; // label
        currentY += fieldHeight; // field
        currentY += 15; // renderTextField 내부 여백
        currentY += 5; // 추가 여백

        // 내구도 필드
        if (selectedItem.isDamageable()) {
            if (isInField(mouseX, mouseY, fieldX, currentY + 15, fieldWidth, fieldHeight)) {
                currentEditField = EditField.DAMAGE;
                return true;
            }
            currentY += 15; // label
            currentY += fieldHeight; // field
            currentY += 15; // renderTextField 내부 여백
            currentY += 5; // 추가 여백
        }

        // 표시 정보 섹션
        currentY += 20; // "=== 표시 정보 ===" 헤더

        // Display Name 필드
        if (isInField(mouseX, mouseY, fieldX, currentY + 15, fieldWidth, fieldHeight)) {
            currentEditField = EditField.DISPLAY_NAME;
            return true;
        }
        currentY += 15; // label
        currentY += fieldHeight; // field
        currentY += 15; // renderTextField 내부 여백
        currentY += 5; // 추가 여백

        // Lore 필드들
        currentY += 15; // Lore 라벨
        for (int i = 0; i < loreInputs.size(); i++) {
            if (isInField(mouseX, mouseY, fieldX, currentY, fieldWidth, fieldHeight)) {
                currentEditField = EditField.LORE;
                currentLoreIndex = i;
                return true;
            }

            // Lore 삭제 버튼
            int deleteX = fieldX + fieldWidth + 5;
            if (mouseX >= deleteX && mouseX < deleteX + 15 &&
                mouseY >= currentY && mouseY < currentY + fieldHeight) {
                loreInputs.remove(i);
                return true;
            }

            currentY += 18;
        }

        // Lore 추가 버튼
        if (mouseX >= fieldX && mouseX < fieldX + 80 &&
            mouseY >= currentY && mouseY < currentY + 16) {
            loreInputs.add("");
            currentEditField = EditField.LORE;
            currentLoreIndex = loreInputs.size() - 1;
            return true;
        }
        currentY += 20;

        // Unbreakable 체크박스
        currentY += 15; // 라벨 아래로 (렌더링과 동일)
        int checkboxX = fieldX;
        if (mouseX >= checkboxX && mouseX < checkboxX + 14 &&
            mouseY >= currentY && mouseY < currentY + 14) {
            unbreakableInput = !unbreakableInput;
            return true;
        }
        currentY += 20;

        // 인챈트 섹션 건너뛰기
        var enchantments = selectedItem.getEnchantments();
        int enchantCount = enchantments.isEmpty() ? 0 : enchantments.getEnchantments().size();
        currentY += 20 + (enchantCount == 0 ? 15 : enchantCount * 15) + 5;

        // NBT 필드
        currentY += 20; // NBT 헤더
        if (isInField(mouseX, mouseY, fieldX, currentY + 15, fieldWidth, fieldHeight * 3)) {
            currentEditField = EditField.NBT;
            return true;
        }
        currentY += 15 + fieldHeight * 3 + 5;

        // 적용 버튼 (scrollOffsetX 고려)
        int buttonX = baseX + 20;
        int buttonWidth = 120;
        int buttonHeight = 25;
        if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
            mouseY >= currentY && mouseY < currentY + buttonHeight) {
            applyChanges();
            return true;
        }

        // 외부 클릭 시 편집 종료
        currentEditField = EditField.NONE;
        currentLoreIndex = -1;

        return false;
    }

    private static boolean isInField(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    /**
     * 키 입력 처리
     */
    public static boolean handleKeyPress(int keyCode, int scanCode) {
        if (!isVisible || currentEditField == EditField.NONE) return false;

        // Backspace
        if (keyCode == 259) {
            handleBackspace();
            return true;
        }

        // Enter - 적용
        if (keyCode == 257 || keyCode == 335) {
            applyChanges();
            currentEditField = EditField.NONE;
            currentLoreIndex = -1;
            return true;
        }

        return false;
    }

    public static boolean handleCharTyped(char chr, int modifiers) {
        if (!isVisible || currentEditField == EditField.NONE) return false;

        switch (currentEditField) {
            case COUNT:
                if (Character.isDigit(chr) && countInput.length() < 3) {
                    countInput += chr;
                    return true;
                }
                break;

            case DAMAGE:
                if (Character.isDigit(chr) && damageInput.length() < 5) {
                    damageInput += chr;
                    return true;
                }
                break;

            case DISPLAY_NAME:
                displayNameInput += chr;
                return true;

            case LORE:
                if (currentLoreIndex >= 0 && currentLoreIndex < loreInputs.size()) {
                    String current = loreInputs.get(currentLoreIndex);
                    loreInputs.set(currentLoreIndex, current + chr);
                    return true;
                }
                break;

            case NBT:
                nbtInput += chr;
                return true;
        }

        return false;
    }

    private static void handleBackspace() {
        switch (currentEditField) {
            case COUNT:
                if (!countInput.isEmpty()) {
                    countInput = countInput.substring(0, countInput.length() - 1);
                }
                break;

            case DAMAGE:
                if (!damageInput.isEmpty()) {
                    damageInput = damageInput.substring(0, damageInput.length() - 1);
                }
                break;

            case DISPLAY_NAME:
                if (!displayNameInput.isEmpty()) {
                    displayNameInput = displayNameInput.substring(0, displayNameInput.length() - 1);
                }
                break;

            case LORE:
                if (currentLoreIndex >= 0 && currentLoreIndex < loreInputs.size()) {
                    String current = loreInputs.get(currentLoreIndex);
                    if (!current.isEmpty()) {
                        loreInputs.set(currentLoreIndex, current.substring(0, current.length() - 1));
                    }
                }
                break;

            case NBT:
                if (!nbtInput.isEmpty()) {
                    nbtInput = nbtInput.substring(0, nbtInput.length() - 1);
                }
                break;
        }
    }

    /**
     * 변경사항 적용
     */
    private static void applyChanges() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || targetSlot == -1) return;

        ItemStack currentItem = client.player.getInventory().getStack(targetSlot);
        if (currentItem.isEmpty()) return;

        // 1. 개수 적용 (유효성 검사)
        if (validateCount(countInput, currentItem)) {
            try {
                int newCount = Integer.parseInt(countInput);
                currentItem.setCount(newCount);
            } catch (NumberFormatException e) {
                // 유효성 검사를 통과했으므로 발생하지 않음
            }
        } else {
            // 유효하지 않으면 원래 값으로 복원
            countInput = String.valueOf(currentItem.getCount());
        }

        // 2. 내구도 적용 (유효성 검사)
        if (currentItem.isDamageable() && validateDurability(damageInput, currentItem)) {
            try {
                int newDurability = Integer.parseInt(damageInput);
                int maxDamage = currentItem.getMaxDamage();
                currentItem.setDamage(maxDamage - newDurability);
            } catch (NumberFormatException e) {
                // 유효성 검사를 통과했으므로 발생하지 않음
            }
        } else if (currentItem.isDamageable()) {
            // 유효하지 않으면 원래 값으로 복원
            damageInput = String.valueOf(currentItem.getMaxDamage() - currentItem.getDamage());
        }

        // 3. Display Name 적용 (유효성 검사: 길이 제한)
        if (validateDisplayName(displayNameInput)) {
            if (!displayNameInput.isEmpty()) {
                currentItem.set(DataComponentTypes.CUSTOM_NAME, Text.literal(displayNameInput));
            } else {
                currentItem.remove(DataComponentTypes.CUSTOM_NAME);
            }
        } else {
            // 유효하지 않으면 원래 값으로 복원
            var customName = currentItem.getComponents().get(DataComponentTypes.CUSTOM_NAME);
            displayNameInput = customName != null ? customName.getString() : "";
        }

        // 4. Lore 적용 (유효성 검사: 각 라인 길이 제한)
        if (validateLore(loreInputs)) {
            if (!loreInputs.isEmpty()) {
                List<Text> loreLines = new ArrayList<>();
                for (String loreLine : loreInputs) {
                    if (!loreLine.isEmpty()) {
                        loreLines.add(Text.literal(loreLine));
                    }
                }
                if (!loreLines.isEmpty()) {
                    currentItem.set(DataComponentTypes.LORE,
                        new net.minecraft.component.type.LoreComponent(loreLines));
                } else {
                    currentItem.remove(DataComponentTypes.LORE);
                }
            } else {
                currentItem.remove(DataComponentTypes.LORE);
            }
        } else {
            // 유효하지 않으면 원래 값으로 복원
            loreInputs.clear();
            var loreComponent = currentItem.getComponents().get(DataComponentTypes.LORE);
            if (loreComponent != null) {
                for (Text line : loreComponent.lines()) {
                    loreInputs.add(line.getString());
                }
            }
        }

        // 5. Unbreakable 적용 (항상 유효)
        if (unbreakableInput) {
            currentItem.set(DataComponentTypes.UNBREAKABLE,
                new net.minecraft.component.type.UnbreakableComponent(true));
        } else {
            currentItem.remove(DataComponentTypes.UNBREAKABLE);
        }

        // 6. Custom NBT 적용 (유효성 검사: NBT 파싱)
        if (validateNbt(nbtInput)) {
            if (!nbtInput.isEmpty() && !nbtInput.equals("{}")) {
                try {
                    NbtCompound nbt = net.minecraft.nbt.StringNbtReader.parse(nbtInput);
                    currentItem.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
                } catch (Exception e) {
                    // 유효성 검사를 통과했으므로 발생하지 않음
                }
            }
        } else {
            // 유효하지 않으면 원래 값으로 복원
            NbtComponent nbtComponent = currentItem.getComponents().get(DataComponentTypes.CUSTOM_DATA);
            nbtInput = nbtComponent != null ? nbtComponent.copyNbt().toString() : "";
        }

        // 변경사항 반영
        client.player.getInventory().setStack(targetSlot, currentItem);
        selectedItem = currentItem.copy();
    }

    /**
     * 개수 유효성 검사
     */
    private static boolean validateCount(String input, ItemStack item) {
        if (input.isEmpty()) return false;
        try {
            int count = Integer.parseInt(input);
            return count > 0 && count <= item.getMaxCount();
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * 내구도 유효성 검사
     */
    private static boolean validateDurability(String input, ItemStack item) {
        if (input.isEmpty()) return false;
        if (!item.isDamageable()) return false;
        try {
            int durability = Integer.parseInt(input);
            int maxDamage = item.getMaxDamage();
            return durability >= 0 && durability <= maxDamage;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Display Name 유효성 검사 (최대 100자)
     */
    private static boolean validateDisplayName(String input) {
        return input.length() <= 100;
    }

    /**
     * Lore 유효성 검사 (각 라인 최대 100자, 최대 20줄)
     */
    private static boolean validateLore(List<String> loreLines) {
        if (loreLines.size() > 20) return false;
        for (String line : loreLines) {
            if (line.length() > 100) return false;
        }
        return true;
    }

    /**
     * NBT 유효성 검사
     */
    private static boolean validateNbt(String input) {
        if (input.isEmpty() || input.equals("{}")) return true;
        try {
            net.minecraft.nbt.StringNbtReader.parse(input);
            return true;
        } catch (Exception e) {
            return false;
        }
    }


    /**
     * 외부에서 아이템이 변경되었는지 확인하고 자동 업데이트
     */
    private static void checkForExternalChanges() {
        if (!isVisible || targetSlot < 0 || targetSlot > 40) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        // 현재 슬롯의 실제 아이템 가져오기
        ItemStack currentItem = client.player.getInventory().getStack(targetSlot);

        // 해시값 비교로 변경 감지
        int currentHash = computeItemHash(currentItem);
        if (currentHash != lastItemHash) {
            // 아이템이 변경되었으므로 다시 로드
            selectedItem = currentItem.copy();
            lastItemHash = currentHash;

            // UI 필드 업데이트
            reloadItemData(currentItem);
        }
    }

    /**
     * 아이템 데이터 UI 필드에 다시 로드
     */
    private static void reloadItemData(ItemStack item) {
        // 빈 슬롯(AIR)인 경우
        if (item.isEmpty()) {
            countInput = "0";
            damageInput = "0";
            displayNameInput = "";
            loreInputs.clear();
            nbtInput = "";
            unbreakableInput = false;
            return;
        }

        // 기본 정보 로드
        countInput = String.valueOf(item.getCount());
        damageInput = String.valueOf(item.getDamage());

        // Display Name 로드
        var customName = item.getComponents().get(DataComponentTypes.CUSTOM_NAME);
        if (customName != null) {
            displayNameInput = customName.getString();
        } else {
            displayNameInput = "";
        }

        // Lore 로드
        loreInputs.clear();
        var loreComponent = item.getComponents().get(DataComponentTypes.LORE);
        if (loreComponent != null) {
            for (Text line : loreComponent.lines()) {
                loreInputs.add(line.getString());
            }
        }

        // NBT 로드
        NbtComponent nbtComponent = item.getComponents().get(DataComponentTypes.CUSTOM_DATA);
        if (nbtComponent != null) {
            nbtInput = nbtComponent.copyNbt().toString();
        } else {
            nbtInput = "";
        }

        // Unbreakable 로드
        unbreakableInput = item.getComponents().getOrDefault(DataComponentTypes.UNBREAKABLE,
            new net.minecraft.component.type.UnbreakableComponent(false)).showInTooltip();
    }

    /**
     * 아이템의 해시값 계산 (외부 변경 감지용)
     */
    private static int computeItemHash(ItemStack item) {
        if (item.isEmpty()) return 0;

        int hash = 17;
        hash = hash * 31 + item.getItem().hashCode();
        hash = hash * 31 + item.getCount();
        hash = hash * 31 + item.getDamage();

        // Components 해시 추가
        var components = item.getComponents();

        // Custom Name
        var customName = components.get(DataComponentTypes.CUSTOM_NAME);
        if (customName != null) {
            hash = hash * 31 + customName.getString().hashCode();
        }

        // Lore
        var lore = components.get(DataComponentTypes.LORE);
        if (lore != null) {
            for (Text line : lore.lines()) {
                hash = hash * 31 + line.getString().hashCode();
            }
        }

        // Unbreakable
        var unbreakable = components.get(DataComponentTypes.UNBREAKABLE);
        if (unbreakable != null) {
            hash = hash * 31 + Boolean.hashCode(unbreakable.showInTooltip());
        }

        // Custom NBT
        var customNbt = components.get(DataComponentTypes.CUSTOM_DATA);
        if (customNbt != null) {
            hash = hash * 31 + customNbt.copyNbt().toString().hashCode();
        }

        // Enchantments
        var enchantments = item.getEnchantments();
        if (!enchantments.isEmpty()) {
            hash = hash * 31 + enchantments.hashCode();
        }

        return hash;
    }

    /**
     * 패널 드래그 확인
     */
    public static boolean isTitleBarClicked(double mouseX, double mouseY) {
        if (!isVisible) return false;

        return mouseX >= panelX && mouseX < panelX + PANEL_WIDTH &&
               mouseY >= panelY && mouseY < panelY + 30;
    }

    public static void drag(double deltaX, double deltaY) {
        panelX += (int)deltaX;
        panelY += (int)deltaY;
    }

    /**
     * 마우스 드래그 처리 (스크롤 바)
     */
    public static boolean handleMouseDrag(double mouseX, double mouseY) {
        if (!isVisible) return false;

        // 세로 스크롤 바 드래그
        if (isDraggingScrollBarY) {
            int scrollBarHeight = PANEL_HEIGHT - 75;

            // 드래그 거리 계산
            int dragDelta = (int)mouseY - scrollBarDragStartY;

            // 핸들 높이 계산
            int totalContentHeight = scrollBarHeight + maxScrollOffsetY;
            float handleRatio = (float) scrollBarHeight / totalContentHeight;
            int handleHeight = Math.max(20, (int)(scrollBarHeight * handleRatio));

            // 핸들이 움직일 수 있는 범위
            int maxHandleY = scrollBarHeight - handleHeight;

            // 드래그 거리를 스크롤 오프셋으로 변환
            if (maxHandleY > 0) {
                float dragRatio = (float)dragDelta / maxHandleY;
                scrollOffsetY = scrollBarDragStartOffsetY + (int)(maxScrollOffsetY * dragRatio);

                // 범위 제한
                scrollOffsetY = Math.max(0, Math.min(scrollOffsetY, maxScrollOffsetY));
            }

            return true;
        }

        // 가로 스크롤 바 드래그
        if (isDraggingScrollBarX) {
            int scrollBarWidth = PANEL_WIDTH - 20;

            // 드래그 거리 계산
            int dragDelta = (int)mouseX - scrollBarDragStartX;

            // 핸들 너비 계산
            int visibleWidth = PANEL_WIDTH - 40;
            int totalContentWidth = visibleWidth + maxScrollOffsetX;
            float handleRatio = (float) scrollBarWidth / totalContentWidth;
            int handleWidth = Math.max(20, (int)(scrollBarWidth * handleRatio));

            // 핸들이 움직일 수 있는 범위
            int maxHandleX = scrollBarWidth - handleWidth;

            // 드래그 거리를 스크롤 오프셋으로 변환
            if (maxHandleX > 0) {
                float dragRatio = (float)dragDelta / maxHandleX;
                scrollOffsetX = scrollBarDragStartOffsetX + (int)(maxScrollOffsetX * dragRatio);

                // 범위 제한
                scrollOffsetX = Math.max(0, Math.min(scrollOffsetX, maxScrollOffsetX));
            }

            return true;
        }

        return false;
    }

    /**
     * 마우스 릴리스 처리 (스크롤 바 드래그 종료)
     */
    public static boolean handleMouseRelease(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (isDraggingScrollBarY) {
                isDraggingScrollBarY = false;
                return true;
            }
            if (isDraggingScrollBarX) {
                isDraggingScrollBarX = false;
                return true;
            }
        }
        return false;
    }

    public static boolean handleScroll(double mouseX, double mouseY, double amount) {
        if (!isVisible) return false;

        // 패널 내부에서 스크롤
        if (mouseX >= panelX && mouseX < panelX + PANEL_WIDTH &&
            mouseY >= panelY && mouseY < panelY + PANEL_HEIGHT) {

            // Shift 키를 누르면 가로 스크롤, 아니면 세로 스크롤
            boolean isShiftPressed = net.minecraft.client.gui.screen.Screen.hasShiftDown();

            if (isShiftPressed && maxScrollOffsetX > 0) {
                // 가로 스크롤
                scrollOffsetX -= (int)(amount * 20);

                // 범위 제한
                if (scrollOffsetX < 0) scrollOffsetX = 0;
                if (scrollOffsetX > maxScrollOffsetX) {
                    scrollOffsetX = maxScrollOffsetX;
                }
            } else {
                // 세로 스크롤
                scrollOffsetY -= (int)(amount * 20);

                // 범위 제한
                if (scrollOffsetY < 0) scrollOffsetY = 0;
                if (maxScrollOffsetY > 0 && scrollOffsetY > maxScrollOffsetY) {
                    scrollOffsetY = maxScrollOffsetY;
                }
            }

            return true;
        }

        return false;
    }
}
