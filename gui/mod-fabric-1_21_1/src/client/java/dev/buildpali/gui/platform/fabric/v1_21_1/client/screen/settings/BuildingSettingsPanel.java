package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPDropdownBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildSliderRow;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGizmoStyleManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionOverlapPolicyManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.SettingsLayout.group;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.SettingsLayout.pair;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;

/**
 * Category 3: 블록 배치, 3D 그리드 스냅 & 브러시 스컬프팅 정밀 패널 (EditorState 영구 바인딩)
 */
public final class BuildingSettingsPanel implements SettingsCategoryPanel {

    public static final String SEC_SNAP = "snap";
    public static final String SEC_GIZMO = "gizmo";
    public static final String SEC_ENGINE = "engine";

    private String focusedSection;

    public void setFocusedSection(String focusedSection) {
        this.focusedSection = (focusedSection == null || focusedSection.isBlank()) ? null : focusedSection;
    }

    public String getFocusedSection() {
        return focusedSection;
    }

    private String[] getSnapOptions() {
        return new String[] {
            Text.translatable("gui.settings.build.snap.opt1").getString(),
            Text.translatable("gui.settings.build.snap.opt2").getString(),
            Text.translatable("gui.settings.build.snap.opt3").getString(),
            Text.translatable("gui.settings.build.snap.opt4").getString()
        };
    }

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        boolean openSnap = focusedSection == null || SEC_SNAP.equals(focusedSection) || SEC_GIZMO.equals(focusedSection);
        boolean openGizmo = focusedSection == null || SEC_GIZMO.equals(focusedSection);
        boolean openEngine = focusedSection == null || SEC_ENGINE.equals(focusedSection);

        // -- placement: grid snap and the live ghost preview --
        AccordionSection accSnap = new AccordionSection(Text.translatable("gui.settings.build.sec.snap").getString(), openSnap);
        FlowLayout bodySnap = accSnap.getBody();

        var snapCombo = BPDropdownBuilder.buildDropdown(getSnapOptions(), state.selectedGridSnap, idx -> state.selectedGridSnap = idx);
        tooltip(snapCombo, Text.translatable("gui.settings.build.snap.combo_tip"));
        FlowLayout snapGroup = group();
        snapGroup.child(label("gui.settings.build.snap.label", "gui.settings.build.snap.tip")).child(w(snapCombo));

        var ghostCheck = new LeverComponent(Text.translatable("gui.settings.build.ghost.check"),
            () -> state.ghostPreview, val -> state.ghostPreview = val);
        size(ghostCheck, Sizing.fill(100), Sizing.fixed(18));
        tooltip(ghostCheck, Text.translatable("gui.settings.build.ghost.tip"));
        bodySnap.child(pair(snapGroup, w(ghostCheck), VerticalAlignment.BOTTOM));
        panel.child(accSnap.getContainer());

        // (brush radius: on the brush panel, the one place it is set)

        // -- the selection gizmo and what a placement does with blocks it overlaps --
        AccordionSection accGizmo = new AccordionSection(Text.translatable("gui.settings.build.sec.gizmo").getString(), openGizmo);
        FlowLayout bodyGizmo = accGizmo.getBody();

        var gizmoStyles = EditorState.GizmoRenderStyle.values();
        String[] gizmoLabels = new String[gizmoStyles.length];
        for (int i = 0; i < gizmoStyles.length; i++) gizmoLabels[i] = SelectionGizmoStyleManager.label(gizmoStyles[i]);
        var gizmoChips = BPViewBuilder.liveChips(gizmoLabels, () -> state.gizmoRenderStyle.ordinal(), i -> {
            state.gizmoRenderStyle = gizmoStyles[i];
            SelectionGizmoStyleManager.persist(state.gizmoRenderStyle);
        });
        tooltip(gizmoChips, Text.translatable("gui.settings.build.gizmo.btn_tip"));
        FlowLayout gizmoGroup = group();
        gizmoGroup.child(label("gui.settings.build.gizmo.label", "gui.settings.build.gizmo.tip")).child(gizmoChips);

        var policies = EditorState.OverlapResolutionPolicy.values();
        String[] policyLabels = new String[policies.length];
        for (int i = 0; i < policies.length; i++) policyLabels[i] = SelectionOverlapPolicyManager.label(policies[i]);
        var policyChips = BPViewBuilder.liveChips(policyLabels, () -> state.overlapResolutionPolicy.ordinal(),
            i -> SelectionOverlapPolicyManager.persist(policies[i]));
        tooltip(policyChips, Text.translatable("gui.settings.build.overlap.btn_tip"));
        FlowLayout overlapGroup = group();
        overlapGroup.child(label("gui.settings.build.overlap.label", "gui.settings.build.overlap.tip")).child(policyChips);

        bodyGizmo.child(pair(gizmoGroup, overlapGroup, VerticalAlignment.TOP));
        panel.child(accGizmo.getContainer());

        // -- what the core module reads from its config file (applied when the settings close) --
        AccordionSection accCore = new AccordionSection(Text.translatable("gui.settings.core.sec.engine").getString(), openEngine);
        FlowLayout bodyCore = accCore.getBody();
        var fileNote = Components.label(Text.translatable("gui.settings.file_note")).color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        fileNote.horizontalSizing(Sizing.fill(100));
        bodyCore.child(fileNote);

        // aiming: the wand item, and whether fluids count
        var wandInput = Components.textBox(Sizing.fill(100), state.wandItemId != null ? state.wandItemId : "minecraft:wooden_axe");
        wandInput.onChanged().subscribe(val -> {
            state.wandItemId = val.trim();
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        size(wandInput, Sizing.fill(100), Sizing.fixed(18));
        FlowLayout wandGroup = group();
        wandGroup.child(label("gui.settings.core.wand_item.label", "gui.settings.core.wand_item.tip")).child(w(wandInput));

        var fluidCheck = new LeverComponent(Text.translatable("gui.settings.core.include_fluids.check"),
            () -> state.includeFluids, val -> {
                state.includeFluids = val;
                EditorConfigPersistenceManager.syncWithCoreBackend(state);
            });
        size(fluidCheck, Sizing.fill(100), Sizing.fixed(18));
        tooltip(fluidCheck, Text.translatable("gui.settings.core.include_fluids.tip"));
        bodyCore.child(wandGroup);

        // how far, and how long per tick
        var raySlider = slider("gui.settings.core.ray_distance", 16, 1024, (int) Math.round(state.rayTraceDistance), "m", v -> {
            state.rayTraceDistance = v;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        var tickBudgetSlider = slider("gui.settings.core.tick_budget", 5, 45, state.tickTimeBudgetMs, "ms", v -> {
            state.tickTimeBudgetMs = v;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        bodyCore.child(pair(raySlider, tickBudgetSlider, VerticalAlignment.TOP));

        // history: how many snapshots and undo steps, and where it is kept
        var historySizeSlider = slider("gui.settings.core.history_size", 5, Math.max(5, dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits.historyMax()), state.historyMaxSize, "", v -> {
            state.historyMaxSize = v;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        var maxUndoSlider = slider("gui.settings.core.undo_count", 5, Math.max(5, dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits.undoMax()), state.historyMaxUndoCount, "", v -> {
            state.historyMaxUndoCount = v;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        bodyCore.child(pair(historySizeSlider, maxUndoSlider, VerticalAlignment.TOP));

        // limits
        var clipSlider = slider("gui.settings.core.clipboard_max", 10000, Math.max(10000, dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits.clipboardMax()), state.clipboardMaxBlocks, "", v -> {
            state.clipboardMaxBlocks = v;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        var volumeSlider = slider("gui.settings.core.max_volume", 100000, Math.max(100000, dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits.maxVolume()), state.maxSelectionVolume, "", v -> {
            state.maxSelectionVolume = v;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        bodyCore.child(pair(clipSlider, volumeSlider, VerticalAlignment.TOP));

        // where history is kept, and what to do with unknown (old) blocks
        String[] persistOptions = {
                Text.translatable("gui.settings.core.persistence.hybrid").getString(),
                Text.translatable("gui.settings.core.persistence.memory").getString(),
                Text.translatable("gui.settings.core.persistence.disk").getString()
        };
        var persistCombo = BPDropdownBuilder.buildDropdown(persistOptions, state.historyPersistenceMode, idx -> {
            state.historyPersistenceMode = idx;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        FlowLayout persistGroup = group();
        persistGroup.child(label("gui.settings.core.persistence_mode.label", "gui.settings.core.persistence_mode.tip")).child(w(persistCombo));

        String[] policyOptions = {
                Text.translatable("gui.settings.core.unknown_policy.warn").getString(),
                Text.translatable("gui.settings.core.unknown_policy.strict").getString(),
                Text.translatable("gui.settings.core.unknown_policy.silent").getString()
        };
        var policyCombo = BPDropdownBuilder.buildDropdown(policyOptions, state.unknownMappingPolicy, idx -> {
            state.unknownMappingPolicy = idx;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        FlowLayout unknownGroup = group();
        unknownGroup.child(label("gui.settings.core.unknown_policy.label", "gui.settings.core.unknown_policy.tip")).child(w(policyCombo));

        var fallbackInput = Components.textBox(Sizing.fill(100), state.unknownMappingFallback != null ? state.unknownMappingFallback : "minecraft:air");
        fallbackInput.onChanged().subscribe(val -> {
            state.unknownMappingFallback = val.trim();
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        size(fallbackInput, Sizing.fill(100), Sizing.fixed(18));
        FlowLayout fallbackGroup = group();
        fallbackGroup.child(label("gui.settings.core.fallback_id.label", "gui.settings.core.fallback_id.tip")).child(w(fallbackInput));
        // where history is kept | fluids; unknown blocks | their fallback (each half used)
        bodyCore.child(pair(persistGroup, w(fluidCheck), VerticalAlignment.BOTTOM));
        bodyCore.child(pair(unknownGroup, fallbackGroup, VerticalAlignment.TOP));

        panel.child(accCore.getContainer());
        return panel;
    }

    private static io.wispforest.owo.ui.component.LabelComponent label(String key, String tipKey) {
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
}
