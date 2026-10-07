package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.GradientBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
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
        col.child(sectionHeader(Text.translatable("gui.panel.gradient_tool.header").getString()));
        if (st.gradientA == null) {
            col.child(infoLabel(Text.translatable("gui.panel.gradient_tool.hint_start").getString()));
        } else {
            col.child(infoLabel(GuiText.tr("gui.panel.gradient_tool.hint_end",
                st.gradientA.getX(), st.gradientA.getY(), st.gradientA.getZ()).getString()));
            col.child(fullWidthBtn(Text.translatable("gui.panel.gradient_tool.reset").getString(), b -> {
                st.gradientA = null;
                if (onRebuild != null) onRebuild.run();
            }));
        }

        col.child(infoLabel(Text.translatable("gui.panel.gradient_tool.shape").getString()));
        col.child(optionChips(new String[]{
            Text.translatable("gui.panel.gradient_tool.shape.plane").getString(),
            Text.translatable("gui.panel.gradient_tool.shape.sphere").getString()}, st.gradientSphere ? 1 : 0,
            i -> st.gradientSphere = i == 1));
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
            col.child(infoLabel("§7" + String.join(", ", shortIds(stops))));
        }
        col.child(fullWidthBtn(Text.translatable("gui.panel.gradient_tool.make_ladder").getString(), b -> {
            st.gradientStops = ladder(st, st.gradientA, null);
            if (onRebuild != null) onRebuild.run();
        }));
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
        // the same blocks the ghost showed
        List<String> stops = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GradientGhost.stops(st, a, b);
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
        st.gradientStops = stops;
        st.showToast(GuiText.tr("gui.toast.gradient_tool_done", stops.size()).getString(), false);
    }
}
