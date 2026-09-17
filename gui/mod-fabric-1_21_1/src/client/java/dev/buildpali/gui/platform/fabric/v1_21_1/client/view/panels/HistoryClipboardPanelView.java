package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.HistoryListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

public class HistoryClipboardPanelView {

    public static void buildHistoryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.hist.header").getString()));
        historyTimeline(content, onRebuild);
        content.child(halfBtnRow(
            Text.translatable("gui.panel.hist.undo").getString(), b -> CommandBuilder.sendUndoCommand(),
            Text.translatable("gui.panel.hist.redo").getString(), b -> CommandBuilder.sendRedoCommand()
        ));
        var snapBox = Components.textBox(Sizing.fill(100), "snapshot1");
        content.child(w(snapBox));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.hist.snapshot").getString(), b -> CommandBuilder.sendSnapshotCommand(snapBox.getText()),
            Text.translatable("gui.panel.hist.restore").getString(), b -> CommandBuilder.sendRestoreCommand(snapBox.getText())
        ));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
    }

    private static void historyTimeline(FlowLayout content, Runnable onRebuild) {
        GuiEditorPackets.historyList();
        content.child(fullWidthBtn(Text.translatable("gui.panel.hist.refresh").getString(), b -> {
            GuiEditorPackets.historyList();
            if (onRebuild != null) onRebuild.run();
        }));
        var redo = HistoryListStore.redoRows();
        var undo = HistoryListStore.undoRows();
        for (int i = redo.size() - 1; i >= 0; i--) {
            final int steps = i + 1;
            content.child(fullWidthBtn("§8↷ " + historyRow(redo.get(i)), b -> {
                GuiEditorPackets.op("redo_to", steps);
                GuiEditorPackets.historyList();
            }));
        }
        content.child(infoLabel(Text.translatable("gui.panel.hist.now").getString()));
        if (undo.isEmpty()) content.child(infoLabel(Text.translatable("gui.panel.hist.empty").getString()));
        for (int i = 0; i < undo.size(); i++) {
            final int steps = i + 1;
            content.child(fullWidthBtn("§7↶ " + historyRow(undo.get(i)), b -> {
                GuiEditorPackets.op("undo_to", steps);
                GuiEditorPackets.historyList();
            }));
        }
    }

    private static String historyRow(String row) {
        int tab = row.indexOf('\t');
        return tab < 0 ? row : row.substring(tab + 1) + " §8" + row.substring(0, tab);
    }

    public static void buildClipboardView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.clip.header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.clip.copy").getString(), b -> CommandBuilder.sendCopyCommand(),
            Text.translatable("gui.panel.clip.cut").getString(), b -> CommandBuilder.sendCommand("cut")
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.clip.rotate").getString(), b -> CommandBuilder.sendRotateCommand(90),
            Text.translatable("gui.panel.clip.flip").getString(), b -> CommandBuilder.sendFlipCommand("x")
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.clip.scale_up").getString(), b -> GuiEditorPackets.op("clip_scale", 200),
            Text.translatable("gui.panel.clip.scale_down").getString(), b -> GuiEditorPackets.op("clip_scale", 50)));
        content.child(fullWidthBtn(Text.translatable("gui.panel.clip.paste").getString(), b -> CommandBuilder.sendPasteCommand()));
        content.child(fullWidthBtn(Text.translatable("gui.panel.clip.share_code").getString(), b -> GuiEditorPackets.bpCommand("schem code")));
        content.child(fullWidthBtn("📋 " + Text.translatable("gui.clipboard_history.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.openClipboardHistoryModal();
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
        IoPanelView.clipboardInstallSection(content, onRebuild);
    }

    public static void buildBlockHistoryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.block_hist.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.block_hist.desc").getString()));

        BlockPos target = CommandContextHelper.getCrosshairTarget();
        var mc = MinecraftClient.getInstance();

        if (target != null && mc.world != null) {
            var state = mc.world.getBlockState(target);
            FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            card.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
            card.padding(Insets.of(4));
            card.gap(2);

            card.child(Components.label(Text.literal("§6" + state.getBlock().getName().getString())));
            card.child(Components.label(Text.literal("§7Pos: §f" + target.getX() + ", " + target.getY() + ", " + target.getZ())));
            content.child(card);

            content.child(separator());
            content.child(sectionHeader(Text.translatable("gui.panel.block_hist.actions_header").getString()));

            content.child(fullWidthBtn(Text.translatable("gui.panel.block_hist.inspect").getString(), b -> {
                CommandBuilder.sendCommand("hist inspect " + target.getX() + " " + target.getY() + " " + target.getZ());
            }));

            content.child(halfBtnRow(
                Text.translatable("gui.panel.block_hist.rollback_1h").getString(), b -> {
                    CommandBuilder.sendCommand("hist rollback " + target.getX() + " " + target.getY() + " " + target.getZ() + " 1h");
                },
                Text.translatable("gui.panel.block_hist.restore_1h").getString(), b -> {
                    CommandBuilder.sendCommand("hist restore " + target.getX() + " " + target.getY() + " " + target.getZ() + " 1h");
                }
            ));

            content.child(fullWidthBtn(Text.translatable("gui.panel.block_hist.scan_radius").getString(), b -> {
                CommandBuilder.sendCommand("hist scan 5");
            }));
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.common.no_target").getString()));
        }

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.block_hist.region_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.block_hist.rollback_sel").getString(), b -> CommandBuilder.sendCommand("hist rollback region 1h"),
            Text.translatable("gui.panel.block_hist.restore_sel").getString(), b -> CommandBuilder.sendCommand("hist restore region 1h")
        ));
    }
}
