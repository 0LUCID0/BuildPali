package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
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
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.halfBtnRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.infoLabel;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.separator;

/**
 * Single-responsibility panel builder for {@code BLOCK_VIEWPORT_3D} (Right Inspector Sidebar):
 * 60fps isometric voxel stage, real-time physical property gauge bars (hardness, blast resistance, light, opacity),
 * and 1-click material/mask/selection actions.
 */
public final class BlockViewportPanelView {

    private BlockViewportPanelView() {}

    public static void buildBlockViewport3dView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.viewport3d.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.viewport3d.desc").getString()));

        content.child(new LiveVoxelPhysicsCanvas());

        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.viewport3d.actions_header").getString()));

        content.child(halfBtnRow(
            Text.translatable("gui.panel.viewport3d.use_material").getString(), b -> {
                String id = currentTargetBlockId();
                if (id != null) PalettePanelView.pickBlock(id);
            },
            Text.translatable("gui.panel.viewport3d.use_mask").getString(), b -> {
                String id = currentTargetBlockId();
                if (id != null) {
                    EditCommandHelper.sendGlobalMaskCommand(id);
                    EditorState.get().showToast(Text.translatable("gui.toast.mask_set", id).getString(), false);
                }
            }
        ));

        content.child(halfBtnRow(
            Text.translatable("gui.panel.viewport3d.find_sel").getString(), b -> {
                String id = currentTargetBlockId();
                if (id != null) SelectionCommandHelper.sendSelTrimCommand(id);
            },
            Text.translatable("gui.panel.viewport3d.count_sel").getString(), b -> {
                String id = currentTargetBlockId();
                if (id != null) EditCommandHelper.sendRegionCountCommand(id);
            }
        ));
    }

    private static String currentTargetBlockId() {
        BlockPos target = CommandContextHelper.getCrosshairTarget();
        var mc = MinecraftClient.getInstance();
        if (target == null || mc.world == null) {
            EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
            return null;
        }
        Identifier id = Registries.BLOCK.getId(mc.world.getBlockState(target).getBlock());
        return id.toString();
    }

    private static String yesNo(boolean v) {
        return Text.translatable(v ? "gui.common.yes" : "gui.common.no").getString();
    }

    static final class LiveVoxelPhysicsCanvas extends BaseComponent {
        private static final int H = 88;

        LiveVoxelPhysicsCanvas() {
            this.sizing(Sizing.fill(100), Sizing.fixed(H));
            this.cursorStyle(CursorStyle.HAND);
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            super.onMouseDown(mouseX, mouseY, button);
            if (button == 0 && mouseX < 58) {
                String id = currentTargetBlockId();
                if (id != null) {
                    PalettePanelView.pickBlock(id);
                    return true;
                }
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
            if (mc.world == null || target == null) {
                GuiIconResources.drawCentered(ctx, GuiIconResources.CUBE, bx + 10, by + 24, 32, 32, 0xFF475569);
                String msg = font.trimToWidth(Text.translatable("gui.panel.common.no_target").getString(), Math.max(20, bw - 50));
                ctx.drawText(font, msg, bx + 44, by + (H - 8) / 2, 0xFF8A8A9A, false);
                return;
            }

            BlockState state = mc.world.getBlockState(target);
            Block block = state.getBlock();
            Identifier id = Registries.BLOCK.getId(block);
            float hardness = block.getHardness();
            float blast = block.getBlastResistance();
            int light = state.getLuminance();
            boolean opaque = state.isOpaque();
            boolean solid = state.isSolidBlock(mc.world, target);

            int sx = bx + 5, sy = by + 6, sw = 48, sh = 54;
            ctx.fill(sx, sy, sx + sw, sy + sh, 0xFF0E1118);
            ctx.fill(sx, sy, sx + sw, sy + 1, 0xFF242B3B);
            ctx.fill(sx, sy + sh - 1, sx + sw, sy + sh, 0xFF242B3B);

            if (light > 0) {
                int alpha = Math.min(0x88, 0x18 + light * 7);
                ctx.fill(sx + 6, sy + 6, sx + sw - 6, sy + sh - 12, (alpha << 24) | 0xFACC15);
            }

            int ax = sx + 8, ay = sy + sh - 6;
            ctx.fill(ax, ay - 9, ax + 1, ay, 0xFF4ADE80);
            ctx.fill(ax, ay, ax + 9, ay + 1, 0xFFF87171);
            ctx.fill(ax - 4, ay + 2, ax, ay + 3, 0xFF60A5FA);

            ItemStack stack = new ItemStack(block.asItem());
            if (!stack.isEmpty() && stack.getItem() != Items.AIR) {
                var matrices = ctx.getMatrices();
                matrices.push();
                matrices.translate(sx + 10, sy + 8, 0);
                matrices.scale(1.75f, 1.75f, 1.0f);
                ctx.drawItem(stack, 0, 0);
                matrices.pop();
            } else {
                GuiIconResources.drawCentered(ctx, GuiIconResources.CUBE, sx, sy, sw, sh - 8, 0xFF60A5FA);
            }

            int footerY = by + 64;
            ctx.fill(bx + 4, footerY, bx + bw - 4, by + H - 3, 0xFF1A1E2B);
            String titleLine = font.trimToWidth(block.getName().getString() + " (" + id.getPath() + ")", Math.max(20, bw - 12));
            String posLine = font.trimToWidth(GuiText.tr("gui.common.pos", target.getX(), target.getY(), target.getZ()).getString(), Math.max(20, bw - 12));
            ctx.drawText(font, titleLine, bx + 7, footerY + 2, 0xFFFBBF24, false);
            ctx.drawText(font, posLine, bx + 7, footerY + 12, 0xFF94A3B8, false);

            int gx = bx + 58;
            int gw = Math.max(24, bw - 63);

            String hbLabel = font.trimToWidth(Text.translatable("gui.panel.viewport3d.hardness",
                String.format(Locale.ROOT, "%.1f", hardness), String.format(Locale.ROOT, "%.1f", blast)).getString(), gw);
            ctx.drawText(font, hbLabel, gx, by + 6, 0xFFE2E8F0, false);
            ctx.fill(gx, by + 16, gx + gw, by + 21, 0xFF1E2434);
            double hRatio = hardness < 0 ? 1.0 : Math.clamp(hardness / 50.0, 0.04, 1.0);
            ctx.fill(gx, by + 16, gx + (int) Math.round(gw * hRatio), by + 21, hardness < 0 ? 0xFFA855F7 : 0xFF38BDF8);

            String lightLabel = font.trimToWidth(Text.translatable("gui.panel.viewport3d.light", light + "/15").getString(), gw);
            ctx.drawText(font, lightLabel, gx, by + 25, 0xFFE2E8F0, false);
            ctx.fill(gx, by + 35, gx + gw, by + 40, 0xFF1E2434);
            if (light > 0) {
                int lw = (int) Math.round(gw * (light / 15.0));
                ctx.fill(gx, by + 35, gx + lw, by + 40, 0xFFFACC15);
            }

            String opLabel = font.trimToWidth(Text.translatable("gui.panel.viewport3d.opaque", yesNo(opaque), yesNo(solid)).getString(), gw);
            ctx.fill(gx, by + 45, gx + gw, by + 58, (opaque && solid) ? 0xFF1E3A2F : 0xFF1E2434);
            ctx.drawText(font, opLabel, gx + 3, by + 48, (opaque && solid) ? 0xFF4ADE80 : 0xFF94A3B8, false);
        }
    }
}
