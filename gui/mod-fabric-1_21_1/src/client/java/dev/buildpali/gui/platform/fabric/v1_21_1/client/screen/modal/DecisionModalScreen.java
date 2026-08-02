package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.modal;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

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
            this.addDrawableChild(ButtonWidget.builder(
                    Text.literal(rememberButtonText()),
                    b -> {
                        rememberChoice = !rememberChoice;
                        b.setMessage(Text.literal(rememberButtonText()));
                    }
            ).dimensions(left + 20, top + 86, boxW - 40, 20).build());
        }

        int actionY = hasRememberToggle() ? top + 114 : top + 88;
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal(confirmLabel),
                b -> {
                    resolved = true;
                    onConfirm.run();
                    close();
                }
        ).dimensions(left + 20, actionY, 156, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal(cancelLabel),
                b -> {
                    resolved = true;
                    onCancel.run();
                    close();
                }
        ).dimensions(left + boxW - 176, actionY, 156, 20).build());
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

    private String rememberButtonText() {
        return (rememberChoice ? "☑ " : "☐ ") + rememberLabel;
    }
}
