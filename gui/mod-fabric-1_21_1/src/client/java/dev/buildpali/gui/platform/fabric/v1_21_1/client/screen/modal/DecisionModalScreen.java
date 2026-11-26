package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.modal;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;

import java.util.List;

/**
 * 재사용 가능한 2-버튼 결정 모달.
 * 필요 시 "기본값으로 저장" 같은 체크형 토글을 포함할 수 있다.
 */
public final class DecisionModalScreen extends Screen {

    private final String titleText;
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
    private long openedMs = 0L;
    private int cardLeft, cardTop, cardWidth, cardHeight;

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
        super(Text.literal(title == null ? "" : title));
        this.titleText = title == null ? "" : title;
        this.headline = headline == null ? "" : headline;
        this.detailLine1 = detailLine1 == null ? "" : detailLine1;
        this.detailLine2 = detailLine2 == null ? "" : detailLine2;
        this.rememberLabel = rememberLabel;
        this.confirmLabel = confirmLabel == null ? "" : confirmLabel;
        this.cancelLabel = cancelLabel == null ? "" : cancelLabel;
        this.accentColor = accentColor;
        this.onConfirm = onConfirm;
        this.onCancel = onCancel;
    }

    private int resolvedBoxWidth() {
        return Math.min(380, Math.max(250, this.width - 24));
    }

    private boolean isDanger() {
        if (accentColor == 0) return true;
        int r = (accentColor >> 16) & 0xFF, g = (accentColor >> 8) & 0xFF, b = accentColor & 0xFF;
        return r > 180 && r > g * 2 && r > b * 2;
    }

    private int resolvedBoxHeight(List<OrderedText> hl, List<OrderedText> d1, List<OrderedText> d2) {
        int headerH = 26;
        int linesH = (hl.size() * 12) + (d1.size() + d2.size()) * 11 + 14;
        return headerH + linesH + (hasRememberToggle() ? 62 : 36);
    }

    @Override
    protected void init() {
        if (openedMs == 0L) openedMs = System.currentTimeMillis();
        int boxW = resolvedBoxWidth();
        List<OrderedText> hl = this.textRenderer.wrapLines(Text.literal(headline), boxW - 24);
        List<OrderedText> d1 = this.textRenderer.wrapLines(Text.literal(detailLine1), boxW - 24);
        List<OrderedText> d2 = this.textRenderer.wrapLines(Text.literal(detailLine2), boxW - 24);
        int boxH = resolvedBoxHeight(hl, d1, d2);
        int left = (this.width - boxW) / 2;
        int top = (this.height - boxH) / 2;
        this.cardLeft = left;
        this.cardTop = top;
        this.cardWidth = boxW;
        this.cardHeight = boxH;

        // Top-right close icon button
        this.addDrawableChild(new CloseButtonWidget(left + boxW - 22, top + 4, 18, () -> {
            rememberChoice = false;
            close();
        }));

        int contentEndY = top + 30 + hl.size() * 12 + (d1.size() + d2.size()) * 11 + 6;
        if (hasRememberToggle()) {
            var remember = new LeverComponent(Text.literal(rememberLabel),
                    () -> rememberChoice, v -> rememberChoice = v);
            remember.setDimensionsAndPosition(boxW - 24, 20, left + 12, contentEndY);
            this.addDrawableChild(remember);
        }

        int cancelW = Math.max(54, Math.min(140, this.textRenderer.getWidth(cancelLabel) + 14));
        int confirmW = Math.max(54, Math.min(140, this.textRenderer.getWidth(confirmLabel) + 14));
        int totalBtnW = cancelW + 8 + confirmW;
        int startX = left + Math.max(10, boxW - 12 - totalBtnW);
        int actionY = top + boxH - 28;
        boolean danger = isDanger();

        // Cancel LEFT, Confirm RIGHT
        this.addDrawableChild(new LabeledActionButtonWidget(
                startX, actionY, cancelW, 20, Text.literal(cancelLabel), false, false, () -> {
            resolved = true;
            if (onCancel != null) onCancel.run();
            close();
        }));

        this.addDrawableChild(new LabeledActionButtonWidget(
                startX + cancelW + 8, actionY, confirmW, 20, Text.literal(confirmLabel), true, danger, () -> {
            resolved = true;
            if (onConfirm != null) onConfirm.run();
            close();
        }));
    }

    private static final class CloseButtonWidget extends ButtonWidget {
        CloseButtonWidget(int x, int y, int size, Runnable action) {
            super(x, y, size, size, Text.translatable("gui.modal.close"), b -> action.run(), DEFAULT_NARRATION_SUPPLIER);
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            int bg = EditorStyle.get(isHovered() ? Token.BUTTON_HOVERED : Token.BUTTON);
            int border = EditorStyle.get(isHovered() ? Token.BORDER : Token.SEPARATOR);
            EditorStyle.drawChamferedFrame(context, getX(), getY(), getWidth(), getHeight(), bg, border, 0);
            if (isFocused()) EditorStyle.drawFocusOutline(context, getX(), getY(), getWidth(), getHeight());
            GuiIconResources.drawCentered(context, GuiIconResources.CLOSE, getX(), getY(), getWidth(), getHeight(),
                    EditorStyle.contrastTextOn(bg));
        }
    }

    private static final class LabeledActionButtonWidget extends ButtonWidget {
        private final boolean primary;
        private final boolean danger;

        LabeledActionButtonWidget(int x, int y, int w, int h, Text message, boolean primary, boolean danger, Runnable action) {
            super(x, y, w, h, message, b -> action.run(), DEFAULT_NARRATION_SUPPLIER);
            this.primary = primary;
            this.danger = danger;
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            int bg;
            int border;
            if (!active) {
                bg = EditorStyle.get(primary ? Token.CHIP_ARMED_DISABLED : Token.BUTTON_DISABLED);
                border = EditorStyle.get(Token.SEPARATOR);
            } else if (danger) {
                int dangerCol = EditorStyle.semanticDangerText();
                bg = EditorStyle.blend(EditorStyle.get(Token.WINDOW_BG), dangerCol, isHovered() ? 0.52f : 0.38f);
                border = dangerCol;
            } else if (primary) {
                bg = EditorStyle.get(isHovered() ? Token.CHIP_ARMED_HOVERED : Token.CHIP_ARMED);
                border = EditorStyle.get(Token.ACCENT);
            } else {
                bg = EditorStyle.get(isHovered() ? Token.BUTTON_HOVERED : Token.BUTTON);
                border = EditorStyle.get(isHovered() ? Token.BORDER : Token.SEPARATOR);
            }
            int hi = active ? EditorStyle.blend(bg, EditorStyle.get(Token.TEXT), EditorStyle.isLightTheme() ? 0.22f : 0.08f) : 0;
            EditorStyle.drawChamferedFrame(context, x, y, w, h, bg, border, hi);
            if (isFocused()) EditorStyle.drawFocusOutline(context, x, y, w, h);
            var tr = net.minecraft.client.MinecraftClient.getInstance().textRenderer;
            int fg = active ? EditorStyle.contrastTextOn(bg) : EditorStyle.get(Token.TEXT_MUTED);
            int tw = tr.getWidth(getMessage());
            context.drawText(tr, getMessage(), x + (w - tw) / 2, y + (h - 8) / 2, fg, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button == 0 && System.currentTimeMillis() - openedMs >= 80L) {
            boolean inside = mouseX >= cardLeft && mouseX <= cardLeft + cardWidth
                    && mouseY >= cardTop && mouseY <= cardTop + cardHeight;
            if (!inside) {
                rememberChoice = false;
                close();
                return true;
            }
        }
        return false;
    }

    @Override
    public void close() {
        if (!resolved) {
            resolved = true;
            rememberChoice = false;
            if (onCancel != null) onCancel.run();
        }
        if (this.client != null) {
            this.client.setScreen(null);
        }
    }

    @Override
    public void removed() {
        if (!resolved) {
            resolved = true;
            rememberChoice = false;
            if (onCancel != null) onCancel.run();
        }
        super.removed();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Keep 3D viewport sharp without MC 1.21.1 blur overwriting our card inside super.render().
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
        List<OrderedText> hl = this.textRenderer.wrapLines(Text.literal(headline), boxW - 24);
        List<OrderedText> d1 = this.textRenderer.wrapLines(Text.literal(detailLine1), boxW - 24);
        List<OrderedText> d2 = this.textRenderer.wrapLines(Text.literal(detailLine2), boxW - 24);
        int boxH = resolvedBoxHeight(hl, d1, d2);
        int left = (this.width - boxW) / 2;
        int top = (this.height - boxH) / 2;
        this.cardLeft = left;
        this.cardTop = top;
        this.cardWidth = boxW;
        this.cardHeight = boxH;

        EditorStyle.withPhysicalPixels(context, s -> {
            int px = left * s, py = top * s, pw = boxW * s, ph = boxH * s;
            int border = EditorStyle.get(Token.BORDER);
            int sep = EditorStyle.get(Token.SEPARATOR);
            context.fill(px, py, px + pw, py + ph, EditorStyle.get(Token.POPUP_BG));
            context.fill(px, py, px + pw, py + 1, border);
            context.fill(px, py + ph - 1, px + pw, py + ph, border);
            context.fill(px, py, px + 1, py + ph, border);
            context.fill(px + pw - 1, py, px + pw, py + ph, border);
            context.fill(px + 10 * s, py + 24 * s, px + pw - 26 * s, py + 24 * s + 1, sep);
        });

        context.drawText(this.textRenderer, titleText, left + 10, top + 9, EditorStyle.get(Token.TEXT), false);

        int yCursor = top + 30;
        int headColor = isDanger() ? EditorStyle.semanticDangerText()
                : (accentColor != 0 ? accentColor : EditorStyle.semanticWarningText());
        for (OrderedText line : hl) {
            int lw = this.textRenderer.getWidth(line);
            context.drawText(this.textRenderer, line, (this.width - lw) / 2, yCursor, headColor, false);
            yCursor += 12;
        }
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
