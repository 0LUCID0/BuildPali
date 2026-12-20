package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.FlipAxis;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.Rotation;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.RotationAxis;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.block.BlockState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Property;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The builder tools' block ghosts while a selection is dragged: what the selection's blocks will be when the drag is
 * let go - extruded (the face's layer repeated outward, or the layers to be carved outlined in red), stacked (a copy at
 * each step), rotated about the grabbed axis, flipped across it. Move and clone are {@link GhostBlockRenderer}'s.
 * <p>
 * The blocks are the selection's snapshot ({@link ClipboardGhostStore#getDragBlocks()}, asked for when the drag
 * starts); they're turned and mirrored the way the server will: cells by {@link ClipboardTransform}'s mappings,
 * states by Minecraft's own rules about Y and in mirrors, by {@link ClipboardTransform#rotateAboutHorizontal} about X
 * and Z (kept as they were where the block won't take the turned value, as the server keeps them).
 */
public final class BuilderGhosts {

    private static final GhostMesh SELECTION = GhostMesh.blocks();
    private static final GhostMesh TRANSFORMED = GhostMesh.blocks();
    private static final GhostMesh CARVED = GhostMesh.outlines();
    private static Object[] transformedKey = new Object[0];
    private static Object[] carvedKey = new Object[0];

    private BuilderGhosts() {
    }

    /** Draws the builder ghost for the drag in progress, if there's one with blocks to show. */
    static void render(MatrixStack matrices, Vec3d cam, EditorState f) {
        if (f.selectionPos1 == null || f.selectionPos2 == null || !SelectionGrabHandler.isGrabbing()) return;
        Map<BlockPos, Integer> drag = ClipboardGhostStore.getDragBlocks();
        if (drag.isEmpty()) return;
        BlockPos min = new BlockPos(Math.min(f.selectionPos1.getX(), f.selectionPos2.getX()),
            Math.min(f.selectionPos1.getY(), f.selectionPos2.getY()), Math.min(f.selectionPos1.getZ(), f.selectionPos2.getZ()));
        int[] size = {Math.abs(f.selectionPos1.getX() - f.selectionPos2.getX()) + 1,
            Math.abs(f.selectionPos1.getY() - f.selectionPos2.getY()) + 1, Math.abs(f.selectionPos1.getZ() - f.selectionPos2.getZ()) + 1};
        String tool = f.builderTool == null ? "" : f.builderTool;
        switch (tool) {
            case "stack" -> {
                int n = SelectionGrabHandler.builderStackCount();
                if (n <= 0) return;
                int[] step = SelectionGrabHandler.builderStackStep();
                if (!SELECTION.builtFor(drag)) SELECTION.buildBlocks(drag, resolve(drag), PreviewPalette.A_BLOCK);
                for (int i = 1; i <= n; i++) SELECTION.draw(matrices, cam, min.add(step[0] * i, step[1] * i, step[2] * i));
            }
            case "rotate" -> {
                double deg = SelectionGrabHandler.builderRotateDegrees();
                if (deg == 0) return;
                RotationAxis axis = axisOf(SelectionGrabHandler.getGrabbedAxis());
                Object[] key = {drag, axis, deg, size[0], size[1], size[2]};
                if (!Arrays.equals(key, transformedKey) || !TRANSFORMED.builtFor(transformedKey)) {
                    transformedKey = key;
                    TRANSFORMED.buildBlocks(transformedKey, rotatedFree(drag, size, axis, deg), PreviewPalette.A_BLOCK);
                }
                TRANSFORMED.draw(matrices, cam, rotatedMin(min, size, axis, deg));
            }
            case "flip" -> {
                if (!SelectionGrabHandler.builderFlipArmed()) return;
                FlipAxis axis = FlipAxis.valueOf(axisOf(SelectionGrabHandler.getGrabbedAxis()).name());
                Object[] key = {drag, axis, size[0], size[1], size[2]};
                if (!Arrays.equals(key, transformedKey) || !TRANSFORMED.builtFor(transformedKey)) {
                    transformedKey = key;
                    TRANSFORMED.buildBlocks(transformedKey, flipped(drag, size, axis), PreviewPalette.A_BLOCK);
                }
                TRANSFORMED.draw(matrices, cam, min);
            }
            case "extrude" -> {
                int k = SelectionGrabHandler.builderExtrudeBlocks();
                SelectionGrabHandler.Face face = SelectionGrabHandler.getGrabbedFace();
                if (k == 0 || face == SelectionGrabHandler.Face.NONE) return;
                Object[] key = {drag, face, k, size[0], size[1], size[2]};
                if (k > 0) {
                    if (!Arrays.equals(key, transformedKey) || !TRANSFORMED.builtFor(transformedKey)) {
                        transformedKey = key;
                        TRANSFORMED.buildBlocks(transformedKey, extruded(drag, size, face, k), PreviewPalette.A_BLOCK);
                    }
                    TRANSFORMED.draw(matrices, cam, min);
                } else {
                    if (!Arrays.equals(key, carvedKey) || !CARVED.builtFor(carvedKey)) {
                        carvedKey = key;
                        CARVED.buildOutlines(carvedKey, carved(drag, size, face, -k), 1f, 0.3f, 0.3f, 0.9f);
                    }
                    CARVED.draw(matrices, cam, min);
                }
            }
            default -> { }
        }
    }

    // ── what each tool will make of the selection's cells (relative to its min corner) ──

    public static RotationAxis axisOf(SelectionGrabHandler.Axis a) {
        return a == SelectionGrabHandler.Axis.X ? RotationAxis.X : a == SelectionGrabHandler.Axis.Z ? RotationAxis.Z : RotationAxis.Y;
    }

    /** Where the rotated selection's min corner lands: the turned box centred where the old one was (as the server). */
    public static BlockPos rotatedMin(BlockPos min, int[] size, RotationAxis axis, Rotation r) {
        return rotatedMin(min, size, axis, (double) r.getDegrees());
    }

    /** {@link #rotatedMin(BlockPos, int[], RotationAxis, Rotation)} for any angle. */
    public static BlockPos rotatedMin(BlockPos min, int[] size, RotationAxis axis, double degrees) {
        int[] n = ClipboardTransform.freeRotatedSize(size[0], size[1], size[2], axis, degrees);
        return min.add(Math.floorDiv(size[0] - n[0], 2), Math.floorDiv(size[1] - n[1], 2), Math.floorDiv(size[2] - n[2], 2));
    }

    /**
     * The selection's cells turned by any angle, as the server turns them: quarter turns exactly
     * ({@link #rotated}), others by three shears, each source cell moving to exactly one cell ({@link ClipboardTransform#freeSource}),
     * the states turned by the nearest quarter turn.
     */
    public static Map<BlockPos, BlockState> rotatedFree(Map<BlockPos, Integer> cells, int[] size, RotationAxis axis, double degrees) {
        if (ClipboardTransform.isQuarterTurn(degrees)) return rotated(cells, size, axis, Rotation.fromDegrees((int) Math.rint(degrees)));
        int[] turned = ClipboardTransform.freeRotatedSize(size[0], size[1], size[2], axis, degrees);
        Rotation stateTurn = ClipboardTransform.nearestQuarter(degrees);
        Map<BlockState, BlockState> statesTurned = new HashMap<>();
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (int x = 0; x < turned[0]; x++) {
            for (int y = 0; y < turned[1]; y++) {
                for (int z = 0; z < turned[2]; z++) {
                    int[] src = ClipboardTransform.freeSource(x, y, z, size, turned, axis, degrees);
                    if (src == null) continue;
                    Integer raw = cells.get(new BlockPos(src[0], src[1], src[2]));
                    BlockState s = raw == null ? null : ClipboardGhostStore.resolveState(raw);
                    if (s == null) continue;
                    out.put(new BlockPos(x, y, z), statesTurned.computeIfAbsent(s, st -> stateTurn == Rotation.NONE ? st : rotateState(st, axis, stateTurn)));
                }
            }
        }
        return out;
    }

    public static Map<BlockPos, BlockState> rotated(Map<BlockPos, Integer> cells, int[] size, RotationAxis axis, Rotation r) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        Map<BlockState, BlockState> turned = new HashMap<>();
        for (Map.Entry<BlockPos, Integer> e : cells.entrySet()) {
            BlockState s = ClipboardGhostStore.resolveState(e.getValue());
            if (s == null) continue;
            BlockPos p = e.getKey();
            int[] at = ClipboardTransform.rotatedPosition(p.getX(), p.getY(), p.getZ(), size[0], size[1], size[2], axis, r);
            out.put(new BlockPos(at[0], at[1], at[2]), turned.computeIfAbsent(s, st -> rotateState(st, axis, r)));
        }
        return out;
    }

    public static Map<BlockPos, BlockState> flipped(Map<BlockPos, Integer> cells, int[] size, FlipAxis axis) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        Map<BlockState, BlockState> mirrored = new HashMap<>();
        for (Map.Entry<BlockPos, Integer> e : cells.entrySet()) {
            BlockState s = ClipboardGhostStore.resolveState(e.getValue());
            if (s == null) continue;
            BlockPos p = e.getKey();
            int[] at = ClipboardTransform.flippedPosition(p.getX(), p.getY(), p.getZ(), size[0], size[1], size[2], axis);
            out.put(new BlockPos(at[0], at[1], at[2]), mirrored.computeIfAbsent(s, st -> flipState(st, axis)));
        }
        return out;
    }

    /** The face's layer (its solid cells) repeated {@code k} layers outward, relative to the selection's min. */
    public static Map<BlockPos, BlockState> extruded(Map<BlockPos, Integer> cells, int[] size, SelectionGrabHandler.Face face, int k) {
        int axis = axisIndex(face), sign = sign(face);
        int layer = sign > 0 ? size[axis] - 1 : 0;
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (Map.Entry<BlockPos, Integer> e : cells.entrySet()) {
            int[] p = {e.getKey().getX(), e.getKey().getY(), e.getKey().getZ()};
            if (p[axis] != layer) continue;
            BlockState s = ClipboardGhostStore.resolveState(e.getValue());
            if (s == null) continue;
            for (int i = 1; i <= k; i++) {
                int[] q = p.clone();
                q[axis] = layer + sign * i;
                out.put(new BlockPos(q[0], q[1], q[2]), s);
            }
        }
        return out;
    }

    /** The selection's solid cells in the {@code k} layers carved from the face inward. */
    static BlockPos[] carved(Map<BlockPos, Integer> cells, int[] size, SelectionGrabHandler.Face face, int k) {
        int axis = axisIndex(face), sign = sign(face);
        int layer = sign > 0 ? size[axis] - 1 : 0;
        List<BlockPos> out = new ArrayList<>();
        for (Map.Entry<BlockPos, Integer> e : cells.entrySet()) {
            int[] p = {e.getKey().getX(), e.getKey().getY(), e.getKey().getZ()};
            int depth = sign > 0 ? layer - p[axis] : p[axis] - layer;
            if (depth >= 0 && depth < k && ClipboardGhostStore.resolveState(e.getValue()) != null) out.add(e.getKey());
        }
        return out.toArray(new BlockPos[0]);
    }

    private static int axisIndex(SelectionGrabHandler.Face face) {
        return switch (face) {
            case X_MIN, X_MAX -> 0;
            case Y_MIN, Y_MAX -> 1;
            default -> 2;
        };
    }

    private static int sign(SelectionGrabHandler.Face face) {
        return face == SelectionGrabHandler.Face.X_MAX || face == SelectionGrabHandler.Face.Y_MAX || face == SelectionGrabHandler.Face.Z_MAX ? 1 : -1;
    }

    // ── block states, as the server turns them ──

    /** About Y by Minecraft's rule; about X or Z by the shared rule, kept where the block won't take it. */
    public static BlockState rotateState(BlockState s, RotationAxis axis, Rotation r) {
        if (axis == RotationAxis.Y) {
            return s.rotate(switch (r) {
                case CW_90 -> BlockRotation.CLOCKWISE_90;
                case CW_180 -> BlockRotation.CLOCKWISE_180;
                case CW_270 -> BlockRotation.COUNTERCLOCKWISE_90;
                default -> BlockRotation.NONE;
            });
        }
        String was = stateString(s);
        String turned = ClipboardTransform.rotateAboutHorizontal(was, axis, r);
        if (turned.equals(was)) return s;
        BlockState out = s;
        for (Map.Entry<String, String> e : props(turned).entrySet()) {
            Property<?> prop = s.getBlock().getStateManager().getProperty(e.getKey());
            if (prop == null) continue;
            BlockState next = with(out, prop, e.getValue());
            if (next == null) return s;   // a value it won't take: as it was
            out = next;
        }
        return out;
    }

    /** Across X or Z by Minecraft's mirror; across Y by the shared rule (Minecraft has no vertical mirror). */
    public static BlockState flipState(BlockState s, FlipAxis axis) {
        if (axis == FlipAxis.X) return s.mirror(BlockMirror.FRONT_BACK);
        if (axis == FlipAxis.Z) return s.mirror(BlockMirror.LEFT_RIGHT);
        BlockState out = s;
        for (Map.Entry<String, String> e : props(ClipboardTransform.flipBlockState(stateString(s), axis)).entrySet()) {
            Property<?> prop = s.getBlock().getStateManager().getProperty(e.getKey());
            if (prop == null) continue;
            BlockState next = with(out, prop, e.getValue());
            if (next != null) out = next;
        }
        return out;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState s, Property<T> prop, String value) {
        Optional<T> v = prop.parse(value);
        return v.map(t -> s.with(prop, t)).orElse(null);
    }

    static String stateString(BlockState s) {
        StringBuilder sb = new StringBuilder(Registries.BLOCK.getId(s.getBlock()).toString());
        if (s.getEntries().isEmpty()) return sb.toString();
        sb.append('[');
        boolean first = true;
        for (Map.Entry<Property<?>, Comparable<?>> e : s.getEntries().entrySet()) {
            if (!first) sb.append(',');
            sb.append(e.getKey().getName()).append('=').append(name(e.getKey(), e.getValue()));
            first = false;
        }
        return sb.append(']').toString();
    }

    @SuppressWarnings("unchecked")
    private static <T extends Comparable<T>> String name(Property<T> prop, Comparable<?> value) {
        return prop.name((T) value);
    }

    private static Map<String, String> props(String state) {
        Map<String, String> out = new HashMap<>();
        int open = state.indexOf('[');
        if (open < 0 || !state.endsWith("]")) return out;
        for (String kv : state.substring(open + 1, state.length() - 1).split(",")) {
            int eq = kv.indexOf('=');
            if (eq > 0) out.put(kv.substring(0, eq).trim(), kv.substring(eq + 1).trim());
        }
        return out;
    }

    private static Map<BlockPos, BlockState> resolve(Map<BlockPos, Integer> blocks) {
        Map<BlockPos, BlockState> out = new HashMap<>(blocks.size() * 2);
        for (Map.Entry<BlockPos, Integer> e : blocks.entrySet()) {
            BlockState s = ClipboardGhostStore.resolveState(e.getValue());
            if (s != null) out.put(e.getKey(), s);
        }
        return out;
    }

}
