package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.ProceduralRecipe;
import dev.buildpali.api.object.RotationMode;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.core.logic.clipboard.transform.ClipboardBlockStateHelper;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransformAdapters;
import dev.buildpali.core.logic.clipboard.transform.ShearTurn;
import dev.buildpali.core.logic.edit.operation.PackedBatchOperation;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.core.logic.shape.SdfShape;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The one rule that turns a block source and its total transform into world blocks, without losing or doubling a block.
 *
 * <p>Coordinates are block centres measured from the pivot and kept doubled as integers, so a pivot on a block corner
 * stays exact. A turn is split into whole quarter turns (exact) and a rest of at most 45 degrees, which
 * {@link RotationMode#SHEAR} applies as three shears: each moves whole rows by a whole number of blocks with rounding
 * symmetric about zero, so the result is a bijection and the same shears with the opposite angle undo it exactly.
 * {@link RotationMode#NEAREST} and a scale other than 1 take the nearest source block instead, so data-carrying
 * blocks are counted and a bake that doubles or drops one is reported as not {@link Bake#ok()}.
 *
 * <p>Parts:
 * <ul>
 *   <li>entry points: {@link #bake(VoxelObject)}, {@link #bake(Map, HalfBlockPos, Transform3d, RotationMode, Options)};</li>
 *   <li>shape objects: {@link #bakeField} samples a {@link ProceduralRecipe.ShapeFieldRecipe} through the inverse transform;</li>
 *   <li>geometry: mirror, scale, quarter turns, shears, nearest-source turn, two-block pairs, offset;</li>
 *   <li>block states: {@link #worldState}, {@link #sourceState};</li>
 *   <li>result: {@link Bake} with the world blocks, where each came from and the data checks.</li>
 * </ul>
 */
public final class VoxelObjectBaker {

    private VoxelObjectBaker() {}

    /** Whether a source block carries data that must exist exactly once (a block entity's contents). */
    public interface DataProbe {
        boolean carriesData(ClipboardBlockEntry entry);
    }

    /** Blocks with block-entity data ({@link Block#getDataKey()}) or entity data attached. */
    public static final DataProbe ENTITY_DATA = e -> e.entityData() != null
        || (e.block() != null && e.block().getDataKey() != null);

    /** The block-state rules and the data probe a bake uses. */
    public static final class Options {
        final ClipboardTransform.StateTransformer states;
        final DataProbe probe;

        public Options(ClipboardTransform.StateTransformer states, DataProbe probe) {
            this.states = states != null ? states : ClipboardTransform.DEFAULT_STATES;
            this.probe = probe != null ? probe : ENTITY_DATA;
        }

        public static Options defaults() {
            return new Options(ClipboardTransform.DEFAULT_STATES, ENTITY_DATA);
        }
    }

    /** A baked placement: world blocks, the source key each came from, and what went wrong if anything. */
    public static final class Bake {
        private final Map<BlockPos3i, ClipboardBlockEntry> blocks;
        private final Map<BlockPos3i, BlockPos3i> sourceOf;
        private final boolean bijective;
        private final int dataDuplicates;
        private final int dataLosses;
        private final int collisions;
        private final int pairConflicts;

        Bake(Map<BlockPos3i, ClipboardBlockEntry> blocks, Map<BlockPos3i, BlockPos3i> sourceOf, boolean bijective,
             int dataDuplicates, int dataLosses, int collisions, int pairConflicts) {
            this.pairConflicts = pairConflicts;
            this.blocks = blocks;
            this.sourceOf = sourceOf;
            this.bijective = bijective;
            this.dataDuplicates = dataDuplicates;
            this.dataLosses = dataLosses;
            this.collisions = collisions;
        }

        /** World position to block, in a stable order. */
        public Map<BlockPos3i, ClipboardBlockEntry> blocks() { return blocks; }
        /** World position to the source key it was made from. */
        public Map<BlockPos3i, BlockPos3i> sourceOf() { return sourceOf; }
        /** Whether every source block appears exactly once (shears without scale always). */
        public boolean bijective() { return bijective; }
        /** Data-carrying source blocks placed more than once (extra copies). */
        public int dataDuplicates() { return dataDuplicates; }
        /** Data-carrying source blocks not placed at all. */
        public int dataLosses() { return dataLosses; }
        /** Source blocks that landed on a cell another one already took (never for shears). */
        public int collisions() { return collisions; }
        /** Two-block pairs (bed, double chest, door) the shears would part whose partner cell holds another pair. */
        public int pairConflicts() { return pairConflicts; }
        /** Whether the bake may be written: no data doubled or lost, no collision and no pair parted. */
        public boolean ok() { return dataDuplicates == 0 && dataLosses == 0 && collisions == 0 && pairConflicts == 0; }
    }

    public static Bake bake(VoxelObject obj) {
        return bake(obj, Options.defaults());
    }

    public static Bake bake(VoxelObject obj, Options options) {
        if (obj.recipe() instanceof ProceduralRecipe.ShapeFieldRecipe) {
            return bakeField((ProceduralRecipe.ShapeFieldRecipe) obj.recipe(), obj.pivot(), obj.transform(), options);
        }
        return bake(obj.blocks(), obj.pivot(), obj.transform(), obj.rotationMode(), options);
    }

    // ------------------------------------------------------------------ shape field

    /**
     * Bakes a round shape from its field: each world block centre near the placement is taken back through the
     * transform (offset, then the turns Y, X, Z, then the scale, then the mirror) and is solid when the field there
     * is inside; a hollow shape keeps the solid blocks with one of their six world neighbours outside the surface
     * field. A scale {@code s} samples {@code f(p / s) · min(s)}. Nothing is moved block by block, so turns and
     * scales lose nothing; the result is no bijection, so world edits on it cannot be absorbed (drift is refused).
     */
    static Bake bakeField(ProceduralRecipe.ShapeFieldRecipe recipe, HalfBlockPos pivot, Transform3d t, Options options) {
        Options o = options != null ? options : Options.defaults();
        Transform3d tr = t != null ? t : Transform3d.identity();
        SdfShape shape = ShapeObjectRecipe.shapeOf(recipe);
        FieldPlacement fp = new FieldPlacement(pivot, tr);

        // The world box: the shape's cell box (one block bigger) carried forward through the transform.
        int[] cells = shape.cellRange();
        double[] origin = shape.origin();
        double[] lo = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
        double[] hi = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int corner = 0; corner < 8; corner++) {
            double[] p = new double[3];
            for (int a = 0; a < 3; a++) {
                int cell = (corner >> a & 1) == 0 ? cells[a] - 1 : cells[a + 3] + 1;
                p[a] = cell - origin[a];
            }
            double[] w = fp.forward(p);
            for (int a = 0; a < 3; a++) {
                lo[a] = Math.min(lo[a], w[a]);
                hi[a] = Math.max(hi[a], w[a]);
            }
        }
        int x0 = (int) Math.floor(lo[0]) - 1, y0 = (int) Math.floor(lo[1]) - 1, z0 = (int) Math.floor(lo[2]) - 1;
        int x1 = (int) Math.ceil(hi[0]) + 1, y1 = (int) Math.ceil(hi[1]) + 1, z1 = (int) Math.ceil(hi[2]) + 1;

        Block block = SimpleBlock.parse(recipe.getBlockState());
        String st = ClipboardTransformAdapters.toBlockState(block);
        String ws = worldState(st, tr, o.states);
        if (!ws.equals(st)) block = ClipboardTransformAdapters.withState(block, ws);

        double k = fp.minScale();
        Map<BlockPos3i, ClipboardBlockEntry> out = new LinkedHashMap<>();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = y0; y <= y1; y++) {
                    if (!BlockSampling.inside(fieldAt(shape, fp, x, y, z, false, k))) continue;
                    if (recipe.isHollow()
                        && BlockSampling.inside(fieldAt(shape, fp, x + 1, y, z, true, k))
                        && BlockSampling.inside(fieldAt(shape, fp, x - 1, y, z, true, k))
                        && BlockSampling.inside(fieldAt(shape, fp, x, y + 1, z, true, k))
                        && BlockSampling.inside(fieldAt(shape, fp, x, y - 1, z, true, k))
                        && BlockSampling.inside(fieldAt(shape, fp, x, y, z + 1, true, k))
                        && BlockSampling.inside(fieldAt(shape, fp, x, y, z - 1, true, k))) continue;
                    BlockPos3i w = new BlockPos3i(x, y, z);
                    out.put(w, new ClipboardBlockEntry(w, block));
                }
            }
        }
        return new Bake(out, java.util.Collections.<BlockPos3i, BlockPos3i>emptyMap(), false, 0, 0, 0, 0);
    }

    /** The fill (or surface) field, scaled back to world blocks, at the world block centre (x, y, z). */
    private static double fieldAt(SdfShape shape, FieldPlacement fp, int x, int y, int z, boolean surface, double k) {
        double[] p = fp.inverse(x, y, z);
        return k * (surface ? shape.surfaceAt(p[0], p[1], p[2]) : shape.fillAt(p[0], p[1], p[2]));
    }

    /**
     * The continuous form of the block bake's placement: mirror and scale about the pivot, turns about Z, X, then Y
     * (each about the pivot as the block bake moves it, so a quarter turn lands on the same grid), then the offset.
     */
    private static final class FieldPlacement {
        final double[] finalPivot = new double[3];
        final double[] scale;
        final boolean[] mirror;
        final double offX, offY, offZ;
        /** Per turn in {@link #TURN_ORDER}: its cosine and sine (exact for quarter turns), first and second axis,
         *  and the axis the pivot moved on or -1. */
        final double[] cos = new double[3], sin = new double[3];
        final boolean[] turns = new boolean[3];
        final int[] first = new int[3], second = new int[3], shifted = new int[3];

        FieldPlacement(HalfBlockPos pv, Transform3d tr) {
            int[] p2 = {pv.x2(), pv.y2(), pv.z2()};
            scale = new double[]{Math.abs(tr.scaleX()), Math.abs(tr.scaleY()), Math.abs(tr.scaleZ())};
            mirror = new boolean[]{tr.mirrorX(), tr.mirrorY(), tr.mirrorZ()};
            for (int i = 0; i < TURN_ORDER.length; i++) {
                Transform3d.Axis axis = TURN_ORDER[i];
                double theta = tr.angle(axis);
                int f = axis == Transform3d.Axis.X ? 1 : 0;
                int s = axis == Transform3d.Axis.Y ? 2 : axis == Transform3d.Axis.X ? 2 : 1;
                first[i] = f;
                second[i] = s;
                shifted[i] = -1;
                if (theta == 0) continue;
                turns[i] = true;
                double rest = theta - 90.0 * quarters(theta);
                if (rest == 0) {
                    int q = Math.floorMod(quarters(theta), 4);
                    cos[i] = q == 0 ? 1 : q == 2 ? -1 : 0;
                    sin[i] = q == 1 ? 1 : q == 3 ? -1 : 0;
                } else {
                    cos[i] = Math.cos(Math.toRadians(theta));
                    sin[i] = Math.sin(Math.toRadians(theta));
                }
                if ((quarters(theta) & 1) != 0 && ((p2[f] ^ p2[s]) & 1) != 0) {
                    int even = (p2[f] & 1) == 0 ? f : s;
                    p2[even] += 1;
                    shifted[i] = even;
                }
            }
            for (int a = 0; a < 3; a++) finalPivot[a] = p2[a] / 2.0;
            offX = tr.offsetX();
            offY = tr.offsetY();
            offZ = tr.offsetZ();
        }

        double minScale() {
            return Math.min(scale[0], Math.min(scale[1], scale[2]));
        }

        /** A point given from the original pivot in the source frame, as a world point. */
        double[] forward(double[] src) {
            double[] q = src.clone();
            for (int a = 0; a < 3; a++) {
                if (mirror[a]) q[a] = -q[a];
                q[a] *= scale[a];
            }
            for (int i = 0; i < 3; i++) {
                if (!turns[i]) continue;
                if (shifted[i] >= 0) q[shifted[i]] -= 0.5;
                double c = cos[i], s = sin[i];
                double f = q[first[i]], g = q[second[i]];
                q[first[i]] = f * c - g * s;
                q[second[i]] = f * s + g * c;
            }
            return new double[]{q[0] + finalPivot[0] + offX, q[1] + finalPivot[1] + offY, q[2] + finalPivot[2] + offZ};
        }

        /** A world point taken back to the source frame, measured from the original pivot. */
        double[] inverse(double x, double y, double z) {
            double[] q = {x - offX - finalPivot[0], y - offY - finalPivot[1], z - offZ - finalPivot[2]};
            for (int i = 2; i >= 0; i--) {
                if (!turns[i]) continue;
                double c = cos[i], s = sin[i];
                double f = q[first[i]], g = q[second[i]];
                q[first[i]] = f * c + g * s;
                q[second[i]] = -f * s + g * c;
                if (shifted[i] >= 0) q[shifted[i]] += 0.5;
            }
            for (int a = 0; a < 3; a++) {
                q[a] /= scale[a];
                if (mirror[a]) q[a] = -q[a];
            }
            return q;
        }
    }

    /**
     * Bakes {@code source} (keyed by offset from {@code pivot.floorBlock()}) turned about {@code pivot} by {@code t}.
     */
    public static Bake bake(Map<BlockPos3i, ClipboardBlockEntry> source, HalfBlockPos pivot, Transform3d t,
                            RotationMode mode, Options options) {
        Options o = options != null ? options : Options.defaults();
        Transform3d tr = t != null ? t : Transform3d.identity();
        RotationMode m = mode != null ? mode : RotationMode.SHEAR;
        int n = source.size();
        BlockPos3i[] keys = source.keySet().toArray(new BlockPos3i[0]);
        BlockPos3i anchor = pivot.floorBlock();
        int[] p2 = {pivot.x2(), pivot.y2(), pivot.z2()};

        Cells c = new Cells(n);
        for (int i = 0; i < n; i++) {
            BlockPos3i k = keys[i];
            c.u[0][i] = 2 * (anchor.getX() + k.getX()) - p2[0];
            c.u[1][i] = 2 * (anchor.getY() + k.getY()) - p2[1];
            c.u[2][i] = 2 * (anchor.getZ() + k.getZ()) - p2[2];
            c.src[i] = i;
        }

        // 1. mirror (exact: a doubled coordinate keeps its parity when negated)
        boolean[] mirror = {tr.mirrorX(), tr.mirrorY(), tr.mirrorZ()};
        for (int a = 0; a < 3; a++) {
            if (!mirror[a]) continue;
            for (int i = 0; i < c.n; i++) c.u[a][i] = -c.u[a][i];
        }

        // 2. scale (nearest source block, not a bijection)
        boolean exact = tr.unscaled() && (m == RotationMode.SHEAR || tr.quarterTurnsOnly());
        if (!tr.unscaled()) c = scale(c, p2, new double[]{tr.scaleX(), tr.scaleY(), tr.scaleZ()});

        // 3. turns about Z, X, then Y (Y outermost: a turn about Y is about the world's vertical)
        boolean sheared = false;
        for (Transform3d.Axis axis : TURN_ORDER) {
            double theta = tr.angle(axis);
            if (theta == 0) continue;
            int f = axis == Transform3d.Axis.X ? 1 : 0;
            int s = axis == Transform3d.Axis.Y ? 2 : axis == Transform3d.Axis.X ? 2 : 1;
            int k = quarters(theta);
            double phi = theta - 90.0 * k;
            if ((k & 1) != 0 && ((p2[f] ^ p2[s]) & 1) != 0) {
                // A quarter turn swaps the two axes' grids: move the pivot half a block on the whole-block axis
                // (toward +) so both sit on the same grid. The cells do not move.
                int even = (p2[f] & 1) == 0 ? f : s;
                p2[even] += 1;
                for (int i = 0; i < c.n; i++) c.u[even][i] -= 1;
            }
            quarterTurn(c, f, s, k);
            if (phi != 0) {
                if (m == RotationMode.SHEAR) {
                    shearTurn(c, f, s, phi);
                    sheared = true;
                }
                else c = nearestTurn(c, p2, f, s, phi);
            }
        }

        // 3b. shears may part a two-block pair: its partner follows the reference cell
        int pairConflicts = exact && sheared ? keepPairs(c, keys, source, tr) : 0;

        // 4. offset and world positions
        int ox = roundSym(tr.offsetX()), oy = roundSym(tr.offsetY()), oz = roundSym(tr.offsetZ());
        Map<String, String> stateCache = new HashMap<>();
        Map<BlockPos3i, ClipboardBlockEntry> out = new LinkedHashMap<>(c.n * 2);
        Map<BlockPos3i, BlockPos3i> from = new HashMap<>(c.n * 2);
        int[] used = new int[n];
        int collisions = 0;
        for (int i = 0; i < c.n; i++) {
            BlockPos3i w = new BlockPos3i((p2[0] + c.u[0][i]) / 2 + ox, (p2[1] + c.u[1][i]) / 2 + oy,
                (p2[2] + c.u[2][i]) / 2 + oz);
            if (out.containsKey(w)) {
                collisions++;
                continue;
            }
            int si = c.src[i];
            used[si]++;
            ClipboardBlockEntry e = source.get(keys[si]);
            Block b = e.block();
            if (b != null) {
                String st = ClipboardTransformAdapters.toBlockState(b);
                String ws = stateCache.computeIfAbsent(st, x -> worldState(x, tr, o.states));
                if (!ws.equals(st)) b = ClipboardTransformAdapters.withState(b, ws);
            }
            out.put(w, new ClipboardBlockEntry(w, b, e.entityData()));
            from.put(w, keys[si]);
        }

        int dup = 0, lost = 0;
        boolean everyOnce = collisions == 0;
        for (int i = 0; i < n; i++) {
            if (used[i] != 1) everyOnce = false;
            if (!o.probe.carriesData(source.get(keys[i]))) continue;
            if (used[i] == 0) lost++;
            else if (used[i] > 1) dup += used[i] - 1;
        }
        return new Bake(out, from, exact ? collisions == 0 : everyOnce, dup, lost, collisions, pairConflicts);
    }

    private static final Transform3d.Axis[] TURN_ORDER = {Transform3d.Axis.Z, Transform3d.Axis.X, Transform3d.Axis.Y};

    /** Cells being baked: doubled coordinates from the pivot and the source index of each. */
    private static final class Cells {
        final int n;
        final int[][] u;
        final int[] src;

        Cells(int n) {
            this.n = n;
            this.u = new int[3][n];
            this.src = new int[n];
        }
    }

    /** Whole quarter turns in {@code degrees} ({@link ShearTurn#quarters}). */
    static int quarters(double degrees) {
        return ShearTurn.quarters(degrees);
    }

    /** {@link ShearTurn#roundSym}: a half rounds away from zero. */
    static int roundSym(double v) {
        return ShearTurn.roundSym(v);
    }

    /** Turns every cell by {@code k} quarter turns ({@link ShearTurn#quarterTurn}). */
    private static void quarterTurn(Cells c, int f, int s, int k) {
        if (Math.floorMod(k, 4) == 0) return;
        for (int i = 0; i < c.n; i++) {
            int[] p = ShearTurn.quarterTurn(c.u[f][i], c.u[s][i], k);
            c.u[f][i] = p[0];
            c.u[s][i] = p[1];
        }
    }

    /** Turns every cell by {@code phi} (at most 45 degrees either way) as three shears ({@link ShearTurn#shear}). */
    static void shearTurn(Cells c, int f, int s, double phi) {
        for (int i = 0; i < c.n; i++) {
            int[] p = ShearTurn.shear(c.u[f][i], c.u[s][i], phi);
            c.u[f][i] = p[0];
            c.u[s][i] = p[1];
        }
    }

    /**
     * Puts each two-block pair back together after the shears: the partner (bed head, right half of a double chest,
     * upper half of a door or tall plant) moves to the reference cell plus the pair's step turned by the transform's
     * quarter turns, the way its block state turns. A plain block on that cell swaps into the partner's old cell, so
     * every block still appears once; another pair's block there is a conflict and is counted, not moved.
     */
    private static int keepPairs(Cells c, BlockPos3i[] keys, Map<BlockPos3i, ClipboardBlockEntry> source, Transform3d tr) {
        Map<BlockPos3i, Integer> keyIndex = new HashMap<>(keys.length * 2);
        for (int i = 0; i < keys.length; i++) keyIndex.put(keys[i], i);
        int[] partner = new int[keys.length];
        int[][] step = new int[keys.length][];
        java.util.Arrays.fill(partner, -1);
        boolean[] paired = new boolean[keys.length];
        for (int i = 0; i < keys.length; i++) {
            int[] d = pairStep(source.get(keys[i]));
            if (d == null) continue;
            Integer p = keyIndex.get(new BlockPos3i(keys[i].getX() + d[0], keys[i].getY() + d[1], keys[i].getZ() + d[2]));
            if (p == null || !isPartnerOf(source.get(keys[i]), source.get(keys[p]))) continue;
            partner[i] = p;
            step[i] = turnStep(d, tr);
            paired[i] = true;
            paired[p] = true;
        }
        int[] cellOf = new int[keys.length];
        for (int i = 0; i < c.n; i++) cellOf[c.src[i]] = i;
        Map<Long, Integer> at = index(c);
        int conflicts = 0;
        for (int r = 0; r < keys.length; r++) {
            if (partner[r] < 0) continue;
            int rc = cellOf[r], pc = cellOf[partner[r]];
            int tx = c.u[0][rc] + 2 * step[r][0], ty = c.u[1][rc] + 2 * step[r][1], tz = c.u[2][rc] + 2 * step[r][2];
            if (c.u[0][pc] == tx && c.u[1][pc] == ty && c.u[2][pc] == tz) continue;
            long target = pack(tx, ty, tz), was = pack(c.u[0][pc], c.u[1][pc], c.u[2][pc]);
            Integer occ = at.get(target);
            if (occ != null && paired[c.src[occ]]) {
                conflicts++;
                continue;
            }
            if (occ != null) {
                c.u[0][occ] = c.u[0][pc];
                c.u[1][occ] = c.u[1][pc];
                c.u[2][occ] = c.u[2][pc];
                at.put(was, occ);
            } else {
                at.remove(was);
            }
            c.u[0][pc] = tx;
            c.u[1][pc] = ty;
            c.u[2][pc] = tz;
            at.put(target, pc);
        }
        return conflicts;
    }

    /** The step from a pair's reference block to its partner, or null when {@code e} is no pair's reference. */
    static int[] pairStep(ClipboardBlockEntry e) {
        Map<String, String> p = properties(e);
        if (p == null) return null;
        if ("foot".equals(p.get("part"))) return horizontal(p.get("facing"));
        if ("left".equals(p.get("type")) && p.containsKey("facing")) return horizontal(clockwise(p.get("facing")));
        if ("lower".equals(p.get("half"))) return new int[]{0, 1, 0};
        return null;
    }

    private static boolean isPartnerOf(ClipboardBlockEntry ref, ClipboardBlockEntry other) {
        if (other == null || other.block() == null || !blockId(other).equals(blockId(ref))) return false;
        Map<String, String> r = properties(ref), o = properties(other);
        if (o == null) return false;
        if ("foot".equals(r.get("part"))) return "head".equals(o.get("part"));
        if ("left".equals(r.get("type"))) return "right".equals(o.get("type"));
        return "upper".equals(o.get("half"));
    }

    /** The block's id without its properties. */
    private static String blockId(ClipboardBlockEntry e) {
        String st = ClipboardTransformAdapters.toBlockState(e.block());
        int open = st.indexOf('[');
        return open < 0 ? st : st.substring(0, open);
    }

    private static Map<String, String> properties(ClipboardBlockEntry e) {
        if (e == null || e.block() == null) return null;
        String st = ClipboardTransformAdapters.toBlockState(e.block());
        int open = st.indexOf('[');
        if (open < 0 || !st.endsWith("]")) return null;
        return ClipboardBlockStateHelper.parseProperties(st.substring(open + 1, st.length() - 1));
    }

    private static int[] horizontal(String facing) {
        if (facing == null) return null;
        switch (facing) {
            case "north": return new int[]{0, 0, -1};
            case "south": return new int[]{0, 0, 1};
            case "east": return new int[]{1, 0, 0};
            case "west": return new int[]{-1, 0, 0};
            default: return null;
        }
    }

    private static String clockwise(String facing) {
        switch (facing) {
            case "north": return "east";
            case "east": return "south";
            case "south": return "west";
            case "west": return "north";
            default: return facing;
        }
    }

    /** A one-block step mirrored and turned by the transform's nearest quarter turns (as block states turn). */
    private static int[] turnStep(int[] d, Transform3d tr) {
        int[] v = d.clone();
        if (tr.mirrorX()) v[0] = -v[0];
        if (tr.mirrorY()) v[1] = -v[1];
        if (tr.mirrorZ()) v[2] = -v[2];
        for (Transform3d.Axis axis : TURN_ORDER) {
            int k = quarters(tr.angle(axis));
            if (k == 0) continue;
            int f = axis == Transform3d.Axis.X ? 1 : 0;
            int s = axis == Transform3d.Axis.Y ? 2 : axis == Transform3d.Axis.X ? 2 : 1;
            int[] q = ShearTurn.quarterTurn(v[f], v[s], k);
            v[f] = q[0];
            v[s] = q[1];
        }
        return v;
    }

    /** Index of every cell by its packed doubled coordinates. */
    private static Map<Long, Integer> index(Cells c) {
        Map<Long, Integer> at = new HashMap<>(c.n * 2);
        for (int i = 0; i < c.n; i++) at.put(pack(c.u[0][i], c.u[1][i], c.u[2][i]), i);
        return at;
    }

    private static long pack(int x, int y, int z) {
        return ((long) (x & 0x1FFFFF) << 42) | ((long) (y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
    }

    /** The cell of parity {@code par} nearest to the doubled coordinate {@code v}. */
    private static int nearestOnGrid(double v, int par) {
        return par + 2 * roundSym((v - par) / 2.0);
    }

    /** Scales by {@code k} per axis: every target cell takes the nearest source cell. */
    private static Cells scale(Cells c, int[] p2, double[] k) {
        if (c.n == 0) return c;
        Map<Long, Integer> at = index(c);
        int[] lo = new int[3], hi = new int[3], par = new int[3];
        for (int a = 0; a < 3; a++) {
            int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
            for (int i = 0; i < c.n; i++) {
                min = Math.min(min, c.u[a][i]);
                max = Math.max(max, c.u[a][i]);
            }
            par[a] = p2[a] & 1;
            lo[a] = (int) Math.floor((min - 1) * k[a]) - 2;
            hi[a] = (int) Math.ceil((max + 1) * k[a]) + 2;
        }
        java.util.List<int[]> cells = new java.util.ArrayList<>();
        for (int x = firstOnGrid(lo[0], par[0]); x <= hi[0]; x += 2) {
            int sx = nearestOnGrid(x / k[0], par[0]);
            for (int y = firstOnGrid(lo[1], par[1]); y <= hi[1]; y += 2) {
                int sy = nearestOnGrid(y / k[1], par[1]);
                for (int z = firstOnGrid(lo[2], par[2]); z <= hi[2]; z += 2) {
                    Integer i = at.get(pack(sx, sy, nearestOnGrid(z / k[2], par[2])));
                    if (i != null) cells.add(new int[]{x, y, z, c.src[i]});
                }
            }
        }
        return fromList(cells);
    }

    /** Turns by {@code phi} in the (f, s) plane: every target cell takes the nearest source cell. */
    private static Cells nearestTurn(Cells c, int[] p2, int f, int s, double phi) {
        if (c.n == 0) return c;
        Map<Long, Integer> at = index(c);
        double r = Math.toRadians(phi), cos = Math.cos(r), sin = Math.sin(r);
        int reach = 0;
        for (int i = 0; i < c.n; i++) reach = Math.max(reach, Math.abs(c.u[f][i]) + Math.abs(c.u[s][i]));
        reach += 2;
        int other = 3 - f - s;
        int pf = p2[f] & 1, ps = p2[s] & 1;
        java.util.Set<Integer> layers = new java.util.TreeSet<>();
        for (int i = 0; i < c.n; i++) layers.add(c.u[other][i]);
        java.util.List<int[]> cells = new java.util.ArrayList<>();
        for (int x = firstOnGrid(-reach, pf); x <= reach; x += 2) {
            for (int y = firstOnGrid(-reach, ps); y <= reach; y += 2) {
                int sf = nearestOnGrid(x * cos + y * sin, pf);
                int ss = nearestOnGrid(-x * sin + y * cos, ps);
                for (int layer : layers) {
                    int[] v = new int[3];
                    v[f] = sf;
                    v[s] = ss;
                    v[other] = layer;
                    Integer i = at.get(pack(v[0], v[1], v[2]));
                    if (i == null) continue;
                    int[] cell = new int[4];
                    cell[f] = x;
                    cell[s] = y;
                    cell[other] = layer;
                    cell[3] = c.src[i];
                    cells.add(cell);
                }
            }
        }
        return fromList(cells);
    }

    private static int firstOnGrid(int lo, int par) {
        return ((lo & 1) == par) ? lo : lo + 1;
    }

    private static Cells fromList(java.util.List<int[]> cells) {
        Cells out = new Cells(cells.size());
        for (int i = 0; i < cells.size(); i++) {
            int[] v = cells.get(i);
            out.u[0][i] = v[0];
            out.u[1][i] = v[1];
            out.u[2][i] = v[2];
            out.src[i] = v[3];
        }
        return out;
    }

    // ------------------------------------------------------------------ block states

    /**
     * The state a source block takes once placed with {@code t}: mirrored, then turned by the nearest quarter turn
     * about Z, X and Y; a 16-step {@code rotation} (signs, banners, heads) also takes the rest of the Y turn in
     * 22.5-degree steps. The intended angle lives in the transform, so every bake quantises it afresh.
     */
    public static String worldState(String state, Transform3d t, ClipboardTransform.StateTransformer states) {
        String s = state;
        if (t.mirrorX()) s = states.flip(s, ClipboardTransform.FlipAxis.X);
        if (t.mirrorY()) s = states.flip(s, ClipboardTransform.FlipAxis.Y);
        if (t.mirrorZ()) s = states.flip(s, ClipboardTransform.FlipAxis.Z);
        s = turnState(s, ClipboardTransform.RotationAxis.Z, quarters(t.angleZ()), states);
        s = turnState(s, ClipboardTransform.RotationAxis.X, quarters(t.angleX()), states);
        s = turnState(s, ClipboardTransform.RotationAxis.Y, quarters(t.angleY()), states);
        double restY = t.angleY() - 90.0 * quarters(t.angleY());
        if (restY != 0) s = turnSixteenth(s, roundSym(restY / 22.5));
        return s;
    }

    /** The source state that {@link #worldState} would turn into {@code state}: used to absorb world edits. */
    public static String sourceState(String state, Transform3d t, ClipboardTransform.StateTransformer states) {
        String s = state;
        double restY = t.angleY() - 90.0 * quarters(t.angleY());
        if (restY != 0) s = turnSixteenth(s, -roundSym(restY / 22.5));
        s = turnState(s, ClipboardTransform.RotationAxis.Y, -quarters(t.angleY()), states);
        s = turnState(s, ClipboardTransform.RotationAxis.X, -quarters(t.angleX()), states);
        s = turnState(s, ClipboardTransform.RotationAxis.Z, -quarters(t.angleZ()), states);
        if (t.mirrorZ()) s = states.flip(s, ClipboardTransform.FlipAxis.Z);
        if (t.mirrorY()) s = states.flip(s, ClipboardTransform.FlipAxis.Y);
        if (t.mirrorX()) s = states.flip(s, ClipboardTransform.FlipAxis.X);
        return s;
    }

    private static String turnState(String s, ClipboardTransform.RotationAxis axis, int k,
                                    ClipboardTransform.StateTransformer states) {
        int q = Math.floorMod(k, 4);
        if (q == 0) return s;
        return states.rotate(s, axis, ClipboardTransform.Rotation.fromDegrees(q * 90));
    }

    /** Adds {@code steps} to a 0-15 {@code rotation} property, if the state has one. */
    private static String turnSixteenth(String s, int steps) {
        if (steps == 0 || !s.contains("rotation=")) return s;
        ClipboardTransformAdapters.ParsedState p = ClipboardTransformAdapters.parseBlockState(s);
        String r = p.properties.get("rotation");
        if (r == null) return s;
        try {
            p.properties.put("rotation", Integer.toString(Math.floorMod(Integer.parseInt(r) + steps, 16)));
        } catch (NumberFormatException e) {
            return s;
        }
        StringBuilder sb = new StringBuilder(p.id).append('[');
        boolean first = true;
        for (Map.Entry<String, String> e : new java.util.TreeMap<>(p.properties).entrySet()) {
            if (!first) sb.append(',');
            sb.append(e.getKey()).append('=').append(e.getValue());
            first = false;
        }
        return sb.append(']').toString();
    }

    // ------------------------------------------------------------------ packed output

    /** {@link #bake(VoxelObject)} as a packed batch for the edit queue (only when the bake is {@link Bake#ok()}). */
    public static PackedBatchOperation bakeToPackedBatch(VoxelObject voxelObject, String batchId, String sourceId,
                                                         int priority) {
        if (voxelObject == null || voxelObject.blocks().isEmpty()) {
            return new PackedBatchOperation(batchId, sourceId, priority, new long[0], new int[0]);
        }
        Bake bake = bake(voxelObject);
        int count = bake.blocks().size();
        long[] positions = new long[count];
        int[] ids = new int[count];
        int idx = 0;
        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> e : bake.blocks().entrySet()) {
            BlockPos3i p = e.getKey();
            positions[idx] = PackedPos.pack(p.getX(), p.getY(), p.getZ());
            ids[idx] = GlobalBlockPalette.getOrCreateId(e.getValue().block());
            idx++;
        }
        return new PackedBatchOperation(batchId, sourceId, priority, positions, ids);
    }
}
