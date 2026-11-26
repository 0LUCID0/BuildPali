package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import net.minecraft.client.MinecraftClient;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildSliderRow;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorGuiScale;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ModernUiKit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UserFontManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * Category 1: 2D IDE 패널 + 3D 월드 커스텀 Hex/팔레트 색상 피커 패널
 */
public final class UiThemeSettingsPanel implements SettingsCategoryPanel {

    private final List<ButtonComponent> presetButtons = new ArrayList<>();

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);
        presetButtons.clear();

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: 2D IDE GUI 패널 테마 ──
        AccordionSection acc2D = new AccordionSection(Text.translatable("gui.settings.theme.sec.gui").getString(), true);
        FlowLayout body2D = acc2D.getBody();

        // 1-1. 테마 프리셋
        var themeLbl = Components.label(Text.translatable("gui.settings.theme.presets.label")).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        tooltip(themeLbl, Text.translatable("gui.settings.theme.presets.tip"));
        FlowLayout presetGroup = group();
        presetGroup.child(themeLbl);

        // the four presets in one row (the page is wide; two rows of two left it half empty)
        FlowLayout presetRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        presetRow.gap(4);
        presetRow.child(w(themeBtn(Text.translatable("gui.settings.theme.preset.dark").getString(), 0, state)));
        presetRow.child(w(themeBtn(Text.translatable("gui.settings.theme.preset.cyber").getString(), 1, state)));
        presetRow.child(w(themeBtn(Text.translatable("gui.settings.theme.preset.minimal").getString(), 2, state)));
        presetRow.child(w(themeBtn(Text.translatable("gui.settings.theme.preset.light").getString(), 3, state)));
        presetGroup.child(presetRow);
        body2D.child(presetGroup);

        // 1-2. 반투명 유리 슬라이더 (실제 panelGlassOpacity 바인딩)
        int initialOpacity = state.panelGlassOpacity > 0 ? state.panelGlassOpacity : 85;
        var opacitySlider = buildSliderRow(Text.translatable("gui.settings.theme.opacity.label").getString(), 10, 100, initialOpacity, Text.translatable("gui.settings.theme.opacity.unit").getString(), v -> {
            state.panelGlassOpacity = v;
            EditorStyle.setOpacity(v);
        });
        tooltip(opacitySlider, Text.translatable("gui.settings.theme.opacity.tip"));
        opacitySlider.padding(Insets.of(0));   // the shared slider row is inset 4 px; here it lines up with the rows above

        // 1-2a. the editor's own GUI scale (supports 0.25x fractional steps with TrueType font, or Auto)
        var guiScaleLbl = Components.label(Text.translatable("gui.settings.theme.gui_scale.label")).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        tooltip(guiScaleLbl, Text.translatable("gui.settings.theme.gui_scale.tip"));
        FlowLayout scaleGroup = group();
        scaleGroup.child(guiScaleLbl);

        FlowLayout scaleRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        scaleRow.gap(3);
        scaleRow.verticalAlignment(VerticalAlignment.CENTER);
        String autoTxt = Text.translatable("gui.settings.theme.gui_scale.auto").getString();
        var valueBtn = Components.button(Text.literal(formatScaleChip(state, autoTxt)), b -> {});
        var autoBtn = Components.button(Text.literal(autoTxt), b -> {
            state.editorGuiScale = 0.0;
            valueBtn.setMessage(Text.literal(formatScaleChip(state, autoTxt)));
            b.renderer(EditorStyle.chip(true));
            EditorConfigPersistenceManager.autoSaveSettings();
            EditorGuiScale.apply();
        });
        autoBtn.renderer(EditorStyle.chip(state.editorGuiScale <= 0.0));
        size(autoBtn, Sizing.fixed(40), Sizing.fixed(20));
        var decBtn = Components.button(Text.literal("-"), b -> {
            double base = state.editorGuiScale > 0.0 ? state.editorGuiScale : EditorStyle.guiScaleExact();
            state.editorGuiScale = EditorGuiScale.quantize(Math.max(EditorGuiScale.MIN_SCALE, base - EditorGuiScale.STEP));
            valueBtn.setMessage(Text.literal(formatScaleChip(state, autoTxt)));
            autoBtn.renderer(EditorStyle.chip(false));
            EditorConfigPersistenceManager.autoSaveSettings();
            EditorGuiScale.apply();
        });
        decBtn.renderer(EditorStyle.chip(false));
        size(decBtn, Sizing.fixed(20), Sizing.fixed(20));
        valueBtn.renderer(EditorStyle.chip(false));
        size(valueBtn, Sizing.expand(), Sizing.fixed(20));
        var incBtn = Components.button(Text.literal("+"), b -> {
            double base = state.editorGuiScale > 0.0 ? state.editorGuiScale : EditorStyle.guiScaleExact();
            state.editorGuiScale = EditorGuiScale.quantize(Math.min(EditorGuiScale.MAX_SCALE, base + EditorGuiScale.STEP));
            valueBtn.setMessage(Text.literal(formatScaleChip(state, autoTxt)));
            autoBtn.renderer(EditorStyle.chip(false));
            EditorConfigPersistenceManager.autoSaveSettings();
            EditorGuiScale.apply();
        });
        incBtn.renderer(EditorStyle.chip(false));
        size(incBtn, Sizing.fixed(20), Sizing.fixed(20));
        scaleRow.child(w(autoBtn));
        scaleRow.child(w(decBtn));
        scaleRow.child(w(valueBtn));
        scaleRow.child(w(incBtn));
        scaleGroup.child(scaleRow);
        body2D.child(pair(opacitySlider, scaleGroup, VerticalAlignment.TOP));

        var fontSwitch = (ModernUiKit.pillSwitchRow(
            Text.translatable("gui.settings.theme.modern_font.label").getString(),
            "settings.theme.modern_font",
            () -> state.editorModernFont,
            enabled -> {
                state.editorModernFont = enabled;
                EditorConfigPersistenceManager.autoSaveSettings();
                EditorGuiScale.apply();
            },
            Text.translatable("gui.settings.theme.modern_font.tip")));

        // 1-2b. User custom TTF/OTF font selector (config/buildpali/fonts/)
        var customFontLbl = Components.label(Text.translatable("gui.settings.theme.custom_font.label")).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        tooltip(customFontLbl, Text.translatable("gui.settings.theme.custom_font.tip"));
        FlowLayout fontGroup = group();
        fontGroup.child(customFontLbl);

        FlowLayout fontRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        fontRow.gap(3);
        fontRow.verticalAlignment(VerticalAlignment.CENTER);
        var fontCycleBtn = Components.button(
            Text.literal(customFontButtonLabel(state.editorCustomFont)),
            b -> {
                List<String> fonts = UserFontManager.listAvailableFonts();
                if (fonts.isEmpty()) {
                    state.editorCustomFont = "";
                    UserFontManager.invalidateCache();
                    state.showToast(Text.translatable("gui.settings.theme.custom_font.empty").getString(), false);
                } else {
                    int cur = state.editorCustomFont == null || state.editorCustomFont.isBlank()
                        ? -1 : fonts.indexOf(state.editorCustomFont);
                    String next = (cur + 1 >= fonts.size()) ? "" : fonts.get(cur + 1);
                    state.editorCustomFont = next;
                    UserFontManager.invalidateCache();
                    EditorConfigPersistenceManager.autoSaveSettings();
                    EditorGuiScale.apply();
                }
                b.setMessage(Text.literal(customFontButtonLabel(state.editorCustomFont)));
            });
        size(fontCycleBtn, Sizing.expand(), Sizing.fixed(20));
        // chip like the scale row's buttons (it was drawn with the vanilla stone texture)
        fontCycleBtn.renderer(EditorStyle.chip(false));
        UIButtonStyler.markCustomRenderer(fontCycleBtn);
        tooltip(fontCycleBtn, Text.translatable("gui.settings.theme.custom_font.cycle_tip"));
        fontRow.child(w(fontCycleBtn));
        fontRow.child(w(BPViewBuilder.squareIconBtn(
            GuiIconResources.REFRESH, 20, "settings.theme.custom_font.refresh",
            Text.translatable("gui.settings.theme.custom_font.refresh"),
            b -> {
                UserFontManager.invalidateCache();
                int count = UserFontManager.listAvailableFonts().size();
                if (state.editorCustomFont != null && !state.editorCustomFont.isBlank()
                    && UserFontManager.resolveFontFile(state.editorCustomFont) == null) {
                    state.editorCustomFont = "";
                }
                fontCycleBtn.setMessage(Text.literal(customFontButtonLabel(state.editorCustomFont)));
                EditorGuiScale.apply();
                state.showToast(GuiText.tr(
                    "gui.settings.theme.custom_font.refreshed", count).getString(), false);
            })));
        fontRow.child(w(BPViewBuilder.squareIconBtn(
            GuiIconResources.FOLDER, 20, "settings.theme.custom_font.open_folder",
            Text.translatable("gui.settings.theme.custom_font.open_folder"),
            b -> UserFontManager.openFontsFolder())));
        fontGroup.child(fontRow);
        body2D.child(pair(fontSwitch, fontGroup, VerticalAlignment.BOTTOM));


        // 1-3. 2D GUI 액센트 색상 커스텀 Hex 피커
        CustomColorPicker guiAccentPicker = new CustomColorPicker(Text.translatable("gui.settings.theme.accent.label").getString(), state.uiAccentColor, color -> {
            state.uiAccentColor = color;
            EditorStyle.setOverride(EditorStyle.Token.ACCENT, color);   // saves and repaints
        });
        tooltip(guiAccentPicker.getLayout(), Text.translatable("gui.settings.theme.accent.tip"));
        body2D.child(pair(guiAccentPicker.getLayout(), null, VerticalAlignment.CENTER));

        panel.child(acc2D.getContainer());

        // ── Style editor (Axiom's): every colour of the editor, shareable as one line ──
        AccordionSection accStyle = new AccordionSection(Text.translatable("gui.settings.style.header").getString(), false);
        FlowLayout styleBody = accStyle.getBody();
        revertTo = EditorStyle.export();
        var nameBox = Components.textBox(Sizing.fill(100), EditorStyle.name());
        nameBox.setMaxLength(40);
        nameBox.setPlaceholder(Text.translatable("gui.settings.style.name"));
        nameBox.onChanged().subscribe(v -> EditorStyle.setName(v));
        FlowLayout nameGroup = group();
        nameGroup.child(Components.label(Text.translatable("gui.settings.style.name")).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))));
        nameGroup.child(w(nameBox));
        styleBody.child(nameGroup);
        FlowLayout actions = BPViewBuilder.iconRow(4);
        actions.child(w(BPViewBuilder.squareIconBtn(
                GuiIconResources.REFRESH, 20, "settings.style.reset",
                Text.translatable("gui.settings.style.reset"),
                b -> {
                    EditorStyle.resetOverrides();
                    rebuildStyleRows();
                })));
        actions.child(w(BPViewBuilder.squareIconBtn(
                GuiIconResources.UNDO, 20, "settings.style.revert",
                Text.translatable("gui.settings.style.revert"),
                b -> {
                    EditorStyle.importStyle(revertTo);
                    rebuildStyleRows();
                })));
        actions.child(w(BPViewBuilder.squareIconBtn(
                GuiIconResources.EXPORT, 20, "settings.style.export",
                Text.translatable("gui.settings.style.export"),
                b -> {
                    MinecraftClient.getInstance().keyboard.setClipboard(EditorStyle.export());
                    EditorState.get().showToast(Text.translatable("gui.settings.style.copied").getString(), false);
                })));
        actions.child(w(BPViewBuilder.squareIconBtn(
                GuiIconResources.PASTE, 20, "settings.style.import",
                Text.translatable("gui.settings.style.import"),
                b -> {
                    String why = EditorStyle.importStyle(MinecraftClient.getInstance().keyboard.getClipboard());
                    EditorState.get().showToast(why == null
                        ? Text.translatable("gui.settings.style.imported").getString()
                        : Text.translatable("gui.settings.style.import_failed", why).getString(), why != null);
                    rebuildStyleRows();
                })));
        styleBody.child(actions);
        styleRows = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        styleRows.gap(2);
        styleBody.child(styleRows);
        rebuildStyleRows();
        panel.child(accStyle.getContainer());

        // ── 아코디언 섹션 2: 3D 월드 뷰포트 오버레이 테마 ──
        AccordionSection acc3D = new AccordionSection(Text.translatable("gui.settings.theme.sec.world").getString(), true);
        FlowLayout body3D = acc3D.getBody();

        // 2-1. 3D 선택 바운딩 박스 색상 피커
        CustomColorPicker boxColorPicker = new CustomColorPicker(Text.translatable("gui.settings.theme.selbox.label").getString(), state.selectionBoxColor, color -> {
            state.selectionBoxColor = color;
            EditorConfigPersistenceManager.autoSaveSettings();
        });
        tooltip(boxColorPicker.getLayout(), Text.translatable("gui.settings.theme.selbox.tip"));

        // 2-2. 3D 가상 청사진 홀로그램 색상 피커
        CustomColorPicker hologramColorPicker = new CustomColorPicker(Text.translatable("gui.settings.theme.holo.label").getString(), state.hologramColor, color -> {
            state.hologramColor = color;
            EditorConfigPersistenceManager.autoSaveSettings();
        });
        tooltip(hologramColorPicker.getLayout(), Text.translatable("gui.settings.theme.holo.tip"));
        body3D.child(pair(boxColorPicker.getLayout(), hologramColorPicker.getLayout(), VerticalAlignment.CENTER));
        // (the "Floor grid: visible" and "Pivot marker: glowing sphere" lines are gone: fixed text shaped like
        // settings, for a grid and a marker style nothing in the editor draws or lets you choose)

        panel.child(acc3D.getContainer());

        return panel;
    }

    /** Two settings side by side, each in half the width ({@code right} null: an empty right half, for alignment). */
    private static FlowLayout pair(Component left, Component right, VerticalAlignment align) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(12);
        row.verticalAlignment(align);
        row.child(half(left));
        row.child(half(right));
        return row;
    }

    private static FlowLayout half(Component c) {
        FlowLayout col = Containers.verticalFlow(Sizing.expand(50), Sizing.content());
        if (c != null) col.child(c);
        return col;
    }

    /** A label and the controls it names, kept close (2 px) so the page's 6 px gaps fall between groups. */
    private static FlowLayout group() {
        FlowLayout g = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        g.gap(2);
        return g;
    }

    private ButtonComponent themeBtn(String title, int index, EditorState state) {
        boolean active = state.selectedThemePreset == index;
        var btn = Components.button(Text.literal(title), b -> {
            MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            state.selectedThemePreset = index;
            refreshPresetHighlights(state);
            EditorStyle.setPreset(index);   // saves and repaints
            rebuildStyleRows();
        });
        size(btn, Sizing.expand(25), Sizing.fixed(18));   // four quarters of what the gaps leave (fill(25) would run over)
        btn.renderer(EditorStyle.chip(active));
        UIButtonStyler.markCustomRenderer(btn);
        tooltip(btn, Text.translatable("gui.settings.theme.preset.tip", title));
        presetButtons.add(btn);
        return btn;
    }

    /** The style editor's colour rows: one picker per token, rebuilt after a preset, reset or import. */
    private FlowLayout styleRows;
    /** What Revert goes back to: the style when this tab was opened. */
    private String revertTo = "";

    private void rebuildStyleRows() {
        if (styleRows == null) return;
        styleRows.clearChildren();
        // two colours per row: one per row left the right half of the page empty
        Component pendingLeft = null;
        for (EditorStyle.Token t : EditorStyle.Token.values()) {
            String label = Text.translatable("gui.settings.style.token." + t.key).getString()
                + (EditorStyle.isOverridden(t) ? " *" : "");
            int shown = EditorStyle.isOverridden(t) || t != EditorStyle.Token.WINDOW_BG ? EditorStyle.get(t) : EditorStyle.presetColor(t);
            if (t == EditorStyle.Token.WINDOW_BG) shown = EditorStyle.isOverridden(t) ? overriddenWindowBg() : EditorStyle.presetColor(t);
            CustomColorPicker picker = new CustomColorPicker(label, shown, c -> EditorStyle.setOverride(t, c));
            if (pendingLeft == null) {
                pendingLeft = picker.getLayout();
            } else {
                styleRows.child(pair(pendingLeft, picker.getLayout(), VerticalAlignment.CENTER));
                pendingLeft = null;
            }
        }
        if (pendingLeft != null) styleRows.child(pair(pendingLeft, null, VerticalAlignment.CENTER));
    }

    /** The window background as set (without the opacity the palette applies on top). */
    private static int overriddenWindowBg() {
        String line = EditorStyle.export();
        for (String part : line.split(";")) {
            if (part.startsWith("window_bg=")) {
                Integer c = EditorStyle.parseColor(part.substring("window_bg=".length()));
                if (c != null) return c;
            }
        }
        return EditorStyle.presetColor(EditorStyle.Token.WINDOW_BG);
    }

    private static String formatScaleChip(EditorState state, String autoTxt) {
        if (state.editorGuiScale <= 0.0) {
            return autoTxt + " (" + EditorGuiScale.formatScale(EditorStyle.guiScaleExact()) + ")";
        }
        return EditorGuiScale.formatScale(state.editorGuiScale);
    }

    private static String customFontButtonLabel(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return Text.translatable("gui.settings.theme.custom_font.default").getString();
        }
        return UserFontManager.displayLabel(fileName);
    }

    private void refreshPresetHighlights(EditorState state) {
        for (int i = 0; i < presetButtons.size(); i++) {
            boolean active = state.selectedThemePreset == i;
            presetButtons.get(i).renderer(EditorStyle.chip(active));
        }
    }
}
