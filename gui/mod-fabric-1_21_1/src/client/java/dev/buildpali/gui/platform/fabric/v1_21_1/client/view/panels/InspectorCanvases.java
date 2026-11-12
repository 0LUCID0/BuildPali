package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Property;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Single-responsibility 60fps visual canvas components for the Right-Sidebar Inspector panels
 * ({@code PROPERTIES}, {@code BLOCK_STATE_INSPECTOR}, and {@code NBT_EDITOR}).
 */
final class InspectorCanvases {

    private InspectorCanvases() {}

    /**
     * Real-time crosshair target banner (48px): automatically follows whatever block or entity the user aims at in the
     * 3D viewport without rebuilding the dock.
     */
    static final class LiveTargetBanner extends BaseComponent {
        private static final int H = 48;

        LiveTargetBanner() {
            this.sizing(Sizing.fill(100), Sizing.fixed(H));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var mc = MinecraftClient.getInstance();
            var font = mc.textRenderer;
            int bx = this.x, by = this.y, bw = this.width;

            ctx.fill(bx, by, bx + bw, by + H, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            ctx.fill(bx, by, bx + bw, by + 1, EditorStyle.get(EditorStyle.Token.BORDER));
            ctx.fill(bx, by + H - 1, bx + bw, by + H, EditorStyle.get(EditorStyle.Token.BORDER));

            if (mc.crosshairTarget instanceof EntityHitResult hit && !(hit.getEntity() instanceof PlayerEntity)) {
                Entity e = hit.getEntity();
                Identifier id = Registries.ENTITY_TYPE.getId(e.getType());
                ctx.fill(bx, by, bx + 3, by + H, 0xFFA855F7);
                ctx.fill(bx + 7, by + 8, bx + 35, by + 36, 0xFF221E30);
                GuiIconResources.drawCentered(ctx, GuiIconResources.icon16("rule_mobs"), bx + 7, by + 8, 28, 28, 0xFFD8B4FE);

                int tx = bx + 40;
                int maxTextW = Math.max(20, bw - 44);
                String name = font.trimToWidth(e.getName().getString(), maxTextW);
                String typeStr = font.trimToWidth(id.toString(), maxTextW);
                BlockPos ep = e.getBlockPos();
                String posStr = font.trimToWidth(GuiText.tr("gui.common.pos", ep.getX(), ep.getY(), ep.getZ()).getString(), maxTextW);

                ctx.drawText(font, name, tx, by + 6, 0xFFE9D5FF, false);
                ctx.drawText(font, typeStr, tx, by + 17, 0xFF94A3B8, false);
                ctx.drawText(font, posStr, tx, by + 29, 0xFFCBD5E1, false);
                return;
            }

            BlockPos target = CommandContextHelper.getCrosshairTarget();
            if (mc.world != null && target != null) {
                BlockState state = mc.world.getBlockState(target);
                Block block = state.getBlock();
                Identifier id = Registries.BLOCK.getId(block);
                BlockEntity be = mc.world.getBlockEntity(target);
                int propCount = state.getProperties().size();

                ctx.fill(bx, by, bx + 3, by + H, be != null ? 0xFFFACC15 : 0xFF38BDF8);

                ctx.fill(bx + 7, by + 8, bx + 35, by + 36, 0xFF1F2430);
                ctx.fill(bx + 7, by + 35, bx + 35, by + 36, 0xFF334155);
                ItemStack stack = new ItemStack(block.asItem());
                if (!stack.isEmpty() && stack.getItem() != Items.AIR) {
                    ctx.drawItem(stack, bx + 13, by + 14);
                } else {
                    GuiIconResources.drawCentered(ctx, GuiIconResources.CUBE, bx + 7, by + 8, 28, 28, 0xFF60A5FA);
                }

                int rightEdge = bx + bw - 4;
                if (be != null) {
                    String nbtTag = "NBT";
                    int tw = font.getWidth(nbtTag) + 6;
                    ctx.fill(rightEdge - tw, by + 5, rightEdge, by + 15, 0x44FACC15);
                    ctx.drawText(font, nbtTag, rightEdge - tw + 3, by + 6, 0xFFFACC15, false);
                    rightEdge -= (tw + 3);
                }
                if (propCount > 0) {
                    String pTag = propCount + "P";
                    int tw = font.getWidth(pTag) + 6;
                    ctx.fill(rightEdge - tw, by + 5, rightEdge, by + 15, 0x3338BDF8);
                    ctx.drawText(font, pTag, rightEdge - tw + 3, by + 6, 0xFF38BDF8, false);
                    rightEdge -= (tw + 3);
                }

                int tx = bx + 40;
                int nameMaxW = Math.max(16, rightEdge - tx - 2);
                int fullMaxW = Math.max(16, bw - 44);
                String title = font.trimToWidth(block.getName().getString(), nameMaxW);
                String path = font.trimToWidth(id.toString(), fullMaxW);
                String rawPos = GuiText.tr("gui.common.pos", target.getX(), target.getY(), target.getZ()).getString();
                if (font.getWidth(rawPos) > fullMaxW) {
                    String compactPos = "@ " + target.getX() + ", " + target.getY() + ", " + target.getZ();
                    rawPos = font.getWidth(compactPos) <= fullMaxW
                        ? compactPos
                        : target.getX() + ", " + target.getY() + ", " + target.getZ();
                }
                String posLine = font.trimToWidth(rawPos, fullMaxW);

                ctx.drawText(font, title, tx, by + 6, 0xFFFBBF24, false);
                ctx.drawText(font, path, tx, by + 18, 0xFF64748B, false);
                ctx.drawText(font, posLine, tx, by + 30, 0xFF94A3B8, false);
            } else {
                ctx.fill(bx, by, bx + 3, by + H, 0xFF475569);
                GuiIconResources.drawCentered(ctx, GuiIconResources.SEARCH, bx + 6, by + 10, 24, 28, 0xFF64748B);
                BPViewBuilder.drawWrappedCanvasText(ctx, font, Text.translatable("gui.panel.nbt.no_target_hint").getString(),
                    bx + 32, by + 4, Math.max(20, bw - 36), H - 8, 0xFF8A8A9A);
            }
        }
    }

    /**
     * Interactive 3-zone visual diagram (56px) for BlockState orientation & flags:
     * Zone 1: Facing Compass Rose; Zone 2: Slab/Stair Half Cross-Section & XYZ Axis; Zone 3: Waterlogged & Lit/Open pills.
     */
    static final class StateOrientationCanvas extends BaseComponent {
        private static final int H = 56;

        StateOrientationCanvas() {
            this.sizing(Sizing.fill(100), Sizing.fixed(H));
            this.cursorStyle(CursorStyle.HAND);
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            super.onMouseDown(mouseX, mouseY, button);
            if (button != 0 || width <= 0) return false;
            int w1 = width / 3;
            int w2 = (width * 2) / 3;
            if (mouseX < w1) {
                EditCommandHelper.sendQuickStateFlipCommand("facing");
                return true;
            } else if (mouseX < w2) {
                if (mouseX - w1 < (w2 - w1) / 2.0) {
                    EditCommandHelper.sendQuickStateFlipCommand("half");
                } else {
                    EditCommandHelper.sendQuickStateFlipCommand("axis");
                }
                return true;
            } else {
                if (mouseY < (H - 11) / 2.0) {
                    EditCommandHelper.sendQuickStateFlipCommand("waterlogged");
                } else {
                    EditCommandHelper.sendQuickStateFlipCommand("axis");
                }
                return true;
            }
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var mc = MinecraftClient.getInstance();
            var font = mc.textRenderer;
            int bx = this.x, by = this.y, bw = this.width;
            int sceneH = H - 12;

            ctx.fill(bx, by, bx + bw, by + sceneH, EditorStyle.get(EditorStyle.Token.PANEL_HEADER_BG));
            ctx.fill(bx, by + sceneH, bx + bw, by + H, EditorStyle.get(EditorStyle.Token.SECTION_BG));

            BlockPos target = CommandContextHelper.getCrosshairTarget();
            BlockState state = (mc.world != null && target != null) ? mc.world.getBlockState(target) : null;

            String facingVal = findPropValue(state, "facing", "horizontal_facing");
            String halfVal = findPropValue(state, "half", "type");
            String axisVal = findPropValue(state, "axis");
            boolean waterlogged = "true".equals(findPropValue(state, "waterlogged"));
            boolean litOrOpen = "true".equals(findPropValue(state, "lit", "open", "powered"));

            int w1 = bw / 3;
            int w2 = (bw * 2) / 3;

            int borderCol = EditorStyle.get(EditorStyle.Token.BORDER);
            ctx.fill(bx + w1, by + 3, bx + w1 + 1, by + sceneH - 3, borderCol);
            ctx.fill(bx + w2, by + 3, bx + w2 + 1, by + sceneH - 3, borderCol);

            // Zone 1: Facing Compass
            int cx1 = bx + w1 / 2;
            int cy1 = by + sceneH / 2;
            int r = Math.min(16, Math.max(8, w1 / 2 - 6));
            ctx.fill(cx1 - r, cy1 - r, cx1 + r + 1, cy1 + r + 1, 0xFF1E2230);
            ctx.fill(cx1 - r + 1, cy1 - r + 1, cx1 + r, cy1 + r, 0xFF12151E);
            ctx.drawText(font, "N", cx1 - 2, cy1 - r + 2, "north".equals(facingVal) ? 0xFFFFD84A : 0xFF64748B, false);
            ctx.drawText(font, "S", cx1 - 2, cy1 + r - 8, "south".equals(facingVal) ? 0xFFFFD84A : 0xFF64748B, false);
            if (r >= 13) {
                ctx.drawText(font, "W", cx1 - r + 2, cy1 - 3, "west".equals(facingVal) ? 0xFFFFD84A : 0xFF64748B, false);
                ctx.drawText(font, "E", cx1 + r - 6, cy1 - 3, "east".equals(facingVal) ? 0xFFFFD84A : 0xFF64748B, false);
            }
            int needleCol = facingVal != null ? 0xFF38BDF8 : 0xFF475569;
            ctx.fill(cx1 - 2, cy1 - 2, cx1 + 3, cy1 + 3, needleCol);
            if ("north".equals(facingVal)) ctx.fill(cx1 - 1, cy1 - r + 9, cx1 + 2, cy1 - 2, 0xFFFFD84A);
            else if ("south".equals(facingVal)) ctx.fill(cx1 - 1, cy1 + 3, cx1 + 2, cy1 + r - 8, 0xFFFFD84A);
            else if ("west".equals(facingVal)) ctx.fill(cx1 - r + 8, cy1 - 1, cx1 - 2, cy1 + 2, 0xFFFFD84A);
            else if ("east".equals(facingVal)) ctx.fill(cx1 + 3, cy1 - 1, cx1 + r - 7, cy1 + 2, 0xFFFFD84A);
            else if ("up".equals(facingVal)) ctx.fill(cx1 - 3, cy1 - 3, cx1 + 4, cy1 + 4, 0xFF4ADE80);
            else if ("down".equals(facingVal)) ctx.fill(cx1 - 3, cy1 - 3, cx1 + 4, cy1 + 4, 0xFFF43F5E);

            // Zone 2: Half Cross-Section & XYZ Axis
            int z2W = w2 - w1;
            int slabX = bx + w1 + Math.max(4, z2W / 4 - 9);
            int slabY = by + (sceneH - 24) / 2;
            boolean topLit = "top".equals(halfVal) || "upper".equals(halfVal) || "double".equals(halfVal);
            boolean botLit = "bottom".equals(halfVal) || "lower".equals(halfVal) || "double".equals(halfVal);
            ctx.fill(slabX, slabY, slabX + 18, slabY + 11, topLit ? 0xFFFFD84A : 0xFF282E3D);
            ctx.fill(slabX, slabY + 13, slabX + 18, slabY + 24, botLit ? 0xFFFFD84A : 0xFF282E3D);

            int axX = bx + w1 + (z2W * 3) / 4;
            int axY = by + sceneH / 2 + 2;
            ctx.fill(axX, axY - 12, axX + 2, axY + 2, "y".equals(axisVal) ? 0xFF4ADE80 : 0xFF334155);
            ctx.fill(axX, axY, axX + 11, axY + 2, "x".equals(axisVal) ? 0xFFF87171 : 0xFF334155);
            ctx.fill(axX - 7, axY + 4, axX, axY + 6, "z".equals(axisVal) ? 0xFF60A5FA : 0xFF334155);
            String axLabel = axisVal != null ? axisVal.toUpperCase(Locale.ROOT) : "XYZ";
            ctx.drawText(font, axLabel, axX - font.getWidth(axLabel) / 2, axY - 20, axisVal != null ? 0xFFE2E8F0 : 0xFF64748B, false);

            // Zone 3: Waterlogged & Lit/Open Pills
            int z3X = bx + w2 + 4;
            int z3W = Math.max(16, bw - w2 - 8);
            int pill1Y = by + 5;
            int pill2Y = by + 24;
            String waterLbl = "Water";
            String stateLbl = "State";
            ctx.fill(z3X, pill1Y, z3X + z3W, pill1Y + 15, waterlogged ? 0xFF1E3A8A : 0xFF1E2230);
            if (waterlogged) ctx.fill(z3X, pill1Y + 14, z3X + z3W, pill1Y + 15, 0xFF38BDF8);
            ctx.drawText(font, font.trimToWidth(waterLbl, z3W - 4), z3X + 3, pill1Y + 4, waterlogged ? 0xFF93C5FD : 0xFF64748B, false);

            ctx.fill(z3X, pill2Y, z3X + z3W, pill2Y + 15, litOrOpen ? 0xFF422006 : 0xFF1E2230);
            if (litOrOpen) ctx.fill(z3X, pill2Y + 14, z3X + z3W, pill2Y + 15, 0xFFFACC15);
            ctx.drawText(font, font.trimToWidth(stateLbl, z3W - 4), z3X + 3, pill2Y + 4, litOrOpen ? 0xFFFDE047 : 0xFF64748B, false);

            String caption;
            if (isInBoundingBox(mouseX, mouseY) && mouseY < by + sceneH) {
                int relX = mouseX - bx;
                if (relX < w1) {
                    caption = "facing: " + (facingVal != null ? facingVal : "-");
                } else if (relX < w2) {
                    caption = (relX - w1 < z2W / 2)
                        ? ("half: " + (halfVal != null ? halfVal : "-"))
                        : ("axis: " + (axisVal != null ? axisVal : "-"));
                } else {
                    caption = "waterlogged: " + waterlogged;
                }
            } else if (bw < 155) {
                caption = "F:" + (facingVal != null ? facingVal : "-")
                    + " · H:" + (halfVal != null ? halfVal : "-")
                    + " · A:" + (axisVal != null ? axisVal : "-");
            } else {
                caption = "facing=" + (facingVal != null ? facingVal : "-")
                    + " · half=" + (halfVal != null ? halfVal : "-")
                    + " · axis=" + (axisVal != null ? axisVal : "-");
            }
            ctx.drawText(font, font.trimToWidth(caption, bw - 8), bx + 4, by + sceneH + 2, 0xFFCBD5E1, false);
        }

        private static String findPropValue(BlockState state, String... names) {
            if (state == null) return null;
            for (Property<?> p : state.getProperties()) {
                for (String n : names) {
                    if (p.getName().equalsIgnoreCase(n)) {
                        return String.valueOf(state.get(p)).toLowerCase(Locale.ROOT);
                    }
                }
            }
            return null;
        }
    }

    /**
     * Live interactive BlockState property table: updates at 60fps as the user aims at different blocks in the 3D
     * viewport, and flips any property on click.
     */
    static final class LiveBlockStateGrid extends BaseComponent {
        private static final int ROW_H = 18;
        private final int boxHeight;
        private int scrollIndex = 0;

        LiveBlockStateGrid(int boxHeight) {
            this.boxHeight = boxHeight;
            this.sizing(Sizing.fill(100), Sizing.fixed(boxHeight));
            this.cursorStyle(CursorStyle.HAND);
        }

        private List<Property<?>> currentProperties(BlockState state) {
            if (state == null) return List.of();
            List<Property<?>> list = new ArrayList<>(state.getProperties());
            list.sort(Comparator.comparing(Property::getName));
            return list;
        }

        @Override
        public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
            var mc = MinecraftClient.getInstance();
            BlockPos target = CommandContextHelper.getCrosshairTarget();
            if (mc.world == null || target == null) return false;
            List<Property<?>> props = currentProperties(mc.world.getBlockState(target));
            int maxRows = Math.max(1, boxHeight / ROW_H);
            if (props.size() <= maxRows) return false;
            scrollIndex = Math.clamp(scrollIndex - (int) Math.signum(amount), 0, Math.max(0, props.size() - maxRows));
            return true;
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            super.onMouseDown(mouseX, mouseY, button);
            if (button != 0) return false;
            var mc = MinecraftClient.getInstance();
            BlockPos target = CommandContextHelper.getCrosshairTarget();
            if (mc.world == null || target == null) return false;
            List<Property<?>> props = currentProperties(mc.world.getBlockState(target));
            int row = (int) (mouseY / ROW_H) + scrollIndex;
            if (row >= 0 && row < props.size()) {
                EditCommandHelper.sendQuickStateFlipCommand(props.get(row).getName());
                return true;
            }
            return false;
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var mc = MinecraftClient.getInstance();
            var font = mc.textRenderer;
            int bx = this.x, by = this.y, bw = this.width;

            ctx.fill(bx, by, bx + bw, by + boxHeight, EditorStyle.get(EditorStyle.Token.PANEL_HEADER_BG));
            BlockPos target = CommandContextHelper.getCrosshairTarget();
            if (mc.world == null || target == null) {
                int slotBg = EditorStyle.get(EditorStyle.Token.SECTION_BG);
                int muted = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
                for (int r = 0; r < 3; r++) {
                    int ry = by + 4 + r * 14;
                    ctx.fill(bx + 4, ry, bx + bw - 4, ry + 11, slotBg);
                    ctx.drawText(font, "—", bx + 8, ry + 2, muted, false);
                }
                return;
            }

            BlockState state = mc.world.getBlockState(target);
            List<Property<?>> props = currentProperties(state);
            if (props.isEmpty()) {
                BPViewBuilder.drawWrappedCanvasText(ctx, font, Text.translatable("gui.panel.nbt.no_properties").getString(),
                    bx + 6, by + 4, Math.max(20, bw - 12), boxHeight - 8, 0xFF64748B);
                return;
            }

            int maxRows = Math.max(1, boxHeight / ROW_H);
            scrollIndex = Math.clamp(scrollIndex, 0, Math.max(0, props.size() - maxRows));
            int hoveredRow = isInBoundingBox(mouseX, mouseY) ? ((mouseY - by) / ROW_H) + scrollIndex : -1;

            for (int i = 0; i < maxRows && (i + scrollIndex) < props.size(); i++) {
                int idx = i + scrollIndex;
                Property<?> prop = props.get(idx);
                String valStr = String.valueOf(state.get(prop));
                int ry = by + i * ROW_H;
                boolean hover = idx == hoveredRow;

                int rowBg = hover ? 0xFF262B3C : (idx % 2 == 0 ? 0xFF181B24 : 0xFF14161D);
                ctx.fill(bx, ry, bx + bw, ry + ROW_H - 1, rowBg);

                int badgeCol;
                int textCol;
                if (prop instanceof BooleanProperty) {
                    boolean b = "true".equalsIgnoreCase(valStr);
                    badgeCol = b ? 0x334ADE80 : 0x33F87171;
                    textCol = b ? 0xFF4ADE80 : 0xFFF87171;
                } else if (prop instanceof IntProperty) {
                    badgeCol = 0x33FBBF24;
                    textCol = 0xFFFBBF24;
                } else {
                    badgeCol = 0x3338BDF8;
                    textCol = 0xFF60A5FA;
                }

                ctx.fill(bx, ry, bx + 2, ry + ROW_H - 1, textCol);

                String pillText = valStr;
                int pillW = Math.min(bw / 2, font.getWidth(pillText) + 8);
                int pillX = bx + bw - pillW - 3;
                ctx.fill(pillX, ry + 2, pillX + pillW, ry + ROW_H - 3, badgeCol);
                ctx.drawText(font, font.trimToWidth(pillText, pillW - 4), pillX + 4, ry + 5, textCol, false);

                int keyMaxW = Math.max(16, pillX - (bx + 6) - 4);
                ctx.drawText(font, font.trimToWidth(prop.getName(), keyMaxW), bx + 6, ry + 5, 0xFFE2E8F0, false);
            }
        }
    }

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

            ctx.fill(bx, by, bx + bw, by + H, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            ctx.fill(bx, by + H - 1, bx + bw, by + H, EditorStyle.get(EditorStyle.Token.BORDER));

            int cx = bx + 24, cy = by + H / 2;
            int r = 16;
            ctx.fill(cx - r, cy - r, cx + r + 1, cy + r + 1, 0xFF1E2434);
            ctx.fill(cx - r + 1, cy - r + 1, cx + r, cy + r, 0xFF0F131C);
            double rad = Math.toRadians(st.displayYaw);
            int px = cx + (int) Math.round(Math.sin(rad) * (r - 3));
            int py = cy - (int) Math.round(Math.cos(rad) * (r - 3));
            ctx.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFF60A5FA);
            ctx.fill(px - 2, py - 2, px + 2, py + 2, 0xFFFFD84A);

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
            ctx.drawText(font, line1, rx, by + 6, 0xFFE2E8F0, false);

            int barY = by + 20;
            ctx.fill(rx, barY, rx + rw, barY + 6, 0xFF1E2434);
            int fillW = (int) Math.round((Math.clamp(st.displayScaleTenths, 1, 40) / 40.0) * rw);
            ctx.fill(rx, barY, rx + fillW, barY + 6, 0xFF38BDF8);

            String contentLine = font.trimToWidth(st.displayContent == null || st.displayContent.isEmpty() ? "-" : st.displayContent, rw);
            ctx.drawText(font, contentLine, rx, by + 30, 0xFF94A3B8, false);
        }
    }
}
