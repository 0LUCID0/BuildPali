package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 에디터 세션을 유지하는 인스크린 범용 확인/결정 모달 (BuildPaliDecisionModal)
 *
 * <p>바닐라 Screen 전환 없이 에디터 3D 뷰포트 위에서 직접 동작하여
 * 카메라 조준점, 열린 도크 상태, 기즈모 선택 영역을 완벽하게 보존합니다.</p>
 */
public final class BuildPaliDecisionModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final String title;
    private final String headline;
    private final String detailLine1;
    private final String detailLine2;
    private final String confirmLabel;
    private final String cancelLabel;
    private final int accentColor;
    private final Runnable onConfirm;
    private final Runnable onCancel;
    private final Runnable onClose;

    private FlowLayout overlay;
    private boolean resolved = false;

    public BuildPaliDecisionModal(
            BuildPaliOwoMainScreen mainScreen,
            String title,
            String headline,
            String detailLine1,
            String detailLine2,
            String confirmLabel,
            String cancelLabel,
            int accentColor,
            Runnable onConfirm,
            Runnable onCancel,
            Runnable onClose
    ) {
        this.mainScreen = mainScreen;
        this.title = title == null ? "gui.modal.confirm.title" : title;
        this.headline = headline == null ? "" : headline;
        this.detailLine1 = detailLine1 == null ? "" : detailLine1;
        this.detailLine2 = detailLine2 == null ? "" : detailLine2;
        this.confirmLabel = confirmLabel == null ? "gui.button.confirm_text" : confirmLabel;
        this.cancelLabel = cancelLabel == null ? "gui.button.cancel" : cancelLabel;
        this.accentColor = accentColor;
        this.onConfirm = onConfirm;
        this.onCancel = onCancel;
        this.onClose = onClose;
    }

    private static Text resolveText(String str) {
        if (str == null || str.isEmpty()) return Text.empty();
        if (str.startsWith("gui.") || str.startsWith("key.") || str.startsWith("category.")) {
            return Text.translatable(str);
        }
        return Text.literal(str);
    }

    private static boolean isRedDominant(int argb) {
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        return r > 180 && r > g * 2 && r > b * 2;
    }

    public FlowLayout buildModal() {
        overlay = ModalChrome.backdrop(this::handleCancel);

        FlowLayout card = ModalChrome.styleCard(AdaptiveContainer.fluidCard(0.38, 300, 440));
        ModalChrome.bindEscape(card, this::handleCancel);

        // 1. 헤더 (타이틀 + 닫기 버튼)
        card.child(ModalChrome.headerBlock(resolveText(title), null, null, this::handleCancel));

        boolean danger = accentColor == 0 || isRedDominant(accentColor);

        // 2. 바디 내용
        if (!headline.isEmpty()) {
            var headLbl = Components.label(resolveText(headline));
            headLbl.color(Color.ofArgb(danger ? EditorStyle.semanticDangerText() : EditorStyle.get(Token.TEXT)));
            headLbl.horizontalSizing(Sizing.fill(100));
            card.child(w(headLbl));
        }

        if (!detailLine1.isEmpty()) {
            var d1 = Components.label(resolveText(detailLine1));
            d1.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
            d1.horizontalSizing(Sizing.fill(100));
            card.child(w(d1));
        }

        if (!detailLine2.isEmpty()) {
            var d2 = Components.label(resolveText(detailLine2));
            d2.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
            d2.horizontalSizing(Sizing.fill(100));
            card.child(w(d2));
        }

        FlowLayout actions = ModalChrome.footer();

        ButtonComponent cancelBtn = ModalChrome.neutralButton(
                resolveText(cancelLabel), "decision.cancel", b -> handleCancel());
        actions.child(w(cancelBtn));

        ButtonComponent confirmBtn = danger
                ? ModalChrome.dangerButton(resolveText(confirmLabel), "decision.confirm", b -> handleConfirm())
                : ModalChrome.primaryButton(resolveText(confirmLabel), "decision.confirm", b -> handleConfirm());
        actions.child(w(confirmBtn));

        card.child(actions);
        AdaptiveContainer.scrollMiddle(card);
        overlay.child(card);

        return overlay;
    }

    private void handleConfirm() {
        if (resolved) return;
        resolved = true;
        playClickSound();
        closeModal();
        if (onConfirm != null) onConfirm.run();
    }

    public void handleCancel() {
        if (resolved) return;
        resolved = true;
        playClickSound();
        closeModal();
        if (onCancel != null) onCancel.run();
    }

    public void closeModal() {
        if (onClose != null) onClose.run();
    }

    private void playClickSound() {
        var mc = MinecraftClient.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        }
    }
}
