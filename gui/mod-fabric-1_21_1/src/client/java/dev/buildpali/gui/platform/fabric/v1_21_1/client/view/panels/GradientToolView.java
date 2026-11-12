package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.GradientBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

/**
 * The gradient tool: a click on the start point, a click on the end point, and the selection is painted from one
 * to the other — across planes square to that direction, or out from the start as a sphere — through a ladder of
 * blocks between the two chosen ones ({@link GradientBuilder}), or through the blocks set in {@code gradientStops}.
 * The server's {@code #gradient[line|sphere:x,y,z:x,y,z]} pattern does the painting.
 */
public final class GradientToolView {

    private GradientToolView() {}

    /** The tool's options under the tool row. */
    public static void buildOptions(FlowLayout col, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        LinePanelView.buildLineModeSwitcher(col, onRebuild);
        col.child(sectionHeader(Text.translatable("gui.panel.gradient_tool.header").getString()));
        if (st.gradientA == null) {
            col.child(infoLabel(Text.translatable("gui.panel.gradient_tool.hint_start").getString()));
        } else {
            FlowLayout startRow = iconRow(2);
            startRow.child(w(squareIconBtn(GuiIconResources.REFRESH, 18, "tool.gradient.reset",
                Text.translatable("gui.panel.gradient_tool.reset"), b -> {
                    st.gradientA = null;
                    if (onRebuild != null) onRebuild.run();
                })));
            startRow.child(infoLabel(GuiText.tr("gui.panel.gradient_tool.hint_end",
                st.gradientA.getX(), st.gradientA.getY(), st.gradientA.getZ()).getString()));
            col.child(startRow);
        }

        col.child(infoLabel(Text.translatable("gui.panel.gradient_tool.shape").getString()));
        FlowLayout shapeRow = iconRow(3);
        shapeRow.child(w(squareToggleBtn(GuiIconResources.FACES, 22, "tool.gradient.shape.plane",
            Text.translatable("gui.panel.gradient_tool.shape.plane"), () -> !st.gradientSphere, b -> {
                st.gradientSphere = false;
                if (onRebuild != null) onRebuild.run();
            })));
        shapeRow.child(w(squareToggleBtn(GuiIconResources.SPHERE, 22, "tool.gradient.shape.sphere",
            Text.translatable("gui.panel.gradient_tool.shape.sphere"), () -> st.gradientSphere, b -> {
                st.gradientSphere = true;
                if (onRebuild != null) onRebuild.run();
            })));
        col.child(shapeRow);
        col.child(infoLabel(Text.translatable("gui.panel.gradient_tool.curve").getString()));
        col.child(optionChips(new String[]{
            Text.translatable("gui.panel.gradient_tool.curve.linear").getString(),
            Text.translatable("gui.panel.gradient_tool.curve.smooth").getString(),
            Text.translatable("gui.panel.gradient_tool.curve.in").getString(),
            Text.translatable("gui.panel.gradient_tool.curve.out").getString()}, st.gradientCurve,
            i -> st.gradientCurve = i));
        col.child(leverRow(Text.translatable("gui.panel.gradient_tool.cut").getString(), () -> st.gradientCut, v -> st.gradientCut = v));
        col.child(leverRow(Text.translatable("gui.panel.gradient_tool.dither").getString(), () -> st.gradientDither, v -> st.gradientDither = v));
        col.child(leverRow(Text.translatable("gui.panel.gradient_tool.fill").getString(), () -> st.gradientFill, v -> st.gradientFill = v));

        col.child(separator());
        col.child(infoLabel(Text.translatable("gui.panel.gradient_tool.from").getString()));
        var from = Components.textBox(Sizing.fill(100), st.gradientFrom);
        from.onChanged().subscribe(s -> {
            st.gradientFrom = s.trim();
            st.gradientStops = null;
        });
        col.child(w(from));
        col.child(infoLabel(Text.translatable("gui.panel.gradient_tool.to").getString()));
        var to = Components.textBox(Sizing.fill(100), st.gradientTo);
        to.onChanged().subscribe(s -> {
            st.gradientTo = s.trim();
            st.gradientStops = null;
        });
        col.child(w(to));
        col.child(buildSliderRow(Text.translatable("gui.panel.gradient_tool.steps").getString(), 2, 16, st.gradientSteps, v -> {
            st.gradientSteps = v;
            st.gradientStops = null;
        }));
        col.child(dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.chips(() -> {
            st.gradientStops = null;
            if (onRebuild != null) onRebuild.run();
        }));

        List<String> shown = st.gradientStops;
        if (shown == null || shown.isEmpty()) {
            col.child(infoLabel(Text.translatable("gui.panel.gradient_tool.stops_auto").getString()));
        } else {
            FlowLayout bar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(12));
            final List<String> stops = shown;
            bar.surface((context, component) -> {
                int x = component.x(), y = component.y(), wd = component.width(), h = component.height();
                for (int i = 0; i < stops.size(); i++) {
                    int x0 = x + wd * i / stops.size(), x1 = x + wd * (i + 1) / stops.size();
                    context.fill(x0, y, x1, y + h, BlockColorHelper.getColor(stops.get(i)));
                }
            });
            col.child(bar);
            col.child(infoLabel(String.join(", ", shortIds(stops))));
        }
        FlowLayout actionRow = iconRow(3);
        actionRow.child(w(squareIconBtn(GuiIconResources.LAYERS, 22, "tool.gradient.make_ladder",
            Text.translatable("gui.panel.gradient_tool.make_ladder"), b -> {
                st.gradientStops = ladder(st, st.gradientA, null);
                if (onRebuild != null) onRebuild.run();
            })));
        col.child(actionRow);
    }

    private static List<String> shortIds(List<String> ids) {
        List<String> out = new ArrayList<>();
        for (String id : ids) out.add(id.startsWith("minecraft:") ? id.substring(10) : id);
        return out;
    }

    /**
     * The blocks from {@code gradientFrom} to {@code gradientTo} in {@code gradientSteps} rungs, measured on walls
     * when the two points lie more above each other than apart (a climb up a wall or a pillar), else on floors.
     */
    public static List<String> ladder(EditorState st, BlockPos a, BlockPos b) {
        Block from = block(st.gradientFrom), to = block(st.gradientTo);
        List<String> out = new ArrayList<>();
        if (from == null || to == null) {
            out.add(st.gradientFrom);
            out.add(st.gradientTo);
            return out;
        }
        GradientBuilder.Surface surface = GradientBuilder.Surface.FLOOR;
        if (a != null && b != null) {
            int dx = Math.abs(b.getX() - a.getX()), dy = Math.abs(b.getY() - a.getY()), dz = Math.abs(b.getZ() - a.getZ());
            if (dy >= Math.max(dx, dz)) surface = GradientBuilder.Surface.WALL;
        }
        for (Block blk : GradientBuilder.buildGradient(from, to, st.gradientSteps, null, surface).blocks) {
            out.add(Registries.BLOCK.getId(blk).toString());
        }
        return out;
    }

    private static Block block(String id) {
        Identifier key = Identifier.tryParse(id == null ? "" : id.trim().contains(":") ? id.trim() : "minecraft:" + (id == null ? "" : id.trim()));
        return key != null && Registries.BLOCK.containsId(key) ? Registries.BLOCK.get(key) : null;
    }

    /**
     * The stops as they will be placed: a block whose picture turns with its facing (glazed terracotta) gets the facing
     * that makes the seams smoothest ({@link dev.buildpali.core.logic.texture.FaceOrientation}), on the face that
     * shows — the top of a floor, the side of a wall toward the camera — along the run from {@code a} to {@code b}.
     * Unchanged for a sphere, without a selection, or when the run goes through the wall rather than along it.
     */
    public static List<String> oriented(EditorState st, BlockPos a, BlockPos b, List<String> stops) {
        if (st.gradientSphere || st.selectionPos1 == null || st.selectionPos2 == null || stops == null || a == null || b == null) return stops;
        net.minecraft.util.math.Direction shown = shownFace(st.selectionPos1, st.selectionPos2);
        net.minecraft.util.math.Direction run = net.minecraft.util.math.Direction.getFacing(
            b.getX() - a.getX(), b.getY() - a.getY(), b.getZ() - a.getZ());
        if (run.getAxis() == shown.getAxis() || a.equals(b)) return stops;
        dev.buildpali.core.logic.texture.FaceFeatures.Edge toward = edgeFor(shown, run);
        List<List<dev.buildpali.core.logic.texture.FaceFeatures>> options = new ArrayList<>();
        List<List<String>> names = new ArrayList<>();
        net.minecraft.util.math.Direction[] ways = {net.minecraft.util.math.Direction.NORTH, net.minecraft.util.math.Direction.EAST,
            net.minecraft.util.math.Direction.SOUTH, net.minecraft.util.math.Direction.WEST};
        for (String id : stops) {
            List<dev.buildpali.core.logic.texture.FaceFeatures> faces = new ArrayList<>();
            List<String> ids = new ArrayList<>();
            Block blk = block(id);
            if (blk != null && turns(blk)) {
                for (var w : ways) {
                    var state = blk.getDefaultState().with(net.minecraft.state.property.Properties.HORIZONTAL_FACING, w);
                    var f = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable.face(state, shown);
                    if (f == null) continue;
                    faces.add(f);
                    ids.add(Registries.BLOCK.getId(blk) + "[facing=" + w.asString() + "]");
                }
            }
            if (faces.isEmpty()) {
                var f = blk == null ? null : dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable.face(blk.getDefaultState(), shown);
                if (f == null) return stops;   // a stop with no face to compare: leave the ladder as it is
                faces.add(f);
                ids.add(id);
            }
            options.add(faces);
            names.add(ids);
        }
        int[] pick = dev.buildpali.core.logic.texture.FaceOrientation.choose(options, toward);
        List<String> out = new ArrayList<>();
        for (int k = 0; k < pick.length; k++) out.add(names.get(k).get(pick[k]));
        return out;
    }

    /** Whether the block's picture turns with a horizontal facing (its sides one picture turned: glazed terracotta). */
    static boolean turns(Block blk) {
        var st = blk.getDefaultState();
        return st.contains(net.minecraft.state.property.Properties.HORIZONTAL_FACING)
            && dev.buildpali.core.logic.texture.SideKinds.classify(
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorUpload.sides(st)).kind
                == dev.buildpali.core.logic.texture.SideKinds.Kind.TURNED;
    }

    /**
     * The face that shows: the selection's thinnest way (a floor shows its top, a wall its side), toward the camera.
     */
    public static net.minecraft.util.math.Direction shownFace(BlockPos p1, BlockPos p2) {
        int tx = Math.abs(p1.getX() - p2.getX()), ty = Math.abs(p1.getY() - p2.getY()), tz = Math.abs(p1.getZ() - p2.getZ());
        var cam = net.minecraft.client.MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
        double cx = (p1.getX() + p2.getX()) / 2.0 + 0.5, cy = (p1.getY() + p2.getY()) / 2.0 + 0.5, cz = (p1.getZ() + p2.getZ()) / 2.0 + 0.5;
        if (ty <= tx && ty <= tz) return cam.y >= cy ? net.minecraft.util.math.Direction.UP : net.minecraft.util.math.Direction.DOWN;
        if (tx <= tz) return cam.x >= cx ? net.minecraft.util.math.Direction.EAST : net.minecraft.util.math.Direction.WEST;
        return cam.z >= cz ? net.minecraft.util.math.Direction.SOUTH : net.minecraft.util.math.Direction.NORTH;
    }

    /** The edge of {@code shown}'s picture that faces {@code world} (pictures as BlockFaceTable lays them). */
    public static dev.buildpali.core.logic.texture.FaceFeatures.Edge edgeFor(net.minecraft.util.math.Direction shown,
                                                                     net.minecraft.util.math.Direction world) {
        double[] o = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable.facePoint(shown, 0.5, 0.5, 0.5);
        double[] p = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable.facePoint(shown,
            0.5 + world.getOffsetX(), 0.5 + world.getOffsetY(), 0.5 + world.getOffsetZ());
        double du = p[0] - o[0], dv = p[1] - o[1];
        if (Math.abs(du) >= Math.abs(dv)) {
            return du > 0 ? dev.buildpali.core.logic.texture.FaceFeatures.Edge.RIGHT : dev.buildpali.core.logic.texture.FaceFeatures.Edge.LEFT;
        }
        return dv > 0 ? dev.buildpali.core.logic.texture.FaceFeatures.Edge.BOTTOM : dev.buildpali.core.logic.texture.FaceFeatures.Edge.TOP;
    }

    /** {@code #gradient[line|sphere:a:b][stops]} with the tool's flags. */
    public static String pattern(EditorState st, BlockPos a, BlockPos b, List<String> stops) {
        StringBuilder list = new StringBuilder();
        for (String s : stops) {
            String id = CommandContextHelper.patternToken(s);
            if (id.isEmpty()) continue;
            if (list.length() > 0) list.append(',');
            list.append(id.startsWith("minecraft:") ? id.substring(10) : id);
        }
        String shape = st.gradientSphere ? "sphere" : "line";
        return String.format(Locale.ROOT, "#gradient[%s:%d,%d,%d:%d,%d,%d][%s]", shape, a.getX(), a.getY(), a.getZ(),
            b.getX(), b.getY(), b.getZ(), list)
            + (st.gradientDither ? "[dither]" : "") + CURVE_FLAGS[Math.max(0, Math.min(3, st.gradientCurve))] + (st.gradientCut ? "[cut]" : "");
    }

    private static final String[] CURVE_FLAGS = {"", "[smooth]", "[in]", "[out]"};

    /** The tool's curve as the pattern's. */
    public static dev.buildpali.core.logic.edit.pattern.GradientPattern.Curve curve(EditorState st) {
        return dev.buildpali.core.logic.edit.pattern.GradientPattern.Curve.values()[Math.max(0, Math.min(3, st.gradientCurve))];
    }

    /** The second click: paints the selection from {@code a} to {@code b}. */
    public static void apply(EditorState st, BlockPos a, BlockPos b) {
        // the same blocks the ghost showed (turned blocks facing their best way)
        List<String> stops = oriented(st, a, b, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GradientGhost.stops(st, a, b));
        if (stops.size() < 2) {
            st.showToast(Text.translatable("gui.toast.gradient_too_few").getString(), true);
            return;
        }
        String pattern = pattern(st, a, b, stops);
        if (pattern.length() > 256) {
            st.showToast(Text.translatable("gui.toast.gradient_too_long").getString(), true);
            return;
        }
        if (st.gradientFill) GuiEditorPackets.op("set", pattern);
        else GuiEditorPackets.op("replace", pattern, 1, "", "#existing");
        st.showToast(GuiText.tr("gui.toast.gradient_tool_done", stops.size()).getString(), false);
    }
}
