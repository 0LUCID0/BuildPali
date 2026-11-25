package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.iconGrid;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareIconBtn;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squarePrimaryBtn;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel;

/**
 * Single-responsibility panel builder for {@code CLIPBOARD} (Right Library Sidebar):
 * 60fps clipboard stage card, copy/cut/rotate/flip/scale/paste controls, and studio modal launcher.
 */
public final class ClipboardPanelView {

    private ClipboardPanelView() {}

    public static void buildClipboardView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.clip.header").getString()));
        content.child(new LiveClipboardStageCanvas());
        FlowLayout grid = iconGrid(3);
        grid.child(w(squareIconBtn(GuiIconResources.CLIPBOARD, 22, "clip.copy",
                Text.translatable("gui.panel.clip.copy"), b -> ClipboardCommandHelper.sendCopyCommandWithTracking())));
        grid.child(w(squareIconBtn(GuiIconResources.CUT, 22, "clip.cut",
                Text.translatable("gui.panel.clip.cut"), b -> GuiEditorPackets.op("cut"))));
        grid.child(w(squarePrimaryBtn(GuiIconResources.PASTE, 22, "clip.paste",
                Text.translatable("gui.panel.clip.paste"), b -> ClipboardCommandHelper.sendPasteCommand())));
        grid.child(w(squareIconBtn(GuiIconResources.ROTATE, 22, "clip.rotate",
                Text.translatable("gui.panel.clip.rotate"), b -> ClipboardCommandHelper.sendRotateCommand(90))));
        grid.child(w(squareIconBtn(GuiIconResources.FLIP, 22, "clip.flip",
                Text.translatable("gui.panel.clip.flip"), b -> ClipboardCommandHelper.sendFlipCommand("x"))));
        grid.child(w(squareIconBtn(GuiIconResources.EXPAND, 22, "clip.scale_up",
                Text.translatable("gui.panel.clip.scale_up"), b -> GuiEditorPackets.op("clip_scale", 200))));
        grid.child(w(squareIconBtn(GuiIconResources.CONTRACT, 22, "clip.scale_down",
                Text.translatable("gui.panel.clip.scale_down"), b -> GuiEditorPackets.op("clip_scale", 50))));
        grid.child(w(squareIconBtn(GuiIconResources.CODE, 22, "clip.share_code",
                Text.translatable("gui.panel.clip.share_code"), b -> GuiEditorPackets.bpCommand("schem code"))));
        grid.child(w(squareIconBtn(GuiIconResources.HISTORY, 22, "clip.history_modal",
                Text.translatable("gui.clipboard_history.open_btn"), b -> {
                    if (mainScreen != null) mainScreen.modals().openClipboardHistoryModal();
                })));
        grid.child(w(squareIconBtn(GuiIconResources.SETTINGS, 22, "clip.settings",
                Text.translatable("gui.panel.edit.settings_btn"),
                b -> BuildPaliOwoMainScreen.openSettings(BuildPaliSettingsModal.CAT_BUILD, BuildingSettingsPanel.SEC_ENGINE))));
        content.child(grid);
        IoPanelView.clipboardInstallSection(content, onRebuild);
    }

    static final class LiveClipboardStageCanvas extends BaseComponent {
        private static final int H = 44;

        LiveClipboardStageCanvas() {
            this.sizing(Sizing.fill(100), Sizing.fixed(H));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var mc = MinecraftClient.getInstance();
            var font = mc.textRenderer;
            EditorState st = EditorState.get();
            int bx = this.x, by = this.y, bw = this.width;
            int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
            int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
            int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);

            ctx.fill(bx, by, bx + bw, by + H, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            ctx.fill(bx, by, bx + 3, by + H, accent);
            ctx.fill(bx, by + H - 1, bx + bw, by + H, EditorStyle.get(EditorStyle.Token.BORDER));

            GuiIconResources.drawCentered(ctx, GuiIconResources.CLIPBOARD, bx + 6, by + 8, 28, 28, accent);

            int tx = bx + 38;
            int tw = Math.max(20, bw - 42);
            if (st.selectionPos1 != null && st.selectionPos2 != null) {
                int w = Math.abs(st.selectionPos2.getX() - st.selectionPos1.getX()) + 1;
                int h = Math.abs(st.selectionPos2.getY() - st.selectionPos1.getY()) + 1;
                int d = Math.abs(st.selectionPos2.getZ() - st.selectionPos1.getZ()) + 1;
                long vol = (long) w * h * d;
                String volStr = GuiText.tr("gui.panel.sel.vol_format", w, h, d, vol).getString();
                if (font.getWidth(volStr) > tw) {
                    volStr = w + "×" + h + "×" + d + " (" + vol + ")";
                }
                ctx.drawText(font, font.trimToWidth(volStr, tw), tx, by + 8, textCol, false);
                ctx.drawText(font, font.trimToWidth("Rot 90° · Flip X · Scale 2x/0.5x", tw), tx, by + 22, mutedCol, false);
            } else {
                ctx.drawText(font, font.trimToWidth(Text.translatable("gui.panel.region.no_selection").getString(), tw), tx, by + 8, textCol, false);
                ctx.drawText(font, font.trimToWidth("Rot 90° · Flip X · Scale 2x/0.5x", tw), tx, by + 22, mutedCol, false);
            }
        }
    }
}
