package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIAnimationManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIFeedbackRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIResponsiveManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.minecraft.text.Text;

/**
 * GUI 렌더링 로직 모듈화 - UIThemeManager 통합
 * Axiom 스타일의 세련된 렌더링 구현
 */
public class RenderingModule {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-rendering");

    /**
     * 드래그 중인 아이템 렌더링 (테마 색상 적용)
     */
    public static void renderDraggedItem(DrawContext context, ItemStack draggedStack,
                                        double mouseX, double mouseY, TextRenderer textRenderer) {
        if (!draggedStack.isEmpty()) {
            context.getMatrices().push();
            context.getMatrices().translate(0, 0, 200);
            context.drawItem(draggedStack, (int)mouseX - 8, (int)mouseY - 8);
            context.drawItemInSlot(textRenderer, draggedStack, (int)mouseX - 8, (int)mouseY - 8);
            context.getMatrices().pop();
        }
    }

    /**
     * 개수 선택 드래그 UI 렌더링 (Axiom 스타일)
     */
    public static void renderCountSelection(DrawContext context, int selectedCount,
                                           int dragStartSlot, int[] slotPos,
                                           double mouseX, double mouseY, TextRenderer textRenderer) {
        String countText = "Count: " + selectedCount;
        int textWidth = textRenderer.getWidth(countText);
        int displayX;
        int displayY;

        if (slotPos != null) {
            displayX = slotPos[0] + 9 - textWidth / 2;
            displayY = slotPos[1] - 18;
        } else {
            displayX = (int)mouseX - textWidth / 2;
            displayY = (int)mouseY - 25;
        }

        // 테마 색상 적용
        int bgColor = UIThemeManager.getColor("surface");
        int borderColor = UIThemeManager.getColor("primary");
        int textColor = UIThemeManager.getColor("text_primary");

        // 배경
        context.fill(displayX - 6, displayY - 6, displayX + textWidth + 6, displayY + 16, bgColor);
        // 테두리
        context.fill(displayX - 6, displayY - 6, displayX + textWidth + 6, displayY - 4, borderColor);

        context.drawTextWithShadow(textRenderer, countText, displayX, displayY, textColor);
    }

    /**
     * 드래그 분배 미리보기 렌더링 (좌/우클릭 구분)
     */
    public static void renderDragSplitPreview(DrawContext context, ItemStack previewStack,
                                             int dragStartSlotForSplit, int dragEndSlotForPreview,
                                             boolean isRightClick,
                                             double mouseX, double mouseY, TextRenderer textRenderer) {
        if (previewStack.isEmpty()) return;

        int startSlot = dragStartSlotForSplit;
        int endSlot = dragEndSlotForPreview;
        int minSlot = Math.min(startSlot, endSlot);
        int maxSlot = Math.max(startSlot, endSlot);

        int totalItems = previewStack.getCount();
        int numSlots = maxSlot - minSlot + 1;

        String previewText;
        if (isRightClick) {
            // 우클릭: 각 슬롯에 1개씩
            int itemsToPlace = Math.min(totalItems, numSlots);
            previewText = String.format("Drop 1 per slot (%d slots)", itemsToPlace);
        } else {
            // 좌클릭: 균등 분배
            int itemsPerSlot = totalItems / numSlots;
            int remainder = totalItems % numSlots;
            previewText = String.format("Distribute %d items (%d each", totalItems, itemsPerSlot);
            if (remainder > 0) {
                previewText += String.format(", +%d)", remainder);
            } else {
                previewText += ")";
            }
        }

        int textWidth = textRenderer.getWidth(previewText);
        int previewX = (int)mouseX - textWidth / 2;
        int previewY = (int)mouseY - 35;

        int bgColor = UIThemeManager.getColor("surface");
        int textColor = UIThemeManager.getColor("success");

        // 배경
        context.fill(previewX - 6, previewY - 3, previewX + textWidth + 6, previewY + 13, bgColor);
        // 텍스트
        context.drawTextWithShadow(textRenderer, previewText, previewX, previewY, textColor);
    }


    /**
     * 기능 블록 버튼 렌더링 (Axiom 스타일)
     */
    public static void renderFunctionalBlockButton(DrawContext context, int buttonX, int buttonY,
                                                  int buttonWidth, int buttonHeight,
                                                  double mouseX, double mouseY,
                                                  TextRenderer textRenderer) {
        boolean isHovered = mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
                          mouseY >= buttonY && mouseY < buttonY + buttonHeight;

        // 테마 색상
        int bgColor = isHovered ? UIThemeManager.getColor("primary_hover") : UIThemeManager.getColor("surface_variant");
        int textColor = isHovered ? UIThemeManager.getColor("text_primary") : UIThemeManager.getColor("text_secondary");
        int borderColor = UIThemeManager.getColor("border");

        // 버튼 배경
        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, bgColor);

        // 버튼 테두리
        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + 1, borderColor);
        context.fill(buttonX, buttonY + buttonHeight - 1, buttonX + buttonWidth, buttonY + buttonHeight, borderColor);
        context.fill(buttonX, buttonY, buttonX + 1, buttonY + buttonHeight, borderColor);
        context.fill(buttonX + buttonWidth - 1, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, borderColor);

        // 버튼 텍스트
        context.drawCenteredTextWithShadow(textRenderer, Text.translatable("gui.render.functional_block").getString(), buttonX + buttonWidth / 2,
            buttonY + (buttonHeight - textRenderer.fontHeight) / 2, textColor);
    }

    /**
     * 줌 정보 렌더링 (Axiom 스타일)
     */
    public static void renderZoomInfo(DrawContext context, float zoom, int centerX,
                                     int screenHeight, TextRenderer textRenderer) {
        int infoY = screenHeight - 15;
        String zoomText = String.format("Zoom: %.1f%%", zoom * 100);
        int textColor = UIThemeManager.getColor("text_primary");
        context.drawTextWithShadow(textRenderer, zoomText, centerX + 10, infoY, textColor);
    }

    /**
     * 호버 효과가 있는 버튼 렌더링 (Axiom 스타일)
     */
    public static void renderThemedButton(DrawContext context, int x, int y, int width, int height,
                                         String text, boolean isHovered, boolean isPressed,
                                         TextRenderer textRenderer) {
        UIFeedbackRenderer.renderHoverButton(context, x, y, width, height, text, isHovered, isPressed, textRenderer);
    }

    /**
     * 로딩 스피너 렌더링 (Axiom 스타일)
     */
    public static void renderSpinner(DrawContext context, int x, int y, int size) {
        UIFeedbackRenderer.renderSpinner(context, x, y, size);
    }

    /**
     * 진행 바 렌더링 (Axiom 스타일)
     */
    public static void renderProgressBar(DrawContext context, int x, int y, int width, int height,
                                        float progress, String label) {
        UIFeedbackRenderer.renderProgressBar(context, x, y, width, height, progress, label);
    }

    /**
     * 토스트 알림 렌더링 (Axiom 스타일)
     */
    public static void renderToast(DrawContext context, int x, int y, String message,
                                  String type, TextRenderer textRenderer) {
        UIFeedbackRenderer.renderToast(context, x, y, message, type, textRenderer);
    }

    /**
     * 펄스 효과 렌더링 (Axiom 스타일)
     */
    public static void renderPulseEffect(DrawContext context, int x, int y, int size) {
        UIFeedbackRenderer.renderPulseEffect(context, x, y, size, UIThemeManager.getColor("primary"));
    }

    /**
     * 토스트 알림 생성 (편의 메서드)
     */
    public static void showToast(String message, String type) {
        UIFeedbackRenderer.showToast(message, type);
    }

    /**
     * 토스트 알림 표시 여부
     */
    public static boolean shouldShowToast() {
        return UIFeedbackRenderer.shouldShowToast();
    }

    /**
     * 현재 토스트 메시지
     */
    public static String getCurrentToastMessage() {
        return UIFeedbackRenderer.getCurrentToastMessage();
    }

    /**
     * 현재 토스트 타입
     */
    public static String getCurrentToastType() {
        return UIFeedbackRenderer.getCurrentToastType();
    }

    /**
     * 애니메이션이 활성화되어 있는지 확인
     */
    public static boolean isAnimating(String animationKey) {
        return UIAnimationManager.isAnimating(animationKey);
    }

    /**
     * 애니메이션 페이드 값 계산
     */
    public static float getAnimationFade(String animationKey) {
        return UIAnimationManager.calculateFade(animationKey);
    }

    /**
     * 애니메이션 슬라이드 X 오프셋
     */
    public static int getAnimationSlideX(String animationKey, int maxDistance) {
        return UIAnimationManager.calculateSlideX(animationKey, maxDistance);
    }

    /**
     * 애니메이션 스케일 값
     */
    public static float getAnimationScale(String animationKey) {
        return UIAnimationManager.calculateScale(animationKey);
    }

    /**
     * 리플 효과 렌더링
     */
    public static void renderAnimatedRipple(DrawContext context, int x, int y, String animationKey, int maxRadius) {
        int radius = UIAnimationManager.calculateRippleRadius(animationKey, maxRadius);
        float alpha = UIAnimationManager.calculateRippleAlpha(animationKey);

        if (radius > 0 && alpha > 0) {
            int rippleColor = UIThemeManager.getColorWithAlpha("primary", alpha);
            // 간단한 원형 리플 (실제로는 더 복잡한 그래픽 필요)
            context.fill(x - radius, y - radius, x + radius, y + radius, rippleColor);
        }
    }

    /**
     * 페이드 애니메이션으로 컴포넌트 렌더링
     */
    public static int getAnimatedAlpha(String animationKey) {
        float fade = UIAnimationManager.calculateFade(animationKey);
        return (int) (fade * 255);
    }

    /**
     * 슬라이드 애니메이션으로 위치 조정
     */
    public static int getAnimatedX(int baseX, String animationKey, int maxDistance) {
        int slideX = UIAnimationManager.calculateSlideX(animationKey, maxDistance);
        return baseX + slideX;
    }

    /**
     * 스케일 애니메이션으로 크기 조정 (중심 기준)
     */
    public static int getAnimatedWidth(int baseWidth, String animationKey) {
        float scale = UIAnimationManager.calculateScale(animationKey);
        return (int) (baseWidth * scale);
    }

    /**
     * 포커스 링 렌더링 (접근성)
     */
    public static void renderFocusRing(DrawContext context, int x, int y, int width, int height) {
        int color = UIResponsiveManager.getFocusRingColor();
        int thickness = UIResponsiveManager.getFocusRingThickness();
        int offset = UIResponsiveManager.getFocusRingOffset();

        // 외부 포커스 링
        context.fill(x - offset, y - offset, x + width + offset, y - offset + thickness, color);
        context.fill(x - offset, y + height + offset - thickness, x + width + offset, y + height + offset, color);
        context.fill(x - offset, y - offset, x - offset + thickness, y + height + offset, color);
        context.fill(x + width + offset - thickness, y - offset, x + width + offset, y + height + offset, color);
    }

    /**
     * 반응형 크기 계산
     */
    public static int getResponsiveWidth(int baseWidth) {
        return UIResponsiveManager.getResponsivePanelWidth(baseWidth);
    }

    /**
     * 반응형 간격 계산
     */
    public static int getResponsiveSpacing(int baseSpacing) {
        return UIResponsiveManager.getResponsiveSpacing(baseSpacing);
    }

    /**
     * 스케일된 폰트 크기
     */
    public static int getScaledFontSize(int baseFontSize) {
        return UIResponsiveManager.getScaledFontSize(baseFontSize);
    }

    /**
     * 터치 대상 크기 확인
     */
    public static boolean isTouchTargetSufficient(int width, int height) {
        int minSize = UIResponsiveManager.getMinimumTouchTarget();
        return width >= minSize && height >= minSize;
    }
}

