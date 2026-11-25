package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.modal;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;

import java.util.List;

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

    private int resolvedBoxWidth() {
        return Math.min(360, Math.max(240, this.width - 24));
    }

    private int resolvedBoxHeight(List<OrderedText> d1, List<OrderedText> d2) {
        int textH = 34 + (d1.size() + d2.size()) * 11;
        return textH + (hasRememberToggle() ? 66 : 40);
    }

    @Override
    protected void init() {
        int boxW = resolvedBoxWidth();
        List<OrderedText> d1 = this.textRenderer.wrapLines(Text.literal(detailLine1), boxW - 24);
        List<OrderedText> d2 = this.textRenderer.wrapLines(Text.literal(detailLine2), boxW - 24);
        int boxH = resolvedBoxHeight(d1, d2);
        int left = (this.width - boxW) / 2;
        int top = (this.height - boxH) / 2;

        int rememberY = top + 36 + (d1.size() + d2.size()) * 11 + 4;
        if (hasRememberToggle()) {
            var remember = new LeverComponent(Text.literal(rememberLabel),
                    () -> rememberChoice, v -> rememberChoice = v);
            remember.setDimensionsAndPosition(boxW - 24, 20, left + 12, rememberY);
            this.addDrawableChild(remember);
        }

        int actionY = top + boxH - 32;
        int centerX = left + boxW / 2;
        // Cancel LEFT, Confirm RIGHT (matches BuildPaliDecisionModal)
        this.addDrawableChild(new SquareIconButtonWidget(
                centerX - 28, actionY, 24, GuiIconResources.CLOSE, false, cancelLabel,
                () -> {
                    resolved = true;
                    onCancel.run();
                    close();
                }));

        this.addDrawableChild(new SquareIconButtonWidget(
                centerX + 4, actionY, 24, GuiIconResources.CHECK, true, confirmLabel,
                () -> {
                    resolved = true;
                    onConfirm.run();
                    close();
                }));
    }

    private static final class SquareIconButtonWidget extends ButtonWidget {
        private final Identifier icon;
        private final boolean primary;

        SquareIconButtonWidget(int x, int y, int size, Identifier icon, boolean primary,
                               String tooltip, Runnable action) {
            super(x, y, size, size, Text.empty(), b -> action.run(), DEFAULT_NARRATION_SUPPLIER);
            this.icon = icon;
            this.primary = primary;
            if (tooltip != null && !tooltip.isEmpty()) {
                setTooltip(Tooltip.of(Text.literal(tooltip)));
            }
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            int bg;
            if (!active) {
                bg = EditorStyle.get(primary ? Token.CHIP_ARMED_DISABLED : Token.BUTTON_DISABLED);
            } else if (primary) {
                bg = isHovered() ? EditorStyle.get(Token.CHIP_ARMED_HOVERED) : EditorStyle.get(Token.CHIP_ARMED);
            } else {
                bg = isHovered() ? EditorStyle.get(Token.BUTTON_HOVERED) : EditorStyle.get(Token.BUTTON);
            }
            int border = primary ? EditorStyle.get(Token.ACCENT)
                    : (isHovered() ? EditorStyle.get(Token.BORDER) : EditorStyle.get(Token.SEPARATOR));
            int hi = active ? EditorStyle.blend(bg, EditorStyle.get(Token.TEXT), EditorStyle.isLightTheme() ? 0.22f : 0.08f) : 0;
            EditorStyle.drawChamferedFrame(context, x, y, w, h, bg, border, hi);
            if (isFocused()) {
                EditorStyle.drawFocusOutline(context, x, y, w, h);
            }
            int iconColor = active ? EditorStyle.contrastTextOn(bg) : EditorStyle.get(Token.TEXT_MUTED);
            GuiIconResources.drawCentered(context, icon, x, y, w, h, iconColor);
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
        context.fill(0, 0, this.width, this.height, 0x55000000);

        int boxW = resolvedBoxWidth();
        List<OrderedText> d1 = this.textRenderer.wrapLines(Text.literal(detailLine1), boxW - 24);
        List<OrderedText> d2 = this.textRenderer.wrapLines(Text.literal(detailLine2), boxW - 24);
        int boxH = resolvedBoxHeight(d1, d2);
        int left = (this.width - boxW) / 2;
        int top = (this.height - boxH) / 2;

        EditorStyle.withPhysicalPixels(context, s -> {
            int px = left * s, py = top * s, pw = boxW * s, ph = boxH * s;
            int border = EditorStyle.get(Token.BORDER);
            int sep = EditorStyle.get(Token.SEPARATOR);
            context.fill(px, py, px + pw, py + ph, EditorStyle.get(Token.POPUP_BG));
            context.fill(px, py, px + pw, py + 1, border);
            context.fill(px, py + ph - 1, px + pw, py + ph, border);
            context.fill(px, py, px + 1, py + ph, border);
            context.fill(px + pw - 1, py, px + pw, py + ph, border);
            context.fill(px + 10 * s, py + 28 * s, px + pw - 10 * s, py + 28 * s + 1, sep);
        });

        int headColor = accentColor != 0 ? accentColor : EditorStyle.semanticWarningText();
        context.drawCenteredTextWithShadow(this.textRenderer, headline, this.width / 2, top + 12, headColor);

        int yCursor = top + 36;
        int textColor = EditorStyle.get(Token.TEXT);
        for (OrderedText line : d1) {
            int lw = this.textRenderer.getWidth(line);
            context.drawText(this.textRenderer, line, (this.width - lw) / 2, yCursor, textColor, false);
            yCursor += 11;
        }
        int mutedColor = EditorStyle.get(Token.TEXT_MUTED);
        for (OrderedText line : d2) {
            int lw = this.textRenderer.getWidth(line);
            context.drawText(this.textRenderer, line, (this.width - lw) / 2, yCursor, mutedColor, false);
            yCursor += 11;
        }

        super.render(context, mouseX, mouseY, delta);
    }

    private boolean hasRememberToggle() {
        return rememberLabel != null && !rememberLabel.isBlank();
    }

}
