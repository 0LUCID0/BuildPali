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
 * ⛰️ Category 4: 지형 노이즈 생성기 & 침식 알고리즘 정밀 패널 (:terrain 모듈전용)
 */
public final class TerrainSettingsPanel implements SettingsCategoryPanel {

    private int selectedAlgo = 0; // 0: Perlin, 1: Simplex, 2: Voronoi, 3: Ridged
    private int selectedSeedMode = 0; // 0: Random, 1: Fixed
    private FlowLayout seedInputRow;

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(2));
        panel.gap(6);

        // ── 🅰️ 아코디언 섹션 1: 노이즈 생성 알고리즘 & 시드 ──
        AccordionSection accNoise = new AccordionSection("노이즈 알고리즘 & 수식 파라미터", true);
        FlowLayout bodyNoise = accNoise.getBody();

        // 1-1. 노이즈 알고리즘
        bodyNoise.child(Components.label(Text.literal("• 절차적 노이즈 알고리즘 (Procedural Noise)")).color(Color.ofArgb(0xFFCCCCCC)));
        FlowLayout algoRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        algoRow.gap(4);
        algoRow.child(w(algoBtn("⛰️ Perlin", 0)));
        algoRow.child(w(algoBtn("🏔️ Simplex", 1)));
        algoRow.child(w(algoBtn("💎 Voronoi", 2)));
        algoRow.child(w(algoBtn("🏜️ Ridged", 3)));
        bodyNoise.child(algoRow);

        // 1-2. 시드 방식
        bodyNoise.child(Components.label(Text.literal("• 노이즈 시드(Seed) 생성 방식")).color(Color.ofArgb(0xFFCCCCCC)));
        FlowLayout seedRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        seedRow.gap(4);
        seedRow.child(w(seedBtn("🎲 랜덤 (Random)", 0)));
        seedRow.child(w(seedBtn("📌 시드 고정 (Fixed)", 1)));
        bodyNoise.child(seedRow);

        // 시드 고정용 커스텀 입력창 (Fixed 모드일 때만 표시)
        seedInputRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        seedInputRow.verticalAlignment(VerticalAlignment.CENTER);
        seedInputRow.gap(6);
        seedInputRow.child(Components.label(Text.literal("  └ 📌 고정 시드 값: ")).color(Color.ofArgb(0xFFFFAA00)));

        var seedInput = Components.textBox(Sizing.fixed(120), "123456789");
        seedInput.setMaxLength(16);
        seedInputRow.child((io.wispforest.owo.ui.core.Component) seedInput);
        
        updateSeedInputVisibility();
        bodyNoise.child(seedInputRow);

        // 1-3. 옥타브 세부 조절
        FlowLayout octaveRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        octaveRow.verticalAlignment(VerticalAlignment.CENTER);
        octaveRow.child(Components.label(Text.literal("• 노이즈 옥타브 (Octaves): ")).color(Color.ofArgb(0xFFCCCCCC)));
        var octaveSlider = Components.discreteSlider(Sizing.fixed(130), 1, 8);
        octaveSlider.setFromDiscreteValue(4);
        octaveRow.child((io.wispforest.owo.ui.core.Component) octaveSlider);
        bodyNoise.child(octaveRow);

        panel.child(accNoise.getContainer());

        EditorState state = EditorState.get();

        // ── 🅱️ 아코디언 섹션 2: 지형 침식 & 수면 높이 ──
        AccordionSection accErosion = new AccordionSection("지형 유수 침식 & 수면 높이", true);
        FlowLayout bodyErosion = accErosion.getBody();

        // 2-1. 수력 침식 강도 슬라이더 (EditorState 동적 반영)
        FlowLayout erosionRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        erosionRow.verticalAlignment(VerticalAlignment.CENTER);
        erosionRow.child(Components.label(Text.literal("• 유수 침식(Hydraulic) 강도: ")).color(Color.ofArgb(0xFFCCCCCC)));
        var erosionSlider = Components.discreteSlider(Sizing.fixed(130), 0, 100);
        erosionSlider.setFromDiscreteValue((int) Math.round(state.hydraulicErosionIntensity * 100.0));
        erosionSlider.onChanged().subscribe(v -> state.hydraulicErosionIntensity = v / 100.0);
        erosionRow.child((io.wispforest.owo.ui.core.Component) erosionSlider);
        bodyErosion.child(erosionRow);

        // 2-2. 해수면 높이 슬라이더 (월드 전역 상태 / EditorState 동적 반영)
        FlowLayout seaRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        seaRow.verticalAlignment(VerticalAlignment.CENTER);
        seaRow.child(Components.label(Text.literal("• 뷰포트 월드 해수면 기준 (Sea Level): ")).color(Color.ofArgb(0xFFCCCCCC)));
        var seaSlider = Components.discreteSlider(Sizing.fixed(130), 30, 128);
        seaSlider.setFromDiscreteValue(state.seaLevelY);
        seaSlider.onChanged().subscribe(v -> state.seaLevelY = (int) Math.round(v));
        seaRow.child((io.wispforest.owo.ui.core.Component) seaSlider);
        bodyErosion.child(seaRow);

        panel.child(accErosion.getContainer());

        // ── 🅲 아코디언 섹션 3: 지층 & 표토 레이어 ──
        AccordionSection accSoil = new AccordionSection("표토(Top Soil) & 암반 지층", false);
        FlowLayout bodySoil = accSoil.getBody();
        bodySoil.child(Components.label(Text.literal("• 잔디/표토 토양 두께: 3 Blocks")).color(Color.ofArgb(0xFFCCCCCC)));
        bodySoil.child(Components.label(Text.literal("• 암반 지층 바닥: Y=-64 (Deepslate Base)")).color(Color.ofArgb(0xFFAAAAAA)));
        panel.child(accSoil.getContainer());

        return panel;
    }

    private void updateSeedInputVisibility() {
        if (seedInputRow != null) {
            if (selectedSeedMode == 1) { // Fixed mode
                seedInputRow.sizing(Sizing.fill(100), Sizing.fixed(20));
            } else { // Random mode
                seedInputRow.sizing(Sizing.fill(100), Sizing.fixed(0));
            }
        }
    }

    private ButtonComponent algoBtn(String title, int index) {
        boolean active = selectedAlgo == index;
        var btn = Components.button(Text.literal(title), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            selectedAlgo = index;
        });
        size(btn, Sizing.fixed(75), Sizing.fixed(18));
        btn.renderer(ButtonComponent.Renderer.flat(active ? 0xFFFFAA00 : 0xFF2D2D32, 0xFF357ABD, 0xFF18181A));
        return btn;
    }

    private ButtonComponent seedBtn(String title, int index) {
        boolean active = selectedSeedMode == index;
        var btn = Components.button(Text.literal(title), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            selectedSeedMode = index;
            updateSeedInputVisibility();
        });
        size(btn, Sizing.fixed(110), Sizing.fixed(18));
        btn.renderer(ButtonComponent.Renderer.flat(active ? 0xFF55FF55 : 0xFF2D2D32, 0xFF357ABD, 0xFF18181A));
        return btn;
    }
}
