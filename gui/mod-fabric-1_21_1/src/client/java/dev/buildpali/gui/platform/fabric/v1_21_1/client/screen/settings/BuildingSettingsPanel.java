package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGizmoStyleManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionOverlapPolicyManager;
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

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 🛠️ Category 3: 블록 배치, 3D 그리드 스냅 & 브러시 스컬프팅 정밀 패널 (EditorState 영구 바인딩)
 */
public final class BuildingSettingsPanel implements SettingsCategoryPanel {

    private final String[] MODE_OPTIONS = {
            "🎯 표면 조준 (Surface Raycast - 기본)",
            "📌 허공 고정 거리 (Fixed Depth Reach)"
    };

    private final String[] SNAP_OPTIONS = {
            "1 Block (표준 그리드 스냅)",
            "0.5 Block (서브 복셀 하프 그리드)",
            "2 Blocks (더블 그리드 스냅)",
            "4 Blocks (청크 서브 그리드 스냅)"
    };

    private final String[] PATTERN_OPTIONS = {
            "🧱 단일 블록 (Single Material)",
            "🎲 비율 혼합 (Percentage Random Mix)",
            "🌊 노이즈 확산 (Perlin Noise Distribution)"
    };

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 🅰️ 아코디언 섹션 1: 블록 배치 & 3D 그리드 스냅 ──
        AccordionSection accSnap = new AccordionSection("블록 설치 & 3D 그리드 스냅 규격", true);
        FlowLayout bodySnap = accSnap.getBody();

        // 1-1. 기본 배치 방식 토글 (콤보박스)
        FlowLayout modeRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        modeRow.verticalAlignment(VerticalAlignment.CENTER);
        modeRow.gap(6);
        modeRow.child(Components.label(Text.literal("• 기본 블록 배치 모드: ")).color(Color.ofArgb(0xFFCCCCCC)));
        modeRow.child(w(createCombobox(MODE_OPTIONS, state.selectedBuildMode, idx -> state.selectedBuildMode = idx)));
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

        // 1-3. 3D 그리드 스냅 단위 (콤보박스)
        FlowLayout snapRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        snapRow.verticalAlignment(VerticalAlignment.CENTER);
        snapRow.gap(6);
        snapRow.child(Components.label(Text.literal("• 3D 그리드 스냅 단위: ")).color(Color.ofArgb(0xFFCCCCCC)));
        snapRow.child(w(createCombobox(SNAP_OPTIONS, state.selectedGridSnap, idx -> state.selectedGridSnap = idx)));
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

        // 2-2. 패턴 채우기 모드 (콤보박스)
        FlowLayout patternRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        patternRow.verticalAlignment(VerticalAlignment.CENTER);
        patternRow.gap(6);
        patternRow.child(Components.label(Text.literal("• 블록 패턴 혼합 모드: ")).color(Color.ofArgb(0xFFCCCCCC)));
        patternRow.child(w(createCombobox(PATTERN_OPTIONS, state.selectedPattern, idx -> state.selectedPattern = idx)));
        bodyBrush.child(patternRow);

        panel.child(accBrush.getContainer());

        // ── 🅲 아코디언 섹션 3: 히스토리 & Undo 백업 한도 ──
        AccordionSection accHistory = new AccordionSection("히스토리 & Undo 실행 취소 한도", false);
        FlowLayout bodyHistory = accHistory.getBody();
        bodyHistory.child(Components.label(Text.literal("• 최대 Undo 실행 취소 단계: 50 단계 (Auto-Backup)")).color(Color.ofArgb(0xFFCCCCCC)));
        
        FlowLayout ghostRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        ghostRow.verticalAlignment(VerticalAlignment.CENTER);
        ghostRow.gap(6);
        var ghostCheck = Components.checkbox(Text.literal("실시간 3D 가상 청사진 고스트 미리보기"));
        ghostCheck.checked(state.ghostPreview);
        ghostCheck.onChanged(val -> state.ghostPreview = val);
        ghostRow.child((io.wispforest.owo.ui.core.Component) ghostCheck);
        bodyHistory.child(ghostRow);

        FlowLayout gizmoStyleRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        gizmoStyleRow.verticalAlignment(VerticalAlignment.CENTER);
        gizmoStyleRow.gap(6);
        gizmoStyleRow.child(Components.label(Text.literal("• 기즈모 렌더 스타일: ")).color(Color.ofArgb(0xFFCCCCCC)));
        var gizmoStyleBtn = Components.button(
                Text.literal(gizmoStyleLabel(state.gizmoRenderStyle)),
                b -> {
                    state.gizmoRenderStyle = SelectionGizmoStyleManager.next(state.gizmoRenderStyle);
                    SelectionGizmoStyleManager.persist(state.gizmoRenderStyle);
                    b.setMessage(Text.literal(gizmoStyleLabel(state.gizmoRenderStyle)));
                }
        );
        size(gizmoStyleBtn, Sizing.fixed(230), Sizing.fixed(20));
        gizmoStyleBtn.renderer(ButtonComponent.Renderer.flat(0xFF222226, 0xFF3D3D42, 0xFF141416));
        gizmoStyleRow.child(w(gizmoStyleBtn));
        bodyHistory.child(gizmoStyleRow);

        FlowLayout overlapRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        overlapRow.verticalAlignment(VerticalAlignment.CENTER);
        overlapRow.gap(6);
        overlapRow.child(Components.label(Text.literal("• 객체 겹침 처리 기본값: ")).color(Color.ofArgb(0xFFCCCCCC)));
        var overlapPolicyBtn = Components.button(
                Text.literal(policyLabel(state.overlapResolutionPolicy)),
                b -> {
                    state.overlapResolutionPolicy = SelectionOverlapPolicyManager.next(state.overlapResolutionPolicy);
                    SelectionOverlapPolicyManager.persist(state.overlapResolutionPolicy);
                    b.setMessage(Text.literal(policyLabel(state.overlapResolutionPolicy)));
                }
        );
        size(overlapPolicyBtn, Sizing.fixed(230), Sizing.fixed(20));
        overlapPolicyBtn.renderer(ButtonComponent.Renderer.flat(0xFF222226, 0xFF3D3D42, 0xFF141416));
        overlapRow.child(w(overlapPolicyBtn));
        bodyHistory.child(overlapRow);

        panel.child(accHistory.getContainer());

        return panel;
    }

    private ButtonComponent createCombobox(String[] options, int currentIndex, Consumer<Integer> onSelect) {
        String currentLabel = options[currentIndex] + "  ▼";
        var btn = Components.button(Text.literal(currentLabel), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            int nextIdx = (currentIndex + 1) % options.length;
            onSelect.accept(nextIdx);
            b.setMessage(Text.literal(options[nextIdx] + "  ▼"));
        });
        size(btn, Sizing.fixed(200), Sizing.fixed(20));
        btn.renderer(ButtonComponent.Renderer.flat(0xFF222226, 0xFF3D3D42, 0xFF141416));
        return btn;
    }

    private static String policyLabel(EditorState.OverlapResolutionPolicy policy) {
        return SelectionOverlapPolicyManager.label(policy) + "  ▼";
    }

    private static String gizmoStyleLabel(EditorState.GizmoRenderStyle style) {
        return SelectionGizmoStyleManager.label(style) + "  ▼";
    }
}
