package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.common.macro.ActionSequenceStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.JobListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * Single-responsibility 60fps visual canvas components for {@link WorldPanelView}, {@link MonitoringPanelView},
 * and {@link LeftToolPanelView}.
 */
final class WorldTelemetryCanvases {

    private WorldTelemetryCanvases() {}

    /**
     * 60fps Live Animated Rebuild Telemetry Canvas for {@link WorldPanelView}.
     */
    static final class LiveRebuildTelemetryCanvas extends BaseComponent {
        LiveRebuildTelemetryCanvas() {
            this.sizing(Sizing.fill(100), Sizing.fixed(40));
            this.margins(Insets.of(1, 0, 2, 0));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var font = MinecraftClient.getInstance().textRenderer;
            int bx = this.x, by = this.y, bw = this.width, bh = this.height;
            ctx.fill(bx, by, bx + bw, by + bh, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            ctx.drawBorder(bx, by, bw, bh, EditorStyle.get(EditorStyle.Token.BORDER));

            boolean running = AnimatedRebuild.running();
            int rem = AnimatedRebuild.remaining();
            var st = EditorState.get();

            int ix = bx + 4, iy = by + 4;
            ctx.fill(ix, iy, ix + 32, iy + 32, 0xFF0B0E14);
            ctx.drawBorder(ix, iy, 32, 32, running ? 0xFF38BDF8 : 0xFF334155);
            for (int l = 0; l < 4; l++) {
                int ly = iy + 24 - l * 6;
                int lCol = running && ((System.currentTimeMillis() / 180) % 4 == l)
                        ? 0xFFFACC15 : (l == 0 ? 0xFF0284C7 : l == 1 ? 0xFF0EA5E9 : l == 2 ? 0xFF38BDF8 : 0xFF7DD3FC);
                ctx.fill(ix + 5 + l, ly, ix + 27 - l, ly + 4, lCol);
            }

            int rx = ix + 37;
            int rw = Math.max(20, bw - (rx - bx) - 4);
            if (running) {
                String hdr = "▶ Rebuilding (" + rem + " left)";
                ctx.drawText(font, font.trimToWidth(hdr, rw), rx, by + 6, 0xFFFACC15, false);
                String spd = AnimatedRebuild.speed + " blk/tick";
                ctx.drawText(font, font.trimToWidth(spd, rw), rx, by + 17, 0xFF38BDF8, false);
                int barY = by + 29;
                ctx.fill(rx, barY, rx + rw, barY + 6, 0xFF0B0E14);
                int pulseW = Math.max(6, (int) ((rw - 2) * (0.25 + 0.75 * Math.abs(Math.sin(System.currentTimeMillis() / 300.0)))));
                ctx.fill(rx + 1, barY + 1, rx + 1 + pulseW, barY + 5, 0xFF38BDF8);
            } else {
                boolean hasSel = st.selectionPos1 != null && st.selectionPos2 != null;
                String hdr = hasSel ? ("Ready: " + SelectionPanelView.sizeText(st)) : "No Selection";
                if (hasSel && font.getWidth(hdr) > rw) {
                    hdr = SelectionPanelView.sizeText(st);
                }
                ctx.drawText(font, font.trimToWidth(hdr, rw), rx, by + 6, hasSel ? 0xFF4ADE80 : EditorStyle.get(EditorStyle.Token.TEXT_MUTED), false);
                String sub = AnimatedRebuild.speed + " blk/tick";
                ctx.drawText(font, font.trimToWidth(sub, rw), rx, by + 18, 0xFF38BDF8, false);
                ctx.fill(rx, by + 30, rx + rw, by + 34, hasSel ? 0xFF1E3A5F : 0xFF1E2430);
            }
        }
    }

    /**
     * 60fps Live Camera & Waypoint Telemetry Canvas for {@link WorldPanelView}.
     */
    static final class LiveCameraWaypointCanvas extends BaseComponent {
        LiveCameraWaypointCanvas() {
            this.sizing(Sizing.fill(100), Sizing.fixed(38));
            this.margins(Insets.of(1, 0, 2, 0));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var mc = MinecraftClient.getInstance();
            var font = mc.textRenderer;
            int bx = this.x, by = this.y, bw = this.width, bh = this.height;
            ctx.fill(bx, by, bx + bw, by + bh, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            ctx.drawBorder(bx, by, bw, bh, EditorStyle.get(EditorStyle.Token.BORDER));
            ctx.fill(bx, by, bx + 2, by + bh, 0xFFFACC15);

            boolean freeCam = EditorCameraManager.isActive();
            double x = 0, y = 0, z = 0;
            float yaw = 0, pitch = 0;
            if (freeCam) {
                var pos = EditorCameraManager.getInterpolatedPos(partialTicks);
                x = pos.x; y = pos.y; z = pos.z;
                yaw = EditorCameraManager.getYaw(partialTicks);
                pitch = EditorCameraManager.getPitch(partialTicks);
            } else if (mc.player != null) {
                x = mc.player.getX(); y = mc.player.getEyeY(); z = mc.player.getZ();
                yaw = mc.player.getYaw(); pitch = mc.player.getPitch();
            }

            String modeBadge = freeCam ? "CAM" : "PLY";
            int mbW = font.getWidth(modeBadge) + 6;
            ctx.fill(bx + 5, by + 4, bx + 5 + mbW, by + 15, freeCam ? 0xFF1E3A8A : 0xFF1E3A2F);
            ctx.drawText(font, modeBadge, bx + 8, by + 6, freeCam ? 0xFF93C5FD : 0xFF86EFAC, false);

            String coords = String.format(Locale.ROOT, "%.0f, %.0f, %.0f", x, y, z);
            ctx.drawText(font, font.trimToWidth(coords, Math.max(20, bw - mbW - 14)), bx + 8 + mbW, by + 6, EditorStyle.get(EditorStyle.Token.TEXT), false);

            String dir = Direction.fromRotation(yaw).asString().toUpperCase(Locale.ROOT);
            int notesCount = AnnotationStore.list().size();
            int viewsCount = SavedViewStore.list().size();
            String row2 = String.format(Locale.ROOT, "◎ %s (%.0f°/%.0f°) · ✎ %d · ▶ %d",
                    dir.substring(0, 1), MathHelper.wrapDegrees(yaw), pitch, notesCount, viewsCount);
            ctx.drawText(font, font.trimToWidth(row2, Math.max(20, bw - 10)), bx + 6, by + 22, EditorStyle.get(EditorStyle.Token.TEXT_MUTED), false);
        }
    }

    /**
     * 60fps Live Server TPS, JVM Memory, and Active Job Queue Gauge Canvas for {@link MonitoringPanelView}.
     */
    static final class LiveSystemTelemetryCanvas extends BaseComponent {
        LiveSystemTelemetryCanvas() {
            this.sizing(Sizing.fill(100), Sizing.fixed(62));
            this.margins(Insets.of(1, 0, 2, 0));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            JobListStore.requestIfStale(1000);
            var font = MinecraftClient.getInstance().textRenderer;
            int bx = this.x, by = this.y, bw = this.width, bh = this.height;
            ctx.fill(bx, by, bx + bw, by + bh, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            ctx.drawBorder(bx, by, bw, bh, EditorStyle.get(EditorStyle.Token.BORDER));

            double tps = JobListStore.tps();
            double dispTps = tps < 0 ? 20.0 : tps;
            int tpsCol = tps < 0 || tps >= 18.0 ? 0xFF4ADE80 : tps >= 12.0 ? 0xFFFACC15 : 0xFFFB7185;

            Runtime rt = Runtime.getRuntime();
            long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
            long maxMb = Math.max(1, rt.maxMemory() / (1024 * 1024));
            float memRatio = Math.clamp((float) usedMb / maxMb, 0f, 1f);
            int memCol = memRatio < 0.75f ? 0xFF38BDF8 : memRatio < 0.90f ? 0xFFFACC15 : 0xFFFB7185;

            var jobs = JobListStore.jobs();
            int waiting = JobListStore.waiting();

            int padX = bx + 5, barW = Math.max(24, bw - 10);

            String tpsTxt = "TPS " + (tps < 0 ? "20.0" : String.format(Locale.ROOT, "%.1f", tps));
            String jobBadge = jobs.size() + " run · " + waiting + " wait";
            ctx.drawText(font, tpsTxt, padX, by + 4, tpsCol, false);
            int jbW = font.getWidth(jobBadge);
            if (padX + font.getWidth(tpsTxt) + 8 + jbW < bx + bw - 4) {
                ctx.drawText(font, jobBadge, bx + bw - 5 - jbW, by + 4, jobs.isEmpty() ? 0xFF64748B : 0xFFFACC15, false);
            }
            int tBarY = by + 14;
            ctx.fill(padX, tBarY, padX + barW, tBarY + 5, 0xFF0B0E14);
            int tFill = Math.round(barW * Math.clamp((float) (dispTps / 20.0), 0f, 1f));
            ctx.fill(padX, tBarY, padX + tFill, tBarY + 5, tpsCol);

            int memPct = Math.round(memRatio * 100f);
            String memTxt = "MEM " + usedMb + "/" + maxMb + "MB (" + memPct + "%)";
            if (font.getWidth(memTxt) > barW) {
                memTxt = "MEM " + usedMb + "/" + maxMb + "M " + memPct + "%";
            }
            ctx.drawText(font, font.trimToWidth(memTxt, barW), padX, by + 23, 0xFFCBD5E1, false);
            int mBarY = by + 33;
            ctx.fill(padX, mBarY, padX + barW, mBarY + 5, 0xFF0B0E14);
            ctx.fill(padX, mBarY, padX + Math.round(barW * memRatio), mBarY + 5, memCol);

            ctx.fill(padX, by + 42, padX + barW, by + 58, 0xFF0E121B);
            ctx.drawBorder(padX, by + 42, barW, 16, 0xFF1E293B);
            if (!jobs.isEmpty()) {
                var j = jobs.get(0);
                int jFill = Math.round((barW - 2) * Math.clamp(j.percent() / 100f, 0f, 1f));
                ctx.fill(padX + 1, by + 43, padX + 1 + jFill, by + 57, j.paused() ? 0x55FACC15 : 0x552563EB);
                String jLine = "#" + j.number() + " " + j.name() + " " + j.percent() + "% (" + j.blocksPerSecond() + "/s)";
                ctx.drawText(font, font.trimToWidth(jLine, barW - 8), padX + 4, by + 46, 0xFFE2E8F0, false);
            } else {
                String tpsDisp = tps < 0 ? "…" : String.format(Locale.ROOT, "%.1f", tps);
                String idle = GuiText.tr("gui.panel.monitor.perf_line", tpsDisp, usedMb, maxMb).getString();
                if (font.getWidth("● " + idle) > barW - 8) {
                    long pct = maxMb > 0 ? Math.min(100, Math.round(usedMb * 100.0 / maxMb)) : 0;
                    idle = tpsDisp + " TPS · " + pct + "% MEM";
                }
                ctx.drawText(font, font.trimToWidth("● " + idle, barW - 8), padX + 4, by + 46, EditorStyle.get(EditorStyle.Token.TEXT_MUTED), false);
            }
        }
    }

    /**
     * 60fps Action Sequencer Pipeline Tape Canvas for {@link MonitoringPanelView}.
     */
    static final class LiveSequencerTapeCanvas extends BaseComponent {
        LiveSequencerTapeCanvas() {
            this.sizing(Sizing.fill(100), Sizing.fixed(36));
            this.margins(Insets.of(1, 0, 2, 0));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var font = MinecraftClient.getInstance().textRenderer;
            int bx = this.x, by = this.y, bw = this.width, bh = this.height;
            boolean rec = ActionSequenceStore.isRecording();
            ctx.fill(bx, by, bx + bw, by + bh, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            ctx.drawBorder(bx, by, bw, bh, rec ? 0xFFFB7185 : EditorStyle.get(EditorStyle.Token.BORDER));

            var seq = ActionSequenceStore.getActiveSequence();
            int count = seq != null ? seq.getActions().size() : 0;
            int cursor = seq != null ? seq.getStepCursor() : 0;
            String title = seq != null ? GuiText.label(seq.getName()) : "No Sequence";
            String hdr = (rec ? "● REC  " : "▶ ") + title + " (" + (count > 0 ? (cursor + 1) + "/" + count : "0") + ")";
            int hdrCol = rec && ((System.currentTimeMillis() / 400) % 2 == 0) ? 0xFFFB7185 : 0xFFFACC15;
            ctx.drawText(font, font.trimToWidth(hdr, Math.max(20, bw - 10)), bx + 5, by + 4, hdrCol, false);

            int nx = bx + 5, ny = by + 17;
            if (seq == null || count == 0) {
                ctx.drawText(font, font.trimToWidth("Empty pipeline", bw - 10), nx, ny + 3, 0xFF64748B, false);
                return;
            }
            int maxNodes = Math.min(count, Math.max(2, (bw - 12) / 23));
            for (int i = 0; i < maxNodes; i++) {
                int nodeW = 18;
                boolean isCurrent = (i == cursor);
                ctx.fill(nx, ny, nx + nodeW, ny + 14, isCurrent ? 0xFF1E3A5F : 0xFF1E293B);
                ctx.drawBorder(nx, ny, nodeW, 14, isCurrent ? 0xFFFACC15 : 0xFF38BDF8);
                String num = String.valueOf(i + 1);
                ctx.drawText(font, num, nx + (nodeW - font.getWidth(num)) / 2, ny + 3, isCurrent ? 0xFFFACC15 : 0xFF93C5FD, false);
                nx += nodeW;
                if (i < maxNodes - 1 || count > maxNodes) {
                    ctx.fill(nx, ny + 6, nx + 5, ny + 8, 0xFF475569);
                    nx += 5;
                }
            }
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            var seq = ActionSequenceStore.getActiveSequence();
            if (button == 0 && seq != null && !seq.getActions().isEmpty()) {
                int count = seq.getActions().size();
                int maxNodes = Math.min(count, Math.max(2, (this.width - 12) / 23));
                int relX = (int) mouseX - 5;
                int relY = (int) mouseY - 17;
                if (relX >= 0 && relY >= 0 && relY <= 14) {
                    int idx = relX / 23;
                    if (idx >= 0 && idx < maxNodes && (relX % 23) <= 18) {
                        seq.setStepCursor(idx);
                        return true;
                    }
                }
            }
            return super.onMouseDown(mouseX, mouseY, button);
        }
    }

    /**
     * RuleTileGrid-style 2x5 icon tile launcher (58px) shown in the Left Tools dock when no tool is armed.
     */
    static final class WorkStudioLauncherCanvas extends BaseComponent {
        private static final int H = 56, TILE = 20, GAP = 2;

        private record Tile(String icon, String labelKey, boolean studio, Consumer<BuildPaliOwoMainScreen> action) {}

        private static Tile dockOrModal(String icon, String labelKey, Consumer<BuildPaliOwoMainScreen> dockAction) {
            return new Tile(icon, labelKey, false, s -> {
                if (LeftToolPanelView.isCompactScreen(s)) {
                    s.modals().openSection(Text.translatable(labelKey).getString());
                } else {
                    dockAction.accept(s);
                }
            });
        }

        private static final Tile[] TILES = {
            dockOrModal("marquee", "gui.work.selection", LeftToolGlobalActionsView::activateSelectionTool),
            dockOrModal("fill", "gui.work.fill", s -> s.activateRightPanel(DockablePanel.PanelType.OPERATIONS)),
            dockOrModal("lock", "gui.work.mask", s -> s.activateRightPanel(DockablePanel.PanelType.MASK)),
            new Tile("swap", "gui.work.palette_replace", false, s -> s.modals().openSection(Text.translatable("gui.work.palette_replace").getString())),
            dockOrModal("move", "gui.panel.object.header", s -> s.activateRightPanel(DockablePanel.PanelType.OBJECT)),
            new Tile("palette", "gui.dropdown_header.pattern.title", true, s -> s.modals().openPatternModal()),
            new Tile("gradient", "gui.panel.gradient.header", true, s -> s.modals().openMultiGradientModal()),
            dockOrModal("filter_color", "gui.panel.color.header", s -> s.activateRightPanel(DockablePanel.PanelType.COLOR_FILTER)),
            dockOrModal("filter", "gui.panel.prop_filter.header", s -> s.activateRightPanel(DockablePanel.PanelType.PROPERTY_FILTER)),
            new Tile("deform", "gui.panel.edit.distort", true, s -> s.modals().openDeformStudioModal())
        };

        private final BuildPaliOwoMainScreen screen;

        WorkStudioLauncherCanvas(BuildPaliOwoMainScreen screen) {
            this.screen = screen;
            this.sizing(Sizing.fill(100), Sizing.fixed(H));
            this.cursorStyle(CursorStyle.HAND);
        }

        private int tileIndexAt(double relX, double relY) {
            int rowW = 5 * TILE + 4 * GAP;
            int startX = Math.max(2, (width - rowW) / 2);
            for (int i = 0; i < TILES.length; i++) {
                int col = i % 5, row = i / 5;
                int tx = startX + col * (TILE + GAP);
                int ty = 2 + row * (TILE + GAP);
                if (relX >= tx && relX < tx + TILE && relY >= ty && relY < ty + TILE) {
                    return i;
                }
            }
            return -1;
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            super.onMouseDown(mouseX, mouseY, button);
            if (button != 0 || screen == null) return false;
            int idx = tileIndexAt(mouseX, mouseY);
            if (idx >= 0 && idx < TILES.length) {
                TILES[idx].action().accept(screen);
                return true;
            }
            return false;
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var font = MinecraftClient.getInstance().textRenderer;
            int bx = this.x, by = this.y, bw = this.width;
            int rowW = 5 * TILE + 4 * GAP;
            int startX = bx + Math.max(2, (bw - rowW) / 2);
            int hovered = isInBoundingBox(mouseX, mouseY) ? tileIndexAt(mouseX - bx, mouseY - by) : -1;

            int bgIdle = EditorStyle.get(EditorStyle.Token.BUTTON);
            int bgHover = EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED);
            int bgStudio = EditorStyle.get(EditorStyle.Token.CHIP_ARMED);
            int borderIdle = EditorStyle.get(EditorStyle.Token.BORDER);
            int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
            int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
            int textMuted = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);

            for (int i = 0; i < TILES.length; i++) {
                Tile t = TILES[i];
                int col = i % 5, row = i / 5;
                int tx = startX + col * (TILE + GAP);
                int ty = by + 2 + row * (TILE + GAP);
                boolean over = (i == hovered);
                int bg = over ? bgHover : (t.studio() ? bgStudio : bgIdle);
                ctx.fill(tx, ty, tx + TILE, ty + TILE, bg);
                ctx.fill(tx, ty + TILE - 1, tx + TILE, ty + TILE, over ? accent : (t.studio() ? accent : borderIdle));
                int iconTint = over || t.studio() ? textCol : textMuted;
                GuiIconResources.draw(ctx, GuiIconResources.icon16(t.icon()),
                    tx + (TILE - 16) / 2, ty + (TILE - 16) / 2, iconTint);
            }

            if (hovered >= 0) {
                String label = font.trimToWidth(Text.translatable(TILES[hovered].labelKey()).getString(), Math.max(20, bw - 8));
                ctx.drawText(font, label, bx + (bw - font.getWidth(label)) / 2, by + H - 10, accent, false);
            }
        }
    }
}
