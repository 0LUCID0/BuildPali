package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.fullWidthBtn;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.halfBtnRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;

/**
 * Single-responsibility panel builder for {@code CLIPBOARD} (Right Library Sidebar):
 * 60fps clipboard stage card, copy/cut/rotate/flip/scale/paste controls, and studio modal launcher.
 */
public final class ClipboardPanelView {

    private ClipboardPanelView() {}

    public static void buildClipboardView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.clip.header").getString()));
        content.child(new LiveClipboardStageCanvas());
        content.child(halfBtnRow(
            Text.translatable("gui.panel.clip.copy").getString(), b -> ClipboardCommandHelper.sendCopyCommandWithTracking(),
            Text.translatable("gui.panel.clip.cut").getString(), b -> GuiEditorPackets.op("cut")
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
        content.child(fullWidthBtn("★ " + Text.translatable("gui.clipboard_history.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openClipboardHistoryModal();
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD, dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel.SEC_ENGINE)));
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

            ctx.fill(bx, by, bx + bw, by + H, 0xFF141720);
            ctx.fill(bx, by, bx + 3, by + H, 0xFF38BDF8);
            ctx.fill(bx, by + H - 1, bx + bw, by + H, 0xFF282E3E);

            GuiIconResources.drawCentered(ctx, GuiIconResources.CLIPBOARD, bx + 6, by + 8, 28, 28, 0xFF60A5FA);

            int tx = bx + 38;
            int tw = Math.max(20, bw - 42);
            if (st.selectionPos1 != null && st.selectionPos2 != null) {
                int w = Math.abs(st.selectionPos2.getX() - st.selectionPos1.getX()) + 1;
                int h = Math.abs(st.selectionPos2.getY() - st.selectionPos1.getY()) + 1;
                int d = Math.abs(st.selectionPos2.getZ() - st.selectionPos1.getZ()) + 1;
                long vol = (long) w * h * d;
                ctx.drawText(font, font.trimToWidth(GuiText.tr("gui.panel.sel.vol_format", w, h, d, vol).getString(), tw), tx, by + 8, 0xFFFBBF24, false);
                ctx.drawText(font, font.trimToWidth("↻ 90° · ⇄ Flip X · ⤢ 2x / 0.5x", tw), tx, by + 22, 0xFF94A3B8, false);
            } else {
                ctx.drawText(font, font.trimToWidth(Text.translatable("gui.panel.region.no_selection").getString(), tw), tx, by + 8, 0xFF94A3B8, false);
                ctx.drawText(font, font.trimToWidth("↻ 90° · ⇄ Flip X · ⤢ 2x / 0.5x", tw), tx, by + 22, 0xFF64748B, false);
            }
        }
    }
}
