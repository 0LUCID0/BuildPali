package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Single-responsibility 60fps visual canvas components for {@link EntityManagerPanelView}:
 * top-down 2D Entity Radar with interactive category breakdown, and Armor Stand joint picker mannequin.
 */
final class EntityInspectorCanvases {

    private static final String[] FILTERS = {"all", "monsters", "animals", "items", "displays"};
    private static final int[] FILTER_COLORS = {0xFF60A5FA, 0xFFEF4444, 0xFF4ADE80, 0xFFFACC15, 0xFFA855F7};

    private EntityInspectorCanvases() {}

    static final class LiveEntityRadarCanvas extends BaseComponent {
        private static final int H = 80;
        private final IntSupplier scanRadius;
        private final Supplier<String> filterType;
        private final Consumer<String> onSelectFilter;

        LiveEntityRadarCanvas(IntSupplier scanRadius, Supplier<String> filterType, Consumer<String> onSelectFilter) {
            this.scanRadius = scanRadius;
            this.filterType = filterType;
            this.onSelectFilter = onSelectFilter;
            this.sizing(Sizing.fill(100), Sizing.fixed(H));
            this.cursorStyle(CursorStyle.HAND);
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            super.onMouseDown(mouseX, mouseY, button);
            if (button == 0 && mouseX >= 62 && mouseY >= 14) {
                int idx = Math.clamp((int) ((mouseY - 14) / 12), 0, FILTERS.length - 1);
                onSelectFilter.accept(FILTERS[idx]);
                String label = Text.translatable("gui.panel.entity.filter." + FILTERS[idx]).getString();
                EditorState.get().showToast(Text.translatable("gui.panel.entity.filter_selected", label).getString(), false);
                return true;
            }
            return false;
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var mc = MinecraftClient.getInstance();
            var font = mc.textRenderer;
            int bx = this.x, by = this.y, bw = this.width;
            String curFilter = filterType.get();

            int borderCol = dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.get(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.BORDER);
            ctx.fill(bx, by, bx + bw, by + H, dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.get(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.SECTION_BG));
            ctx.fill(bx, by, bx + bw, by + 1, borderCol);
            ctx.fill(bx, by + H - 1, bx + bw, by + H, borderCol);

            BlockPos center = CommandContextHelper.getCrosshairTarget();
            if (center == null && mc.player != null) center = mc.player.getBlockPos();

            int rx = bx + 5, ry = by + 18, rw = 52, rh = 52;
            int rcx = rx + rw / 2, rcy = ry + rh / 2;
            ctx.fill(rx, ry, rx + rw, ry + rh, 0xFF0B0E14);
            ctx.fill(rx, ry, rx + rw, ry + 1, 0xFF1E293B);
            ctx.fill(rx, ry + rh - 1, rx + rw, ry + rh, 0xFF1E293B);
            ctx.fill(rx + 2, rcy, rx + rw - 2, rcy + 1, 0xFF1E293B);
            ctx.fill(rcx, ry + 2, rcx + 1, ry + rh - 2, 0xFF1E293B);
            drawBoxOutline(ctx, rcx - 12, rcy - 12, 25, 25, 0xFF192231);

            int[] counts = new int[5];
            if (mc.world != null && center != null) {
                double rad = Math.max(2, scanRadius.getAsInt());
                List<Entity> list = mc.world.getOtherEntities(mc.player, new Box(center).expand(rad));
                for (Entity e : list) {
                    if (e instanceof PlayerEntity) continue;
                    int cat = classify(e);
                    counts[0]++;
                    if (cat >= 1 && cat < counts.length) counts[cat]++;

                    boolean match = "all".equals(curFilter)
                        || (cat == 1 && "monsters".equals(curFilter))
                        || (cat == 2 && "animals".equals(curFilter))
                        || (cat == 3 && "items".equals(curFilter))
                        || (cat == 4 && "displays".equals(curFilter));

                    double dx = (e.getX() - center.getX()) / rad;
                    double dz = (e.getZ() - center.getZ()) / rad;
                    int px = rcx + (int) Math.round(Math.clamp(dx, -0.92, 0.92) * (rw / 2.0 - 3));
                    int py = rcy + (int) Math.round(Math.clamp(dz, -0.92, 0.92) * (rh / 2.0 - 3));
                    int col = FILTER_COLORS[cat];
                    if (!match) col = (0x55 << 24) | (col & 0x00FFFFFF);
                    ctx.fill(px - 1, py - 1, px + 2, py + 2, col);
                }
            }
            ctx.fill(rcx - 1, rcy - 1, rcx + 2, rcy + 2, 0xFFFFFFFF);

            String posLine = center != null
                ? GuiText.tr("gui.panel.entity.target_pos", center.getX(), center.getY(), center.getZ()).getString()
                : Text.translatable("gui.panel.common.no_target").getString();
            if (center != null && font.getWidth(posLine) > bw - 10) {
                posLine = "@ " + center.getX() + ", " + center.getY() + ", " + center.getZ();
            }
            ctx.drawText(font, font.trimToWidth(posLine, bw - 10), bx + 5, by + 4, dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Canvas.GAUGE_AMBER, false);

            int lx = bx + 62;
            int lw = Math.max(24, bw - 66);
            for (int i = 0; i < FILTERS.length; i++) {
                int fy = by + 15 + i * 12;
                boolean active = FILTERS[i].equals(curFilter);
                ctx.fill(lx, fy, lx + lw, fy + 11, active ? 0xFF1E293B : 0xFF141720);
                ctx.fill(lx, fy, lx + 2, fy + 11, FILTER_COLORS[i]);
                String name = Text.translatable("gui.panel.entity.filter." + FILTERS[i]).getString();
                String cntStr = String.valueOf(counts[i]);
                int cntW = font.getWidth(cntStr);
                ctx.drawText(font, font.trimToWidth(name, Math.max(12, lw - cntW - 8)), lx + 5, fy + 2,
                    active ? 0xFFFFFFFF : 0xFF94A3B8, false);
                ctx.drawText(font, cntStr, lx + lw - cntW - 2, fy + 2, FILTER_COLORS[i], false);
            }
        }

        private static int classify(Entity e) {
            if (e instanceof Monster) return 1;
            if (e instanceof PassiveEntity) return 2;
            if (e instanceof ItemEntity) return 3;
            if (e instanceof DisplayEntity || e instanceof ArmorStandEntity) return 4;
            return 0;
        }

        private static void drawBoxOutline(OwoUIDrawContext ctx, int x, int y, int w, int h, int col) {
            ctx.fill(x, y, x + w, y + 1, col);
            ctx.fill(x, y + h - 1, x + w, y + h, col);
            ctx.fill(x, y, x + 1, y + h, col);
            ctx.fill(x + w - 1, y, x + w, y + h, col);
        }
    }

    static final class LiveArmorStandMannequinCanvas extends BaseComponent {
        private static final int H = 54;
        private final IntSupplier selectedJoint;
        private final IntConsumer onSelectJoint;
        private final Supplier<int[]> jointPitches;
        private final Runnable onRebuild;

        LiveArmorStandMannequinCanvas(IntSupplier selectedJoint, IntConsumer onSelectJoint,
                                      Supplier<int[]> jointPitches, Runnable onRebuild) {
            this.selectedJoint = selectedJoint;
            this.onSelectJoint = onSelectJoint;
            this.jointPitches = jointPitches;
            this.onRebuild = onRebuild;
            this.sizing(Sizing.fill(100), Sizing.fixed(H));
            this.cursorStyle(CursorStyle.HAND);
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            super.onMouseDown(mouseX, mouseY, button);
            if (button == 0 && width > 0) {
                int idx = Math.clamp((int) (mouseX * 6 / width), 0, 5);
                onSelectJoint.accept(idx);
                if (onRebuild != null) onRebuild.run();
                return true;
            }
            return false;
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var mc = MinecraftClient.getInstance();
            var font = mc.textRenderer;
            int bx = this.x, by = this.y, bw = this.width;
            int curJoint = selectedJoint.getAsInt();
            int[] pitches = jointPitches.get();

            ctx.fill(bx, by, bx + bw, by + H, 0xFF141720);
            String[] keys = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};
            int colW = Math.max(14, bw / 6);

            for (int i = 0; i < 6; i++) {
                int cx = bx + i * colW;
                boolean sel = (i == curJoint);
                ctx.fill(cx + 1, by + 2, cx + colW - 1, by + H - 14, sel ? 0xFF1E3A8A : 0xFF1A1E29);
                if (sel) ctx.fill(cx + 1, by + H - 15, cx + colW - 1, by + H - 14, 0xFFFFD84A);

                String name = font.trimToWidth(Text.translatable("gui.panel.entity.joint." + keys[i]).getString(), colW - 4);
                ctx.drawText(font, name, cx + (colW - font.getWidth(name)) / 2, by + 6, sel ? 0xFFFFD84A : 0xFF94A3B8, false);

                String deg = pitches[i] + "°";
                ctx.drawText(font, font.trimToWidth(deg, colW - 2), cx + (colW - font.getWidth(deg)) / 2, by + 22,
                    sel ? 0xFFFFFFFF : 0xFF60A5FA, false);
            }

            String activeJointName = Text.translatable("gui.panel.entity.joint." + keys[Math.clamp(curJoint, 0, 5)]).getString();
            ctx.drawText(font, font.trimToWidth("▶ " + activeJointName, bw - 8), bx + 4, by + H - 11, 0xFFFFD84A, false);
        }
    }
}
