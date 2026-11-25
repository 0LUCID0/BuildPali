package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.hud.SchematicProgressHud;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.VerificationRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.ModuleAvailabilityRegistry;

public class IoPanelView {

    private static String clipboardCodeSeen = "";

    public static void clipboardInstallSection(FlowLayout content, Runnable onRebuild) {
        String text;
        try {
            text = MinecraftClient.getInstance().keyboard.getClipboard();
        } catch (Throwable t) {
            return;
        }
        if (text == null) return;
        String code = text.trim();
        int colon = code.indexOf(':', "bpstruct1:".length());
        if (!code.startsWith("bpstruct1:") || colon < 0 || code.equals(clipboardCodeSeen)
                || code.length() > GuiEditorPackets.MAX_BLUEPRINT_CODE) return;
        String name = code.substring("bpstruct1:".length(), colon);
        content.child(sectionHeader(Text.translatable("gui.panel.install.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.install.found", name, Math.max(1, code.length() / 1024)).getString()));
        FlowLayout installRow = iconRow(3);
        installRow.child(w(squareIconBtn(GuiIconResources.CHECK, 22, "panel.io.install",
            Text.translatable("gui.panel.install.install"), b -> {
                GuiEditorPackets.installBlueprint(code);
                clipboardCodeSeen = code;
                GuiEditorPackets.schemList();
                if (onRebuild != null) onRebuild.run();
            })));
        installRow.child(w(squareIconBtn(GuiIconResources.CLOSE, 22, "panel.io.ignore",
            Text.translatable("gui.panel.install.ignore"), b -> {
                clipboardCodeSeen = code;
                if (onRebuild != null) onRebuild.run();
            })));
        content.child(installRow);
    }

    public static void buildIoView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.io.header").getString()));
        clipboardInstallSection(content, onRebuild);

        GuiEditorPackets.schemList();

        var entries = SchematicListStore.getEntries();
        String selected = SchematicListStore.getSelected();

        FlowLayout topRow = iconRow(3);
        topRow.child(w(squareIconBtn(GuiIconResources.REFRESH, 22, "panel.io.refresh",
            Text.translatable("gui.panel.io.refresh"), b -> {
                GuiEditorPackets.schemList();
                if (onRebuild != null) onRebuild.run();
            })));
        topRow.child(w(squareIconBtn(GuiIconResources.FOLDER, 22, "panel.io.studio",
            Text.translatable("gui.schematic_browser.open_studio"), b -> {
                if (mainScreen != null) mainScreen.modals().openSchematicBrowserModal();
            })));
        topRow.child(w(squareIconBtn(GuiIconResources.EXPORT, 22, "panel.io.export",
            Text.translatable("gui.export_modal.open_btn"), b -> {
                if (mainScreen != null) mainScreen.modals().openExportModal();
            })));
        content.child(topRow);

        if (selected != null && !selected.isEmpty()) {
            BlueprintThumbnailTexture.ensureRegistered();
            content.child(new BlueprintLibraryCanvases.LiveBlueprintStageCanvas(selected, onRebuild));
            FlowLayout selActions = iconRow(3);
            selActions.child(w(squareIconBtn(GuiIconResources.PASTE, 22, "panel.io.place",
                Text.translatable("gui.panel.io.place"), b -> ClipboardCommandHelper.sendPasteCommand())));
            selActions.child(w(squareIconBtn(GuiIconResources.CLOSE, 22, "panel.io.delete",
                Text.translatable("gui.panel.io.delete"), b -> {
                    if (mainScreen != null) {
                        mainScreen.modals().openDecisionModal(
                                Text.translatable("gui.schematic_browser.delete_title").getString(),
                                Text.translatable("gui.schematic_browser.delete_headline", selected).getString(),
                                Text.translatable("gui.schematic_browser.delete_detail1").getString(),
                                Text.translatable("gui.schematic_browser.delete_detail2").getString(),
                                Text.translatable("gui.panel.io.delete").getString(),
                                Text.translatable("gui.modal.cancel").getString(),
                                EditorStyle.semanticDangerText(),
                                () -> {
                                    GuiEditorPackets.schemDelete(selected);
                                    SchematicListStore.setSelected("");
                                    EditorState.get().deactivateActiveTool();
                                    GuiEditorPackets.schemList();
                                    if (onRebuild != null) onRebuild.run();
                                },
                                null
                        );
                    } else {
                        GuiEditorPackets.schemDelete(selected);
                        SchematicListStore.setSelected("");
                        EditorState.get().deactivateActiveTool();
                        GuiEditorPackets.schemList();
                        if (onRebuild != null) onRebuild.run();
                    }
                })));
            content.child(selActions);
            verifySection(content, selected, onRebuild);
        } else {
            content.child(new BlueprintLibraryCanvases.LiveBlueprintLibraryBanner());
        }

        if (entries.isEmpty()) {
            content.child(infoLabel(Text.translatable("gui.panel.io.empty").getString()));
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.io.count", entries.size()).getString()));
            String placeholder = Text.translatable("gui.panel.io.search").getString();
            var search = Components.textBox(Sizing.fill(100), SchematicListStore.getQuery());
            search.setSuggestion(SchematicListStore.getQuery().isEmpty() ? placeholder : null);
            content.child(w(search));
            FlowLayout list = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            list.gap(3);
            content.child(list);
            fillBlueprintList(list, entries, selected, onRebuild);
            search.onChanged().subscribe(text -> {
                SchematicListStore.setQuery(text);
                search.setSuggestion(text == null || text.isEmpty() ? placeholder : null);
                fillBlueprintList(list, entries, selected, onRebuild);
            });
        }

        var stampState = EditorState.get();
        content.child(leverRow(Text.translatable("gui.panel.io.stamp_random").getString(),
            () -> stampState.stampRandomRotate, v -> stampState.stampRandomRotate = v));

        content.child(infoLabel(Text.translatable("gui.panel.io.save_header").getString()));
        var nameBox = Components.textBox(Sizing.fill(100), "my_structure");
        content.child(w(nameBox));
        FlowLayout bottomActions = iconRow(3);
        bottomActions.child(w(squareIconBtn(GuiIconResources.SAVE, 22, "panel.io.save",
            Text.translatable("gui.panel.io.save"), b -> {
                GuiEditorPackets.schemSaveSelection(SchematicListStore.getFolder() + nameBox.getText());
                GuiEditorPackets.schemList();
                if (onRebuild != null) onRebuild.run();
            })));
        bottomActions.child(w(squareIconBtn(GuiIconResources.SETTINGS, 22, "panel.io.settings",
            Text.translatable("gui.panel.edit.settings_btn"),
            b -> BuildPaliOwoMainScreen.openSettings(
                BuildPaliSettingsModal.CAT_BUILD,
                BuildingSettingsPanel.SEC_ENGINE))));
        content.child(bottomActions);
    }

    private static void verifySection(FlowLayout content, String selected, Runnable onRebuild) {
        if (!ModuleAvailabilityRegistry.is3dioLoaded()) return;
        var st = EditorState.get();
        content.child(infoLabel(Text.translatable("gui.io.section.verify").getString()));
        if (!st.verifyActive) {
            content.child(infoLabel(Text.translatable("gui.panel.io.verify_hint").getString()));
            FlowLayout startRow = iconRow(3);
            startRow.child(w(squareIconBtn(GuiIconResources.PLAY, 22, "panel.io.verify_start",
                Text.translatable("gui.io.btn.verify_start"), b -> {
                    SystemCommandHelper.sendVerifyStartCommand(selected);
                    if (onRebuild != null) onRebuild.run();
                })));
            content.child(startRow);
            return;
        }
        String stats = VerificationRenderer.getStatsSummary();
        content.child(infoLabel(st.verifyFileName + (stats.isEmpty() ? "" : "  " + stats)));
        FlowLayout stopRow = iconRow(3);
        stopRow.child(w(squareIconBtn(GuiIconResources.STOP, 22, "panel.io.verify_stop",
            Text.translatable("gui.io.btn.verify_stop"), b -> {
                SystemCommandHelper.sendVerifyStopCommand();
                if (onRebuild != null) onRebuild.run();
            })));
        content.child(stopRow);
        content.child(leverRow(Text.translatable("gui.io.hud").getString(),
            SchematicProgressHud::isVisible,
            SchematicProgressHud::setVisible));
    }

    private static void fillBlueprintList(FlowLayout list, List<SchematicListStore.Entry> entries,
                                          String selected, Runnable onRebuild) {
        list.clearChildren();
        String folder = SchematicListStore.getFolder();
        String query = SchematicListStore.getQuery();
        Runnable refill = () -> fillBlueprintList(list, entries, selected, onRebuild);
        if (query.isBlank() && !folder.isEmpty()) {
            FlowLayout navRow = iconRow(3);
            navRow.child(w(squareIconBtn(GuiIconResources.ARROW_UP, 18, "panel.io.up",
                Text.translatable("gui.panel.io.up"), b -> {
                    SchematicListStore.setFolder(SchematicListStore.parentOf(folder));
                    refill.run();
                })));
            navRow.child(infoLabel("/" + folder));
            list.child(navRow);
        }
        var rows = SchematicListStore.rows(entries, folder, query);
        if (rows.isEmpty()) {
            list.child(infoLabel(Text.translatable(query.isBlank() ? "gui.panel.io.folder_empty" : "gui.panel.io.no_match").getString()));
        }
        for (var row : rows) {
            if (row.folder()) {
                var folderBtn = Components.button(Text.literal(row.label() + "/"), b -> {
                    SchematicListStore.setFolder(row.path());
                    refill.run();
                });
                size(folderBtn, Sizing.fill(100), Sizing.fixed(18));
                folderBtn.renderer(EditorStyle.chip(false));
                folderBtn.textShadow(false);
                OwoCompat.tooltip(folderBtn, Text.literal(row.path()));
                list.child(w(folderBtn));
                continue;
            }
            final String name = row.path();
            boolean isSel = name.equals(selected);
            var tr = MinecraftClient.getInstance().textRenderer;
            int maxBtnTextW = 110;
            String label = row.label()
                    + (row.size() == null || row.size().isEmpty() ? "" : " (" + row.size() + ")");
            if (tr != null && tr.getWidth(label) > maxBtnTextW) {
                label = row.label();
                if (tr.getWidth(label) > maxBtnTextW) {
                    int ellW = tr.getWidth("…");
                    label = tr.trimToWidth(label, Math.max(12, maxBtnTextW - ellW)) + "…";
                }
            }
            var fileBtn = Components.button(Text.literal(label), b -> {
                SchematicListStore.setSelected(name);
                BlueprintThumbnailTexture.clear();
                GuiEditorPackets.schemLoad(name);
                EditorState.get().armPastePlacement();
                if (onRebuild != null) onRebuild.run();
            });
            size(fileBtn, Sizing.fill(100), Sizing.fixed(18));
            fileBtn.renderer(EditorStyle.chip(isSel));
            UIButtonStyler.markCustomRenderer(fileBtn);
            fileBtn.textShadow(false);
            OwoCompat.tooltip(fileBtn,
                Text.literal(name + (row.size() == null || row.size().isEmpty() ? "" : "  (" + row.size() + ")")));
            list.child(w(fileBtn));
        }
    }
}
