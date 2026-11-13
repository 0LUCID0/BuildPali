package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.modal;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;

/**
 * 재사용 가능한 2-버튼 결정 모달.
 * 필요 시 "기본값으로 저장" 같은 체크형 토글을 포함할 수 있다.
 */
public final class DecisionModalScreen extends Screen {

    private final String headline;
    private final String detailLine1;
    private final String detailLine2;
    private final String rememberLabel;
    private final String confirmLabel;
    private final String cancelLabel;
    private final Runnable onConfirm;
    private final Runnable onCancel;
    private final int accentColor;

    private boolean rememberChoice = false;
    private boolean resolved = false;

    public DecisionModalScreen(
            String title,
            String headline,
            String detailLine1,
            String detailLine2,
            String rememberLabel,
            String confirmLabel,
            String cancelLabel,
            int accentColor,
            Runnable onConfirm,
            Runnable onCancel
    ) {
        super(Text.literal(title));
        this.headline = headline;
        this.detailLine1 = detailLine1;
        this.detailLine2 = detailLine2;
        this.rememberLabel = rememberLabel;
        this.confirmLabel = confirmLabel;
        this.cancelLabel = cancelLabel;
        this.accentColor = accentColor;
        this.onConfirm = onConfirm;
        this.onCancel = onCancel;
    }

    @Override
    protected void init() {
        int boxW = 360;
        int boxH = hasRememberToggle() ? 150 : 124;
        int left = (this.width - boxW) / 2;
        int top = (this.height - boxH) / 2;

        if (hasRememberToggle()) {
            var remember = new LeverComponent(Text.literal(rememberLabel),
                    () -> rememberChoice, v -> rememberChoice = v);
            remember.setDimensionsAndPosition(boxW - 40, 20, left + 20, top + 86);
            this.addDrawableChild(remember);
        }

        int actionY = hasRememberToggle() ? top + 114 : top + 88;
        int centerX = left + boxW / 2;
        this.addDrawableChild(new SquareIconButtonWidget(
                centerX - 28, actionY, 24, GuiIconResources.CHECK,
                EditorFixedColors.Semantic.SUCCESS, EditorFixedColors.Semantic.SUCCESS_HOVER,
                EditorFixedColors.Semantic.SUCCESS_HOVER, confirmLabel,
                () -> {
                    resolved = true;
                    onConfirm.run();
                    close();
                }));

        this.addDrawableChild(new SquareIconButtonWidget(
                centerX + 4, actionY, 24, GuiIconResources.CLOSE,
                EditorStyle.get(EditorStyle.Token.BUTTON), EditorFixedColors.Semantic.DANGER_HOVER,
                EditorStyle.get(EditorStyle.Token.BORDER), cancelLabel,
                () -> {
                    resolved = true;
                    onCancel.run();
                    close();
                }));
    }

    private static final class SquareIconButtonWidget extends ButtonWidget {
        private final Identifier icon;
        private final int idleBg;
        private final int hoverBg;
        private final int borderColor;

        SquareIconButtonWidget(int x, int y, int size, Identifier icon,
                               int idleBg, int hoverBg, int borderColor,
                               String tooltip, Runnable action) {
            super(x, y, size, size, Text.empty(), b -> action.run(), DEFAULT_NARRATION_SUPPLIER);
            this.icon = icon;
            this.idleBg = idleBg;
            this.hoverBg = hoverBg;
            this.borderColor = borderColor;
            if (tooltip != null && !tooltip.isEmpty()) {
                setTooltip(Tooltip.of(Text.literal(tooltip)));
            }
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();
            int bg = !active ? EditorStyle.get(EditorStyle.Token.BUTTON_DISABLED) : (isHovered() ? hoverBg : idleBg);
            int border = isFocused() ? EditorFixedColors.Semantic.FOCUS_INDICATOR_BAR : borderColor;
            context.fill(x, y, x + w, y + h, bg);
            context.drawBorder(x, y, w, h, border);
            GuiIconResources.drawCentered(context, icon, x, y, w, h,
                active ? EditorFixedColors.Semantic.ICON_WHITE : EditorFixedColors.Semantic.ICON_DISABLED);
        }
    }

    @Override
    public void close() {
        if (!resolved) {
            resolved = true;
            onCancel.run();
        }
        if (this.client != null) {
            this.client.setScreen(null);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    public boolean rememberChoice() {
        return rememberChoice;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0xAA000000);

        int boxW = 360;
        int boxH = hasRememberToggle() ? 150 : 124;
        int left = (this.width - boxW) / 2;
        int top = (this.height - boxH) / 2;
        context.fill(left, top, left + boxW, top + boxH, 0xEE1A1A1A);
        context.fill(left, top, left + boxW, top + 1, 0xFF3A3A3A);
        context.fill(left, top + boxH - 1, left + boxW, top + boxH, 0xFF3A3A3A);
        context.fill(left, top, left + 1, top + boxH, 0xFF3A3A3A);
        context.fill(left + boxW - 1, top, left + boxW, top + boxH, 0xFF3A3A3A);

        context.drawCenteredTextWithShadow(this.textRenderer, headline, this.width / 2, top + 12, accentColor);
        context.drawCenteredTextWithShadow(this.textRenderer, detailLine1, this.width / 2, top + 36, 0xFFE0E0E0);
        context.drawCenteredTextWithShadow(this.textRenderer, detailLine2, this.width / 2, top + 50, 0xFFBDBDBD);

        super.render(context, mouseX, mouseY, delta);
    }

    private boolean hasRememberToggle() {
        return rememberLabel != null && !rememberLabel.isBlank();
    }

}
