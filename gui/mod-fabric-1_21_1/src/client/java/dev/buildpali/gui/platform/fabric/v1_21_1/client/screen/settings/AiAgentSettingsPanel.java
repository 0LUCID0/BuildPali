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
 * 🤖 Category 6: AI 에이전트 모델 프로바이더 & 안전 제약 설정 패널 (EditorState 영구 바인딩)
 */
public final class AiAgentSettingsPanel implements SettingsCategoryPanel {

    private FlowLayout dynamicConfigContainer;

    private final String[] MODEL_OPTIONS = {
            "✨ Gemini 1.5 Pro / Flash (Google Cloud)",
            "🤖 Claude 3.5 Sonnet (Anthropic Cloud)",
            "🧠 GPT-4o / GPT-4o-mini (OpenAI Cloud)",
            "💻 Ollama / LM Studio (로컬 호스트 LLM)"
    };

    private final String[] AGENT_MODE_OPTIONS = {
            "🏰 3D Structure Builder (자연어 3D 건축 에이전트)",
            "🎨 Terrain & Landscape (자연어 지형 조각 에이전트)",
            "🛠️ Script & Macro Automator (매크로 자율 에이전트)"
    };

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 🅰️ 아코디언 섹션 1: LLM 프로바이더 & API 키 / 로컬 엔드포인트 ──
        AccordionSection accModel = new AccordionSection("LLM AI 모델 프로바이더 & 엔드포인트", true);
        FlowLayout bodyModel = accModel.getBody();

        // 1-1. LLM 모델 선택 (콤보박스)
        FlowLayout modelRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        modelRow.verticalAlignment(VerticalAlignment.CENTER);
        modelRow.gap(6);
        modelRow.child(Components.label(Text.literal("• LLM AI 엔진 모델: ")).color(Color.ofArgb(0xFFCCCCCC)));
        modelRow.child(w(createCombobox(MODEL_OPTIONS, state.selectedAiModel, idx -> {
            state.selectedAiModel = idx;
            rebuildDynamicConfig();
        })));
        bodyModel.child(modelRow);

        // 1-2. 자연어 에이전트 모드 (콤보박스)
        FlowLayout modeRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        modeRow.verticalAlignment(VerticalAlignment.CENTER);
        modeRow.gap(6);
        modeRow.child(Components.label(Text.literal("• 자연어 에이전트 역할: ")).color(Color.ofArgb(0xFFCCCCCC)));
        modeRow.child(w(createCombobox(AGENT_MODE_OPTIONS, state.selectedAgentRole, idx -> state.selectedAgentRole = idx)));
        bodyModel.child(modeRow);

        // 1-3. 클라우드 API Key vs 로컬 호스트 엔드포인트 동적 용기
        dynamicConfigContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        dynamicConfigContainer.gap(4);
        rebuildDynamicConfig();
        bodyModel.child(dynamicConfigContainer);

        panel.child(accModel.getContainer());

        // ── 🅱️ 아코디언 섹션 2: 자동 조형 안전 제약 & 한도 ──
        AccordionSection accSafety = new AccordionSection("자동 조형 안전 제약 & 속도 한도", true);
        FlowLayout bodySafety = accSafety.getBody();

        // 2-1. 1회 최대 생성 블록 한도 슬라이더
        FlowLayout limitRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        limitRow.verticalAlignment(VerticalAlignment.CENTER);
        limitRow.child(Components.label(Text.literal("• 1회 최대 생성 블록 한도: ")).color(Color.ofArgb(0xFFCCCCCC)));
        var limitSlider = Components.discreteSlider(Sizing.fixed(130), 10, 1000);
        limitSlider.setFromDiscreteValue(250);
        limitRow.child((io.wispforest.owo.ui.core.Component) limitSlider);
        bodySafety.child(limitRow);

        // 2-2. 안전 승인 단계 체크박스
        FlowLayout approveRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        approveRow.verticalAlignment(VerticalAlignment.CENTER);
        approveRow.gap(6);
        var approveCheck = Components.checkbox(Text.literal("건설 전 3D 고스트 청사진 사용자 승인 단계 거치기"));
        approveCheck.checked(state.requirePreviewApproval);
        approveCheck.onChanged(val -> state.requirePreviewApproval = val);
        approveRow.child((io.wispforest.owo.ui.core.Component) approveCheck);
        bodySafety.child(approveRow);

        // 2-3. 자동 스냅샷 Undo 체크박스
        FlowLayout snapRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        snapRow.verticalAlignment(VerticalAlignment.CENTER);
        snapRow.gap(6);
        var snapCheck = Components.checkbox(Text.literal("AI 건설 직전 자동 Undo 백업 스냅샷 저장"));
        snapCheck.checked(state.autoSnapshotUndo);
        snapCheck.onChanged(val -> state.autoSnapshotUndo = val);
        snapRow.child((io.wispforest.owo.ui.core.Component) snapCheck);
        bodySafety.child(snapRow);

        panel.child(accSafety.getContainer());

        // ── 🅲 아코디언 섹션 3: 컨텍스트 윈도우 & 월드 분석 ──
        AccordionSection accScan = new AccordionSection("컨텍스트 윈도우 & 주변 월드 분석", false);
        FlowLayout bodyScan = accScan.getBody();
        
        FlowLayout biomeRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        biomeRow.verticalAlignment(VerticalAlignment.CENTER);
        biomeRow.gap(6);
        var biomeCheck = Components.checkbox(Text.literal("주변 바이옴 및 고도 분석 컨텍스트 주입"));
        biomeCheck.checked(state.autoScanBiome);
        biomeCheck.onChanged(val -> state.autoScanBiome = val);
        biomeRow.child((io.wispforest.owo.ui.core.Component) biomeCheck);
        bodyScan.child(biomeRow);

        panel.child(accScan.getContainer());

        return panel;
    }

    private void rebuildDynamicConfig() {
        if (dynamicConfigContainer == null) return;
        dynamicConfigContainer.clearChildren();
        EditorState state = EditorState.get();

        if (state.selectedAiModel == 3) { // 💻 Ollama / LM Studio (Local LLM)
            // 로컬 URL
            FlowLayout urlRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            urlRow.verticalAlignment(VerticalAlignment.CENTER);
            urlRow.gap(6);
            urlRow.child(Components.label(Text.literal("• 🌐 로컬 호스트 Base URL: ")).color(Color.ofArgb(0xFFFFAA00)));
            var urlInput = Components.textBox(Sizing.fixed(140), state.localLlmUrl);
            urlInput.setMaxLength(64);
            urlInput.onChanged().subscribe(val -> state.localLlmUrl = val);
            urlRow.child((io.wispforest.owo.ui.core.Component) urlInput);
            dynamicConfigContainer.child(urlRow);

            // 로컬 모델명
            FlowLayout modelNameRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            modelNameRow.verticalAlignment(VerticalAlignment.CENTER);
            modelNameRow.gap(6);
            modelNameRow.child(Components.label(Text.literal("• 🏷️ 로컬 LLM 모델 이름: ")).color(Color.ofArgb(0xFFFFAA00)));
            var nameInput = Components.textBox(Sizing.fixed(140), state.localLlmModel);
            nameInput.setMaxLength(32);
            nameInput.onChanged().subscribe(val -> state.localLlmModel = val);
            modelNameRow.child((io.wispforest.owo.ui.core.Component) nameInput);
            dynamicConfigContainer.child(modelNameRow);
        } else { // ☁️ Cloud LLM (Gemini, Claude, OpenAI)
            FlowLayout keyRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            keyRow.verticalAlignment(VerticalAlignment.CENTER);
            keyRow.gap(6);
            keyRow.child(Components.label(Text.literal("• 🔑 AI Cloud Provider API Key: ")).color(Color.ofArgb(0xFFCCCCCC)));
            var keyInput = Components.textBox(Sizing.fixed(140), state.aiApiKey);
            keyInput.setMaxLength(64);
            keyInput.onChanged().subscribe(val -> state.aiApiKey = val);
            keyRow.child((io.wispforest.owo.ui.core.Component) keyInput);
            dynamicConfigContainer.child(keyRow);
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
