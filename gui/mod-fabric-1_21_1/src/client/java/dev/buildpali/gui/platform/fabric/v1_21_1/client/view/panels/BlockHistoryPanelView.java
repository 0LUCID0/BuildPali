package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.fullWidthBtn;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.halfBtnRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.infoLabel;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.separator;

/**
 * Single-responsibility panel builder for {@code BLOCK_HISTORY} (Right Inspector Sidebar):
 * 60fps crosshair target & time-window / radius scrubber canvas + block audit & rollback actions.
 */
public final class BlockHistoryPanelView {

    private static int blockHistMinutes = 60;
    private static int blockHistRadius = 5;

    private BlockHistoryPanelView() {}

    public static void buildBlockHistoryView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.block_hist.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.block_hist.desc").getString()));

        content.child(new LiveBlockHistoryScrubberCanvas());

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.block_hist.actions_header").getString()));

        content.child(fullWidthBtn(Text.translatable("gui.panel.block_hist.inspect").getString(), b -> {
            BlockPos target = requireCrosshairTarget();
            if (target != null) {
                ClipboardCommandHelper.sendHistoryFindCommand(0, 60 * 24 * 7, target);
            }
        }));

        content.child(halfBtnRow(
            Text.translatable("gui.panel.block_hist.rollback_1h").getString(), b -> {
                BlockPos target = requireCrosshairTarget();
                if (target != null) {
                    ClipboardCommandHelper.sendHistoryRestoreCommand(false, blockHistMinutes, 0, target);
                }
            },
            Text.translatable("gui.panel.block_hist.restore_1h").getString(), b -> {
                BlockPos target = requireCrosshairTarget();
                if (target != null) {
                    ClipboardCommandHelper.sendHistoryRestoreCommand(true, blockHistMinutes, 0, target);
                }
            }
        ));

        content.child(fullWidthBtn(Text.translatable("gui.panel.block_hist.scan_radius").getString(), b -> {
            BlockPos target = requireCrosshairTarget();
            if (target != null) {
                ClipboardCommandHelper.sendHistoryFindCommand(blockHistRadius, blockHistMinutes, target);
            }
        }));

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.block_hist.region_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.block_hist.rollback_sel").getString(), b -> ClipboardCommandHelper.sendHistoryRestoreCommand(false, blockHistMinutes, 0, null),
            Text.translatable("gui.panel.block_hist.restore_sel").getString(), b -> ClipboardCommandHelper.sendHistoryRestoreCommand(true, blockHistMinutes, 0, null)
        ));
    }

    private static BlockPos requireCrosshairTarget() {
        BlockPos target = CommandContextHelper.getCrosshairTarget();
        if (target == null) {
            EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
        }
        return target;
    }

    static final class LiveBlockHistoryScrubberCanvas extends BaseComponent {
        private static final int H = 66;
        private static final int[] TIME_MINS = {15, 60, 360, 1440, 10080};
        private static final String[] TIME_LABELS = {"15m", "1h", "6h", "24h", "7d"};
        private static final int[] RADII = {1, 5, 10, 20};
        private static final String[] RADIUS_LABELS = {"1m", "5m", "10m", "20m"};

        LiveBlockHistoryScrubberCanvas() {
            this.sizing(Sizing.fill(100), Sizing.fixed(H));
            this.cursorStyle(CursorStyle.HAND);
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            super.onMouseDown(mouseX, mouseY, button);
            if (button != 0 || width <= 0) return false;
            if (mouseY >= 34 && mouseY < 49) {
                int idx = Math.clamp((int) (mouseX * TIME_MINS.length / width), 0, TIME_MINS.length - 1);
                blockHistMinutes = TIME_MINS[idx];
                return true;
            }
            if (mouseY >= 50 && mouseY < H) {
                int idx = Math.clamp((int) (mouseX * RADII.length / width), 0, RADII.length - 1);
                blockHistRadius = RADII[idx];
                return true;
            }
            return false;
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var mc = MinecraftClient.getInstance();
            var font = mc.textRenderer;
            int bx = this.x, by = this.y, bw = this.width;

            ctx.fill(bx, by, bx + bw, by + H, 0xFF141720);
            ctx.fill(bx, by, bx + bw, by + 1, 0xFF282E3E);
            ctx.fill(bx, by + H - 1, bx + bw, by + H, 0xFF282E3E);

            BlockPos target = CommandContextHelper.getCrosshairTarget();
            if (target != null && mc.world != null) {
                var state = mc.world.getBlockState(target);
                var block = state.getBlock();
                ctx.fill(bx, by, bx + 3, by + 32, 0xFF38BDF8);
                var stack = new ItemStack(block.asItem());
                if (!stack.isEmpty() && stack.getItem() != Items.AIR) {
                    ctx.drawItem(stack, bx + 8, by + 8);
                } else {
                    GuiIconResources.draw(ctx, GuiIconResources.HISTORY, bx + 8, by + 8, 0xFF38BDF8);
                }
                int tx = bx + 28;
                int tw = Math.max(20, bw - 32);
                ctx.drawText(font, font.trimToWidth("§6" + block.getName().getString(), tw), tx, by + 5, 0xFFFBBF24, false);
                ctx.drawText(font, font.trimToWidth("§7" + GuiText.tr("gui.common.pos", target.getX(), target.getY(), target.getZ()).getString(), tw), tx, by + 17, 0xFF94A3B8, false);
            } else {
                ctx.fill(bx, by, bx + 3, by + 32, 0xFF475569);
                GuiIconResources.draw(ctx, GuiIconResources.HISTORY, bx + 8, by + 8, 0xFF64748B);
                ctx.drawText(font, font.trimToWidth(Text.translatable("gui.panel.common.no_target").getString(), Math.max(20, bw - 32)), bx + 28, by + 12, 0xFF8A8A9A, false);
            }

            int tColW = Math.max(12, bw / TIME_MINS.length);
            for (int i = 0; i < TIME_MINS.length; i++) {
                int cx = bx + i * tColW;
                boolean active = (blockHistMinutes == TIME_MINS[i]);
                ctx.fill(cx + 1, by + 34, cx + tColW - 1, by + 48, active ? 0xFF1E3A8A : 0xFF1B1F2C);
                if (active) ctx.fill(cx + 1, by + 47, cx + tColW - 1, by + 48, 0xFF60A5FA);
                String lbl = TIME_LABELS[i];
                ctx.drawText(font, lbl, cx + (tColW - font.getWidth(lbl)) / 2, by + 37, active ? 0xFFE2E8F0 : 0xFF64748B, false);
            }

            int rColW = Math.max(16, bw / RADII.length);
            for (int i = 0; i < RADII.length; i++) {
                int cx = bx + i * rColW;
                boolean active = (blockHistRadius == RADII[i]);
                ctx.fill(cx + 1, by + 50, cx + rColW - 1, by + 64, active ? 0xFF1E3A2F : 0xFF1B1F2C);
                if (active) ctx.fill(cx + 1, by + 63, cx + rColW - 1, by + 64, 0xFF4ADE80);
                String lbl = "R:" + RADIUS_LABELS[i];
                ctx.drawText(font, font.trimToWidth(lbl, rColW - 2), cx + (rColW - font.getWidth(lbl)) / 2, by + 53, active ? 0xFF86EFAC : 0xFF64748B, false);
            }
        }
    }
}
