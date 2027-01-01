package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import dev.buildpali.core.logic.edit.pattern.GradientPattern;
import dev.buildpali.core.logic.texture.FaceFeatures;
import dev.buildpali.core.logic.texture.FaceOrientation;
import dev.buildpali.core.logic.texture.SideKinds;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.GradientBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorUpload;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GradientGhost;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure gradient ladder computation and command dispatch logic independent of UI widgets.
 */
public final class GradientToolLogic {

    private static final String[] CURVE_FLAGS = {"", ",curve=smooth", ",curve=in", ",curve=out"};

    private GradientToolLogic() {}

    /** Builds block ladder stops from {@code gradientFrom} to {@code gradientTo}. */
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
        Identifier key = Identifier.tryParse(id == null ? "" : id.trim().contains(":") ? id.trim() : "minecraft:" + id.trim());
        return key != null && Registries.BLOCK.containsId(key) ? Registries.BLOCK.get(key) : null;
    }

    /** Chooses optimal horizontal facings for turned stops along the run from {@code a} to {@code b}. */
    public static List<String> oriented(EditorState st, BlockPos a, BlockPos b, List<String> stops) {
        return oriented(st, a, b, stops, shownFace(st));
    }

    private static Direction shownFace(EditorState st) {
        return st.selectionPos1 == null || st.selectionPos2 == null ? null : shownFace(st.selectionPos1, st.selectionPos2);
    }

    private static List<String> oriented(EditorState st, BlockPos a, BlockPos b, List<String> stops, Direction shown) {
        if (st.gradientSphere || shown == null || stops == null || a == null || b == null) return stops;
        Direction run = Direction.getFacing(b.getX() - a.getX(), b.getY() - a.getY(), b.getZ() - a.getZ());
        if (run.getAxis() == shown.getAxis() || a.equals(b)) return stops;
        FaceFeatures.Edge toward = edgeFor(shown, run);
        List<List<FaceFeatures>> options = new ArrayList<>();
        List<List<String>> names = new ArrayList<>();
        Direction[] ways = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (String id : stops) {
            List<FaceFeatures> faces = new ArrayList<>();
            List<String> ids = new ArrayList<>();
            Block blk = block(id);
            if (blk != null && turns(blk)) {
                for (var w : ways) {
                    var state = blk.getDefaultState().with(Properties.HORIZONTAL_FACING, w);
                    var f = BlockFaceTable.face(state, shown);
                    if (f == null) continue;
                    faces.add(f);
                    ids.add(Registries.BLOCK.getId(blk) + "[facing=" + w.asString() + "]");
                }
            }
            if (faces.isEmpty()) {
                var f = blk == null ? null : BlockFaceTable.face(blk.getDefaultState(), shown);
                if (f == null) return stops;
                faces.add(f);
                ids.add(id);
            }
            options.add(faces);
            names.add(ids);
        }
        int[] pick = FaceOrientation.choose(options, toward);
        List<String> out = new ArrayList<>();
        for (int k = 0; k < pick.length; k++) out.add(names.get(k).get(pick[k]));
        return out;
    }

    public static boolean turns(Block blk) {
        var st = blk.getDefaultState();
        return st.contains(Properties.HORIZONTAL_FACING)
            && SideKinds.classify(BlockColorUpload.sides(st)).kind == SideKinds.Kind.TURNED;
    }

    public static Direction shownFace(BlockPos p1, BlockPos p2) {
        int tx = Math.abs(p1.getX() - p2.getX()), ty = Math.abs(p1.getY() - p2.getY()), tz = Math.abs(p1.getZ() - p2.getZ());
        var cam = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
        double cx = (p1.getX() + p2.getX()) / 2.0 + 0.5, cy = (p1.getY() + p2.getY()) / 2.0 + 0.5, cz = (p1.getZ() + p2.getZ()) / 2.0 + 0.5;
        if (ty <= tx && ty <= tz) return cam.y >= cy ? Direction.UP : Direction.DOWN;
        if (tx <= tz) return cam.x >= cx ? Direction.EAST : Direction.WEST;
        return cam.z >= cz ? Direction.SOUTH : Direction.NORTH;
    }

    public static FaceFeatures.Edge edgeFor(Direction shown, Direction world) {
        double[] o = BlockFaceTable.facePoint(shown, 0.5, 0.5, 0.5);
        double[] p = BlockFaceTable.facePoint(shown, 0.5 + world.getOffsetX(), 0.5 + world.getOffsetY(), 0.5 + world.getOffsetZ());
        double du = p[0] - o[0], dv = p[1] - o[1];
        if (Math.abs(du) >= Math.abs(dv)) {
            return du > 0 ? FaceFeatures.Edge.RIGHT : FaceFeatures.Edge.LEFT;
        }
        return dv > 0 ? FaceFeatures.Edge.BOTTOM : FaceFeatures.Edge.TOP;
    }

    public static String pattern(EditorState st, BlockPos a, BlockPos b, List<String> stops) {
        StringBuilder list = new StringBuilder();
        for (String s : stops) {
            String id = CommandContextHelper.patternToken(s);
            if (id.isEmpty()) continue;
            if (list.length() > 0) list.append(',');
            list.append(id.startsWith("minecraft:") ? id.substring(10) : id);
        }
        String shape = st.gradientSphere ? "sphere" : "line";
        return String.format(Locale.ROOT, "gradient(%s(%d,%d,%d,%d,%d,%d),%s", shape, a.getX(), a.getY(), a.getZ(),
            b.getX(), b.getY(), b.getZ(), list)
            + (st.gradientDither ? ",dither=blue" : "") + CURVE_FLAGS[Math.max(0, Math.min(3, st.gradientCurve))]
            + (st.gradientCut ? ",cut=true" : "") + ")";
    }

    public static GradientPattern.Curve curve(EditorState st) {
        return GradientPattern.Curve.values()[Math.max(0, Math.min(3, st.gradientCurve))];
    }

    public static void apply(EditorState st, BlockPos a, BlockPos b) {
        List<String> stops = oriented(st, a, b, GradientGhost.stops(st, a, b));
        if (stops.size() < 2) {
            st.showToast(Text.translatable("gui.toast.gradient_too_few").getString(), true);
            return;
        }
        String pattern = pattern(st, a, b, stops);
        if (pattern.length() > 256) {
            st.showToast(Text.translatable("gui.toast.gradient_too_long").getString(), true);
            return;
        }
        Direction shown = shownFace(st);   // as it is seen now: its next run may find another selection or camera
        LastToolEdit.run(() -> {
            String now = pattern(st, a, b, oriented(st, a, b, GradientGhost.stops(st, a, b), shown));
            if (st.gradientFill) GuiEditorPackets.op("set", now);
            else GuiEditorPackets.op("replace", now, 1, "", "existing()");
        });
        st.showToast(GuiText.tr("gui.toast.gradient_tool_done", stops.size()).getString(), false);
    }
}
