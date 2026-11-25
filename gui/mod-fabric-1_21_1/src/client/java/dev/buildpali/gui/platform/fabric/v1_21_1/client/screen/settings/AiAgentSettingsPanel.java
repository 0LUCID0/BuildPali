package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPDropdownBuilder;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildSliderRow;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;

/**
 * Category 6: AI 에이전트 모델 프로바이더 & 안전 제약 설정 패널 (EditorState 영구 바인딩)
 */
public final class AiAgentSettingsPanel implements SettingsCategoryPanel {

    private FlowLayout dynamicConfigContainer;
    private TextBoxComponent baseInput;

    private String[] getModelOptions() {
        return new String[] {
            Text.translatable("gui.settings.ai.model.opt1").getString(),
            Text.translatable("gui.settings.ai.model.opt2").getString(),
            Text.translatable("gui.settings.ai.model.opt3").getString(),
            Text.translatable("gui.settings.ai.model.opt4").getString()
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
        // what the core and AI modules read from their config files: applied when the settings close
        var fileNote = Components.label(Text.translatable("gui.settings.file_note")).color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        fileNote.horizontalSizing(Sizing.fill(100));
        bodyModel.child(fileNote);

        // 1-1. LLM 모델 선택 (콤보박스)
        FlowLayout modelRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        modelRow.verticalAlignment(VerticalAlignment.CENTER);
        modelRow.gap(6);
        var modelLbl = Components.label(Text.translatable("gui.settings.ai.model.label")).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        tooltip(modelLbl, Text.translatable("gui.settings.ai.model.tip"));
        modelRow.child(modelLbl);
        var modelCombo = BPDropdownBuilder.buildDropdown(getModelOptions(), state.selectedAiModel, idx -> {
            state.selectedAiModel = idx;
            if (idx < 3) {   // a cloud provider: its endpoint and a model of theirs, both editable
                state.aiBaseUrl = EditorConfigPersistenceManager.PROVIDER_URLS[idx];
                state.aiModel = EditorConfigPersistenceManager.PROVIDER_MODELS[idx];
                if (baseInput != null) baseInput.setText(state.aiBaseUrl);
            }
            rebuildDynamicConfig();
            EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        tooltip(modelCombo, Text.translatable("gui.settings.ai.model.combo_tip"));
        modelRow.child(w(modelCombo));
        bodyModel.child(modelRow);


        // 1-3. 클라우드 API Key vs 로컬 호스트 엔드포인트 동적 용기
        dynamicConfigContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        dynamicConfigContainer.gap(4);
        rebuildDynamicConfig();
        bodyModel.child(dynamicConfigContainer);

        panel.child(accModel.getContainer());


        // ── 아코디언 섹션 4:  LLM 추론 파라미터 & 프롬프트 제어 (Inference & Prompt Controls) ──
        AccordionSection accInference = new AccordionSection(Text.translatable("gui.settings.ai.sec.reasoning").getString(), true);
        FlowLayout bodyInf = accInference.getBody();

        // 4-2. 창의성 / 추론 온도 슬라이더 (Temperature: 0.0 ~ 1.0)
        var tempSlider = buildSliderRow(Text.translatable("gui.settings.ai.temp.label").getString(), 0, 100, (int) Math.round(state.aiTemperature * 100), "%", v -> {
            state.aiTemperature = v / 100.0;
            EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        tooltip(tempSlider, Text.translatable("gui.settings.ai.temp.tip"));
        bodyInf.child(tempSlider);

        // 4-3. 최대 응답 토큰 슬라이더 (Max Tokens: 128 ~ 4096)
        var tokensSlider = buildSliderRow(Text.translatable("gui.settings.ai.tokens.label").getString(), 128, 4096, state.aiMaxTokens, "", v -> {
            state.aiMaxTokens = v;
            EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        tooltip(tokensSlider, Text.translatable("gui.settings.ai.tokens.tip"));
        bodyInf.child(tokensSlider);

        // 4-4. Chain-of-Thought 단계별 사고 활성화 체크박스
        FlowLayout cotRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        cotRow.verticalAlignment(VerticalAlignment.CENTER);
        cotRow.gap(6);
        var cotCheck = new LeverComponent(Text.translatable("gui.settings.ai.cot.check"),
            () -> state.aiEnableChainOfThought, val -> {
                state.aiEnableChainOfThought = val;
                EditorConfigPersistenceManager.syncWithAiBackend(state);
            });
        size(cotCheck, Sizing.fill(100), Sizing.fixed(18));
        tooltip(cotCheck, Text.translatable("gui.settings.ai.cot.tip"));
        cotRow.child(w(cotCheck));
        bodyInf.child(cotRow);

        // 4-5. Few-Shot 모범 예시 주입 체크박스
        FlowLayout fewshotRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        fewshotRow.verticalAlignment(VerticalAlignment.CENTER);
        fewshotRow.gap(6);
        var fewshotCheck = new LeverComponent(Text.translatable("gui.settings.ai.fewshot.check"),
            () -> state.aiEnableFewShot, val -> {
                state.aiEnableFewShot = val;
                EditorConfigPersistenceManager.syncWithAiBackend(state);
            });
        size(fewshotCheck, Sizing.fill(100), Sizing.fixed(18));
        tooltip(fewshotCheck, Text.translatable("gui.settings.ai.fewshot.tip"));
        fewshotRow.child(w(fewshotCheck));
        bodyInf.child(fewshotRow);

        // 4-6. 즉시 자동 실행 (Auto-Execute) 체크박스
        FlowLayout autoExecRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        autoExecRow.verticalAlignment(VerticalAlignment.CENTER);
        autoExecRow.gap(6);
        var autoExecCheck = new LeverComponent(Text.translatable("gui.settings.ai.auto_exec.check"),
            () -> state.aiAutoExecute, val -> {
                state.aiAutoExecute = val;
                EditorConfigPersistenceManager.syncWithAiBackend(state);
            });
        size(autoExecCheck, Sizing.fill(100), Sizing.fixed(18));
        tooltip(autoExecCheck, Text.translatable("gui.settings.ai.auto_exec.tip"));
        autoExecRow.child(w(autoExecCheck));
        bodyInf.child(autoExecRow);

        // 4-7. 커스텀 API Base URL 텍스트박스
        FlowLayout baseRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        baseRow.gap(4);
        var baseLbl = Components.label(Text.translatable("gui.settings.ai.base_url.label")).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        tooltip(baseLbl, Text.translatable("gui.settings.ai.base_url.tip"));
        baseRow.child(baseLbl);
        baseInput = Components.textBox(Sizing.fill(100), state.aiBaseUrl != null ? state.aiBaseUrl : "https://api.openai.com/v1/chat/completions");
        baseInput.setMaxLength(256);
        baseInput.onChanged().subscribe(val -> {
            state.aiBaseUrl = val.trim();
            EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        size(baseInput, Sizing.fill(100), Sizing.fixed(18));
        baseRow.child(w(baseInput));
        bodyInf.child(baseRow);

        // 4-8. 로컬 모델 캐시 주기 슬라이더 (Cache TTL: 30 ~ 3600s)
        var ttlSlider = buildSliderRow(Text.translatable("gui.settings.ai.cache_ttl.label").getString(), 30, 3600, state.localModelsCacheTtlSeconds, "s", v -> {
            state.localModelsCacheTtlSeconds = v;
            EditorConfigPersistenceManager.syncWithAiBackend(state);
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
            var urlLbl = Components.label(Text.translatable("gui.settings.ai.url.label")).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
            tooltip(urlLbl, Text.translatable("gui.settings.ai.url.tip"));
            urlRow.child(urlLbl);
            var urlInput = Components.textBox(Sizing.fixed(140), state.localLlmUrl);
            urlInput.setMaxLength(64);
            
            var urlWarnLbl = Components.label(Text.literal("")).color(Color.ofArgb(EditorStyle.semanticDangerText()));
            urlInput.onChanged().subscribe(val -> {
                state.localLlmUrl = val;
                String trimmed = val.trim();
                if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                    urlWarnLbl.text(Text.translatable("gui.settings.ai.url.warn"));
                } else {
                    urlWarnLbl.text(Text.literal(""));
                }
                EditorConfigPersistenceManager.syncWithAiBackend(state);
            });
            w(urlInput).horizontalSizing(Sizing.expand(100));   // what its label leaves (a fixed 140 ran over)
            urlRow.child(w(urlInput));
            urlRow.child(urlWarnLbl);
            dynamicConfigContainer.child(urlRow);

            // 로컬 모델명
            FlowLayout modelNameRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            modelNameRow.verticalAlignment(VerticalAlignment.CENTER);
            modelNameRow.gap(6);
            var modelNameLbl = Components.label(Text.translatable("gui.settings.ai.model_name.label")).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
            tooltip(modelNameLbl, Text.translatable("gui.settings.ai.model_name.tip"));
            modelNameRow.child(modelNameLbl);
            var nameInput = Components.textBox(Sizing.fixed(140), state.localLlmModel);
            nameInput.setMaxLength(32);
            nameInput.onChanged().subscribe(val -> {
                state.localLlmModel = val;
                EditorConfigPersistenceManager.syncWithAiBackend(state);
            });
            modelNameRow.child(w(nameInput));
            dynamicConfigContainer.child(modelNameRow);
        } else { // a cloud provider through its OpenAI-style API
            // the key: typed in hidden, never shown back; the line under it says whether one is saved
            FlowLayout keyRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            keyRow.verticalAlignment(VerticalAlignment.CENTER);
            keyRow.gap(6);
            var keyLbl = Components.label(Text.translatable("gui.settings.ai.key.label")).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
            tooltip(keyLbl, Text.translatable("gui.settings.ai.key.tip"));
            keyRow.child(keyLbl);
            var keyInput = Components.textBox(Sizing.fixed(140), "");
            keyInput.setMaxLength(512);
            keyInput.setRenderTextProvider((text, first) -> OrderedText.styledForwardsVisitedString("\u2022".repeat(text.length()), Style.EMPTY));
            LabelComponent keyStatus = Components.label(keyStatusText(state.aiApiKey));
            keyInput.onChanged().subscribe(val -> {
                String typed = val.trim();
                if (typed.isEmpty()) return;   // clearing the box keeps the saved key
                state.aiApiKey = typed;
                EditorConfigPersistenceManager.syncWithAiBackend(state);
                keyStatus.text(keyStatusText(typed));
            });
            keyRow.child(w(keyInput));
            dynamicConfigContainer.child(keyRow);
            dynamicConfigContainer.child(keyStatus);

            // the model, as the provider names it
            FlowLayout cloudModelRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            cloudModelRow.verticalAlignment(VerticalAlignment.CENTER);
            cloudModelRow.gap(6);
            var cloudModelLbl = Components.label(Text.translatable("gui.settings.ai.cloud_model.label")).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
            tooltip(cloudModelLbl, Text.translatable("gui.settings.ai.cloud_model.tip"));
            cloudModelRow.child(cloudModelLbl);
            int provider = Math.max(0, Math.min(2, state.selectedAiModel));
            var cloudModelInput = Components.textBox(Sizing.fixed(140),
                state.aiModel == null || state.aiModel.isBlank() ? EditorConfigPersistenceManager.PROVIDER_MODELS[provider] : state.aiModel);
            cloudModelInput.setMaxLength(64);
            cloudModelInput.onChanged().subscribe(val -> {
                state.aiModel = val.trim();
                EditorConfigPersistenceManager.syncWithAiBackend(state);
            });
            cloudModelRow.child(w(cloudModelInput));
            dynamicConfigContainer.child(cloudModelRow);
        }
    }


    /** "Saved key: ...abcd" or "No key saved": the key itself is never shown. */
    private static Text keyStatusText(String key) {
        if (key == null || key.isBlank() || key.startsWith("sk-...")) {
            return Text.translatable("gui.settings.ai.key.none").styled(st -> st.withColor(EditorStyle.semanticDangerText()));
        }
        String tail = key.length() > 4 ? key.substring(key.length() - 4) : "";
        return Text.translatable("gui.settings.ai.key.saved", tail).styled(st -> st.withColor(EditorStyle.semanticSuccessText()));
    }
}
