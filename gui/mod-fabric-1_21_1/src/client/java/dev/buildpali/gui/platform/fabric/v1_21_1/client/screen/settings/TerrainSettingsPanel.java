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

    private String[] getNoiseAlgoOptions() {
        return new String[] {
            Text.translatable("gui.settings.terrain.noise.opt1").getString(),
            Text.translatable("gui.settings.terrain.noise.opt2").getString(),
            Text.translatable("gui.settings.terrain.noise.opt3").getString(),
            Text.translatable("gui.settings.terrain.noise.opt4").getString()
        };
    }

    private String[] getSeedModeOptions() {
        return new String[] {
            Text.translatable("gui.settings.terrain.seed_mode.opt1").getString(),
            Text.translatable("gui.settings.terrain.seed_mode.opt2").getString()
        };
    }

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: 절차적 노이즈 스컬프팅 알고리즘 ──
        AccordionSection accNoise = new AccordionSection(Text.translatable("gui.settings.terrain.sec.noise").getString(), true);
        FlowLayout bodyNoise = accNoise.getBody();

        // 1-1. 노이즈 알고리즘 선택 (콤보박스)
        FlowLayout noiseRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        noiseRow.verticalAlignment(VerticalAlignment.CENTER);
        noiseRow.gap(6);
        var noiseLbl = Components.label(Text.translatable("gui.settings.terrain.noise.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(noiseLbl, Text.translatable("gui.settings.terrain.noise.tip"));
        noiseRow.child(noiseLbl);
        var noiseCombo = createCombobox(getNoiseAlgoOptions(), state.selectedNoiseAlgo, idx -> state.selectedNoiseAlgo = idx);
        tooltip(noiseCombo, Text.translatable("gui.settings.terrain.noise.combo_tip"));
        noiseRow.child(w(noiseCombo));
        bodyNoise.child(noiseRow);

        // 1-2. 시드 설정 모드 (콤보박스 & 고정시드 텍스트박스 동적 컨테이너)
        FlowLayout seedRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        seedRow.verticalAlignment(VerticalAlignment.CENTER);
        seedRow.gap(6);
        var seedLbl = Components.label(Text.translatable("gui.settings.terrain.seed_mode.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(seedLbl, Text.translatable("gui.settings.terrain.seed_mode.tip"));
        seedRow.child(seedLbl);
        var seedCombo = createCombobox(getSeedModeOptions(), state.isFixedSeed ? 1 : 0, idx -> {
            state.isFixedSeed = (idx == 1);
            rebuildSeedInputContainer();
        });
        tooltip(seedCombo, Text.translatable("gui.settings.terrain.seed_mode.combo_tip"));
        seedRow.child(w(seedCombo));
        bodyNoise.child(seedRow);

        // 1-3. 고정 시드 커스텀 텍스트 박스 컨테이너 (동적 가시성)
        seedInputContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        rebuildSeedInputContainer();
        bodyNoise.child(seedInputContainer);

        panel.child(accNoise.getContainer());

        // ── 아코디언 섹션 2: 월드 해수면 기준 높이 & 침식 (Sea Level Datum) ──
        AccordionSection accSea = new AccordionSection(Text.translatable("gui.settings.terrain.sec.sea").getString(), true);
        FlowLayout bodySea = accSea.getBody();

        var seaSlider = buildSliderRow(Text.translatable("gui.settings.terrain.sea_level.label").getString(), -64, 320, state.seaLevelY, Text.translatable("gui.settings.terrain.sea_level.unit").getString(), v -> state.seaLevelY = v);
        tooltip(seaSlider, Text.translatable("gui.settings.terrain.sea_level.tip"));
        bodySea.child(seaSlider);

        var erosionSlider = buildSliderRow(Text.translatable("gui.settings.terrain.erosion.label").getString(), 0, 100, (int) Math.round(state.hydraulicErosionIntensity * 100), Text.translatable("gui.settings.terrain.erosion.unit").getString(), v -> state.hydraulicErosionIntensity = v / 100.0);
        tooltip(erosionSlider, Text.translatable("gui.settings.terrain.erosion.tip"));
        bodySea.child(erosionSlider);

        panel.child(accSea.getContainer());

        // ── 아코디언 섹션 3: 지형 쉐이더 & 라이팅 캐시 ──
        AccordionSection accCache = new AccordionSection(Text.translatable("gui.settings.terrain.sec.cache").getString(), false);
        FlowLayout bodyCache = accCache.getBody();
        var octLbl = Components.label(Text.translatable("gui.settings.terrain.octaves.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(octLbl, Text.translatable("gui.settings.terrain.octaves.tip"));
        bodyCache.child(octLbl);

        var smoothLbl = Components.label(Text.translatable("gui.settings.terrain.smooth.label")).color(Color.ofArgb(0xFFAAAAAA));
        tooltip(smoothLbl, Text.translatable("gui.settings.terrain.smooth.tip"));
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
            fixedRow.child(Components.label(Text.translatable("gui.settings.terrain.fixed_seed.label")).color(Color.ofArgb(0xFFFFAA00)));

            var seedBox = Components.textBox(Sizing.fixed(140), state.fixedSeedValue);
            seedBox.setMaxLength(32);
            seedBox.onChanged().subscribe(val -> state.fixedSeedValue = val);
            tooltip(seedBox, Text.translatable("gui.settings.terrain.fixed_seed.tip"));
            fixedRow.child(w(seedBox));

            seedInputContainer.child(fixedRow);
        }
    }


    private io.wispforest.owo.ui.container.FlowLayout createCombobox(String[] options, int currentIndex, Consumer<Integer> onSelect) {
        return dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildDropdown(options, currentIndex, onSelect);
    }
}
