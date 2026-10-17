package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.HistoryListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.fullWidthBtn;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.halfBtnRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.infoLabel;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;

/**
 * Single-responsibility panel builder for {@code HISTORY} (Right World/Jobs Sidebar):
 * 60fps Undo/Redo stack ratio scrubber canvas, interactive timeline cards, and snapshot controls.
 */
public class HistoryClipboardPanelView {

    public static void buildHistoryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.hist.header").getString()));
        content.child(new LiveHistoryStackCanvas(onRebuild));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.hist.undo").getString(), b -> ClipboardCommandHelper.sendUndoCommand(),
            Text.translatable("gui.panel.hist.redo").getString(), b -> ClipboardCommandHelper.sendRedoCommand()
        ));
        historyTimeline(content, onRebuild);
        var snapBox = Components.textBox(Sizing.fill(100), "snapshot1");
        content.child(w(snapBox));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.hist.snapshot").getString(), b -> ClipboardCommandHelper.sendSnapshotCommand(snapBox.getText()),
            Text.translatable("gui.panel.hist.restore").getString(), b -> ClipboardCommandHelper.sendRestoreCommand(snapBox.getText())
        ));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD, dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel.SEC_ENGINE)));
    }

    private static void historyTimeline(FlowLayout content, Runnable onRebuild) {
        GuiEditorPackets.historyList();

        content.child(fullWidthBtn(Text.translatable("gui.panel.hist.refresh").getString(), b -> {
            GuiEditorPackets.historyList();
            if (onRebuild != null) onRebuild.run();
        }));

        var redo = HistoryListStore.redoRows();
        var undo = HistoryListStore.undoRows();

        int total = undo.size() + redo.size();
        String stepText = undo.size() + " / " + total;
        FlowLayout stepRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(14));
        stepRow.padding(Insets.of(0, 0, 2, 0));
        stepRow.child(Components.label(
            Text.literal("§8" + GuiText.tr("gui.history.step", stepText).getString()))
            .color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED))));
        content.child(stepRow);

        for (int i = redo.size() - 1; i >= 0; i--) {
            final int steps = i + 1;
            final String label = historyRow(redo.get(i));
            FlowLayout card = buildTimelineCard("§9+" + steps + " §8→ " + label, 0xFF161926, 0xFF6366F1);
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

        FlowLayout nowCard = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        nowCard.surface(EditorStyle.surface(EditorStyle.Token.ACCENT));
        nowCard.padding(Insets.of(3, 6, 3, 6));
        nowCard.margins(Insets.of(1, 0, 1, 0));
        nowCard.child(Components.label(
            Text.literal("§f● " + Text.translatable("gui.panel.hist.now").getString()))
            .color(Color.ofArgb(0xFFFFFFFF)));
        content.child(nowCard);

        if (undo.isEmpty()) {
            content.child(infoLabel(Text.translatable("gui.panel.hist.empty").getString()));
        }
        for (int i = 0; i < undo.size(); i++) {
            final int steps = i + 1;
            final String label = historyRow(undo.get(i));
            int alpha = Math.max(0x55, 0xCC - i * 0x18);
            int cardBg  = (alpha << 24) | 0x18202C;
            int cardBdr = (Math.min(0xFF, alpha + 0x20) << 24) | 0x38BDF8;
            FlowLayout card = buildTimelineCard("§b-" + steps + " §7← " + label, cardBg, cardBdr);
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

    private static final class LiveHistoryStackCanvas extends BaseComponent {
        private final Runnable onRebuild;

        LiveHistoryStackCanvas(Runnable onRebuild) {
            this.onRebuild = onRebuild;
            this.sizing(Sizing.fill(100), Sizing.fixed(48));
            this.margins(Insets.of(1, 0, 2, 0));
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            if (button == 0) {
                if (mouseY < 20 && mouseX > this.width - 28) {
                    GuiEditorPackets.historyList();
                    if (onRebuild != null) onRebuild.run();
                    return true;
                }
                if (mouseY >= 20) {
                    if (mouseX < this.width / 2.0) {
                        ClipboardCommandHelper.sendUndoCommand();
                    } else {
                        ClipboardCommandHelper.sendRedoCommand();
                    }
                    GuiEditorPackets.historyList();
                    return true;
                }
            }
            return super.onMouseDown(mouseX, mouseY, button);
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var font = MinecraftClient.getInstance().textRenderer;
            int bx = this.x, by = this.y, bw = this.width, bh = this.height;
            ctx.fill(bx, by, bx + bw, by + bh, 0xFF131722);
            ctx.drawBorder(bx, by, bw, bh, 0xFF283246);

            int undoCount = HistoryListStore.undoRows().size();
            int redoCount = HistoryListStore.redoRows().size();
            int total = undoCount + redoCount;

            GuiIconResources.draw(ctx, GuiIconResources.HISTORY, bx + 5, by + 3, 0xFF38BDF8);
            String stepHdr = "Step " + undoCount + " / " + total;
            ctx.drawText(font, font.trimToWidth(stepHdr, Math.max(20, bw - 48)), bx + 23, by + 6, 0xFFE2E8F0, false);

            boolean hovRef = mouseX >= bw - 26 && mouseY >= 0 && mouseY < 20;
            ctx.fill(bx + bw - 24, by + 3, bx + bw - 4, by + 17, hovRef ? 0xFF2563EB : 0xFF1E293B);
            ctx.drawText(font, "⟳", bx + bw - 17, by + 6, 0xFF93C5FD, false);

            int barX = bx + 6, barY = by + 21, barW = Math.max(20, bw - 12), barH = 9;
            ctx.fill(barX, barY, barX + barW, barY + barH, 0xFF0B0E14);
            ctx.drawBorder(barX, barY, barW, barH, 0xFF334155);
            if (total > 0) {
                int undoW = Math.round((barW - 2) * (undoCount / (float) total));
                if (undoW > 0) {
                    ctx.fill(barX + 1, barY + 1, barX + 1 + undoW, barY + barH - 1, 0xFF0284C7);
                }
                if (barW - 2 - undoW > 0) {
                    ctx.fill(barX + 1 + undoW, barY + 1, barX + barW - 1, barY + barH - 1, 0xFF4338CA);
                }
                int curX = Math.clamp(barX + 1 + undoW, barX + 1, barX + barW - 3);
                ctx.fill(curX - 1, barY - 1, curX + 2, barY + barH + 1, 0xFFFACC15);
            }

            int halfW = (barW - 4) / 2;
            boolean hovUndo = mouseY >= 20 && mouseX >= 0 && mouseX < bw / 2;
            boolean hovRedo = mouseY >= 20 && mouseX >= bw / 2 && mouseX < bw;
            ctx.fill(barX, by + 33, barX + halfW, by + 45, hovUndo ? 0xFF1E3A5F : 0xFF172030);
            ctx.fill(barX + halfW + 4, by + 33, barX + barW, by + 45, hovRedo ? 0xFF282554 : 0xFF1A1B2E);

            String uTxt = "↶ Undo: " + undoCount;
            String rTxt = "↷ Redo: " + redoCount;
            ctx.drawText(font, font.trimToWidth(uTxt, halfW - 4), barX + 4, by + 35, undoCount > 0 ? 0xFF38BDF8 : 0xFF64748B, false);
            ctx.drawText(font, font.trimToWidth(rTxt, halfW - 4), barX + halfW + 8, by + 35, redoCount > 0 ? 0xFF818CF8 : 0xFF64748B, false);
        }
    }

    private static FlowLayout buildTimelineCard(String text, int bgColor, int borderColor) {
        FlowLayout card = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        card.surface(Surface.flat(bgColor));
        card.padding(Insets.of(2, 6, 2, 6));
        card.margins(Insets.of(1, 0, 1, 0));
        FlowLayout bar = Containers.verticalFlow(Sizing.fixed(2), Sizing.fill(100));
        bar.surface(Surface.flat(borderColor));
        bar.margins(Insets.right(4));
        card.child(w(bar));
        card.child(Components.label(Text.literal(text)).color(Color.ofArgb(0xDDEEEEEE)));
        return card;
    }

    private static String historyRow(String row) {
        int tab = row.indexOf('\t');
        return tab < 0 ? row : row.substring(tab + 1) + " §8" + row.substring(0, tab);
    }
}
