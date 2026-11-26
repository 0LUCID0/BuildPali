package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPDropdownBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiModelDiscoveryClient;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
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

        // provider | model, then the provider's own fields (rebuilt when the provider or the model list changes)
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
        boolean local = state.selectedAiModel == 3;

        // 1. provider | model: the model from the provider's own list (Ollama /api/tags, or the API's /models)
        dynamicConfigContainer.child(pair(buildProviderGroup(state), buildModelGroup(state, local), VerticalAlignment.TOP));
        AiModelDiscoveryClient.ensureFresh(state, this::rebuildDynamicConfig);

        if (local) { // Ollama / LM Studio (Local LLM)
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
            dynamicConfigContainer.child(urlGroup);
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

            var baseInput = Components.textBox(Sizing.fill(100), state.aiBaseUrl != null ? state.aiBaseUrl : "https://api.openai.com/v1/chat/completions");
            baseInput.setMaxLength(256);
            size(baseInput, Sizing.fill(100), Sizing.fixed(18));
            baseInput.onChanged().subscribe(val -> {
                state.aiBaseUrl = val.trim();
                EditorConfigPersistenceManager.syncWithAiBackend(state);
            });
            FlowLayout baseGroup = group();
            baseGroup.child(label("gui.settings.ai.base_url.label", "gui.settings.ai.base_url.tip")).child(w(baseInput));
            dynamicConfigContainer.child(pair(keyGroup, baseGroup, VerticalAlignment.TOP));
        }
    }

    /**
     * The model as a choice from the provider's list, with the saved one kept in it even when the list lacks it, and a
     * refresh button. With no list (server down, no key yet) it is a text field as before.
     */
    private FlowLayout buildModelGroup(EditorState state, boolean local) {
        String labelKey = local ? "gui.settings.ai.model_name.label" : "gui.settings.ai.cloud_model.label";
        String tipKey = local ? "gui.settings.ai.model_name.tip" : "gui.settings.ai.cloud_model.tip";
        int provider = Math.max(0, Math.min(2, state.selectedAiModel));
        String saved = AiModelDiscoveryClient.unquote(local ? state.localLlmModel
            : (state.aiModel == null || state.aiModel.isBlank() ? EditorConfigPersistenceManager.PROVIDER_MODELS[provider] : state.aiModel));
        java.util.function.Consumer<String> apply = m -> {
            m = AiModelDiscoveryClient.unquote(m);   // a pasted or older quoted name is saved without its quotes
            if (local) state.localLlmModel = m; else state.aiModel = m;
            EditorConfigPersistenceManager.syncWithAiBackend(state);
        };

        // content height: the dropdown opens its list below itself, inside this row (a fixed 18 px clipped it)
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        row.verticalAlignment(VerticalAlignment.TOP);
        java.util.List<String> models = new java.util.ArrayList<>(AiModelDiscoveryClient.getCachedModels(state));
        if (models.isEmpty()) {
            var input = Components.textBox(Sizing.expand(), saved == null ? "" : saved);
            input.setMaxLength(64);
            size(input, Sizing.expand(), Sizing.fixed(20));
            input.onChanged().subscribe(val -> apply.accept(val.trim()));
            row.child(w(input));
        } else {
            if (saved != null && !saved.isBlank() && !models.contains(saved)) models.add(0, saved);
            String[] options = models.toArray(new String[0]);
            int current = Math.max(0, models.indexOf(saved));
            var combo = BPDropdownBuilder.buildDropdown(options, current, idx -> apply.accept(options[idx]));
            combo.horizontalSizing(Sizing.expand());
            row.child(combo);
        }
        row.child(w(BPViewBuilder.squareIconBtn(GuiIconResources.REFRESH, 20, "settings.ai.models.refresh",
            Text.translatable("gui.settings.ai.models.refresh"),
            b -> AiModelDiscoveryClient.refresh(state, this::rebuildDynamicConfig))));

        FlowLayout group = group();
        group.child(label(labelKey, tipKey)).child(row);
        return group;
    }

    /** The provider choice (built again with the rows: a component is not moved from one row to the next). */
    private FlowLayout buildProviderGroup(EditorState state) {
        var providerCombo = BPDropdownBuilder.buildDropdown(getModelOptions(), state.selectedAiModel, idx -> {
            state.selectedAiModel = idx;
            state.useLocalLlm = idx == 3;
            if (idx < 3) {   // a cloud provider: its endpoint and a model of theirs, both editable
                state.aiBaseUrl = EditorConfigPersistenceManager.PROVIDER_URLS[idx];
                state.aiModel = EditorConfigPersistenceManager.PROVIDER_MODELS[idx];
            }
            rebuildDynamicConfig();   // reads the URL and model just set, and asks for that provider's models
            EditorConfigPersistenceManager.syncWithAiBackend(state);
        });
        tooltip(providerCombo, Text.translatable("gui.settings.ai.model.combo_tip"));
        FlowLayout g = group();
        g.child(label("gui.settings.ai.model.label", "gui.settings.ai.model.tip")).child(w(providerCombo));
        return g;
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
