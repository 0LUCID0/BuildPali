package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.ParentComponent;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * ⚙ BuildPali 에디터 팝업 모달 설정창 (Centered Modal Settings Popup)
 */
public final class BuildPaliSettingsModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private FlowLayout modalOverlay;

    public BuildPaliSettingsModal(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    public FlowLayout buildModal() {
        // ── 화면 전체 투명 암전 배경 (Dim Backdrop) ──
        modalOverlay = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        modalOverlay.surface(Surface.flat(0x88000000)); // 50% 반투명 딤
        modalOverlay.horizontalAlignment(HorizontalAlignment.CENTER);
        modalOverlay.verticalAlignment(VerticalAlignment.CENTER);

        // Backdrop 클릭 시 닫기
        modalOverlay.mouseDown().subscribe((x, y, btn) -> {
            closeModal();
            return true;
        });

        // ── 모달 메인 다이얼로그 카드 (Modal Card) ──
        FlowLayout card = Containers.verticalFlow(Sizing.fixed(380), Sizing.content());
        card.surface(Surface.flat(0xF118181A));
        card.padding(Insets.of(16));
        card.gap(12);

        // 카드 내부 클릭 시 배경 이벤트 전파 차단
        card.mouseDown().subscribe((x, y, btn) -> true);

        // 1. 헤더 (타이틀 + 닫기 버튼)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);

        var titleLabel = Components.label(Text.literal("⚙ BuildPali 에디터 환경 설정"));
        titleLabel.color(Color.ofArgb(0xFF4A9EFF));
        header.child(titleLabel);

        header.child(Components.label(Text.literal(" ")).sizing(Sizing.fill(), Sizing.content()));

        var closeBtn = Components.button(Text.literal("✖"), b -> closeModal());
        size(closeBtn, Sizing.fixed(18), Sizing.fixed(18));
        closeBtn.renderer(io.wispforest.owo.ui.component.ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF1A1A1A));
        header.child(w(closeBtn));

        card.child(header);

        // 구분선
        FlowLayout sep1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        sep1.surface(Surface.flat(0xFF333336));
        card.child(sep1);

        // 2. 설정 옵션 항목들
        EditorState state = EditorState.get();

        // [옵션 1] 비행 속도 감도
        FlowLayout opt1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        opt1.verticalAlignment(VerticalAlignment.CENTER);
        opt1.child(Components.label(Text.literal("✈️ 비행 이동 속도: ")).color(Color.ofArgb(0xFFCCCCCC)));

        var speedSlider = Components.discreteSlider(Sizing.fixed(140), 1, 160);
        speedSlider.setFromDiscreteValue((int) Math.round(state.flightSpeed * 10.0));
        speedSlider.onChanged().subscribe(v -> state.flightSpeed = v / 10.0);
        opt1.child((io.wispforest.owo.ui.core.Component) speedSlider);
        card.child(opt1);

        // [옵션 2] 고정 설치 거리
        FlowLayout opt2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        opt2.verticalAlignment(VerticalAlignment.CENTER);
        opt2.child(Components.label(Text.literal("🎯 고정 설치 거리: ")).color(Color.ofArgb(0xFFCCCCCC)));

        var distSlider = Components.discreteSlider(Sizing.fixed(140), 1, 50);
        distSlider.setFromDiscreteValue((int) Math.round(state.fixedPlaceDistance));
        distSlider.onChanged().subscribe(v -> state.fixedPlaceDistance = v);
        opt2.child((io.wispforest.owo.ui.core.Component) distSlider);
        card.child(opt2);

        // [옵션 3] 사운드 및 효과음
        FlowLayout opt3 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        opt3.verticalAlignment(VerticalAlignment.CENTER);
        opt3.child(Components.label(Text.literal("🔊 UI 조작 효과음: ")).color(Color.ofArgb(0xFFCCCCCC)));
        var soundToggle = Components.button(Text.literal("켜짐 (ON)"), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        });
        size(soundToggle, Sizing.fixed(90), Sizing.fixed(20));
        soundToggle.renderer(io.wispforest.owo.ui.component.ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF1A1A1A));
        opt3.child(w(soundToggle));
        card.child(opt3);

        // 구분선
        FlowLayout sep2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        sep2.surface(Surface.flat(0xFF333336));
        card.child(sep2);

        // 3. 하단 닫기 버튼
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.horizontalAlignment(HorizontalAlignment.RIGHT);

        var okBtn = Components.button(Text.literal("완료"), b -> closeModal());
        size(okBtn, Sizing.fixed(60), Sizing.fixed(22));
        okBtn.renderer(io.wispforest.owo.ui.component.ButtonComponent.Renderer.flat(0xFF4A9EFF, 0xFF357ABD, 0xFF222224));
        footer.child(w(okBtn));

        card.child(footer);
        modalOverlay.child(card);

        return modalOverlay;
    }

    public void closeModal() {
        if (modalOverlay != null && modalOverlay.parent() != null) {
            ((ParentComponent) modalOverlay.parent()).removeChild(modalOverlay);
        }
    }
}
