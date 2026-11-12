package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.infoLabel;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;

/**
 * 사용자 맞춤형 재질/팔레트 프리셋 관리자 (PalettePresetsPanelView).
 *
 * <p>사용자의 창작 자유도를 제한하는 하드코딩된 테마를 일절 배제하고,
 * 사용자가 현재 조형 중인 블록 패턴을 이름과 함께 자유롭게 저장하고 불러올 수 있는 순수 편의성 구조를 제공합니다.</p>
 */
public class PalettePresetsPanelView {

    public record PalettePreset(String id, String name, String formula, String desc) {
        public PalettePreset(String key, String formula, String desc) {
            this(UUID.randomUUID().toString(), key, formula, desc);
        }

        public String key() {
            return name;
        }
    }

    private static final List<PalettePreset> USER_PALETTES = new ArrayList<>();
    public static final List<PalettePreset> PALETTE_PRESETS = USER_PALETTES;

    public static synchronized List<PalettePreset> getUserPalettes() {
        return Collections.unmodifiableList(new ArrayList<>(USER_PALETTES));
    }

    public static synchronized void savePalette(String name, String formula) {
        String cleanFormula = (formula != null && !formula.isBlank()) ? formula.trim() : CurrentMaterial.get();
        String cleanName = (name != null && !name.isBlank()) ? name.trim() : ("Palette #" + (USER_PALETTES.size() + 1));
        USER_PALETTES.add(new PalettePreset(UUID.randomUUID().toString(), cleanName, cleanFormula, "Custom Preset"));
    }

    public static synchronized boolean deletePalette(String id) {
        return USER_PALETTES.removeIf(p -> p.id().equals(id) || p.name().equals(id));
    }

    public static void buildPaletteManagerView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.palettes.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.palettes.desc").getString()));

        // 1. 현재 패턴 저장 섹션
        FlowLayout saveSection = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        saveSection.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
        saveSection.padding(Insets.of(5));
        saveSection.gap(3);

        String activePattern = CurrentMaterial.get();
        if (activePattern == null || activePattern.isBlank()) activePattern = "stone";

        FlowLayout nameRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        nameRow.gap(3);
        nameRow.verticalAlignment(VerticalAlignment.CENTER);

        var nameBox = Components.textBox(Sizing.expand(45), "");
        nameBox.setPlaceholder(Text.translatable("gui.creative.palette.palette_preset"));
        size(nameBox, Sizing.expand(45), Sizing.fixed(18));

        var formulaBox = Components.textBox(Sizing.expand(55), activePattern);
        size(formulaBox, Sizing.expand(55), Sizing.fixed(18));

        nameRow.child(w(nameBox));
        nameRow.child(w(formulaBox));
        saveSection.child(nameRow);

        var saveBtn = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareSemanticBtn(
                GuiIconResources.SAVE, 20, "palettes.save",
                Text.translatable("gui.panel.palettes.save_tip"),
                0xFF1E3A2F, 0xFF2B5443, 0xFF34D399, b -> {
                    String pName = nameBox.getText().trim();
                    String pFormula = formulaBox.getText().trim();
                    if (pFormula.isEmpty()) pFormula = CurrentMaterial.get();
                    if (pName.isEmpty()) pName = Text.translatable("gui.creative.palette.palette_preset").getString() + " #" + (USER_PALETTES.size() + 1);
                    savePalette(pName, pFormula);
                    EditorState.get().showToast(Text.translatable("gui.panel.palettes.saved_toast", pName).getString(), false);
                    nameBox.setText("");
                    if (onRebuild != null) onRebuild.run();
                });
        saveSection.child(w(saveBtn));

        content.child(saveSection);

        // 2. 저장된 커스텀 프리셋 목록
        if (USER_PALETTES.isEmpty()) {
            FlowLayout emptyCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            emptyCard.padding(Insets.of(8));
            var emptyLbl = Components.label(Text.translatable("gui.creative.palette.no_presets"));
            emptyLbl.color(Color.ofArgb(0xFF64748B));
            emptyCard.child(w(emptyLbl));
            content.child(emptyCard);
        } else {
            for (PalettePreset p : new ArrayList<>(USER_PALETTES)) {
                FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
                card.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
                card.padding(Insets.of(4));
                card.gap(2);

                FlowLayout cardHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(14));
                cardHeader.verticalAlignment(VerticalAlignment.CENTER);
                var nameLbl = Components.label(Text.literal(p.name()));
                nameLbl.color(Color.ofArgb(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Canvas.GAUGE_AMBER));
                cardHeader.child(w(nameLbl));

                FlowLayout sp = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
                cardHeader.child(sp);

                var delBtn = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareIconBtn(
                        GuiIconResources.CLOSE, 16, "palettes.delete." + p.id(),
                        Text.translatable("gui.panel.palettes.delete_tip"), b -> {
                            deletePalette(p.id());
                            if (onRebuild != null) onRebuild.run();
                        });
                cardHeader.child(w(delBtn));
                card.child(cardHeader);

                var formulaLbl = Components.label(Text.literal(p.formula()));
                formulaLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
                formulaLbl.horizontalSizing(Sizing.fill(100));
                card.child(w(formulaLbl));

                FlowLayout btnRow = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.iconRow(3);

                btnRow.child(w(dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareIconBtn(
                        GuiIconResources.FILL, 18, "palettes.fill." + p.id(),
                        Text.translatable("gui.panel.palettes.fill"), b -> {
                            EditCommandHelper.sendSetCommand(p.formula());
                            EditorState.get().showToast(Text.translatable("gui.toast.palette_applied", p.name()).getString(), false);
                        })));

                btnRow.child(w(dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareIconBtn(
                        GuiIconResources.BRUSH, 18, "palettes.brush." + p.id(),
                        Text.translatable("gui.panel.palettes.brush"), b -> {
                            PalettePanelView.pickBlock(p.formula());
                            EditorState.get().showToast(Text.translatable("gui.toast.palette_brush_set", p.name()).getString(), false);
                        })));

                btnRow.child(w(dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareIconBtn(
                        GuiIconResources.CLIPBOARD, 18, "palettes.copy." + p.id(),
                        Text.translatable("gui.panel.palettes.copy_formula"), b -> {
                            if (MinecraftClient.getInstance() != null) {
                                MinecraftClient.getInstance().keyboard.setClipboard(p.formula());
                                EditorState.get().showToast(Text.translatable("gui.panel.palettes.formula_copied").getString(), false);
                            }
                        })));
                card.child(btnRow);

                content.child(card);
            }
        }
    }
}

