package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

import java.util.Locale;
import java.util.function.Supplier;

/**
 * Specialized 60fps preview canvases extracted from {@link InspectorCanvases}
 * for Sign Board and Display Entity inspection.
 */
final class InspectorVisualCanvases {

    private InspectorVisualCanvases() {}

    /**
     * Visual Oak Sign Board preview canvas (38px): shows live sign text from targeted SignBlockEntity in the world,
     * or previews the edited sign lines on a wooden board plate.
     */
    static final class LiveSignBoardCanvas extends BaseComponent {
        private static final int H = 38;
        private final Supplier<String> line1;
        private final Supplier<String> line2;

        LiveSignBoardCanvas(Supplier<String> line1, Supplier<String> line2) {
            this.line1 = line1;
            this.line2 = line2;
            this.sizing(Sizing.fill(100), Sizing.fixed(H));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var mc = MinecraftClient.getInstance();
            var font = mc.textRenderer;
            int bx = this.x, by = this.y, bw = this.width;

            // Oak sign diorama domain palette
            ctx.fill(bx + 4, by + 2, bx + bw - 4, by + H - 6, 0xFF6B4F2E);
            ctx.fill(bx + 5, by + 3, bx + bw - 5, by + H - 7, 0xFF85633A);
            ctx.fill(bx + bw / 2 - 3, by + H - 6, bx + bw / 2 + 3, by + H, 0xFF4E3820);

            String s1 = line1.get();
            String s2 = line2.get();
            BlockPos target = CommandContextHelper.getCrosshairTarget();
            if (mc.world != null && target != null && mc.world.getBlockEntity(target) instanceof SignBlockEntity sign) {
                String w1 = sign.getFrontText().getMessage(0, false).getString();
                String w2 = sign.getFrontText().getMessage(1, false).getString();
                if (!w1.isBlank() || !w2.isBlank()) {
                    s1 = w1;
                    s2 = w2;
                }
            }
            int maxW = Math.max(20, bw - 18);
            String t1 = font.trimToWidth(s1 == null ? "" : s1, maxW);
            String t2 = font.trimToWidth(s2 == null ? "" : s2, maxW);
            ctx.drawText(font, t1, bx + (bw - font.getWidth(t1)) / 2, by + 6, 0xFF1E140A, false);
            ctx.drawText(font, t2, bx + (bw - font.getWidth(t2)) / 2, by + 18, 0xFF1E140A, false);
        }
    }

    /**
     * Interactive Display Entity scale & yaw compass canvas (44px): click on the compass dial to set {@code displayYaw}
     * in 15° steps, and visualizes current scale & content.
     */
    static final class LiveDisplayCompassCanvas extends BaseComponent {
        private static final int H = 44;
        private final Runnable onRebuild;

        LiveDisplayCompassCanvas(Runnable onRebuild) {
            this.onRebuild = onRebuild;
            this.sizing(Sizing.fill(100), Sizing.fixed(H));
            this.cursorStyle(CursorStyle.HAND);
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            super.onMouseDown(mouseX, mouseY, button);
            if (button != 0) return false;
            int cx = 24, cy = H / 2;
            double dx = mouseX - cx, dy = mouseY - cy;
            if (dx * dx + dy * dy <= 22 * 22) {
                double deg = Math.toDegrees(Math.atan2(dx, -dy));
                if (deg < 0) deg += 360;
                int step = ((int) Math.round(deg / 15.0)) % 24;
                EditorState.get().displayYaw = step * 15;
                if (onRebuild != null) onRebuild.run();
                return true;
            }
            return false;
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var mc = MinecraftClient.getInstance();
            var font = mc.textRenderer;
            EditorState st = EditorState.get();
            int bx = this.x, by = this.y, bw = this.width;

            int border = EditorStyle.get(EditorStyle.Token.BORDER);
            int wellBg = EditorStyle.get(EditorStyle.Token.WINDOW_BG);
            int accent = EditorStyle.get(EditorStyle.Token.ACCENT);

            ctx.fill(bx, by, bx + bw, by + H, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            ctx.fill(bx, by + H - 1, bx + bw, by + H, border);

            int cx = bx + 24, cy = by + H / 2;
            int r = 16;
            ctx.fill(cx - r, cy - r, cx + r + 1, cy + r + 1, border);
            ctx.fill(cx - r + 1, cy - r + 1, cx + r, cy + r, wellBg);
            double rad = Math.toRadians(st.displayYaw);
            int px = cx + (int) Math.round(Math.sin(rad) * (r - 3));
            int py = cy - (int) Math.round(Math.cos(rad) * (r - 3));
            ctx.fill(cx - 1, cy - 1, cx + 2, cy + 2, accent);
            ctx.fill(px - 2, py - 2, px + 2, py + 2, EditorStyle.semanticWarningText());

            int rx = bx + 48;
            int rw = Math.max(20, bw - 54);
            String fullLine1 = st.displayKind.toUpperCase(Locale.ROOT) + " · " + String.format(Locale.ROOT, "%.1fx", st.displayScaleTenths / 10f) + " · " + st.displayYaw + "°";
            if (font.getWidth(fullLine1) > rw) {
                String shortKind = st.displayKind.equalsIgnoreCase("block")
                    ? "BLK"
                    : st.displayKind.substring(0, Math.min(3, st.displayKind.length())).toUpperCase(Locale.ROOT);
                fullLine1 = shortKind + " " + String.format(Locale.ROOT, "%.1fx", st.displayScaleTenths / 10f) + " " + st.displayYaw + "°";
            }
            String line1 = font.trimToWidth(fullLine1, rw);
            ctx.drawText(font, line1, rx, by + 6, EditorStyle.get(EditorStyle.Token.TEXT), false);

            int barY = by + 20;
            ctx.fill(rx, barY, rx + rw, barY + 6, wellBg);
            int fillW = (int) Math.round((Math.clamp(st.displayScaleTenths, 1, 40) / 40.0) * rw);
            ctx.fill(rx, barY, rx + fillW, barY + 6, accent);

            String contentLine = font.trimToWidth(st.displayContent == null || st.displayContent.isEmpty() ? "-" : st.displayContent, rw);
            ctx.drawText(font, contentLine, rx, by + 30, EditorStyle.get(EditorStyle.Token.TEXT_MUTED), false);
        }
    }
}
