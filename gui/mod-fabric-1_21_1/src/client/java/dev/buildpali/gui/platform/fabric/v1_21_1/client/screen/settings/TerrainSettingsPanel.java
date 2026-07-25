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

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * ⛰️ Category 4: 지형 노이즈 생성기 & 침식 알고리즘 정밀 패널 (드롭다운 콤보박스 적용)
 */
public final class TerrainSettingsPanel implements SettingsCategoryPanel {

    private int selectedAlgo = 0; // 0: Perlin, 1: Simplex, 2: Voronoi, 3: Ridged
    private int selectedSeedMode = 0; // 0: Random, 1: Fixed
    private FlowLayout seedInputRow;

    private final String[] ALGO_OPTIONS = {
            "⛰️ Perlin Noise (정통 스무스 지형)",
            "🏔️ Simplex Noise (날카로운 산맥 지형)",
            "💎 Voronoi Noise (동굴 셀룰러 형성)",
            "🏜️ Ridged Multifractal (협곡 산맥)"
    };

    private final String[] SEED_OPTIONS = {
            "🎲 랜덤 (Random Seed Engine)",
            "📌 시드 고정 (Fixed Custom Seed)"
    };

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(2));
        panel.gap(6);

        // ── 🅰️ 아코디언 섹션 1: 노이즈 생성 알고리즘 & 시드 ──
        AccordionSection accNoise = new AccordionSection("노이즈 알고리즘 & 수식 파라미터", true);
        FlowLayout bodyNoise = accNoise.getBody();

        // 1-1. 노이즈 알고리즘 (콤보박스)
        FlowLayout algoRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        algoRow.verticalAlignment(VerticalAlignment.CENTER);
        algoRow.gap(6);
        algoRow.child(Components.label(Text.literal("• 절차적 노이즈 알고리즘: ")).color(Color.ofArgb(0xFFCCCCCC)));
        algoRow.child(w(createCombobox(ALGO_OPTIONS, selectedAlgo, idx -> selectedAlgo = idx)));
        bodyNoise.child(algoRow);

        // 1-2. 시드 방식 (콤보박스)
        FlowLayout seedRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        seedRow.verticalAlignment(VerticalAlignment.CENTER);
        seedRow.gap(6);
        seedRow.child(Components.label(Text.literal("• 노이즈 시드 생성 방식: ")).color(Color.ofArgb(0xFFCCCCCC)));
        seedRow.child(w(createCombobox(SEED_OPTIONS, selectedSeedMode, idx -> {
            selectedSeedMode = idx;
            updateSeedInputVisibility();
        })));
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

        // ── 🅱️ 아코디언 섹션 2: 뷰포트 월드 해수면 & 지형 환경 ──
        AccordionSection accErosion = new AccordionSection("뷰포트 월드 해수면 & 지형 환경", true);
        FlowLayout bodyErosion = accErosion.getBody();

        // 2-1. 해수면 높이 슬라이더 (월드 전역 수평선 기준 - EditorState 동적 반영)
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
}
