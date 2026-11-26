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
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.SettingsLayout.group;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.SettingsLayout.pair;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;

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

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // -- the provider and how to reach it --
        AccordionSection accModel = new AccordionSection(Text.translatable("gui.settings.ai.sec.model").getString(), true);
        FlowLayout bodyModel = accModel.getBody();
        // what the core and AI modules read from their config files: applied when the settings close
        var fileNote = Components.label(Text.translatable("gui.settings.file_note")).color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        fileNote.horizontalSizing(Sizing.fill(100));
        bodyModel.child(fileNote);

        var modelCombo = BPDropdownBuilder.buildDropdown(getModelOptions(), state.selectedAiModel, idx -> {
            state.selectedAiModel = idx;
            if (idx < 3) {   // a cloud provider: its endpoint and a model of theirs, both editable
                state.aiBaseUrl = EditorConfigPersistenceManager.PROVIDER_URLS[idx];
                state.aiModel = EditorConfigPersistenceManager.PROVIDER_MODELS[idx];
            }
            rebuildDynamicConfig();   // reads the URL and model just set
            EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        tooltip(modelCombo, Text.translatable("gui.settings.ai.model.combo_tip"));
        FlowLayout modelGroup = group();
        modelGroup.child(label("gui.settings.ai.model.label", "gui.settings.ai.model.tip")).child(w(modelCombo));
        bodyModel.child(pair(modelGroup, null, VerticalAlignment.TOP));

        // the provider's own fields: key, model and API URL for a cloud one; server URL and model tag for a local one
        dynamicConfigContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        dynamicConfigContainer.gap(6);
        rebuildDynamicConfig();
        bodyModel.child(dynamicConfigContainer);

        panel.child(accModel.getContainer());

        // -- how it answers --
        AccordionSection accInference = new AccordionSection(Text.translatable("gui.settings.ai.sec.reasoning").getString(), true);
        FlowLayout bodyInf = accInference.getBody();

        var tempSlider = slider("gui.settings.ai.temp", 0, 100, (int) Math.round(state.aiTemperature * 100), "%", v -> {
            state.aiTemperature = v / 100.0;
            EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        var tokensSlider = slider("gui.settings.ai.tokens", 128, 4096, state.aiMaxTokens, "", v -> {
            state.aiMaxTokens = v;
            EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        bodyInf.child(pair(tempSlider, tokensSlider, VerticalAlignment.TOP));

        var cotCheck = lever("gui.settings.ai.cot", () -> state.aiEnableChainOfThought, val -> {
            state.aiEnableChainOfThought = val;
            EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        var fewshotCheck = lever("gui.settings.ai.fewshot", () -> state.aiEnableFewShot, val -> {
            state.aiEnableFewShot = val;
            EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        bodyInf.child(pair(w(cotCheck), w(fewshotCheck), VerticalAlignment.CENTER));

        var ttlSlider = slider("gui.settings.ai.cache_ttl", 30, 3600, state.localModelsCacheTtlSeconds, "s", v -> {
            state.localModelsCacheTtlSeconds = v;
            EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        var autoExecCheck = lever("gui.settings.ai.auto_exec", () -> state.aiAutoExecute, val -> {
            state.aiAutoExecute = val;
            EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        bodyInf.child(pair(w(autoExecCheck), ttlSlider, VerticalAlignment.BOTTOM));

        panel.child(accInference.getContainer());
        return panel;
    }

    private void rebuildDynamicConfig() {
        if (dynamicConfigContainer == null) return;
        dynamicConfigContainer.clearChildren();
        EditorState state = EditorState.get();

        if (state.selectedAiModel == 3) { // Ollama / LM Studio (Local LLM)
            var urlInput = Components.textBox(Sizing.fill(100), state.localLlmUrl);
            urlInput.setMaxLength(64);
            size(urlInput, Sizing.fill(100), Sizing.fixed(18));
            var urlWarnLbl = Components.label(Text.literal("")).color(Color.ofArgb(EditorStyle.semanticDangerText()));
            urlInput.onChanged().subscribe(val -> {
                state.localLlmUrl = val;
                String trimmed = val.trim();
                urlWarnLbl.text(trimmed.startsWith("http://") || trimmed.startsWith("https://")
                    ? Text.literal("") : Text.translatable("gui.settings.ai.url.warn"));
                EditorConfigPersistenceManager.syncWithAiBackend(state);
            });
            FlowLayout urlGroup = group();
            urlGroup.child(label("gui.settings.ai.url.label", "gui.settings.ai.url.tip")).child(w(urlInput)).child(urlWarnLbl);

            var nameInput = Components.textBox(Sizing.fill(100), state.localLlmModel);
            nameInput.setMaxLength(32);
            size(nameInput, Sizing.fill(100), Sizing.fixed(18));
            nameInput.onChanged().subscribe(val -> {
                state.localLlmModel = val;
                EditorConfigPersistenceManager.syncWithAiBackend(state);
            });
            FlowLayout nameGroup = group();
            nameGroup.child(label("gui.settings.ai.model_name.label", "gui.settings.ai.model_name.tip")).child(w(nameInput));

            dynamicConfigContainer.child(pair(urlGroup, nameGroup, VerticalAlignment.TOP));
        } else { // a cloud provider through its OpenAI-style API
            // the key: typed in hidden, never shown back; the line under it says whether one is saved
            var keyInput = Components.textBox(Sizing.fill(100), "");
            keyInput.setMaxLength(512);
            size(keyInput, Sizing.fill(100), Sizing.fixed(18));
            keyInput.setRenderTextProvider((text, first) -> OrderedText.styledForwardsVisitedString("•".repeat(text.length()), Style.EMPTY));
            LabelComponent keyStatus = Components.label(keyStatusText(state.aiApiKey));
            keyInput.onChanged().subscribe(val -> {
                String typed = val.trim();
                if (typed.isEmpty()) return;   // clearing the box keeps the saved key
                state.aiApiKey = typed;
                EditorConfigPersistenceManager.syncWithAiBackend(state);
                keyStatus.text(keyStatusText(typed));
            });
            FlowLayout keyGroup = group();
            keyGroup.child(label("gui.settings.ai.key.label", "gui.settings.ai.key.tip")).child(w(keyInput)).child(keyStatus);

            // the model, as the provider names it
            int provider = Math.max(0, Math.min(2, state.selectedAiModel));
            var cloudModelInput = Components.textBox(Sizing.fill(100),
                state.aiModel == null || state.aiModel.isBlank() ? EditorConfigPersistenceManager.PROVIDER_MODELS[provider] : state.aiModel);
            cloudModelInput.setMaxLength(64);
            size(cloudModelInput, Sizing.fill(100), Sizing.fixed(18));
            cloudModelInput.onChanged().subscribe(val -> {
                state.aiModel = val.trim();
                EditorConfigPersistenceManager.syncWithAiBackend(state);
            });
            FlowLayout cloudModelGroup = group();
            cloudModelGroup.child(label("gui.settings.ai.cloud_model.label", "gui.settings.ai.cloud_model.tip")).child(w(cloudModelInput));
            dynamicConfigContainer.child(pair(keyGroup, cloudModelGroup, VerticalAlignment.TOP));

            // the provider's API URL (here with the provider, not under the reasoning settings)
            var baseInput = Components.textBox(Sizing.fill(100), state.aiBaseUrl != null ? state.aiBaseUrl : "https://api.openai.com/v1/chat/completions");
            baseInput.setMaxLength(256);
            size(baseInput, Sizing.fill(100), Sizing.fixed(18));
            baseInput.onChanged().subscribe(val -> {
                state.aiBaseUrl = val.trim();
                EditorConfigPersistenceManager.syncWithAiBackend(state);
            });
            FlowLayout baseGroup = group();
            baseGroup.child(label("gui.settings.ai.base_url.label", "gui.settings.ai.base_url.tip")).child(w(baseInput));
            dynamicConfigContainer.child(baseGroup);
        }
    }

    private static LabelComponent label(String key, String tipKey) {
        var lbl = Components.label(Text.translatable(key)).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        tooltip(lbl, Text.translatable(tipKey));
        return lbl;
    }

    /** A shared slider row ({@code base}.label / .tip) without its 4 px inset, so it lines up with the other rows. */
    private static FlowLayout slider(String base, int min, int max, int current, String unit, java.util.function.Consumer<Integer> onChanged) {
        FlowLayout row = buildSliderRow(Text.translatable(base + ".label").getString(), min, max, current, unit, onChanged);
        tooltip(row, Text.translatable(base + ".tip"));
        row.padding(Insets.of(0));
        return row;
    }

    private static LeverComponent lever(String base, java.util.function.Supplier<Boolean> get, java.util.function.Consumer<Boolean> set) {
        var lever = new LeverComponent(Text.translatable(base + ".check"), get, set);
        size(lever, Sizing.fill(100), Sizing.fixed(18));
        tooltip(lever, Text.translatable(base + ".tip"));
        return lever;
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
