package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 🛠️ Category 3: 블록 배치, 3D 그리드 스냅 & 브러시 스컬프팅 정밀 패널 (아코디언 구조)
 */
public final class BuildingSettingsPanel implements SettingsCategoryPanel {

    private int selectedSnap = 0; // 0: 1 Block, 1: 0.5 Block, 2: 2 Blocks, 3: 4 Blocks
    private int selectedPattern = 0; // 0: Single, 1: Mixed %, 2: Noise Mix

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 🅰️ 아코디언 섹션 1: 블록 배치 & 3D 그리드 스냅 ──
        AccordionSection accSnap = new AccordionSection("블록 설치 & 3D 그리드 스냅 규격", true);
        FlowLayout bodySnap = accSnap.getBody();

        // 1-1. 기본 배치 방식 토글 (표면 조준 vs 허공 고정 거리)
        bodySnap.child(Components.label(Text.literal("• 기본 블록 배치 모드 (Placement Raycast Mode)")).color(Color.ofArgb(0xFFCCCCCC)));
        FlowLayout modeRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        modeRow.gap(4);
        modeRow.child(w(snapBtn("🎯 표면 조준 (기본)", 0)));
        modeRow.child(w(snapBtn("📌 허공 고정 거리", 1)));
        bodySnap.child(modeRow);

        // 1-2. 고정 설치 거리 슬라이더
        FlowLayout distRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        distRow.verticalAlignment(VerticalAlignment.CENTER);
        distRow.child(Components.label(Text.literal("• 허공 고정 설치 Reach 깊이: ")).color(Color.ofArgb(0xFFCCCCCC)));

        var distSlider = Components.discreteSlider(Sizing.fixed(130), 1, 50);
        distSlider.setFromDiscreteValue((int) Math.round(state.fixedPlaceDistance));
        distSlider.onChanged().subscribe(v -> state.fixedPlaceDistance = v);
        distRow.child((io.wispforest.owo.ui.core.Component) distSlider);
        bodySnap.child(distRow);

        // 1-2. 3D 그리드 스냅 단위
        bodySnap.child(Components.label(Text.literal("• 3D 그리드 스냅 단위 (Grid Snap Step)")).color(Color.ofArgb(0xFFCCCCCC)));
        FlowLayout snapRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        snapRow.gap(4);
        snapRow.child(w(snapBtn("1 Block (표준)", 0)));
        snapRow.child(w(snapBtn("0.5 Block (서브)", 1)));
        snapRow.child(w(snapBtn("2 Blocks", 2)));
        snapRow.child(w(snapBtn("4 Blocks", 3)));
        bodySnap.child(snapRow);

        panel.child(accSnap.getContainer());

        // ── 🅱️ 아코디언 섹션 2: 스컬프팅 브러시 & 패턴 채우기 ──
        AccordionSection accBrush = new AccordionSection("스컬프팅 브러시 & 패턴 혼합 모드", true);
        FlowLayout bodyBrush = accBrush.getBody();

        // 2-1. 브러시 반경 크기 슬라이더
        FlowLayout radiusRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        radiusRow.verticalAlignment(VerticalAlignment.CENTER);
        radiusRow.child(Components.label(Text.literal("• 3D 스컬프팅 브러시 반경: ")).color(Color.ofArgb(0xFFCCCCCC)));
        var radiusSlider = Components.discreteSlider(Sizing.fixed(130), 1, 32);
        radiusSlider.setFromDiscreteValue(5);
        radiusRow.child((io.wispforest.owo.ui.core.Component) radiusSlider);
        bodyBrush.child(radiusRow);

        // 2-2. 패턴 채우기 모드
        bodyBrush.child(Components.label(Text.literal("• 블록 패턴 혼합 모드 (Pattern Mix)")).color(Color.ofArgb(0xFFCCCCCC)));
        FlowLayout patternRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        patternRow.gap(4);
        patternRow.child(w(patternBtn("단일 블록", 0)));
        patternRow.child(w(patternBtn("비율 혼합 (%)", 1)));
        patternRow.child(w(patternBtn("노이즈 확산", 2)));
        bodyBrush.child(patternRow);

        panel.child(accBrush.getContainer());

        // ── 🅲 아코디언 섹션 3: 히스토리 & Undo 백업 한도 ──
        AccordionSection accHistory = new AccordionSection("히스토리 & Undo 실행 취소 한도", false);
        FlowLayout bodyHistory = accHistory.getBody();
        bodyHistory.child(Components.label(Text.literal("• 최대 Undo 실행 취소 단계: 50 단계 (Auto-Backup)")).color(Color.ofArgb(0xFFCCCCCC)));
        bodyHistory.child(Components.label(Text.literal("• 실시간 3D 가상 청사진 미리보기: 활성화 (ON)")).color(Color.ofArgb(0xFFAAAAAA)));
        panel.child(accHistory.getContainer());

        return panel;
    }

    private ButtonComponent snapBtn(String title, int index) {
        boolean active = selectedSnap == index;
        var btn = Components.button(Text.literal(title), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            selectedSnap = index;
        });
        size(btn, Sizing.fixed(80), Sizing.fixed(18));
        btn.renderer(ButtonComponent.Renderer.flat(active ? 0xFF4A9EFF : 0xFF2D2D32, 0xFF357ABD, 0xFF18181A));
        return btn;
    }

    private ButtonComponent patternBtn(String title, int index) {
        boolean active = selectedPattern == index;
        var btn = Components.button(Text.literal(title), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            selectedPattern = index;
        });
        size(btn, Sizing.fixed(95), Sizing.fixed(18));
        btn.renderer(ButtonComponent.Renderer.flat(active ? 0xFF55FF55 : 0xFF2D2D32, 0xFF357ABD, 0xFF18181A));
        return btn;
    }
}
