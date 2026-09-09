package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildSliderRow;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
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

    private String[] getModelOptions() {
        return new String[] {
            Text.translatable("gui.settings.ai.model.opt1").getString(),
            Text.translatable("gui.settings.ai.model.opt2").getString(),
            Text.translatable("gui.settings.ai.model.opt3").getString(),
            Text.translatable("gui.settings.ai.model.opt4").getString()
        };
    }

    private String[] getAgentModeOptions() {
        return new String[] {
            Text.translatable("gui.settings.ai.role.opt1").getString(),
            Text.translatable("gui.settings.ai.role.opt2").getString(),
            Text.translatable("gui.settings.ai.role.opt3").getString()
        };
    }

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: LLM 프로바이더 & API 키 / 로컬 엔드포인트 ──
        AccordionSection accModel = new AccordionSection(Text.translatable("gui.settings.ai.sec.model").getString(), true);
        FlowLayout bodyModel = accModel.getBody();

        // 1-1. LLM 모델 선택 (콤보박스)
        FlowLayout modelRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        modelRow.verticalAlignment(VerticalAlignment.CENTER);
        modelRow.gap(6);
        var modelLbl = Components.label(Text.translatable("gui.settings.ai.model.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(modelLbl, Text.translatable("gui.settings.ai.model.tip"));
        modelRow.child(modelLbl);
        var modelCombo = createCombobox(getModelOptions(), state.selectedAiModel, idx -> {
            state.selectedAiModel = idx;
            rebuildDynamicConfig();
        });
        tooltip(modelCombo, Text.translatable("gui.settings.ai.model.combo_tip"));
        modelRow.child(w(modelCombo));
        bodyModel.child(modelRow);

        // 1-2. 자연어 에이전트 모드 (콤보박스)
        FlowLayout modeRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        modeRow.verticalAlignment(VerticalAlignment.CENTER);
        modeRow.gap(6);
        var modeLbl = Components.label(Text.translatable("gui.settings.ai.role.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(modeLbl, Text.translatable("gui.settings.ai.role.tip"));
        modeRow.child(modeLbl);
        var modeCombo = createCombobox(getAgentModeOptions(), state.selectedAgentRole, idx -> state.selectedAgentRole = idx);
        tooltip(modeCombo, Text.translatable("gui.settings.ai.role.combo_tip"));
        modeRow.child(w(modeCombo));
        bodyModel.child(modeRow);

        // 1-3. 클라우드 API Key vs 로컬 호스트 엔드포인트 동적 용기
        dynamicConfigContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        dynamicConfigContainer.gap(4);
        rebuildDynamicConfig();
        bodyModel.child(dynamicConfigContainer);

        panel.child(accModel.getContainer());

        // ── 아코디언 섹션 2: 자동 조형 안전 제약 & 한도 ──
        AccordionSection accSafety = new AccordionSection(Text.translatable("gui.settings.ai.sec.safety").getString(), true);
        FlowLayout bodySafety = accSafety.getBody();

        // 2-1. 1회 최대 생성 블록 한도 슬라이더 (실제 바인딩)
        int initialLimit = state.maxGeneratedBlocksPerStep > 0 ? state.maxGeneratedBlocksPerStep : 250;
        var blockLimitSlider = buildSliderRow(Text.translatable("gui.settings.ai.block_limit.label").getString(), 10, 1000, initialLimit, Text.translatable("gui.settings.ai.block_limit.unit").getString(), v -> state.maxGeneratedBlocksPerStep = v);
        tooltip(blockLimitSlider, Text.translatable("gui.settings.ai.block_limit.tip"));
        bodySafety.child(blockLimitSlider);

        // 2-2. 안전 승인 단계 체크박스
        FlowLayout approveRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        approveRow.verticalAlignment(VerticalAlignment.CENTER);
        approveRow.gap(6);
        var approveCheck = Components.checkbox(Text.translatable("gui.settings.ai.preview_check"));
        approveCheck.checked(state.requirePreviewApproval);
        approveCheck.onChanged(val -> state.requirePreviewApproval = val);
        tooltip(approveCheck, Text.translatable("gui.settings.ai.preview_tip"));
        approveRow.child(w(approveCheck));
        bodySafety.child(approveRow);

        // 2-3. 자동 스냅샷 Undo 체크박스
        FlowLayout snapRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        snapRow.verticalAlignment(VerticalAlignment.CENTER);
        snapRow.gap(6);
        var snapCheck = Components.checkbox(Text.translatable("gui.settings.ai.undo_check"));
        snapCheck.checked(state.autoSnapshotUndo);
        snapCheck.onChanged(val -> state.autoSnapshotUndo = val);
        tooltip(snapCheck, Text.translatable("gui.settings.ai.undo_tip"));
        snapRow.child(w(snapCheck));
        bodySafety.child(snapRow);

        panel.child(accSafety.getContainer());

        // ── 아코디언 섹션 3: 컨텍스트 윈도우 & 월드 분석 ──
        AccordionSection accScan = new AccordionSection(Text.translatable("gui.settings.ai.sec.context").getString(), false);
        FlowLayout bodyScan = accScan.getBody();
        
        FlowLayout biomeRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        biomeRow.verticalAlignment(VerticalAlignment.CENTER);
        biomeRow.gap(6);
        var biomeCheck = Components.checkbox(Text.translatable("gui.settings.ai.biome_check"));
        biomeCheck.checked(state.autoScanBiome);
        biomeCheck.onChanged(val -> state.autoScanBiome = val);
        tooltip(biomeCheck, Text.translatable("gui.settings.ai.biome_tip"));
        biomeRow.child(w(biomeCheck));
        bodyScan.child(biomeRow);

        panel.child(accScan.getContainer());

        // ── 아코디언 섹션 4: 🧠 LLM 추론 파라미터 & 프롬프트 제어 (Inference & Prompt Controls) ──
        AccordionSection accInference = new AccordionSection(Text.translatable("gui.settings.ai.sec.reasoning").getString(), true);
        FlowLayout bodyInf = accInference.getBody();

        // 4-1. 로컬 LLM 우선 사용 체크박스
        FlowLayout localRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        localRow.verticalAlignment(VerticalAlignment.CENTER);
        localRow.gap(6);
        var localCheck = Components.checkbox(Text.translatable("gui.settings.ai.use_local.check"));
        localCheck.checked(state.useLocalLlm);
        localCheck.onChanged(val -> {
            state.useLocalLlm = val;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        tooltip(localCheck, Text.translatable("gui.settings.ai.use_local.tip"));
        localRow.child(w(localCheck));
        bodyInf.child(localRow);

        // 4-2. 창의성 / 추론 온도 슬라이더 (Temperature: 0.0 ~ 1.0)
        var tempSlider = buildSliderRow(Text.translatable("gui.settings.ai.temp.label").getString(), 0, 100, (int) Math.round(state.aiTemperature * 100), "%", v -> {
            state.aiTemperature = v / 100.0;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        tooltip(tempSlider, Text.translatable("gui.settings.ai.temp.tip"));
        bodyInf.child(tempSlider);

        // 4-3. 최대 응답 토큰 슬라이더 (Max Tokens: 128 ~ 4096)
        var tokensSlider = buildSliderRow(Text.translatable("gui.settings.ai.tokens.label").getString(), 128, 4096, state.aiMaxTokens, "", v -> {
            state.aiMaxTokens = v;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        tooltip(tokensSlider, Text.translatable("gui.settings.ai.tokens.tip"));
        bodyInf.child(tokensSlider);

        // 4-4. Chain-of-Thought 단계별 사고 활성화 체크박스
        FlowLayout cotRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        cotRow.verticalAlignment(VerticalAlignment.CENTER);
        cotRow.gap(6);
        var cotCheck = Components.checkbox(Text.translatable("gui.settings.ai.cot.check"));
        cotCheck.checked(state.aiEnableChainOfThought);
        cotCheck.onChanged(val -> {
            state.aiEnableChainOfThought = val;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        tooltip(cotCheck, Text.translatable("gui.settings.ai.cot.tip"));
        cotRow.child(w(cotCheck));
        bodyInf.child(cotRow);

        // 4-5. Few-Shot 모범 예시 주입 체크박스
        FlowLayout fewshotRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        fewshotRow.verticalAlignment(VerticalAlignment.CENTER);
        fewshotRow.gap(6);
        var fewshotCheck = Components.checkbox(Text.translatable("gui.settings.ai.fewshot.check"));
        fewshotCheck.checked(state.aiEnableFewShot);
        fewshotCheck.onChanged(val -> {
            state.aiEnableFewShot = val;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        tooltip(fewshotCheck, Text.translatable("gui.settings.ai.fewshot.tip"));
        fewshotRow.child(w(fewshotCheck));
        bodyInf.child(fewshotRow);

        // 4-6. 즉시 자동 실행 (Auto-Execute) 체크박스
        FlowLayout autoExecRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        autoExecRow.verticalAlignment(VerticalAlignment.CENTER);
        autoExecRow.gap(6);
        var autoExecCheck = Components.checkbox(Text.translatable("gui.settings.ai.auto_exec.check"));
        autoExecCheck.checked(state.aiAutoExecute);
        autoExecCheck.onChanged(val -> {
            state.aiAutoExecute = val;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        tooltip(autoExecCheck, Text.translatable("gui.settings.ai.auto_exec.tip"));
        autoExecRow.child(w(autoExecCheck));
        bodyInf.child(autoExecRow);

        // 4-7. 커스텀 API Base URL 텍스트박스
        FlowLayout baseRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        baseRow.gap(4);
        var baseLbl = Components.label(Text.translatable("gui.settings.ai.base_url.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(baseLbl, Text.translatable("gui.settings.ai.base_url.tip"));
        baseRow.child(baseLbl);
        var baseInput = Components.textBox(Sizing.fill(100), state.aiBaseUrl != null ? state.aiBaseUrl : "https://api.openai.com/v1/chat/completions");
        baseInput.onChanged().subscribe(val -> {
            state.aiBaseUrl = val.trim();
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        size(baseInput, Sizing.fill(100), Sizing.fixed(18));
        baseRow.child(w(baseInput));
        bodyInf.child(baseRow);

        // 4-8. 로컬 모델 캐시 주기 슬라이더 (Cache TTL: 30 ~ 3600s)
        var ttlSlider = buildSliderRow(Text.translatable("gui.settings.ai.cache_ttl.label").getString(), 30, 3600, state.localModelsCacheTtlSeconds, "s", v -> {
            state.localModelsCacheTtlSeconds = v;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        tooltip(ttlSlider, Text.translatable("gui.settings.ai.cache_ttl.tip"));
        bodyInf.child(ttlSlider);

        panel.child(accInference.getContainer());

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
            var urlLbl = Components.label(Text.translatable("gui.settings.ai.url.label")).color(Color.ofArgb(0xFFFFAA00));
            tooltip(urlLbl, Text.translatable("gui.settings.ai.url.tip"));
            urlRow.child(urlLbl);
            var urlInput = Components.textBox(Sizing.fixed(140), state.localLlmUrl);
            urlInput.setMaxLength(64);
            
            var urlWarnLbl = Components.label(Text.literal("")).color(Color.ofArgb(0xFFFF5555));
            urlInput.onChanged().subscribe(val -> {
                state.localLlmUrl = val;
                String trimmed = val.trim();
                if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                    urlWarnLbl.text(Text.translatable("gui.settings.ai.url.warn"));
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
            var modelNameLbl = Components.label(Text.translatable("gui.settings.ai.model_name.label")).color(Color.ofArgb(0xFFFFAA00));
            tooltip(modelNameLbl, Text.translatable("gui.settings.ai.model_name.tip"));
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
            var keyLbl = Components.label(Text.translatable("gui.settings.ai.key.label")).color(Color.ofArgb(0xFFCCCCCC));
            tooltip(keyLbl, Text.translatable("gui.settings.ai.key.tip"));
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
