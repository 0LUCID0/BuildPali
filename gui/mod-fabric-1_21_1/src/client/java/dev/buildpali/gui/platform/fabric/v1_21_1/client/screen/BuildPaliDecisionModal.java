package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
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
    private boolean ignoreFirstBackdropClick = true;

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
        this.accentColor = accentColor != 0 ? accentColor : 0xFFE11D48;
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

    public FlowLayout buildModal() {
        int sw = 854, sh = 480;
        var win = net.minecraft.client.MinecraftClient.getInstance().getWindow();
        if (win != null) { sw = win.getScaledWidth(); sh = win.getScaledHeight(); }

        // 3D 뷰포트 대비 적응형 카드 너비 계산 (최소 300 ~ 최대 440, 화면의 38% 보간)
        int cardW = AdaptiveContainer.resolveResponsiveWidth(sw, 0.38, 300, 440);
        int pad = 12;
        int innerW = cardW - (pad * 2);

        // the whole window, placed at its corner: a fill(100) child of the root flow went below the editor's
        // header and ran off the bottom of the screen
        overlay = AdaptiveContainer.screenOverlay();
        overlay.positioning(io.wispforest.owo.ui.core.Positioning.absolute(0, 0));
        overlay.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        overlay.surface(Surface.flat(0x77000000));

        FlowLayout card = AdaptiveContainer.fluidCard(0.38, 300, 440);
        card.padding(Insets.of(pad));
        card.gap(10);
        card.surface(EditorStyle.surface(EditorStyle.Token.POPUP_BG));

        // 1. 헤더 (경고 아이콘 + 타이틀 + 닫기 버튼)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        header.verticalAlignment(VerticalAlignment.CENTER);

        int titleFill = AdaptiveContainer.fillRemainingPercent(innerW, 18 + 6, 60, 92);
        var titleLbl = Components.label(Text.literal("⚠️ ").append(resolveText(title)));
        titleLbl.color(Color.ofArgb(accentColor));
        titleLbl.sizing(Sizing.fill(titleFill), Sizing.content());
        header.child(w(titleLbl));

        var closeBtn = Components.button(Text.literal("✕"), b -> handleCancel());
        size(closeBtn, Sizing.fixed(18), Sizing.fixed(18));
        closeBtn.renderer(EditorStyle.button());
        UIButtonStyler.markCustomRenderer(closeBtn);
        header.child(w(closeBtn));
        card.child(header);

        // 2. 바디 내용
        if (!headline.isEmpty()) {
            var headLbl = Components.label(resolveText(headline));
            headLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
            card.child(w(headLbl));
        }

        if (!detailLine1.isEmpty()) {
            var d1 = Components.label(resolveText(detailLine1));
            d1.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            card.child(w(d1));
        }

        if (!detailLine2.isEmpty()) {
            var d2 = Components.label(resolveText(detailLine2));
            d2.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            card.child(w(d2));
        }

        // 3. 하단 액션 버튼 행 (취소 / 확인) - 2개 버튼과 갭(6px)에 맞춘 동적 fill 변수 산출
        int actionBtnFill = AdaptiveContainer.fillColumnsPercent(innerW, 2, 6);

        FlowLayout actions = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        actions.gap(6);
        actions.verticalAlignment(VerticalAlignment.CENTER);

        var cancelBtn = Components.button(resolveText(cancelLabel), b -> handleCancel());
        size(cancelBtn, Sizing.fill(actionBtnFill), Sizing.fixed(22));
        cancelBtn.renderer(EditorStyle.button());
        actions.child(w(cancelBtn));

        var confirmBtn = Components.button(resolveText(confirmLabel), b -> handleConfirm());
        size(confirmBtn, Sizing.fill(actionBtnFill), Sizing.fixed(22));
        confirmBtn.renderer(ButtonComponent.Renderer.flat(
                accentColor,
                blendColor(accentColor, 0xFFFFFFFF, 0.15f),
                blendColor(accentColor, 0xFF000000, 0.3f)
        ));
        UIButtonStyler.markCustomRenderer(confirmBtn);
        actions.child(w(confirmBtn));

        card.child(actions);
        overlay.child(card);

        return overlay;
    }

    private void handleConfirm() {
        playClickSound();
        if (onConfirm != null) onConfirm.run();
        closeModal();
    }

    private void handleCancel() {
        playClickSound();
        if (onCancel != null) onCancel.run();
        closeModal();
    }

    public void closeModal() {
        if (onClose != null) onClose.run();
    }

    private void playClickSound() {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        }
    }

    private static int blendColor(int base, int target, float ratio) {
        int a = (base >> 24) & 0xFF;
        int r1 = (base >> 16) & 0xFF, g1 = (base >> 8) & 0xFF, b1 = base & 0xFF;
        int r2 = (target >> 16) & 0xFF, g2 = (target >> 8) & 0xFF, b2 = target & 0xFF;
        int r = (int) (r1 + (r2 - r1) * ratio);
        int g = (int) (g1 + (g2 - g1) * ratio);
        int b = (int) (b1 + (b2 - b1) * ratio);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
