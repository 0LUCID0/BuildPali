package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/** 1순위: 단축키 커스텀(주 키/보조 키 2슬롯) & 실시간 리바인딩 & 프리셋 전담 패널 */
public final class KeybindingsSettingsPanel implements SettingsCategoryPanel {

    private static String listeningKeyId = null;
    private static boolean showOnlyConflicts = false;
    private static final Map<String, ButtonComponent> KEY_BUTTONS = new HashMap<>();
    private static FlowLayout activeKeysContainer;
    private static BuildPaliOwoMainScreen activeMainScreen;
    private static ButtonComponent activeConflictBtn;

    private static int listeningSlot;
    private static Map<String, ButtonComponent> secondaryButtons;
    private static boolean showOnlyModified;
    private static String keySearchQuery;
    private static int activeKeyButtonWidth;
    private static KeybindingsPresetCard activePresetCard;
    private static TextBoxComponent keySearchBox;
    private static ButtonComponent clearSearchBtn;
    private static ButtonComponent activeModifiedBtn;

    public static void setShowOnlyConflicts(boolean value) {
        showOnlyConflicts = value;
        if (value) {
            showOnlyModified = false;
            keySearchQuery = "";
            if (keySearchBox != null) keySearchBox.setText("");
        }
        if (activeKeysContainer != null) updateFilterView();
    }

    public static boolean isShowOnlyConflicts() {
        return showOnlyConflicts;
    }

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        activeMainScreen = mainScreen;
        KEY_BUTTONS.clear();
        safeSecondaryButtons().clear();
        listeningKeyId = null;
        listeningSlot = 0;

        MinecraftClient mc = MinecraftClient.getInstance();
        int sw = (mc != null && mc.getWindow() != null) ? mc.getWindow().getScaledWidth() : 854;
        int detailW = Math.min(780, Math.max(380, (int) (sw * 0.80))) - 158;
        activeKeyButtonWidth = detailW >= 340 ? 94 : 68;
        activePresetCard = new KeybindingsPresetCard(
                KeybindingsSettingsPanel::cancelListening,
                () -> {
                    if (activeKeysContainer != null) updateFilterView();
                    else refreshAllButtons();
                },
                KeybindingsSettingsPanel::playClick);

        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.gap(5);
        panel.padding(Insets.of(2));
        panel.child(activePresetCard.build(detailW)).child(buildToolbar());

        activeKeysContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        activeKeysContainer.gap(1);
        panel.child(activeKeysContainer).child(buildVanillaControlsBanner(detailW));

        updateFilterView();
        return panel;
    }

    private FlowLayout buildToolbar() {
        FlowLayout bar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        bar.gap(4);
        bar.verticalAlignment(VerticalAlignment.CENTER);

        String q = safeQuery();
        String placeholder = Text.translatable("gui.settings.keys.search_placeholder").getString();
        keySearchBox = Components.textBox(Sizing.expand(), q);
        size(keySearchBox, Sizing.expand(), Sizing.fixed(18));
        keySearchBox.setMaxLength(32);
        keySearchBox.setSuggestion(q.isEmpty() ? placeholder : null);
        w(keySearchBox).mouseDown().subscribe((mx, my, btn) -> {
            cancelListening();
            return false;
        });
        keySearchBox.onChanged().subscribe(val -> {
            cancelListening();
            keySearchQuery = val == null ? "" : val;
            keySearchBox.setSuggestion(keySearchQuery.isEmpty() ? placeholder : null);
            if (clearSearchBtn != null) clearSearchBtn.active(!keySearchQuery.isEmpty());
            updateFilterView();
        });

        clearSearchBtn = Components.button(Text.empty(), b -> clearSearchAndFilters(false));
        size(clearSearchBtn, Sizing.fixed(18), Sizing.fixed(18));
        GuiIconResources.styleSquareIconButton(clearSearchBtn, GuiIconResources.CLOSE);
        clearSearchBtn.active(!q.isEmpty());
        tooltip(clearSearchBtn, Text.translatable("gui.settings.keys.search_clear_tooltip"));

        activeModifiedBtn = filterToggleBtn(66, "gui.settings.keys.filter.modified_tooltip", () -> {
            if (BuildPaliKeybindingManager.get().countModified() > 0) toggleFilter(true);
        });
        activeConflictBtn = filterToggleBtn(78, null, () -> {
            if (BuildPaliKeybindingManager.get().hasAnyConflict()) toggleFilter(false);
        });
        return bar.child(w(keySearchBox)).child(w(clearSearchBtn)).child(w(activeModifiedBtn)).child(w(activeConflictBtn));
    }

    private static void toggleFilter(boolean modifiedFilter) {
        cancelListening();
        if (modifiedFilter) {
            showOnlyModified = !showOnlyModified;
            if (showOnlyModified) showOnlyConflicts = false;
        } else {
            showOnlyConflicts = !showOnlyConflicts;
            if (showOnlyConflicts) showOnlyModified = false;
        }
        updateFilterView();
    }

    private static ButtonComponent filterToggleBtn(int width, String tipKey, Runnable onClick) {
        var btn = Components.button(Text.empty(), b -> onClick.run());
        size(btn, Sizing.fixed(width), Sizing.fixed(18));
        if (tipKey != null) tooltip(btn, Text.translatable(tipKey));
        return btn;
    }

    private FlowLayout buildVanillaControlsBanner(int detailW) {
        // the hint on its own line (content-sized up to the page width, so its wrapped height is what gets laid
        // out), the button under it
        FlowLayout banner = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        banner.gap(4);
        banner.surface(EditorStyle.modalInsetSurface()).padding(Insets.of(4, 4, 6, 6));
        // the keys these bindings are on now (changed in Minecraft's Controls), not their defaults
        var hintLbl = Components.label(Text.translatable("gui.settings.keys.vanilla_controls_hint",
                (Object[]) dev.buildpali.gui.fabric.GuiEventHandler.inGameKeyNames()));
        hintLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        // detailW less the banner and panel padding and the scrollbar
        hintLbl.maxWidth(Math.max(120, detailW - 30));
        hintLbl.sizing(Sizing.content(), Sizing.content());
        var openBtn = Components.button(Text.translatable("gui.settings.keys.open_vanilla_controls"), b -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.options != null) {
                playClick(1.0f);
                mc.setScreen(new KeybindsScreen(mc.currentScreen, mc.options));
            }
        });
        size(openBtn, Sizing.fixed(78), Sizing.fixed(18));
        styleButton(openBtn, EditorStyle.styledButtonText(openBtn.getMessage(), false), EditorStyle.button());
        tooltip(openBtn, Text.translatable("gui.settings.keys.open_vanilla_controls_tip"));
        FlowLayout buttonRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        buttonRow.horizontalAlignment(HorizontalAlignment.RIGHT);
        buttonRow.child(w(openBtn));
        return banner.child(w(hintLbl)).child(buttonRow);
    }

    public static void updateFilterView() {
        if (activeKeysContainer == null) return;
        var mgr = BuildPaliKeybindingManager.get();
        long conflictCount = mgr.getKeybindings().values().stream().filter(mgr::hasConflict).count();
        long modifiedCount = mgr.countModified();
        if (conflictCount == 0) showOnlyConflicts = false;
        if (modifiedCount == 0) showOnlyModified = false;
        if (clearSearchBtn != null) clearSearchBtn.active(!safeQuery().isEmpty());

        updateFilterPills(conflictCount, modifiedCount);
        if (activePresetCard != null) activePresetCard.refresh();
        activeKeysContainer.clearChildren();
        KEY_BUTTONS.clear();
        safeSecondaryButtons().clear();

        String query = safeQuery().trim().toLowerCase(Locale.ROOT);
        boolean anyAdded = false;
        boolean firstScope = true;
        for (BuildPaliKeybindingManager.KeyScope scope : BuildPaliKeybindingManager.KeyScope.values()) {
            List<BuildPaliKeybindingManager.KeyEntry> entries = mgr.getEntriesByScope(scope).stream()
                    .filter(e -> !showOnlyConflicts || mgr.hasConflict(e))
                    .filter(e -> !showOnlyModified || mgr.isModified(e))
                    .filter(e -> matchesSearch(e, query))
                    .toList();
            if (!entries.isEmpty()) {
                anyAdded = true;
                activeKeysContainer.child(scopeHeader(scope, entries.size(), firstScope));
                firstScope = false;
                for (int i = 0; i < entries.size(); i++) {
                    activeKeysContainer.child(keyRow(entries.get(i), i));
                }
            }
        }
        if (!anyAdded) activeKeysContainer.child(buildEmptyState(conflictCount));
        refreshAllButtons();
        UIButtonStyler.apply(activeKeysContainer);
    }

    private static void updateFilterPills(long conflictCount, long modifiedCount) {
        if (activeModifiedBtn != null) {
            Text modText = Text.translatable("gui.settings.keys.filter.modified_badge", String.valueOf(modifiedCount));
            activeModifiedBtn.active(modifiedCount > 0);
            Text styledMod = modifiedCount == 0
                    ? Text.literal(modText.getString()).styled(s -> s.withColor(EditorStyle.get(Token.TEXT_MUTED)))
                    : EditorStyle.styledButtonText(modText, showOnlyModified);
            styleButton(activeModifiedBtn, styledMod, modifiedCount == 0 ? EditorStyle.button() : EditorStyle.chip(showOnlyModified));
        }
        if (activeConflictBtn != null) {
            boolean hasConflicts = conflictCount > 0;
            activeConflictBtn.active(hasConflicts);
            if (hasConflicts) {
                Text conflictMsg = Text.translatable("gui.settings.keys.filter.conflicts_badge", String.valueOf(conflictCount));
                Text styled = showOnlyConflicts
                        ? EditorStyle.styledTextOn(conflictMsg, Semantic.DANGER_PRESSED)
                        : Text.literal(conflictMsg.getString()).styled(s -> s.withColor(EditorStyle.semanticDangerText()));
                styleButton(activeConflictBtn, styled, showOnlyConflicts ? EditorStyle.dangerButton() : EditorStyle.button());
                tooltip(activeConflictBtn, Text.translatable("gui.settings.keys.filter.conflicts_tooltip"));
            } else {
                Text okMsg = Text.translatable("gui.settings.keys.filter.no_conflicts");
                styleButton(activeConflictBtn,
                        Text.literal(okMsg.getString()).styled(s -> s.withColor(EditorStyle.semanticSuccessText())),
                        EditorStyle.button());
                tooltip(activeConflictBtn, Text.translatable("gui.settings.keys.filter.no_conflicts_tooltip"));
            }
        }
    }

    private static boolean matchesSearch(BuildPaliKeybindingManager.KeyEntry entry, String query) {
        return query == null || query.isEmpty()
                || entry.getName().toLowerCase(Locale.ROOT).contains(query)
                || entry.id.toLowerCase(Locale.ROOT).contains(query)
                || entry.getKeyDisplay().toLowerCase(Locale.ROOT).contains(query)
                || entry.getCompactDisplay().toLowerCase(Locale.ROOT).contains(query)
                || entry.scope.getDisplay().toLowerCase(Locale.ROOT).contains(query);
    }

    private static FlowLayout buildEmptyState(long conflictCount) {
        FlowLayout emptyBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        emptyBox.gap(5);
        emptyBox.padding(Insets.of(10, 10, 6, 6))
                .horizontalAlignment(HorizontalAlignment.CENTER)
                .verticalAlignment(VerticalAlignment.CENTER);
        if (showOnlyConflicts && conflictCount == 0) {
            var emptyLbl = Components.label(Text.translatable("gui.settings.keys.filter.all_resolved"));
            emptyLbl.color(Color.ofArgb(EditorStyle.semanticSuccessText()));
            return emptyBox.child(w(emptyLbl));
        }
        var emptyLbl = Components.label(Text.translatable("gui.settings.keys.empty_search"));
        emptyLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        var resetFilterBtn = Components.button(Text.translatable("gui.settings.keys.filter.reset"), b -> clearSearchAndFilters(true));
        size(resetFilterBtn, Sizing.fixed(96), Sizing.fixed(18));
        styleButton(resetFilterBtn, EditorStyle.styledButtonText(resetFilterBtn.getMessage(), false), EditorStyle.button());
        return emptyBox.child(w(emptyLbl)).child(w(resetFilterBtn));
    }

    private static FlowLayout scopeHeader(BuildPaliKeybindingManager.KeyScope scope, int count, boolean isFirst) {
        int slotW = slotWidth();
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        if (!isFirst) row.margins(Insets.of(4, 0, 0, 0));
        row.gap(4);
        row.padding(Insets.of(0, 0, 6, 4)).verticalAlignment(VerticalAlignment.CENTER);
        row.surface((ctx, c) -> {
            ctx.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), EditorStyle.get(Token.PANEL_HEADER_BG));
            ctx.fill(c.x(), c.y() + c.height() - 1, c.x() + c.width(), c.y() + c.height(), EditorStyle.get(Token.SEPARATOR));
        });

        var lbl = Components.label(Text.translatable("gui.settings.keys.scope_header", scope.getDisplayText()).copy()
                .append(Text.literal(" (" + count + ")")));
        lbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        lbl.sizing(Sizing.expand(), Sizing.content());

        var col1 = Components.label(Text.translatable("gui.settings.keys.col.primary"));
        col1.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        col1.horizontalTextAlignment(HorizontalAlignment.CENTER);
        size(col1, Sizing.fixed(slotW), Sizing.content());

        var col2 = Components.label(Text.translatable("gui.settings.keys.col.secondary"));
        col2.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        col2.horizontalTextAlignment(HorizontalAlignment.CENTER);
        size(col2, Sizing.fixed(slotW), Sizing.content());

        return row.child(w(lbl)).child(w(col1)).child(w(col2)).child(Containers.horizontalFlow(Sizing.fixed(18), Sizing.fixed(1)));
    }

    private static FlowLayout keyRow(BuildPaliKeybindingManager.KeyEntry entry, int rowIndex) {
        var mgr = BuildPaliKeybindingManager.get();
        boolean conflict = mgr.hasConflict(entry);
        boolean modified = mgr.isModified(entry);
        boolean zebra = (rowIndex % 2) == 1;

        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(4);
        row.padding(Insets.of(2, 2, 6, 4)).verticalAlignment(VerticalAlignment.CENTER);
        row.surface((ctx, c) -> drawRowSurface(ctx, c.x(), c.y(), c.width(), c.height(), conflict, modified, zebra));

        Text nameText = conflict
                ? entry.getNameText().copy().append(Text.translatable("gui.settings.keys.conflict_tag"))
                : entry.getNameText();
        var lbl = Components.label(nameText);
        lbl.color(Color.ofArgb(conflict ? EditorStyle.semanticDangerText() : EditorStyle.get(Token.TEXT)));
        lbl.sizing(Sizing.expand(), Sizing.content());
        row.child(w(lbl));
        row.child(w(createSlotButton(mgr, entry, 0)));
        row.child(w(createSlotButton(mgr, entry, 1)));

        if (modified) {
            var resetBtn = Components.button(Text.empty(), b -> {
                playClick(1.05f);
                listeningKeyId = null;
                mgr.resetEntry(entry.id);
                updateFilterView();
            });
            size(resetBtn, Sizing.fixed(18), Sizing.fixed(18));
            GuiIconResources.styleSquareIconButton(resetBtn, GuiIconResources.REFRESH);
            tooltip(resetBtn, Text.translatable("gui.settings.keys.reset_entry_tooltip",
                    formatSnapshot(BuildPaliKeybindingManager.getDefaultBinding(entry.id))));
            row.child(w(resetBtn));
        } else {
            row.child(Containers.horizontalFlow(Sizing.fixed(18), Sizing.fixed(18)));
        }
        return row;
    }

    private static ButtonComponent createSlotButton(BuildPaliKeybindingManager mgr, BuildPaliKeybindingManager.KeyEntry entry, int slot) {
        boolean isListening = entry.id.equals(listeningKeyId) && listeningSlot == slot;
        boolean conflict = mgr.hasConflictForSlot(entry, slot);
        var btn = Components.button(displayTextFor(entry, slot, isListening), b -> onKeyButtonPress(entry.id, slot));
        w(btn).mouseDown().subscribe((mx, my, mouseBtn) -> {
            if (mouseBtn != 1) return false;
            if (!entry.id.equals(listeningKeyId) && entry.chordForSlot(slot) == null) return false;
            playClick(0.85f);
            listeningKeyId = null;
            mgr.unbindSlot(entry.id, slot);
            updateFilterView();
            return true;
        });
        size(btn, Sizing.fixed(slotWidth()), Sizing.fixed(18));
        applySlotButtonStyle(btn, entry, slot, isListening, conflict);
        tooltip(btn, buildKeyButtonTooltip(mgr, entry, slot, isListening, conflict));
        (slot == 1 ? safeSecondaryButtons() : KEY_BUTTONS).put(entry.id, btn);
        return btn;
    }

    private static void drawRowSurface(net.minecraft.client.gui.DrawContext ctx, int x, int y, int w, int h,
                                       boolean conflict, boolean modified, boolean zebra) {
        if (conflict) {
            ctx.fill(x, y, x + w, y + h, EditorStyle.blend(EditorStyle.get(Token.POPUP_BG), Semantic.DANGER_PRESSED, 0.22f));
            ctx.fill(x, y, x + 2, y + h, Semantic.DANGER);
        } else {
            if (zebra) ctx.fill(x, y, x + w, y + h, EditorStyle.tone(Token.POPUP_BG, Token.PANEL_HEADER_BG, 0.55f));
            if (modified) ctx.fill(x, y + 1, x + 2, y + h - 1, EditorStyle.get(Token.ACCENT));
        }
    }

    private static void onKeyButtonPress(String id, int slot) {
        if (id.equals(listeningKeyId) && listeningSlot == slot) {
            playClick(0.95f);
            listeningKeyId = null;
            updateKeyButtonState(id, slot, false);
            return;
        }
        if (keySearchBox != null) keySearchBox.setFocused(false);
        playClick(1.0f);
        startListening(id, slot);
    }

    private static void clearSearchAndFilters(boolean resetToggles) {
        if (resetToggles) {
            showOnlyConflicts = false;
            showOnlyModified = false;
        }
        keySearchQuery = "";
        if (keySearchBox != null) keySearchBox.setText("");
        updateFilterView();
    }

    private static String safeQuery() {
        return keySearchQuery == null ? "" : keySearchQuery;
    }

    private static int slotWidth() {
        return activeKeyButtonWidth > 0 ? activeKeyButtonWidth : 94;
    }

    private static Map<String, ButtonComponent> safeSecondaryButtons() {
        if (secondaryButtons == null) secondaryButtons = new HashMap<>();
        return secondaryButtons;
    }

    private static Text displayTextFor(BuildPaliKeybindingManager.KeyEntry entry, int slot, boolean listening) {
        if (listening) return Text.translatable("gui.settings.keys.press_key");
        var chord = entry != null ? entry.chordForSlot(slot) : null;
        if (chord == null || !chord.isBound()) {
            return slot == 1 ? Text.literal("+") : Text.translatable("gui.settings.keys.unbound");
        }
        return Text.literal(chord.getDisplay());
    }

    private static Text buildKeyButtonTooltip(BuildPaliKeybindingManager mgr, BuildPaliKeybindingManager.KeyEntry entry,
                                              int slot, boolean isListening, boolean conflict) {
        if (isListening) return Text.translatable("gui.settings.keys.press_key_tooltip");
        boolean unbound = entry == null || entry.chordForSlot(slot) == null;
        String key = (slot == 1 && unbound) ? "gui.settings.keys.secondary_tooltip" : "gui.settings.keys.rebind_tooltip";
        var tip = Text.translatable(key).copy();
        if (!conflict) return tip;
        List<BuildPaliKeybindingManager.KeyEntry> others = mgr.getConflictingEntriesForSlot(entry, slot);
        if (others.isEmpty()) return tip.append(Text.translatable("gui.settings.keys.conflict_suffix"));
        String names = others.stream().map(BuildPaliKeybindingManager.KeyEntry::getName).reduce((a, b) -> a + ", " + b).orElse("");
        return tip.append(Text.literal("\n")).append(Text.translatable("gui.settings.keys.conflict_with", names));
    }

    private static String formatSnapshot(BuildPaliKeybindingManager.KeySnapshot snap) {
        if (snap == null || !snap.hasAnyBinding()) {
            return Text.translatable("gui.settings.keys.unbound").getString();
        }
        return snap.getDisplay();
    }

    private static void applySlotButtonStyle(ButtonComponent btn, BuildPaliKeybindingManager.KeyEntry entry,
                                             int slot, boolean listening, boolean conflict) {
        Text text = displayTextFor(entry, slot, listening);
        boolean unbound = !listening && (entry == null || entry.chordForSlot(slot) == null);
        if (listening) styleButton(btn, EditorStyle.styledButtonText(text, true), EditorStyle.chip(true));
        else if (conflict) styleButton(btn, EditorStyle.styledTextOn(text, Semantic.DANGER_PRESSED), EditorStyle.dangerButton());
        else if (unbound) styleButton(btn, Text.literal(text.getString()).styled(s -> s.withColor(EditorStyle.get(Token.TEXT_MUTED))), EditorStyle.button());
        else styleButton(btn, EditorStyle.styledButtonText(text, false), EditorStyle.button());
    }

    private static void styleButton(ButtonComponent btn, Text message, ButtonComponent.Renderer renderer) {
        btn.setMessage(message);
        btn.renderer(renderer);
        btn.textShadow(false);
        UIButtonStyler.markCustomRenderer(btn);
    }

    private static void cancelListening() {
        if (listeningKeyId != null) {
            String prev = listeningKeyId;
            int prevSlot = listeningSlot;
            listeningKeyId = null;
            updateKeyButtonState(prev, prevSlot, false);
        }
    }

    private static void playClick(float pitch) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, pitch));
        }
    }

    /** 리바인드 리스닝 중인지 여부. */
    public static boolean isListening() {
        return listeningKeyId != null;
    }

    private static void updateKeyButtonState(String id, int slot, boolean listening) {
        ButtonComponent b = (slot == 1 ? safeSecondaryButtons() : KEY_BUTTONS).get(id);
        var mgr = BuildPaliKeybindingManager.get();
        var entry = mgr.getEntry(id);
        if (b != null && entry != null) {
            boolean conflict = !listening && mgr.hasConflictForSlot(entry, slot);
            applySlotButtonStyle(b, entry, slot, listening, conflict);
            tooltip(b, buildKeyButtonTooltip(mgr, entry, slot, listening, conflict));
        }
    }

    private static void refreshAllButtons() {
        for (String id : KEY_BUTTONS.keySet()) {
            if (!id.equals(listeningKeyId) || listeningSlot != 0) updateKeyButtonState(id, 0, false);
            if (!id.equals(listeningKeyId) || listeningSlot != 1) updateKeyButtonState(id, 1, false);
        }
    }

    private static void startListening(String id, int slot) {
        if (listeningKeyId != null && (!listeningKeyId.equals(id) || listeningSlot != slot)) {
            updateKeyButtonState(listeningKeyId, listeningSlot, false);
        }
        listeningKeyId = id;
        listeningSlot = slot;
        updateKeyButtonState(id, slot, true);
    }

    /** 리스닝 중 눌린 키를 캡처해 리바인드한다(스크롤 리셋 없이 버튼만 갱신). */
    public static boolean handleRebindKey(int keyCode, int modifiers) {
        if (listeningKeyId == null) return false;
        String id = listeningKeyId;
        int slot = listeningSlot;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            listeningKeyId = null;
            updateKeyButtonState(id, slot, false);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT_SHIFT || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT
                || keyCode == GLFW.GLFW_KEY_LEFT_CONTROL || keyCode == GLFW.GLFW_KEY_RIGHT_CONTROL
                || keyCode == GLFW.GLFW_KEY_LEFT_ALT || keyCode == GLFW.GLFW_KEY_RIGHT_ALT) {
            return true;
        }
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        boolean alt = (modifiers & GLFW.GLFW_MOD_ALT) != 0;
        BuildPaliKeybindingManager.get().rebindSlot(id, slot, ctrl, shift, alt, keyCode);
        listeningKeyId = null;
        if (activeKeysContainer != null) updateFilterView();
        else refreshAllButtons();
        return true;
    }
}
