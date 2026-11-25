package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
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

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.iconRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.separator;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareIconBtn;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;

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
        FlowLayout actionRow = iconRow(4);
        actionRow.child(w(squareIconBtn(GuiIconResources.RULER, 22, "panel.region.size",
            Text.translatable("gui.panel.region.size"), b -> SelectionCommandHelper.sendRegionSizeCommand())));
        actionRow.child(w(squareIconBtn(GuiIconResources.CENTER, 22, "panel.region.center",
            Text.translatable("gui.panel.region.center"), b -> SelectionCommandHelper.sendRegionCenterCommand())));
        actionRow.child(w(squareIconBtn(GuiIconResources.PALETTE, 22, "panel.region.distr",
            Text.translatable("gui.panel.region.distr"), b -> EditCommandHelper.sendRegionDistrCommand())));
        actionRow.child(w(squareIconBtn(GuiIconResources.LIST_VIEW, 22, "panel.region.distr_detail",
            Text.translatable("gui.panel.region.distr_detail"), b -> EditCommandHelper.sendRegionDistrDetailedCommand())));
        content.child(actionRow);
    }

    static final class LiveRegionWireframeCanvas extends BaseComponent {
        private static final int H = 78;

        LiveRegionWireframeCanvas() {
            this.sizing(Sizing.fill(100), Sizing.fixed(H));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var mc = MinecraftClient.getInstance();
            var font = mc.textRenderer;
            EditorState st = EditorState.get();
            int bx = this.x, by = this.y, bw = this.width;

            int secBg = EditorStyle.get(EditorStyle.Token.SECTION_BG);
            int borderCol = EditorStyle.get(EditorStyle.Token.BORDER);
            int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);

            ctx.fill(bx, by, bx + bw, by + H, secBg);
            ctx.fill(bx, by, bx + bw, by + 1, borderCol);
            ctx.fill(bx, by + H - 1, bx + bw, by + H, borderCol);

            if (st.selectionPos1 == null || st.selectionPos2 == null) {
                GuiIconResources.drawCentered(ctx, GuiIconResources.icon16("region"), bx + 10, by + 18, 32, 32, mutedCol);
                BPViewBuilder.drawWrappedCanvasText(
                    ctx, font, Text.translatable("gui.panel.region.no_selection").getString(),
                    bx + 44, by + 4, Math.max(20, bw - 50), H - 8, mutedCol);
                return;
            }

            int w = Math.abs(st.selectionPos2.getX() - st.selectionPos1.getX()) + 1;
            int h = Math.abs(st.selectionPos2.getY() - st.selectionPos1.getY()) + 1;
            int d = Math.abs(st.selectionPos2.getZ() - st.selectionPos1.getZ()) + 1;
            long vol = (long) w * h * d;
            boolean compact = bw < 165;

            int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
            int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
            int wellBg = EditorStyle.get(EditorStyle.Token.WINDOW_BG);

            int sx = bx + 5, sy = by + 6;
            int sw = compact ? 36 : 48;
            int sh = compact ? 30 : 56;
            ctx.fill(sx, sy, sx + sw, sy + sh, wellBg);
            double maxDim = Math.max(1.0, Math.max(w, Math.max(h, d)));
            int boxW = (int) Math.round(8 + (w / maxDim) * (compact ? 14 : 18));
            int boxH = (int) Math.round(8 + (h / maxDim) * (compact ? 12 : 20));
            int depth = (int) Math.round(3 + (d / maxDim) * (compact ? 6 : 8));

            int fx = sx + (sw - boxW - depth) / 2;
            int fy = sy + (sh - boxH + depth) / 2;
            int rx = fx + depth, ry = fy - depth;

            drawRectOutline(ctx, rx, ry, boxW, boxH, borderCol);
            drawRectOutline(ctx, fx, fy, boxW, boxH, accent);
            ctx.fill(fx + boxW - 1, fy - 2, rx + boxW, ry + 2, mutedCol);
            ctx.fill(fx, fy, fx + 3, fy + 3, accent);
            ctx.fill(rx + boxW - 3, ry + boxH - 3, rx + boxW, ry + boxH, EditorStyle.semanticDangerText());
            int midX = (fx + rx + boxW) / 2, midY = (fy + ry + boxH) / 2;
            ctx.fill(midX - 1, midY - 1, midX + 2, midY + 2, EditorStyle.semanticWarningText());

            int cx = (st.selectionPos1.getX() + st.selectionPos2.getX()) / 2;
            int cy = (st.selectionPos1.getY() + st.selectionPos2.getY()) / 2;
            int cz = (st.selectionPos1.getZ() + st.selectionPos2.getZ()) / 2;

            if (compact) {
                int rx2 = bx + 45;
                int rtw = Math.max(20, bw - 49);
                ctx.drawText(font, font.trimToWidth(w + "×" + h + "×" + d, rtw), rx2, by + 7, textCol, false);
                ctx.drawText(font, font.trimToWidth(vol + " blk", rtw), rx2, by + 19, mutedCol, false);

                int ftw = Math.max(20, bw - 10);
                String p1 = "P1: " + st.selectionPos1.getX() + "," + st.selectionPos1.getY() + "," + st.selectionPos1.getZ();
                String p2 = "P2: " + st.selectionPos2.getX() + "," + st.selectionPos2.getY() + "," + st.selectionPos2.getZ();
                String pc = "C: " + cx + "," + cy + "," + cz;
                ctx.drawText(font, font.trimToWidth(p1, ftw), bx + 5, by + 40, mutedCol, false);
                ctx.drawText(font, font.trimToWidth(p2, ftw), bx + 5, by + 52, mutedCol, false);
                ctx.drawText(font, font.trimToWidth(pc, ftw), bx + 5, by + 64, accent, false);
            } else {
                int tx = bx + 57;
                int tw = Math.max(20, bw - 61);
                ctx.drawText(font, font.trimToWidth(GuiText.tr("gui.panel.sel.vol_format", w, h, d, vol).getString(), tw), tx, by + 6, textCol, false);
                ctx.drawText(font, font.trimToWidth(GuiText.tr("gui.panel.sel.pos1_at", st.selectionPos1.getX(), st.selectionPos1.getY(), st.selectionPos1.getZ()).getString(), tw), tx, by + 20, mutedCol, false);
                ctx.drawText(font, font.trimToWidth(GuiText.tr("gui.panel.sel.pos2_at", st.selectionPos2.getX(), st.selectionPos2.getY(), st.selectionPos2.getZ()).getString(), tw), tx, by + 33, mutedCol, false);
                ctx.drawText(font, font.trimToWidth(GuiText.tr("gui.panel.sel.center_at", cx, cy, cz).getString(), tw), tx, by + 46, accent, false);
            }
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

        private static int barColor(int idx) {
            return switch (idx % 4) {
                case 0 -> EditorStyle.get(EditorStyle.Token.ACCENT);
                case 1 -> EditorStyle.semanticSuccessText();
                case 2 -> EditorStyle.semanticWarningText();
                default -> EditorStyle.semanticDangerText();
            };
        }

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

            ctx.fill(bx, by, bx + bw, by + H, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            if (cached.isEmpty()) {
                String msg = font.trimToWidth(Text.translatable("gui.panel.region.distr").getString() + ": -", Math.max(20, bw - 12));
                ctx.drawText(font, msg, bx + 6, by + (H - 8) / 2, EditorStyle.get(EditorStyle.Token.TEXT_MUTED), false);
                return;
            }

            int barTrack = EditorStyle.get(EditorStyle.Token.WINDOW_BG);
            for (int i = 0; i < cached.size(); i++) {
                Entry e = cached.get(i);
                int ry = by + 2 + i * 18;
                int barColor = barColor(i);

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

                ctx.drawText(font, font.trimToWidth(e.name(), Math.max(16, barW - pctW - 4)), barX, ry + 1, EditorStyle.get(EditorStyle.Token.TEXT), false);
                ctx.drawText(font, pctStr, barX + barW - pctW, ry + 1, barColor, false);

                ctx.fill(barX, ry + 11, barX + barW, ry + 15, barTrack);
                int fillW = (int) Math.round(barW * Math.clamp(e.ratio(), 0.03, 1.0));
                ctx.fill(barX, ry + 11, barX + fillW, ry + 15, barColor);
            }
        }
    }
}
