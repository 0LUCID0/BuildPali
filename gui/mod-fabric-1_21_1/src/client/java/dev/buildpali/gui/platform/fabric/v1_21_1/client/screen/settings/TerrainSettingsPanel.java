package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildSliderRow;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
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
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * ⛰ Category 4: 지형 생성, 절차적 노이즈 알고리즘 & 수면 설정 패널 (EditorState 영구 바인딩)
 */
public final class TerrainSettingsPanel implements SettingsCategoryPanel {

    private FlowLayout seedInputContainer;

    private final String[] NOISE_ALGO_OPTIONS = {
            "Perlin Noise (표준 부드러운 언덕 지형)",
            "⛰ Simplex Noise (고속 3D 다차원 조각 지형)",
            "Voronoi Cells (결정체 / 주상절리 지형)",
            "Ridged Multifractal (험준한 산맥/날카로운 암벽)"
    };

    private final String[] SEED_MODE_OPTIONS = {
            "랜덤 월드 시드 (Random Dynamic Seed)",
            "고정 시드 사용 (Fixed Custom Seed)"
    };

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: 절차적 노이즈 스컬프팅 알고리즘 ──
        AccordionSection accNoise = new AccordionSection("절차적 노이즈 엔진 알고리즘", true);
        FlowLayout bodyNoise = accNoise.getBody();

        // 1-1. 노이즈 알고리즘 선택 (콤보박스)
        FlowLayout noiseRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        noiseRow.verticalAlignment(VerticalAlignment.CENTER);
        noiseRow.gap(6);
        var noiseLbl = Components.label(Text.literal("• 절차적 노이즈 알고리즘: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(noiseLbl, Text.literal("지형 생성 시 고저차와 유기적 곡면을 계산하는 노이즈 함수"));
        noiseRow.child(noiseLbl);
        var noiseCombo = createCombobox(NOISE_ALGO_OPTIONS, state.selectedNoiseAlgo, idx -> state.selectedNoiseAlgo = idx);
        tooltip(noiseCombo, Text.literal("Perlin: 완만한 구릉, Simplex: 빠른 3D 조각, Voronoi: 결정체/기둥, Ridged: 뾰족한 산맥"));
        noiseRow.child(w(noiseCombo));
        bodyNoise.child(noiseRow);

        // 1-2. 시드 설정 모드 (콤보박스 & 고정시드 텍스트박스 동적 컨테이너)
        FlowLayout seedRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        seedRow.verticalAlignment(VerticalAlignment.CENTER);
        seedRow.gap(6);
        var seedLbl = Components.label(Text.literal("• 월드 생성 시드 모드: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(seedLbl, Text.literal("난수 생성기 시드: 매번 랜덤 vs 동일 지형 고정"));
        seedRow.child(seedLbl);
        var seedCombo = createCombobox(SEED_MODE_OPTIONS, state.isFixedSeed ? 1 : 0, idx -> {
            state.isFixedSeed = (idx == 1);
            rebuildSeedInputContainer();
        });
        tooltip(seedCombo, Text.literal("고정 시드를 지정하면 동일한 지형을 여러 번 정확하게 복제할 수 있습니다."));
        seedRow.child(w(seedCombo));
        bodyNoise.child(seedRow);

        // 1-3. 고정 시드 커스텀 텍스트 박스 컨테이너 (동적 가시성)
        seedInputContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        rebuildSeedInputContainer();
        bodyNoise.child(seedInputContainer);

        panel.child(accNoise.getContainer());

        // ── 아코디언 섹션 2: 월드 해수면 기준 높이 & 침식 (Sea Level Datum) ──
        AccordionSection accSea = new AccordionSection("월드 환경 해수면 & 침식 (Hydraulic Erosion)", true);
        FlowLayout bodySea = accSea.getBody();

        var seaSlider = buildSliderRow("월드 표준 해수면 높이 (Sea Level Y):", -64, 320, state.seaLevelY, "Y", v -> state.seaLevelY = v);
        tooltip(seaSlider, Text.literal("월드 생성 및 침식 계산의 기준이 되는 기본 해수면 Y 좌표 (-64 ~ 320)"));
        bodySea.child(seaSlider);

        var erosionSlider = buildSliderRow("수리학적 침식 강도 (Erosion):", 0, 100, (int) Math.round(state.hydraulicErosionIntensity * 100), "%", v -> state.hydraulicErosionIntensity = v / 100.0);
        tooltip(erosionSlider, Text.literal("지형 생성 시 물 흐름에 의한 자연스러운 계곡/침식 형성 강도 (0% ~ 100%)"));
        bodySea.child(erosionSlider);

        panel.child(accSea.getContainer());

        // ── 아코디언 섹션 3: 지형 쉐이더 & 라이팅 캐시 ──
        AccordionSection accCache = new AccordionSection("지형 라이팅 & 3D 메시 프리뷰 캐시", false);
        FlowLayout bodyCache = accCache.getBody();
        var octLbl = Components.label(Text.literal("• 노이즈 높이맵 프랙탈 옥타브 (Octaves): 4 Octaves")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(octLbl, Text.literal("높이맵 합산 레이어 수: 옥타브가 높을수록 세부 굴곡이 정밀해집니다."));
        bodyCache.child(octLbl);

        var smoothLbl = Components.label(Text.literal("• 라플라시안 평탄화 스무딩 (Smoothing Pass): 2 Pass")).color(Color.ofArgb(0xFFAAAAAA));
        tooltip(smoothLbl, Text.literal("지형 급경사 및 각진 블록을 부드럽게 다듬는 필터 횟수"));
        bodyCache.child(smoothLbl);
        panel.child(accCache.getContainer());

        return panel;
    }

    private void rebuildSeedInputContainer() {
        if (seedInputContainer == null) return;
        seedInputContainer.clearChildren();
        EditorState state = EditorState.get();

        if (state.isFixedSeed) {
            FlowLayout fixedRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            fixedRow.verticalAlignment(VerticalAlignment.CENTER);
            fixedRow.gap(6);
            fixedRow.child(Components.label(Text.literal("  └ 커스텀 고정 시드 값: ")).color(Color.ofArgb(0xFFFFAA00)));

            var seedBox = Components.textBox(Sizing.fixed(140), state.fixedSeedValue);
            seedBox.setMaxLength(32);
            seedBox.onChanged().subscribe(val -> state.fixedSeedValue = val);
            tooltip(seedBox, Text.literal("고정 시드로 사용할 문자열 또는 정수 값"));
            fixedRow.child(w(seedBox));

            seedInputContainer.child(fixedRow);
        }
    }


    private io.wispforest.owo.ui.container.FlowLayout createCombobox(String[] options, int currentIndex, Consumer<Integer> onSelect) {
        return dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildDropdown(options, currentIndex, onSelect);
    }
}
