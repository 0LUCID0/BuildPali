package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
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
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.iconRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.infoLabel;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.separator;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareIconBtn;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;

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

        FlowLayout actionRow = iconRow(4);
        actionRow.child(w(squareIconBtn(GuiIconResources.EYEDROPPER, 22, "panel.viewport3d.use_material",
            Text.translatable("gui.panel.viewport3d.use_material"), b -> {
                String id = currentTargetBlockId();
                if (id != null) PalettePanelView.pickBlock(id);
            })));
        actionRow.child(w(squareIconBtn(GuiIconResources.FILTER, 22, "panel.viewport3d.use_mask",
            Text.translatable("gui.panel.viewport3d.use_mask"), b -> {
                String id = currentTargetBlockId();
                if (id != null) {
                    EditCommandHelper.sendGlobalMaskCommand(id);
                    EditorState.get().showToast(Text.translatable("gui.toast.mask_set", id).getString(), false);
                }
            })));
        actionRow.child(w(squareIconBtn(GuiIconResources.SEARCH, 22, "panel.viewport3d.find_sel",
            Text.translatable("gui.panel.viewport3d.find_sel"), b -> {
                String id = currentTargetBlockId();
                if (id != null) SelectionCommandHelper.sendSelTrimCommand(id);
            })));
        actionRow.child(w(squareIconBtn(GuiIconResources.LIST_VIEW, 22, "panel.viewport3d.count_sel",
            Text.translatable("gui.panel.viewport3d.count_sel"), b -> {
                String id = currentTargetBlockId();
                if (id != null) EditCommandHelper.sendRegionCountCommand(id);
            })));
        content.child(actionRow);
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

            int secBg = EditorStyle.get(EditorStyle.Token.SECTION_BG);
            int borderCol = EditorStyle.get(EditorStyle.Token.BORDER);
            int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
            int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);

            ctx.fill(bx, by, bx + bw, by + H, secBg);
            ctx.fill(bx, by, bx + bw, by + 1, borderCol);
            ctx.fill(bx, by + H - 1, bx + bw, by + H, borderCol);

            BlockPos target = CommandContextHelper.getCrosshairTarget();
            if (mc.world == null || target == null) {
                GuiIconResources.drawCentered(ctx, GuiIconResources.CUBE, bx + 10, by + 24, 32, 32, mutedCol);
                BPViewBuilder.drawWrappedCanvasText(
                    ctx, font, Text.translatable("gui.panel.common.no_target").getString(),
                    bx + 44, by + 4, Math.max(20, bw - 50), H - 8, mutedCol);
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
            int wellBg = EditorStyle.get(EditorStyle.Token.WINDOW_BG);
            int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
            ctx.fill(sx, sy, sx + sw, sy + sh, wellBg);
            ctx.fill(sx, sy, sx + sw, sy + 1, borderCol);
            ctx.fill(sx, sy + sh - 1, sx + sw, sy + sh, borderCol);

            if (light > 0) {
                int alpha = Math.min(0x88, 0x18 + light * 7);
                ctx.fill(sx + 6, sy + 6, sx + sw - 6, sy + sh - 12, EditorStyle.withAlpha(EditorStyle.semanticWarningText(), alpha));
            }

            int ax = sx + 8, ay = sy + sh - 6;
            ctx.fill(ax, ay - 9, ax + 1, ay, EditorStyle.axisColor('Y'));
            ctx.fill(ax, ay, ax + 9, ay + 1, EditorStyle.axisColor('X'));
            ctx.fill(ax - 4, ay + 2, ax, ay + 3, EditorStyle.axisColor('Z'));

            ItemStack stack = new ItemStack(block.asItem());
            if (!stack.isEmpty() && stack.getItem() != Items.AIR) {
                var matrices = ctx.getMatrices();
                matrices.push();
                matrices.translate(sx + 10, sy + 8, 0);
                matrices.scale(1.75f, 1.75f, 1.0f);
                ctx.drawItem(stack, 0, 0);
                matrices.pop();
            } else {
                GuiIconResources.drawCentered(ctx, GuiIconResources.CUBE, sx, sy, sw, sh - 8, accent);
            }

            int footerY = by + 64;
            ctx.fill(bx + 4, footerY, bx + bw - 4, by + H - 3, EditorStyle.get(EditorStyle.Token.PANEL_HEADER_BG));
            int ftw = Math.max(20, bw - 12);
            String titleLine = font.trimToWidth(block.getName().getString() + " (" + id.getPath() + ")", ftw);
            String rawPos = GuiText.tr("gui.common.pos", target.getX(), target.getY(), target.getZ()).getString();
            if (font.getWidth(rawPos) > ftw) {
                String compactPos = "@ " + target.getX() + ", " + target.getY() + ", " + target.getZ();
                rawPos = font.getWidth(compactPos) <= ftw
                    ? compactPos
                    : target.getX() + ", " + target.getY() + ", " + target.getZ();
            }
            String posLine = font.trimToWidth(rawPos, ftw);
            ctx.drawText(font, titleLine, bx + 7, footerY + 2, textCol, false);
            ctx.drawText(font, posLine, bx + 7, footerY + 12, mutedCol, false);

            int gx = bx + 58;
            int gw = Math.max(24, bw - 63);

            String hbFull = Text.translatable("gui.panel.viewport3d.hardness",
                String.format(Locale.ROOT, "%.1f", hardness), String.format(Locale.ROOT, "%.1f", blast)).getString();
            String hbCompact = "H " + String.format(Locale.ROOT, "%.1f", hardness) + " · R " + String.format(Locale.ROOT, "%.1f", blast);
            String hbLabel = font.trimToWidth(font.getWidth(hbFull) <= gw ? hbFull : hbCompact, gw);
            ctx.drawText(font, hbLabel, gx, by + 6, textCol, false);
            ctx.fill(gx, by + 16, gx + gw, by + 21, wellBg);
            double hRatio = hardness < 0 ? 1.0 : Math.clamp(hardness / 50.0, 0.04, 1.0);
            ctx.fill(gx, by + 16, gx + (int) Math.round(gw * hRatio), by + 21, hardness < 0 ? EditorStyle.semanticDangerText() : accent);

            String lightLabel = font.trimToWidth(Text.translatable("gui.panel.viewport3d.light", light + "/15").getString(), gw);
            ctx.drawText(font, lightLabel, gx, by + 25, textCol, false);
            ctx.fill(gx, by + 35, gx + gw, by + 40, wellBg);
            if (light > 0) {
                int lw = (int) Math.round(gw * (light / 15.0));
                ctx.fill(gx, by + 35, gx + lw, by + 40, EditorStyle.semanticWarningText());
            }

            String opFull = Text.translatable("gui.panel.viewport3d.opaque", yesNo(opaque), yesNo(solid)).getString();
            String opCompact = opaque
                ? (solid ? Text.translatable("gui.panel.viewport3d.opaque_solid_short").getString()
                         : Text.translatable("gui.panel.viewport3d.opaque_short").getString())
                : Text.translatable("gui.panel.viewport3d.transparent_short").getString();
            String opLabel = font.trimToWidth(font.getWidth(opFull) <= gw ? opFull : opCompact, gw);
            int successCol = EditorStyle.semanticSuccessText();
            ctx.fill(gx, by + 45, gx + gw, by + 58, (opaque && solid) ? EditorStyle.withAlpha(successCol, 0x26) : wellBg);
            ctx.drawText(font, opLabel, gx + 3, by + 48, (opaque && solid) ? successCol : mutedCol, false);
        }
    }
}
