package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.halfBtnRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.separator;

/**
 * Single-responsibility panel builder for {@code REGION_INFO} (Right Inspector Sidebar):
 * 60fps isometric bounding-box wireframe & coordinate telemetry + client-side block composition bar chart.
 */
public final class RegionInfoPanelView {

    private RegionInfoPanelView() {}

    public static void buildRegionInfoView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.region.header").getString()));
        content.child(new LiveRegionWireframeCanvas());
        content.child(new LiveRegionDistributionCanvas());

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.region.actions").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.region.size").getString(), b -> SelectionCommandHelper.sendRegionSizeCommand(),
            Text.translatable("gui.panel.region.center").getString(), b -> SelectionCommandHelper.sendRegionCenterCommand()
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.region.distr").getString(), b -> EditCommandHelper.sendRegionDistrCommand(),
            Text.translatable("gui.panel.region.distr_detail").getString(), b -> EditCommandHelper.sendRegionDistrDetailedCommand()
        ));
    }

    static final class LiveRegionWireframeCanvas extends BaseComponent {
        private static final int H = 68;

        LiveRegionWireframeCanvas() {
            this.sizing(Sizing.fill(100), Sizing.fixed(H));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var mc = MinecraftClient.getInstance();
            var font = mc.textRenderer;
            EditorState st = EditorState.get();
            int bx = this.x, by = this.y, bw = this.width;

            ctx.fill(bx, by, bx + bw, by + H, 0xFF141720);
            ctx.fill(bx, by, bx + bw, by + 1, 0xFF282E3E);
            ctx.fill(bx, by + H - 1, bx + bw, by + H, 0xFF282E3E);

            if (st.selectionPos1 == null || st.selectionPos2 == null) {
                GuiIconResources.drawCentered(ctx, GuiIconResources.icon16("region"), bx + 10, by + 18, 32, 32, 0xFF475569);
                String msg = font.trimToWidth(Text.translatable("gui.panel.region.no_selection").getString(), Math.max(20, bw - 50));
                ctx.drawText(font, msg, bx + 44, by + (H - 8) / 2, 0xFF8A8A9A, false);
                return;
            }

            int w = Math.abs(st.selectionPos2.getX() - st.selectionPos1.getX()) + 1;
            int h = Math.abs(st.selectionPos2.getY() - st.selectionPos1.getY()) + 1;
            int d = Math.abs(st.selectionPos2.getZ() - st.selectionPos1.getZ()) + 1;
            long vol = (long) w * h * d;

            int sx = bx + 5, sy = by + 6, sw = 48, sh = 56;
            ctx.fill(sx, sy, sx + sw, sy + sh, 0xFF0E1118);
            double maxDim = Math.max(1.0, Math.max(w, Math.max(h, d)));
            int boxW = (int) Math.round(10 + (w / maxDim) * 18);
            int boxH = (int) Math.round(10 + (h / maxDim) * 20);
            int depth = (int) Math.round(4 + (d / maxDim) * 8);

            int fx = sx + (sw - boxW - depth) / 2;
            int fy = sy + (sh - boxH + depth) / 2;
            int rx = fx + depth, ry = fy - depth;

            drawRectOutline(ctx, rx, ry, boxW, boxH, 0xFF334155);
            drawRectOutline(ctx, fx, fy, boxW, boxH, 0xFF38BDF8);
            ctx.fill(fx + boxW - 1, fy - 2, rx + boxW, ry + 2, 0xFF475569);
            ctx.fill(fx, fy, fx + 3, fy + 3, 0xFF38BDF8);
            ctx.fill(rx + boxW - 3, ry + boxH - 3, rx + boxW, ry + boxH, 0xFFF43F5E);
            int midX = (fx + rx + boxW) / 2, midY = (fy + ry + boxH) / 2;
            ctx.fill(midX - 1, midY - 1, midX + 2, midY + 2, 0xFFFACC15);

            int tx = bx + 57;
            int tw = Math.max(20, bw - 61);
            int cx = (st.selectionPos1.getX() + st.selectionPos2.getX()) / 2;
            int cy = (st.selectionPos1.getY() + st.selectionPos2.getY()) / 2;
            int cz = (st.selectionPos1.getZ() + st.selectionPos2.getZ()) / 2;

            ctx.drawText(font, font.trimToWidth("§6" + GuiText.tr("gui.panel.sel.vol_format", w, h, d, vol).getString(), tw), tx, by + 6, 0xFFFBBF24, false);
            ctx.drawText(font, font.trimToWidth("§7" + GuiText.tr("gui.panel.sel.pos1_at", st.selectionPos1.getX(), st.selectionPos1.getY(), st.selectionPos1.getZ()).getString(), tw), tx, by + 20, 0xFF94A3B8, false);
            ctx.drawText(font, font.trimToWidth("§7" + GuiText.tr("gui.panel.sel.pos2_at", st.selectionPos2.getX(), st.selectionPos2.getY(), st.selectionPos2.getZ()).getString(), tw), tx, by + 33, 0xFF94A3B8, false);
            ctx.drawText(font, font.trimToWidth("§7" + GuiText.tr("gui.panel.sel.center_at", cx, cy, cz).getString(), tw), tx, by + 46, 0xFF38BDF8, false);
        }

        private static void drawRectOutline(OwoUIDrawContext ctx, int x, int y, int w, int h, int color) {
            ctx.fill(x, y, x + w, y + 1, color);
            ctx.fill(x, y + h - 1, x + w, y + h, color);
            ctx.fill(x, y, x + 1, y + h, color);
            ctx.fill(x + w - 1, y, x + w, y + h, color);
        }
    }

    static final class LiveRegionDistributionCanvas extends BaseComponent {
        private static final int H = 76;
        private static final int[] BAR_COLORS = {0xFF38BDF8, 0xFF4ADE80, 0xFFFBBF24, 0xFFA855F7};

        private record Entry(Block block, String id, String name, int count, double ratio) {}

        private BlockPos lastP1, lastP2;
        private long lastSampleMs;
        private List<Entry> cached = List.of();

        LiveRegionDistributionCanvas() {
            this.sizing(Sizing.fill(100), Sizing.fixed(H));
            this.cursorStyle(CursorStyle.HAND);
        }

        private void refreshIfNeeded() {
            EditorState st = EditorState.get();
            var mc = MinecraftClient.getInstance();
            if (mc.world == null || st.selectionPos1 == null || st.selectionPos2 == null) {
                cached = List.of();
                lastP1 = null;
                lastP2 = null;
                return;
            }
            long now = System.currentTimeMillis();
            if (st.selectionPos1.equals(lastP1) && st.selectionPos2.equals(lastP2) && (now - lastSampleMs) < 1500) {
                return;
            }
            lastP1 = st.selectionPos1;
            lastP2 = st.selectionPos2;
            lastSampleMs = now;

            int minX = Math.min(lastP1.getX(), lastP2.getX()), maxX = Math.max(lastP1.getX(), lastP2.getX());
            int minY = Math.min(lastP1.getY(), lastP2.getY()), maxY = Math.max(lastP1.getY(), lastP2.getY());
            int minZ = Math.min(lastP1.getZ(), lastP2.getZ()), maxZ = Math.max(lastP1.getZ(), lastP2.getZ());
            long totalVol = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
            int step = (int) Math.max(1, Math.cbrt(totalVol / 2048.0));

            Map<Block, Integer> counts = new HashMap<>();
            int sampled = 0;
            BlockPos.Mutable mpos = new BlockPos.Mutable();
            for (int x = minX; x <= maxX; x += step) {
                for (int y = minY; y <= maxY; y += step) {
                    for (int z = minZ; z <= maxZ; z += step) {
                        mpos.set(x, y, z);
                        var b = mc.world.getBlockState(mpos).getBlock();
                        if (!mc.world.getBlockState(mpos).isAir()) {
                            counts.merge(b, 1, Integer::sum);
                            sampled++;
                        }
                    }
                }
            }
            final int totalNonAir = Math.max(1, sampled);
            cached = counts.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(4)
                .map(e -> {
                    var b = e.getKey();
                    var id = Registries.BLOCK.getId(b).toString();
                    return new Entry(b, id, b.getName().getString(), e.getValue(), e.getValue() / (double) totalNonAir);
                })
                .toList();
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            super.onMouseDown(mouseX, mouseY, button);
            if (button != 0 || cached.isEmpty()) return false;
            int row = (int) ((mouseY - 2) / 18);
            if (row >= 0 && row < cached.size()) {
                PalettePanelView.pickBlock(cached.get(row).id());
                return true;
            }
            return false;
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            refreshIfNeeded();
            var mc = MinecraftClient.getInstance();
            var font = mc.textRenderer;
            int bx = this.x, by = this.y, bw = this.width;

            ctx.fill(bx, by, bx + bw, by + H, 0xFF14161D);
            if (cached.isEmpty()) {
                String msg = font.trimToWidth(Text.translatable("gui.panel.region.distr").getString() + ": -", Math.max(20, bw - 12));
                ctx.drawText(font, msg, bx + 6, by + (H - 8) / 2, 0xFF64748B, false);
                return;
            }

            for (int i = 0; i < cached.size(); i++) {
                Entry e = cached.get(i);
                int ry = by + 2 + i * 18;
                int barColor = BAR_COLORS[i % BAR_COLORS.length];

                var stack = new ItemStack(e.block().asItem());
                if (!stack.isEmpty() && stack.getItem() != Items.AIR) {
                    var matrices = ctx.getMatrices();
                    matrices.push();
                    matrices.translate(bx + 3, ry + 1, 0);
                    matrices.scale(0.85f, 0.85f, 1.0f);
                    ctx.drawItem(stack, 0, 0);
                    matrices.pop();
                } else {
                    ctx.fill(bx + 5, ry + 4, bx + 15, ry + 14, barColor);
                }

                int barX = bx + 20;
                int barW = Math.max(24, bw - 24);
                String pctStr = String.format(Locale.ROOT, "%.0f%%", e.ratio() * 100.0);
                int pctW = font.getWidth(pctStr);

                ctx.drawText(font, font.trimToWidth(e.name(), Math.max(16, barW - pctW - 4)), barX, ry + 1, 0xFFE2E8F0, false);
                ctx.drawText(font, pctStr, barX + barW - pctW, ry + 1, barColor, false);

                ctx.fill(barX, ry + 11, barX + barW, ry + 15, 0xFF1E2434);
                int fillW = (int) Math.round(barW * Math.clamp(e.ratio(), 0.03, 1.0));
                ctx.fill(barX, ry + 11, barX + fillW, ry + 15, barColor);
            }
        }
    }
}
