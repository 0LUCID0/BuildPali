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
 * Category 6: AI 에이전트 모델 프로바이더 & 안전 제약 설정 패널 (EditorState 영구 바인딩)
 */
public final class AiAgentSettingsPanel implements SettingsCategoryPanel {

    private FlowLayout dynamicConfigContainer;

    private final String[] MODEL_OPTIONS = {
            "✨ Gemini 1.5 Pro / Flash (Google Cloud)",
            "Claude 3.5 Sonnet (Anthropic Cloud)",
            "GPT-4o / GPT-4o-mini (OpenAI Cloud)",
            "Ollama / LM Studio (로컬 호스트 LLM)"
    };

    private final String[] AGENT_MODE_OPTIONS = {
            "3D Structure Builder (자연어 3D 건축 에이전트)",
            "Terrain & Landscape (자연어 지형 조각 에이전트)",
            "Script & Macro Automator (매크로 자율 에이전트)"
    };

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: LLM 프로바이더 & API 키 / 로컬 엔드포인트 ──
        AccordionSection accModel = new AccordionSection("LLM AI 모델 프로바이더 & 엔드포인트", true);
        FlowLayout bodyModel = accModel.getBody();

        // 1-1. LLM 모델 선택 (콤보박스)
        FlowLayout modelRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        modelRow.verticalAlignment(VerticalAlignment.CENTER);
        modelRow.gap(6);
        var modelLbl = Components.label(Text.literal("• LLM AI 엔진 모델: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(modelLbl, Text.literal("자연어 건축 프롬프트를 해석하고 구조물 계획을 수립할 AI 모델 엔진"));
        modelRow.child(modelLbl);
        var modelCombo = createCombobox(MODEL_OPTIONS, state.selectedAiModel, idx -> {
            state.selectedAiModel = idx;
            rebuildDynamicConfig();
        });
        tooltip(modelCombo, Text.literal("로컬 Ollama를 사용하는 경우 GPU 사양에 맞는 경량 코딩 모델(Qwen2.5-Coder 등)을 권장합니다."));
        modelRow.child(w(modelCombo));
        bodyModel.child(modelRow);

        // 1-2. 자연어 에이전트 모드 (콤보박스)
        FlowLayout modeRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        modeRow.verticalAlignment(VerticalAlignment.CENTER);
        modeRow.gap(6);
        var modeLbl = Components.label(Text.literal("• 자연어 에이전트 역할: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(modeLbl, Text.literal("에이전트의 주 행동 양식: 정밀 3D 건축 / 대규모 지형 조각 / 매크로 자동화"));
        modeRow.child(modeLbl);
        var modeCombo = createCombobox(AGENT_MODE_OPTIONS, state.selectedAgentRole, idx -> state.selectedAgentRole = idx);
        tooltip(modeCombo, Text.literal("3D Structure Builder는 인게임 건축물을 단계별로 설계하고 배치합니다."));
        modeRow.child(w(modeCombo));
        bodyModel.child(modeRow);

        // 1-3. 클라우드 API Key vs 로컬 호스트 엔드포인트 동적 용기
        dynamicConfigContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        dynamicConfigContainer.gap(4);
        rebuildDynamicConfig();
        bodyModel.child(dynamicConfigContainer);

        panel.child(accModel.getContainer());

        // ── 아코디언 섹션 2: 자동 조형 안전 제약 & 한도 ──
        AccordionSection accSafety = new AccordionSection("자동 조형 안전 제약 & 속도 한도", true);
        FlowLayout bodySafety = accSafety.getBody();

        // 2-1. 1회 최대 생성 블록 한도 슬라이더 (실제 바인딩)
        int initialLimit = state.maxGeneratedBlocksPerStep > 0 ? state.maxGeneratedBlocksPerStep : 250;
        var blockLimitSlider = buildSliderRow("1회 최대 생성 블록 한도:", 10, 1000, initialLimit, "블록", v -> state.maxGeneratedBlocksPerStep = v);
        tooltip(blockLimitSlider, Text.literal("AI 에이전트가 단일 생성 턴에서 배치할 수 있는 최대 블록 수 (10~1000블록 제한)"));
        bodySafety.child(blockLimitSlider);

        // 2-2. 안전 승인 단계 체크박스
        FlowLayout approveRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        approveRow.verticalAlignment(VerticalAlignment.CENTER);
        approveRow.gap(6);
        var approveCheck = Components.checkbox(Text.literal("건설 전 3D 고스트 청사진 사용자 승인 단계 거치기"));
        approveCheck.checked(state.requirePreviewApproval);
        approveCheck.onChanged(val -> state.requirePreviewApproval = val);
        tooltip(approveCheck, Text.literal("AI가 구상한 건축 구조물을 월드에 직접 놓기 전, 반투명 가상 청사진으로 검토 후 최종 승인합니다."));
        approveRow.child(w(approveCheck));
        bodySafety.child(approveRow);

        // 2-3. 자동 스냅샷 Undo 체크박스
        FlowLayout snapRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        snapRow.verticalAlignment(VerticalAlignment.CENTER);
        snapRow.gap(6);
        var snapCheck = Components.checkbox(Text.literal("AI 건설 직전 자동 Undo 백업 스냅샷 저장"));
        snapCheck.checked(state.autoSnapshotUndo);
        snapCheck.onChanged(val -> state.autoSnapshotUndo = val);
        tooltip(snapCheck, Text.literal("AI가 블록을 배치하기 직전의 지형 상태를 스냅샷으로 저장하여 /bp undo 로 언제든 롤백 가능합니다."));
        snapRow.child(w(snapCheck));
        bodySafety.child(snapRow);

        panel.child(accSafety.getContainer());

        // ── 아코디언 섹션 3: 컨텍스트 윈도우 & 월드 분석 ──
        AccordionSection accScan = new AccordionSection("컨텍스트 윈도우 & 주변 월드 분석", false);
        FlowLayout bodyScan = accScan.getBody();
        
        FlowLayout biomeRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        biomeRow.verticalAlignment(VerticalAlignment.CENTER);
        biomeRow.gap(6);
        var biomeCheck = Components.checkbox(Text.literal("주변 바이옴 및 고도 분석 컨텍스트 주입"));
        biomeCheck.checked(state.autoScanBiome);
        biomeCheck.onChanged(val -> state.autoScanBiome = val);
        tooltip(biomeCheck, Text.literal("플레이어 주변의 바이옴 종류, 해수면 높이, 지형 형태를 AI 프롬프트에 자동으로 주입합니다."));
        biomeRow.child(w(biomeCheck));
        bodyScan.child(biomeRow);

        panel.child(accScan.getContainer());

        return panel;
    }

    private void rebuildDynamicConfig() {
        if (dynamicConfigContainer == null) return;
        dynamicConfigContainer.clearChildren();
        EditorState state = EditorState.get();

        if (state.selectedAiModel == 3) { // Ollama / LM Studio (Local LLM)
            // 로컬 URL
            FlowLayout urlRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            urlRow.verticalAlignment(VerticalAlignment.CENTER);
            urlRow.gap(6);
            var urlLbl = Components.label(Text.literal("• 로컬 호스트 Base URL: ")).color(Color.ofArgb(0xFFFFAA00));
            tooltip(urlLbl, Text.literal("Ollama (기본 포트 11434) 또는 LM Studio (기본 포트 1234) 호스트 주소"));
            urlRow.child(urlLbl);
            var urlInput = Components.textBox(Sizing.fixed(140), state.localLlmUrl);
            urlInput.setMaxLength(64);
            
            var urlWarnLbl = Components.label(Text.literal("")).color(Color.ofArgb(0xFFFF5555));
            urlInput.onChanged().subscribe(val -> {
                state.localLlmUrl = val;
                String trimmed = val.trim();
                if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                    urlWarnLbl.text(Text.literal("⚠ http:// 또는 https:// 필요"));
                } else {
                    urlWarnLbl.text(Text.literal(""));
                }
                dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithAiBackend(state);
            });
            urlRow.child(w(urlInput));
            urlRow.child(urlWarnLbl);
            dynamicConfigContainer.child(urlRow);

            // 로컬 모델명
            FlowLayout modelNameRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            modelNameRow.verticalAlignment(VerticalAlignment.CENTER);
            modelNameRow.gap(6);
            var modelNameLbl = Components.label(Text.literal("• 로컬 LLM 모델 이름: ")).color(Color.ofArgb(0xFFFFAA00));
            tooltip(modelNameLbl, Text.literal("ollama run 시 지정한 모델 태그 (예: qwen2.5-coder:7b, llama3.1:8b)"));
            modelNameRow.child(modelNameLbl);
            var nameInput = Components.textBox(Sizing.fixed(140), state.localLlmModel);
            nameInput.setMaxLength(32);
            nameInput.onChanged().subscribe(val -> {
                state.localLlmModel = val;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithAiBackend(state);
            });
            modelNameRow.child(w(nameInput));
            dynamicConfigContainer.child(modelNameRow);
        } else { // ☁ Cloud LLM (Gemini, Claude, OpenAI)
            FlowLayout keyRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            keyRow.verticalAlignment(VerticalAlignment.CENTER);
            keyRow.gap(6);
            var keyLbl = Components.label(Text.literal("• AI Cloud Provider API Key: ")).color(Color.ofArgb(0xFFCCCCCC));
            tooltip(keyLbl, Text.literal("클라우드 서비스 제공자(Google Cloud, OpenAI, Anthropic) 발급 API 키"));
            keyRow.child(keyLbl);
            var keyInput = Components.textBox(Sizing.fixed(140), state.aiApiKey);
            keyInput.setMaxLength(64);
            keyInput.onChanged().subscribe(val -> {
                state.aiApiKey = val;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithAiBackend(state);
            });
            keyRow.child(w(keyInput));
            dynamicConfigContainer.child(keyRow);
        }
    }


    private io.wispforest.owo.ui.container.FlowLayout createCombobox(String[] options, int currentIndex, Consumer<Integer> onSelect) {
        return dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildDropdown(options, currentIndex, onSelect);
    }
}
