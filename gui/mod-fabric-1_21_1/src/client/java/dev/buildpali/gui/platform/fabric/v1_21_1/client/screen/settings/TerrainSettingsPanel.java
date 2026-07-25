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
 * ⛰️ Category 4: 지형 생성, 절차적 노이즈 알고리즘 & 수면 설정 패널 (EditorState 영구 바인딩)
 */
public final class TerrainSettingsPanel implements SettingsCategoryPanel {

    private FlowLayout seedInputContainer;

    private final String[] NOISE_ALGO_OPTIONS = {
            "🌊 Perlin Noise (표준 부드러운 언덕 지형)",
            "⛰️ Simplex Noise (고속 3D 다차원 조각 지형)",
            "💎 Voronoi Cells (결정체 / 주상절리 지형)",
            "🏔️ Ridged Multifractal (험준한 산맥/날카로운 암벽)"
    };

    private final String[] SEED_MODE_OPTIONS = {
            "🎲 랜덤 월드 시드 (Random Dynamic Seed)",
            "📌 고정 시드 사용 (Fixed Custom Seed)"
    };

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 🅰️ 아코디언 섹션 1: 절차적 노이즈 스컬프팅 알고리즘 ──
        AccordionSection accNoise = new AccordionSection("절차적 노이즈 엔진 알고리즘", true);
        FlowLayout bodyNoise = accNoise.getBody();

        // 1-1. 노이즈 알고리즘 선택 (콤보박스)
        FlowLayout noiseRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        noiseRow.verticalAlignment(VerticalAlignment.CENTER);
        noiseRow.gap(6);
        noiseRow.child(Components.label(Text.literal("• 절차적 노이즈 알고리즘: ")).color(Color.ofArgb(0xFFCCCCCC)));
        noiseRow.child(w(createCombobox(NOISE_ALGO_OPTIONS, state.selectedNoiseAlgo, idx -> state.selectedNoiseAlgo = idx)));
        bodyNoise.child(noiseRow);

        // 1-2. 시드 설정 모드 (콤보박스 & 고정시드 텍스트박스 동적 컨테이너)
        FlowLayout seedRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        seedRow.verticalAlignment(VerticalAlignment.CENTER);
        seedRow.gap(6);
        seedRow.child(Components.label(Text.literal("• 월드 생성 시드 모드: ")).color(Color.ofArgb(0xFFCCCCCC)));
        seedRow.child(w(createCombobox(SEED_MODE_OPTIONS, state.isFixedSeed ? 1 : 0, idx -> {
            state.isFixedSeed = (idx == 1);
            rebuildSeedInputContainer();
        })));
        bodyNoise.child(seedRow);

        // 1-3. 고정 시드 커스텀 텍스트 박스 컨테이너 (동적 가시성)
        seedInputContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        rebuildSeedInputContainer();
        bodyNoise.child(seedInputContainer);

        panel.child(accNoise.getContainer());

        // ── 🅱️ 아코디언 섹션 2: 월드 해수면 기준 높이 (Sea Level Datum) ──
        AccordionSection accSea = new AccordionSection("월드 환경 해수면 기준 높이 (Sea Level Datum)", true);
        FlowLayout bodySea = accSea.getBody();

        FlowLayout seaRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        seaRow.verticalAlignment(VerticalAlignment.CENTER);
        seaRow.child(Components.label(Text.literal("• 월드 표준 해수면 높이 (Sea Level Y): ")).color(Color.ofArgb(0xFFCCCCCC)));

        var seaSlider = Components.discreteSlider(Sizing.fixed(130), -64, 320);
        seaSlider.setFromDiscreteValue(state.seaLevelY);
        seaSlider.onChanged().subscribe(v -> state.seaLevelY = (int) Math.round(v));
        seaRow.child((io.wispforest.owo.ui.core.Component) seaSlider);
        bodySea.child(seaRow);

        panel.child(accSea.getContainer());

        // ── 🅲 아코디언 섹션 3: 지형 쉐이더 & 라이팅 캐시 ──
        AccordionSection accCache = new AccordionSection("지형 라이팅 & 3D 메시 프리뷰 캐시", false);
        FlowLayout bodyCache = accCache.getBody();
        bodyCache.child(Components.label(Text.literal("• 노이즈 높이맵 프레탈 옥타브 (Octaves): 4 Octaves")).color(Color.ofArgb(0xFFCCCCCC)));
        bodyCache.child(Components.label(Text.literal("• 라플라시안 평탄화 스무딩 (Smoothing Pass): 2 Pass")).color(Color.ofArgb(0xFFAAAAAA)));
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
            fixedRow.child(Components.label(Text.literal("  └ 📌 커스텀 고정 시드 값: ")).color(Color.ofArgb(0xFFFFAA00)));

            var seedBox = Components.textBox(Sizing.fixed(140), state.fixedSeedValue);
            seedBox.setMaxLength(32);
            seedBox.onChanged().subscribe(val -> state.fixedSeedValue = val);
            fixedRow.child((io.wispforest.owo.ui.core.Component) seedBox);

            seedInputContainer.child(fixedRow);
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
