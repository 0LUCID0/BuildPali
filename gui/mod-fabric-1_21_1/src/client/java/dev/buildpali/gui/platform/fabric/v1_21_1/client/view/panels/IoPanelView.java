package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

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
        int colon = code.indexOf(':', "bpschem1:".length());
        if (!code.startsWith("bpschem1:") || colon < 0 || code.equals(clipboardCodeSeen)
                || code.length() > GuiEditorPackets.MAX_BLUEPRINT_CODE) return;
        String name = code.substring("bpschem1:".length(), colon);
        content.child(sectionHeader(Text.translatable("gui.panel.install.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.install.found", name, Math.max(1, code.length() / 1024)).getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.install.install").getString(), b -> {
                GuiEditorPackets.installBlueprint(code);
                clipboardCodeSeen = code;
                GuiEditorPackets.schemList();
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable("gui.panel.install.ignore").getString(), b -> {
                clipboardCodeSeen = code;
                if (onRebuild != null) onRebuild.run();
            }));
    }

    public static void buildIoView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.io.header").getString()));
        clipboardInstallSection(content, onRebuild);

        // 패널을 열 때마다 목록을 새로 요청한다 (응답은 비동기 → 새로고침으로 다시 그림).
        GuiEditorPackets.schemList();

        var entries = SchematicListStore.getEntries();
        String selected = SchematicListStore.getSelected();

        content.child(halfBtnRow(
            Text.translatable("gui.panel.io.refresh").getString(), b -> {
                GuiEditorPackets.schemList();
                if (onRebuild != null) onRebuild.run();
            },
            "📁 " + Text.translatable("gui.schematic_browser.open_studio").getString(), b -> {
                if (mainScreen != null) mainScreen.modals().openSchematicBrowserModal();
            }
        ));
        content.child(fullWidthBtn("📦 " + Text.translatable("gui.export_modal.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openExportModal();
        }));

        if (selected != null && !selected.isEmpty()) {
            BlueprintThumbnailTexture.ensureRegistered();
            content.child(w(Components.texture(
                    BlueprintThumbnailTexture.ID,
                    0, 0, 32, 32, 32, 32).sizing(Sizing.fixed(96), Sizing.fixed(96))));
            content.child(halfBtnRow(
                Text.translatable("gui.panel.io.place").getString(), b -> ClipboardCommandHelper.sendPasteCommand(),
                Text.translatable("gui.panel.io.delete").getString(), b -> {
                    if (mainScreen != null) {
                        mainScreen.modals().openDecisionModal(
                                Text.translatable("gui.schematic_browser.delete_title").getString(),
                                Text.translatable("gui.schematic_browser.delete_headline", selected).getString(),
                                Text.translatable("gui.schematic_browser.delete_detail1").getString(),
                                Text.translatable("gui.schematic_browser.delete_detail2").getString(),
                                Text.translatable("gui.panel.io.delete").getString(),
                                Text.translatable("gui.modal.cancel").getString(),
                                0xFFE11D48,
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
                }
            ));
            verifySection(content, selected, onRebuild);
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
        content.child(fullWidthBtn(Text.translatable(stampState.stampRandomRotate
                ? "gui.panel.io.stamp_random_on" : "gui.panel.io.stamp_random_off").getString(), b -> {
            stampState.stampRandomRotate = !stampState.stampRandomRotate;
            if (onRebuild != null) onRebuild.run();
        }));

        content.child(infoLabel(Text.translatable("gui.panel.io.save_header").getString()));
        var nameBox = Components.textBox(Sizing.fill(100), "my_structure");
        content.child(w(nameBox));
        content.child(fullWidthBtn(Text.translatable("gui.panel.io.save").getString(), b -> {
            GuiEditorPackets.schemSaveSelection(SchematicListStore.getFolder() + nameBox.getText());
            GuiEditorPackets.schemList();
            if (onRebuild != null) onRebuild.run();
        }));

    }

    /**
     * Schematic verification (the 3D I/O module): the world against the selected schematic from
     * Pos1, or where the player stands; wrong blocks outlined red, missing ones orange, progress
     * top right. It was only on the old panel layer, which the editor no longer draws.
     */
    private static void verifySection(FlowLayout content, String selected, Runnable onRebuild) {
        if (!dev.buildpali.gui.platform.fabric.v1_21_1.client.util.ModuleAvailabilityRegistry.is3dioLoaded()) return;
        var st = EditorState.get();
        content.child(infoLabel(Text.translatable("gui.io.section.verify").getString()));
        if (!st.verifyActive) {
            content.child(infoLabel(Text.translatable("gui.panel.io.verify_hint").getString()));
            content.child(fullWidthBtn(Text.translatable("gui.io.btn.verify_start").getString(), b -> {
                SystemCommandHelper.sendVerifyStartCommand(selected);
                if (onRebuild != null) onRebuild.run();
            }));
            return;
        }
        String stats = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.VerificationRenderer.getStatsSummary();
        content.child(infoLabel(st.verifyFileName + (stats.isEmpty() ? "" : "  " + stats)));
        boolean hud = dev.buildpali.gui.platform.fabric.v1_21_1.client.hud.SchematicProgressHud.isVisible();
        content.child(halfBtnRow(
            Text.translatable("gui.io.btn.verify_stop").getString(), b -> {
                SystemCommandHelper.sendVerifyStopCommand();
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable(hud ? "gui.io.hud_on" : "gui.io.hud_off").getString(), b -> {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.hud.SchematicProgressHud.setVisible(!hud);
                if (onRebuild != null) onRebuild.run();
            }));
    }

    private static void fillBlueprintList(FlowLayout list, java.util.List<SchematicListStore.Entry> entries,
                                          String selected, Runnable onRebuild) {
        list.clearChildren();
        String folder = SchematicListStore.getFolder();
        String query = SchematicListStore.getQuery();
        Runnable refill = () -> fillBlueprintList(list, entries, selected, onRebuild);
        if (query.isBlank() && !folder.isEmpty()) {
            list.child(infoLabel("§6/" + folder));
            list.child(fullWidthBtn(Text.translatable("gui.panel.io.up").getString(), b -> {
                SchematicListStore.setFolder(SchematicListStore.parentOf(folder));
                refill.run();
            }));
        }
        var rows = SchematicListStore.rows(entries, folder, query);
        if (rows.isEmpty()) {
            list.child(infoLabel(Text.translatable(query.isBlank() ? "gui.panel.io.folder_empty" : "gui.panel.io.no_match").getString()));
        }
        for (var row : rows) {
            if (row.folder()) {
                var folderBtn = fullWidthBtn("§6▸ " + row.label(), b -> {
                    SchematicListStore.setFolder(row.path());
                    refill.run();
                });
                folderBtn.tooltip(Text.literal(row.path()));
                list.child(folderBtn);
                continue;
            }
            final String name = row.path();
            boolean isSel = name.equals(selected);
            String label = (isSel ? "§e▸ " : "§7• ") + row.label()
                    + (row.size() == null || row.size().isEmpty() ? "" : " §8(" + row.size() + ")");
            var fileBtn = fullWidthBtn(label, b -> {
                SchematicListStore.setSelected(name);
                BlueprintThumbnailTexture.clear();
                GuiEditorPackets.schemLoad(name);
                EditorState.get().armPastePlacement();
                if (onRebuild != null) onRebuild.run();
            });
            fileBtn.tooltip(Text.literal(name + (row.size() == null || row.size().isEmpty() ? "" : "  (" + row.size() + ")")));
            list.child(fileBtn);
        }
        UIButtonStyler.apply(list);
    }
}
