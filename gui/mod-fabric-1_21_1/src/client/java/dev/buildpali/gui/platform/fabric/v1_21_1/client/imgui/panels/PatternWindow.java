package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiMinecraftOverlay;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockStateText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImBoolean;
import imgui.type.ImFloat;
import imgui.type.ImInt;
import imgui.type.ImString;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.note;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.pill;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.sameLineIfFits;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.textTab;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * The window that chooses the current material: one block and its states, or a mix of several.
 * <p>Parts: one block or a mix, and going from one to the other · one block with its states · a mix's kind, shares and
 * order · special materials, slots and named presets · what a click in the block list does
 */
public final class PatternWindow {

    private static final String ENTRY_PAYLOAD = "BP_PATTERN_ENTRY";
    /** Materials that are not a block: what is there already, what is held, the copied blocks. */
    private static final String[][] SPECIALS = {
        {"existing()", "gui.pattern.special.keep"},
        {"hand()", "gui.pattern.special.hand"},
        {"hotbar()", "gui.pattern.special.hotbar"},
        {"biomesurface()", "gui.pattern.special.biome"},
        {"clipboard()", "gui.pattern.special.clipboard"},
        {"darken()", "gui.pattern.special.darken"},
        {"lighten()", "gui.pattern.special.lighten"}
    };

    private final BlockPatternModel model = new BlockPatternModel();
    private final BlockCatalogGrid blocks = new BlockCatalogGrid();
    private final ImString presetName = new ImString("", 48);
    private String shown;
    /** Several blocks are being mixed; otherwise a click in the list replaces the one block. */
    private boolean mixing;
    /** The mix that was left for one of its blocks, and that block: going back finds it again. */
    private String mixLeft, mixLeftBlock;
    private boolean replacing;
    private int selected;
    private float footerHeight = 90f;

    public ImString search() {
        return blocks.search;
    }

    public boolean mixing() {
        sync();
        return mixing;
    }

    private void commit() {
        shown = model.toPatternString();
        CurrentMaterial.set(shown);
    }

    /** Takes over a material set elsewhere; more than one plain block opens as a mix. */
    private void sync() {
        String now = CurrentMaterial.get();
        if (now.equals(shown)) return;
        model.loadFromPatternString(now);
        shown = now;
        mixing = model.getEntries().size() > 1 || model.getPatternType() != BlockPatternModel.PatternType.RANDOM;
        selected = Math.max(0, Math.min(selected, model.getEntries().size() - 1));
    }

    public void apply() {
        sync();
        commit();
    }

    public void toggleUnits() {
        sync();
        if (BlockPatternModel.integerMode) model.toPercentMode();
        else model.toIntegerMode();
        commit();
    }

    public boolean setShare(String text) {
        try {
            double share = Double.parseDouble(text);
            if (!Double.isFinite(share)) return false;
            sync();
            model.setShare(selected, share);
            commit();
            return true;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    /** To a mix, or to the selected block of it alone; a mix left for one of its blocks comes back whole. */
    public void setMixing(boolean on) {
        sync();
        if (on == mixing) return;
        String block = model.getEntries().get(selected).getBlockId();
        if (on) {
            if (block.equals(mixLeftBlock)) model.loadFromPatternString(mixLeft);
        } else {
            mixLeft = model.toPatternString();
            mixLeftBlock = block;
            model.loadFromPatternString(block);
        }
        mixing = on;
        selected = 0;
        commit();
    }

    /** A block or special material was clicked. */
    private void pick(String material, boolean more) {
        if (!mixing && !more) {
            model.loadFromPatternString(material);
            selected = 0;
        } else if (mixing && replacing && !more) {
            model.replaceEntry(selected, material);
        } else {
            int there = mixing || holds(material) ? indexOf(material) : -1;
            mixing = true;
            // in a mix by shares a second row of the same block says nothing; in a gradient or a row it does
            if (there >= 0 && model.isWeightedType()) {
                selected = there;
            } else {
                model.mixIn(material);
                selected = model.getEntries().size() - 1;
            }
        }
        commit();
    }

    private int indexOf(String material) {
        List<BlockPatternModel.PatternEntry> entries = model.getEntries();
        for (int i = 0; i < entries.size(); i++) if (entries.get(i).getBlockId().equals(material)) return i;
        return -1;
    }

    private boolean holds(String material) {
        for (BlockPatternModel.PatternEntry e : model.getEntries()) {
            if (e.getBlockId().equals(material) || BlockStateText.isBlock(e.getBlockId()) && BlockStateText.id(e.getBlockId()).equals(material)) return true;
        }
        return false;
    }

    public void draw(Set<String> visibleControlIds, Predicate<String> invokeAction) {
        sync();
        visibleControlIds.add("pattern.bar");
        visibleControlIds.add("catalog.search");
        float width = Math.max(120f, ImGui.getContentRegionAvail().x);
        String typed = ImGuiPatternBar.drawEditable("##pat_edit_bar", CurrentMaterial.get(), Math.max(40f, width - (mixing ? 3 : 1) * 22f - 2f), 20f);
        if (typed != null) {
            CurrentMaterial.set(typed);
            sync();
        }
        if (mixing) {
            ImGui.sameLine(0, 4f);
            if (ImGuiWidgets.iconTile("##pat_eq", GuiIconResources.icon16("equalize"), 20f, tr("gui.pattern.equalize_tip"), null, false)) {
                model.equalize();
                commit();
            }
            ImGui.sameLine(0, 2f);
            if (ImGuiWidgets.iconTile("##pat_int", GuiIconResources.icon16("format_code"), 20f,
                tr(BlockPatternModel.integerMode ? "gui.pattern.mode_int" : "gui.pattern.mode_pct"), null, BlockPatternModel.integerMode)) {
                invokeAction.test("pattern.mode_int");
            }
        }
        ImGui.sameLine(0, mixing ? 2f : 4f);
        if (ImGuiWidgets.iconTile("##pat_rst", GuiIconResources.REFRESH, 20f, tr("gui.common.reset"), tr("gui.pattern.tip.reset"), false)) {
            model.clear();
            mixing = false;
            selected = 0;
            commit();
        }

        float bodyH = Math.max(140f, ImGui.getContentRegionAvail().y);
        boolean split = width >= 360f;
        float leftW = split ? Math.max(156f, Math.min(245f, width * 0.44f)) : width;
        float leftH = split ? bodyH : Math.min(190f, bodyH * 0.48f);
        if (ImGui.beginChild("##pat_left_pane", leftW, leftH, true)) {
            if (textTab(tr("gui.pattern.one") + "##pat_one", !mixing, false, null)) setMixing(false);
            if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(tr("gui.pattern.one"), tr("gui.pattern.one.tip"));
            ImGui.sameLine(0, 4f);
            if (textTab(tr("gui.pattern.mix") + "##pat_mix", mixing, false, null)) setMixing(true);
            if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(tr("gui.pattern.mix"), tr("gui.pattern.mix.tip"));
            ImGui.separator();
            if (ImGui.beginChild("##pat_main", 0f, Math.max(48f, ImGui.getContentRegionAvail().y - footerHeight), false)) {
                if (mixing) drawMix();
                else drawOne();
            }
            ImGuiFit.endChild();
            float top = ImGui.getCursorPosY();
            ImGui.separator();
            drawFooter();
            footerHeight = ImGui.getCursorPosY() - top + ImGui.getStyle().getItemSpacingY();
        }
        ImGuiFit.endChild();

        if (split) ImGui.sameLine(0, 4f);
        float rightW = split ? Math.max(160f, ImGui.getContentRegionAvail().x) : width;
        float rightH = split ? bodyH : Math.max(110f, ImGui.getContentRegionAvail().y);
        if (ImGui.beginChild("##pat_right_pane", rightW, rightH, true)) {
            blocks.draw(false, new BlockCatalogGrid.Host() {
                @Override
                public boolean chosen(String block) {
                    return holds(block);
                }

                @Override
                public void pick(String block, boolean more) {
                    PatternWindow.this.pick(block, more);
                }

                @Override
                public String hint() {
                    return tr(!mixing ? "gui.pattern.catalog.hint_one" : replacing ? "gui.pattern.catalog.hint_replace" : "gui.pattern.catalog.hint_add");
                }
            });
        }
        ImGuiFit.endChild();
    }

    /** The one block, large, and its states. */
    private void drawOne() {
        String block = model.getEntries().get(0).getBlockId();
        ImVec2 at = ImGui.getCursorScreenPos();
        ImGui.dummy(32f, 32f);
        icon(block, at.x, at.y, 32f);
        ImGui.sameLine(0, 8f);
        ImGui.beginGroup();
        ImGuiWidgets.paragraph(txt(name(BlockStateText.isBlock(block) ? BlockStateText.id(block) : block)));
        note(txt(BlockStateText.isBlock(block) ? BlockStateText.id(block) : block));
        ImGui.endGroup();
        if (BlockStateRows.hasStates(block)) {
            ImGui.separator();
            drawStates(0);
        }
    }

    /** What a material is called here: a special one as its button is, a block in the player's language. */
    private static String name(String material) {
        for (String[] s : SPECIALS) if (s[0].equals(material)) return tr(s[1]);
        return BlockStateRows.nameOf(material);
    }

    /** The block's icon, or a plain cube for a material that is no block. */
    private static void icon(String material, float x, float y, float size) {
        if (BlockStateRows.blockOf(material) != null) ImGuiMinecraftOverlay.submitBlock(material, x, y, size);
        else ImGuiWidgets.drawIcon(ImGui.getWindowDrawList(), GuiIconResources.CUBE, x, y, size, size, EditorStyle.get(EditorStyle.Token.TEXT_MUTED));
    }

    private void drawStates(int index) {
        String next = BlockStateRows.draw(model.getEntries().get(index).getBlockId());
        if (next == null) return;
        model.replaceEntry(index, next);
        commit();
    }

    /** The kind of mix, its numbers, its blocks, and the states of the selected one. */
    private void drawMix() {
        BlockPatternModel.PatternType[] types = BlockPatternModel.PatternType.values();
        for (int i = 0; i < types.length; i++) {
            String label = tr(types[i].labelKey);
            if (i > 0) sameLineIfFits(ImGui.calcTextSize(label).x + 12f, 2f);
            if (pill(label, "##pt_" + types[i].name(), model.getPatternType() == types[i])) {
                model.setPatternType(types[i]);
                commit();
            }
        }
        drawTypeControls(Math.max(110f, ImGui.getContentRegionAvail().x));
        ImGui.separator();
        note(tr("gui.pattern.catalog_click"));
        ImGui.sameLine(0, 4f);
        if (pill(tr("gui.pattern.catalog.add"), "##click_add", !replacing)) replacing = false;
        sameLineIfFits(ImGui.calcTextSize(tr("gui.pattern.catalog.replace")).x + 12f, 2f);
        if (pill(tr("gui.pattern.catalog.replace"), "##click_replace", replacing)) replacing = true;
        drawEntries();
        selected = Math.max(0, Math.min(selected, model.getEntries().size() - 1));
        String block = model.getEntries().get(selected).getBlockId();
        if (BlockStateRows.hasStates(block)) {
            ImGui.separator();
            note(txt(tr("gui.pattern.state.title", BlockStateRows.nameOf(BlockStateText.id(block)))));
            drawStates(selected);
        }
    }

    private void drawTypeControls(float paneW) {
        BlockPatternModel.PatternType pt = model.getPatternType();
        if (pt == BlockPatternModel.PatternType.RANDOM) return;

        switch (pt) {
            case GRADIENT -> {
                String[][] axes = {
                    {"y", "gui.pattern.axis.y"},
                    {"-y", "gui.pattern.axis.neg_y"},
                    {"x", "gui.pattern.axis.x"},
                    {"z", "gui.pattern.axis.z"},
                    {"radial", "gui.pattern.axis.radial"}
                };
                for (int i = 0; i < axes.length; i++) {
                    String lbl = tr(axes[i][1]);
                    if (i > 0) sameLineIfFits(ImGui.calcTextSize(lbl).x + 10f, 2f);
                    if (pill(lbl, "##ax_" + i, axes[i][0].equals(model.getGradientAxis()))) {
                        model.setGradientAxis(axes[i][0]);
                        commit();
                    }
                }
                ImBoolean dith = new ImBoolean(model.isGradientDither());
                if (ImGuiWidgets.checkbox(tr("gui.pattern.param.dither") + "##gd_dith", dith)) {
                    model.setGradientDither(dith.get());
                    commit();
                }
                ImGui.sameLine(0, 8f);
                ImBoolean sm = new ImBoolean(model.isGradientSmooth());
                if (ImGuiWidgets.checkbox(tr("gui.pattern.param.smooth") + "##gd_sm", sm)) {
                    model.setGradientSmooth(sm.get());
                    commit();
                }
            }
            case PERLIN, SIMPLEX, RIDGED, VORONOI -> {
                ImGui.alignTextToFramePadding();
                note(tr("gui.pattern.param.scale"));
                ImGui.sameLine(0, 4f);
                ImFloat sc = new ImFloat((float) model.getNoiseScale());
                ImGui.setNextItemWidth(Math.max(60f, Math.min(110f, paneW - 60f)));
                if (ImGui.dragFloat("##pat_nscale", sc.getData(), 0.5f, 1.0f, 64.0f, "%.1f")) {
                    model.setNoiseScale(sc.get());
                    commit();
                }
                ImString ns = new ImString(model.getNoiseSeed(), 24);
                if (ImGuiNumberInputs.seedPicker("pat_nseed", tr("gui.seed.label"), ns,
                    tr("gui.seed.auto_hint"), tr("gui.seed.reroll_tip"), tr("gui.seed.clear_tip"))) {
                    model.setNoiseSeed(ns.get());
                    commit();
                }
            }
            case LINEAR -> {
                String[] dims = {"1D", "2D", "3D"};
                for (int d = 1; d <= 3; d++) {
                    if (d > 1) ImGui.sameLine(0, 2f);
                    if (pill(dims[d - 1], "##ld_" + d, model.getLinearDims() == d)) {
                        model.setLinearDims(d);
                        commit();
                    }
                }
                if (model.getLinearDims() > 1) {
                    ImGui.sameLine(0, 8f);
                    ImInt lsc = new ImInt(model.getLinearScale());
                    ImGui.setNextItemWidth(Math.max(46f, paneW - 110f));
                    if (ImGui.dragInt("##pat_lscale", lsc.getData(), 0.15f, 1, 16, "%d")) {
                        model.setLinearScale(lsc.get());
                        commit();
                    }
                }
            }
            case SCATTER -> {
                ImGui.alignTextToFramePadding();
                note(tr("gui.pattern.param.density"));
                ImGui.sameLine(0, 4f);
                ImFloat dn = new ImFloat((float) model.getScatterDensity());
                ImGui.setNextItemWidth(Math.max(60f, Math.min(110f, paneW - 64f)));
                if (ImGui.dragFloat("##pat_sdens", dn.getData(), 0.02f, 0.05f, 1.0f, "%.2f")) {
                    model.setScatterDensity(dn.get());
                    commit();
                }
            }
            case SURFACE -> {
                ImGui.alignTextToFramePadding();
                note(tr("gui.pattern.param.depth"));
                ImGui.sameLine(0, 4f);
                ImInt dp = new ImInt(model.getSurfaceDepth());
                ImGui.setNextItemWidth(Math.max(54f, Math.min(96f, paneW - 64f)));
                if (ImGui.dragInt("##pat_sdepth", dp.getData(), 0.15f, 1, 16, "%d")) {
                    model.setSurfaceDepth(dp.get());
                    commit();
                }
            }
            default -> {}
        }
    }

    private void drawEntries() {
        List<BlockPatternModel.PatternEntry> entries = model.getEntries();
        boolean weighted = model.isWeightedType(), several = entries.size() > 1;
        float width = Math.max(100f, ImGui.getContentRegionAvail().x), rowH = 18f;
        float buttons = weighted ? 46f + 20f + 20f : 3 * 20f;
        selected = Math.min(selected, entries.size() - 1);
        int from = -1, to = -1, remove = -1;
        for (int i = 0; i < entries.size(); i++) {
            var e = entries.get(i);
            ImGui.beginGroup();
            float x = ImGui.getCursorPosX(), nameW = Math.max(36f, width - buttons - 2f);
            ImVec2 at = ImGui.getCursorScreenPos();
            var dl = ImGui.getWindowDrawList();
            if (i == selected) {
                dl.addRectFilled(at.x, at.y, at.x + width, at.y + rowH,
                    ImGuiThemeBridge.abgr(EditorStyle.withAlpha(EditorStyle.get(EditorStyle.Token.ACCENT), 0x30)), 2f);
            }
            if (ImGui.invisibleButton("##pe_sel_" + i, nameW, rowH)) selected = i;
            String name = txt(name(e.getBlockId()));
            icon(e.getBlockId(), at.x + 1f, at.y + 1f, 16f);
            dl.pushClipRect(at.x + 20f, at.y, at.x + nameW, at.y + rowH, true);
            dl.addText(at.x + 20f, at.y + (rowH - ImGui.getTextLineHeight()) * 0.5f, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT)), name);
            dl.popClipRect();
            if (several && ImGui.beginDragDropSource()) {
                ImGui.setDragDropPayload(ENTRY_PAYLOAD, e, imgui.flag.ImGuiCond.Once);
                ImGui.textUnformatted(name);
                ImGui.endDragDropSource();
            } else if (ImGui.isItemHovered()) {
                ImGuiWidgets.tooltip(name, e.getBlockId() + (several ? "\n" + tr("gui.pattern.tip.reorder") : ""));
            }

            ImGui.sameLine();
            ImGui.setCursorPosX(x + width - buttons);
            if (weighted) {
                ImFloat share = new ImFloat((float) e.getWeight());
                ImGui.setNextItemWidth(44f);
                if (ImGui.dragFloat("##wt_" + i, share.getData(), 0.5f, BlockPatternModel.integerMode ? 1f : 0.1f, 100f,
                    BlockPatternModel.integerMode ? "%.0f" : "%.1f")) {
                    model.setShare(i, share.get());
                    commit();
                }
                ImGui.sameLine(0, 2f);
                if (ImGuiWidgets.iconTile("##lk_" + i, GuiIconResources.LOCK, rowH, tr("gui.pattern.tip.lock"), null, e.isLocked())) e.setLocked(!e.isLocked());
            } else {
                if (i > 0 && ImGuiWidgets.iconTile("##up_" + i, GuiIconResources.icon16("arrow_up"), rowH, tr("gui.pattern.tip.up"), null, false)) {
                    from = i;
                    to = i - 1;
                }
                if (i > 0) ImGui.sameLine();
                ImGui.setCursorPosX(x + width - buttons + 20f);
                if (i < entries.size() - 1) {
                    if (ImGuiWidgets.iconTile("##dn_" + i, GuiIconResources.icon16("arrow_down"), rowH, tr("gui.pattern.tip.down"), null, false)) {
                        from = i;
                        to = i + 1;
                    }
                } else {
                    ImGui.dummy(rowH, rowH);
                }
            }
            if (several) {
                ImGui.sameLine();
                ImGui.setCursorPosX(x + width - 18f);
                if (ImGuiWidgets.iconTile("##pe_" + i, GuiIconResources.CLOSE, rowH, tr("gui.pattern.tip.remove"), null, false)) remove = i;
            }
            ImGui.endGroup();
            if (ImGui.beginDragDropTarget()) {
                var dropped = ImGui.acceptDragDropPayload(ENTRY_PAYLOAD, BlockPatternModel.PatternEntry.class);
                if (dropped != null && dropped != e) {
                    from = entries.indexOf(dropped);
                    to = i;
                }
                ImGui.endDragDropTarget();
            }
        }
        if (from >= 0) {
            model.moveEntry(from, to);
            selected = to;
            commit();
        } else if (remove >= 0) {
            model.removeEntry(remove);
            if (selected > remove) selected--;
            commit();
        }
    }

    /** Materials that are not a block, the hotbar two of them take from, the six slots, and saving under a name. */
    private void drawFooter() {
        for (int i = 0; i < SPECIALS.length; i++) {
            String token = SPECIALS[i][0], label = tr(SPECIALS[i][1]);
            if (i > 0) sameLineIfFits(ImGui.calcTextSize(label).x + 10f, 2f);
            if (pill(label, "##sp_" + i, holds(token))) pick(token, ImGui.getIO().getKeyShift());
            if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(token, null);
        }
        String block = HotbarRow.draw(holds("hand()"), holds("hotbar()"));
        if (block != null) pick(block.startsWith("minecraft:") ? block.substring("minecraft:".length()) : block, ImGui.getIO().getKeyShift());
        drawSlots();
        float saveW = Math.max(44f, ImGui.calcTextSize(tr("gui.pattern.preset_save")).x + 12f);
        float packsW = Math.max(44f, ImGui.calcTextSize(tr("gui.pattern.preset_packs")).x + 12f);
        ImGui.setNextItemWidth(Math.max(54f, ImGui.getContentRegionAvail().x - saveW - packsW - 10f));
        ImGui.inputTextWithHint("##pat_preset_name", tr("gui.pattern.preset_name_hint"), presetName);
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.pattern.preset_save") + "##pat_save_var")) {
            String name = presetName.get().trim().replaceAll("[^a-zA-Z0-9_\\-]", "_");
            if (!name.isEmpty()) {
                GuiEditorPackets.bpCommand("custom arguments add " + name + " " + CurrentMaterial.get());
                GuiEditorPackets.bpCommand("custom preset export " + name + " patterns");
            }
        }
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.pattern.preset_packs") + "##pat_list_packs")) GuiEditorPackets.bpCommand("custom preset list");
    }

    /** Six slots for whole materials. Left click: load, or save when empty; right: save; Shift+right: empty it. */
    private void drawSlots() {
        ImGui.alignTextToFramePadding();
        note(tr("gui.pattern.slots_label"));
        String[] slots = EditorConfigPersistenceManager.getUserPatternPresets();
        for (int s = 0; s < slots.length; s++) {
            ImGui.sameLine(0, s == 0 ? 6f : 2f);
            boolean empty = slots[s] == null || slots[s].isBlank();
            ImVec2 at = ImGui.getCursorScreenPos();
            boolean clicked = ImGui.invisibleButton("##qslot_" + s, 20f, 20f);
            boolean hovered = ImGui.isItemHovered(), inUse = !empty && slots[s].equals(CurrentMaterial.get());
            var dl = ImGui.getWindowDrawList();
            dl.addRectFilled(at.x, at.y, at.x + 20f, at.y + 20f, ImGuiThemeBridge.abgr(EditorStyle.get(
                hovered ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.BUTTON)), 2f);
            dl.addRect(at.x, at.y, at.x + 20f, at.y + 20f, ImGuiThemeBridge.abgr(EditorStyle.get(
                inUse ? EditorStyle.Token.ACCENT : EditorStyle.Token.BORDER)), 2f);
            if (empty) {
                String number = String.valueOf(s + 1);
                dl.addText(at.x + (20f - ImGui.calcTextSize(number).x) * 0.5f, at.y + (20f - ImGui.getTextLineHeight()) * 0.5f,
                    ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)), number);
            } else {
                ImGuiMinecraftOverlay.submitBlock(slots[s], at.x + 2f, at.y + 2f, 16f);
            }
            if (clicked && !empty) {
                CurrentMaterial.set(slots[s]);
                sync();
                EditorState.get().showToast(tr("gui.pattern.storage.loaded", s + 1), false);
            } else if (clicked || ImGui.isItemClicked(1)) {
                boolean clear = !clicked && ImGui.getIO().getKeyShift();
                EditorConfigPersistenceManager.setUserPatternPreset(s, clear ? "" : CurrentMaterial.get());
                if (!clear) EditorState.get().showToast(tr("gui.pattern.storage.saved", s + 1), false);
            }
            if (hovered) ImGuiWidgets.tooltip(empty ? tr("gui.pattern.slot.empty_tip", s + 1) : tr("gui.pattern.slot.saved_tip", s + 1, slots[s]), null);
        }
    }
}
