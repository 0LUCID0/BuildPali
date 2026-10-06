package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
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
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import net.minecraft.util.math.BlockPos;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

public class HistoryClipboardPanelView {

    public static void buildHistoryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.hist.header").getString()));
        historyTimeline(content, onRebuild);
        content.child(halfBtnRow(
            Text.translatable("gui.panel.hist.undo").getString(), b -> ClipboardCommandHelper.sendUndoCommand(),
            Text.translatable("gui.panel.hist.redo").getString(), b -> ClipboardCommandHelper.sendRedoCommand()
        ));
        var snapBox = Components.textBox(Sizing.fill(100), "snapshot1");
        content.child(w(snapBox));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.hist.snapshot").getString(), b -> ClipboardCommandHelper.sendSnapshotCommand(snapBox.getText()),
            Text.translatable("gui.panel.hist.restore").getString(), b -> ClipboardCommandHelper.sendRestoreCommand(snapBox.getText())
        ));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD)));
    }

    private static void historyTimeline(FlowLayout content, Runnable onRebuild) {
        GuiEditorPackets.historyList();

        // ─── Refresh button ───────────────────────────────────────────────────
        content.child(fullWidthBtn(Text.translatable("gui.panel.hist.refresh").getString(), b -> {
            GuiEditorPackets.historyList();
            if (onRebuild != null) onRebuild.run();
        }));

        var redo = HistoryListStore.redoRows();
        var undo = HistoryListStore.undoRows();

        // ─── Step indicator ───────────────────────────────────────────────────
        int total = undo.size() + redo.size();
        String stepText = undo.size() + " / " + total;
        FlowLayout stepRow = io.wispforest.owo.ui.container.Containers
                .horizontalFlow(io.wispforest.owo.ui.core.Sizing.fill(100),
                                io.wispforest.owo.ui.core.Sizing.fixed(14));
        stepRow.padding(io.wispforest.owo.ui.core.Insets.of(0, 0, 2, 0));
        stepRow.child(Components.label(
            Text.literal("§8" + GuiText.tr("gui.history.step", stepText).getString()))
            .color(io.wispforest.owo.ui.core.Color.ofArgb(
                EditorStyle.get(EditorStyle.Token.TEXT_MUTED))));
        content.child(stepRow);

        // ─── REDO cards (future / greyed out) ────────────────────────────────
        for (int i = redo.size() - 1; i >= 0; i--) {
            final int steps = i + 1;
            final String label = historyRow(redo.get(i));
            FlowLayout card = buildTimelineCard(
                "§8↷ " + label,
                /* future */ 0xFF1A1A2A,
                /* border  */ 0xFF2A2A3A,
                /* icon    */ "§8"
            );
            card.mouseDown().subscribe((mx, my, btn) -> {
                if (btn == 0) {
                    GuiEditorPackets.op("redo_to", steps);
                    GuiEditorPackets.historyList();
                    if (onRebuild != null) onRebuild.run();
                    return true;
                }
                return false;
            });
            content.child(card);
        }

        // ─── NOW marker ───────────────────────────────────────────────────────
        FlowLayout nowCard = io.wispforest.owo.ui.container.Containers
                .horizontalFlow(io.wispforest.owo.ui.core.Sizing.fill(100),
                                io.wispforest.owo.ui.core.Sizing.fixed(20));
        nowCard.surface(EditorStyle.surface(EditorStyle.Token.ACCENT));
        nowCard.padding(io.wispforest.owo.ui.core.Insets.of(3, 6, 3, 6));
        nowCard.margins(io.wispforest.owo.ui.core.Insets.of(1, 0, 1, 0));
        nowCard.child(Components.label(
            Text.literal("§f● " + Text.translatable("gui.panel.hist.now").getString()))
            .color(io.wispforest.owo.ui.core.Color.ofArgb(0xFFFFFFFF)));
        content.child(nowCard);

        // ─── UNDO cards (past) ────────────────────────────────────────────────
        if (undo.isEmpty()) {
            content.child(infoLabel(Text.translatable("gui.panel.hist.empty").getString()));
        }
        for (int i = 0; i < undo.size(); i++) {
            final int steps = i + 1;
            final String label = historyRow(undo.get(i));
            // Fade older items further
            int alpha = Math.max(0x55, 0xCC - i * 0x18);
            int cardBg  = (alpha << 24) | 0x1E1E1E;
            int cardBdr = (Math.min(0xFF, alpha + 0x20) << 24) | 0x2E2E2E;
            FlowLayout card = buildTimelineCard("§7↶ " + label, cardBg, cardBdr, "§7");
            card.mouseDown().subscribe((mx, my, btn) -> {
                if (btn == 0) {
                    GuiEditorPackets.op("undo_to", steps);
                    GuiEditorPackets.historyList();
                    if (onRebuild != null) onRebuild.run();
                    return true;
                }
                return false;
            });
            content.child(card);
        }
    }

    /** Builds a styled card row for a timeline entry. */
    private static FlowLayout buildTimelineCard(String text, int bgColor, int borderColor, String prefix) {
        FlowLayout card = io.wispforest.owo.ui.container.Containers
                .horizontalFlow(io.wispforest.owo.ui.core.Sizing.fill(100),
                                io.wispforest.owo.ui.core.Sizing.fixed(18));
        card.surface(io.wispforest.owo.ui.core.Surface.flat(bgColor));
        card.padding(io.wispforest.owo.ui.core.Insets.of(2, 6, 2, 6));
        card.margins(io.wispforest.owo.ui.core.Insets.of(1, 0, 1, 0));
        // Left accent bar
        FlowLayout bar = io.wispforest.owo.ui.container.Containers
                .verticalFlow(io.wispforest.owo.ui.core.Sizing.fixed(2),
                              io.wispforest.owo.ui.core.Sizing.fill(100));
        bar.surface(io.wispforest.owo.ui.core.Surface.flat(borderColor));
        bar.margins(io.wispforest.owo.ui.core.Insets.right(4));
        card.child(dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w(bar));
        card.child(Components.label(Text.literal(text))
            .color(io.wispforest.owo.ui.core.Color.ofArgb(0xDDEEEEEE)));
        return card;
    }

    private static String historyRow(String row) {
        int tab = row.indexOf('\t');
        return tab < 0 ? row : row.substring(tab + 1) + " §8" + row.substring(0, tab);
    }

    public static void buildClipboardView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.clip.header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.clip.copy").getString(), b -> ClipboardCommandHelper.sendCopyCommand(),
            Text.translatable("gui.panel.clip.cut").getString(), b -> ClipboardCommandHelper.sendCutCommand()
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.clip.rotate").getString(), b -> ClipboardCommandHelper.sendRotateCommand(90),
            Text.translatable("gui.panel.clip.flip").getString(), b -> ClipboardCommandHelper.sendFlipCommand("x")
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.clip.scale_up").getString(), b -> GuiEditorPackets.op("clip_scale", 200),
            Text.translatable("gui.panel.clip.scale_down").getString(), b -> GuiEditorPackets.op("clip_scale", 50)));
        content.child(fullWidthBtn(Text.translatable("gui.panel.clip.paste").getString(), b -> ClipboardCommandHelper.sendPasteCommand()));
        content.child(fullWidthBtn(Text.translatable("gui.panel.clip.share_code").getString(), b -> GuiEditorPackets.bpCommand("schem code")));
        content.child(fullWidthBtn("📋 " + Text.translatable("gui.clipboard_history.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openClipboardHistoryModal();
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD)));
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
            card.child(Components.label(Text.literal("§7" + GuiText.tr("gui.common.pos", target.getX(), target.getY(), target.getZ()).getString())));
            content.child(card);

            content.child(separator());
            content.child(sectionHeader(Text.translatable("gui.panel.block_hist.actions_header").getString()));

            content.child(fullWidthBtn(Text.translatable("gui.panel.block_hist.inspect").getString(), b -> {
                ClipboardCommandHelper.sendHistoryFindCommand(0, 60 * 24 * 7, target);   // every edit of that block, a week back
            }));

            content.child(halfBtnRow(
                Text.translatable("gui.panel.block_hist.rollback_1h").getString(), b -> {
                    ClipboardCommandHelper.sendHistoryRestoreCommand(false, 60, 0, target);
                },
                Text.translatable("gui.panel.block_hist.restore_1h").getString(), b -> {
                    ClipboardCommandHelper.sendHistoryRestoreCommand(true, 60, 0, target);
                }
            ));

            content.child(fullWidthBtn(Text.translatable("gui.panel.block_hist.scan_radius").getString(), b -> {
                ClipboardCommandHelper.sendHistoryFindCommand(5, 60, target);
            }));
        } else {
            content.child(infoLabel(Text.translatable("gui.panel.common.no_target").getString()));
        }

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.block_hist.region_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.block_hist.rollback_sel").getString(), b -> ClipboardCommandHelper.sendHistoryRestoreCommand(false, 60, 0, null),
            Text.translatable("gui.panel.block_hist.restore_sel").getString(), b -> ClipboardCommandHelper.sendHistoryRestoreCommand(true, 60, 0, null)
        ));
    }
}
