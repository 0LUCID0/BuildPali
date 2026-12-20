package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.ProceduralRecipe;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.SdfShape;
import dev.buildpali.core.logic.shape.ShapeRegistryImpl;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * A round shape kept as an object's recipe, rebuilt through the shape registry so a turned or scaled shape is re-sampled.
 *
 * <p>The field cannot be stored (it is a lambda), so only the parameters are; {@link #shapeOf} makes the shape again.
 * {@link #object} makes a shape object whose pivot is the field's origin and whose source blocks are the shape as
 * generated, so its first bake writes exactly what the shape command writes.
 */
public final class ShapeObjectRecipe implements ProceduralRecipe.ShapeFieldRecipe {

    /** Shapes with a field (subclasses of {@link SdfShape}): only these can be kept as a shape object. */
    public static final Set<String> ROUND_SHAPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "sphere", "cylinder", "cone", "torus", "dome", "ellipsoid", "circle")));

    private static final ShapeRegistryImpl REGISTRY = new ShapeRegistryImpl();

    private final String shapeType;
    private final Map<String, Double> shapeParameters;
    private final boolean hollow;
    private final String axis;
    private final String blockState;

    public ShapeObjectRecipe(String shapeType, Map<String, Double> shapeParameters, boolean hollow, String axis,
                             String blockState) {
        this.shapeType = Objects.requireNonNull(shapeType, "shapeType").toLowerCase(Locale.ROOT);
        this.shapeParameters = Collections.unmodifiableMap(new TreeMap<>(shapeParameters));
        this.hollow = hollow;
        this.axis = axis != null ? axis.toLowerCase(Locale.ROOT) : ("dome".equals(this.shapeType) ? "up" : "y");
        this.blockState = Objects.requireNonNull(blockState, "blockState");
    }

    /** The same recipe as this class (another implementation's values copied). */
    public static ShapeObjectRecipe of(ProceduralRecipe.ShapeFieldRecipe r) {
        if (r instanceof ShapeObjectRecipe) return (ShapeObjectRecipe) r;
        return new ShapeObjectRecipe(r.getShapeType(), r.getShapeParameters(), r.isHollow(), r.getAxis(), r.getBlockState());
    }

    /** The shape the recipe describes, centred on block (0, 0, 0); throws for a shape without a field. */
    public static SdfShape shapeOf(ProceduralRecipe.ShapeFieldRecipe r) {
        String type = r.getShapeType().toLowerCase(Locale.ROOT);
        if (!ROUND_SHAPES.contains(type)) throw new IllegalArgumentException("Not a round shape: " + type);
        ShapeRegistryImpl.SimpleShapeParameters p = new ShapeRegistryImpl.SimpleShapeParameters();
        for (Map.Entry<String, Double> e : r.getShapeParameters().entrySet()) p.set(e.getKey(), e.getValue());
        p.set("hollow", r.isHollow());
        if ("dome".equals(type)) p.set("facing", ShapeRegistryImpl.facingCode(r.getAxis()));
        else p.set("axis", ShapeRegistryImpl.axisCode(r.getAxis()));
        Shape s = REGISTRY.getGenerator(type).generate(p);
        if (!(s instanceof SdfShape)) throw new IllegalArgumentException("Shape has no field: " + type);
        return (SdfShape) s;
    }

    /**
     * A shape object at {@code centre} (the block the shape command was given): the pivot is the field's origin,
     * the source is the shape as generated, and the transform is the identity.
     */
    public static VoxelObject object(String id, String name, ShapeObjectRecipe recipe, BlockPos3i centre) {
        SdfShape shape = shapeOf(recipe);
        double[] o = shape.origin();
        HalfBlockPos pivot = HalfBlockPos.ofDoubled(2 * centre.getX() + (int) Math.round(2 * o[0]),
            2 * centre.getY() + (int) Math.round(2 * o[1]), 2 * centre.getZ() + (int) Math.round(2 * o[2]));
        VoxelObject bare = new VoxelObject(id, name, pivot, null, null, null).withRecipe(recipe);
        VoxelObjectBaker.Bake bake = VoxelObjectBaker.bakeField(recipe, pivot, null, null);
        BlockPos3i a = pivot.floorBlock();
        Map<BlockPos3i, ClipboardBlockEntry> source = new HashMap<>();
        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> e : bake.blocks().entrySet()) {
            BlockPos3i w = e.getKey();
            BlockPos3i k = new BlockPos3i(w.getX() - a.getX(), w.getY() - a.getY(), w.getZ() - a.getZ());
            source.put(k, new ClipboardBlockEntry(k, e.getValue().block()));
        }
        return bare.withBlocks(source);
    }

    @Override public String getShapeType() { return shapeType; }
    @Override public Map<String, Double> getShapeParameters() { return shapeParameters; }
    @Override public boolean isHollow() { return hollow; }
    @Override public String getAxis() { return axis; }
    @Override public String getBlockState() { return blockState; }

    @Override public String id() { return "shape-" + shapeType; }
    @Override public String ruleType() { return "ShapeField-" + shapeType; }
    @Override public double confidence() { return 1.0; }

    @Override
    public Map<String, String> parameters() {
        Map<String, String> m = new TreeMap<>();
        for (Map.Entry<String, Double> e : shapeParameters.entrySet()) m.put(e.getKey(), String.valueOf(e.getValue()));
        m.put("hollow", String.valueOf(hollow));
        m.put("axis", axis);
        m.put("block", blockState);
        return m;
    }

    @Override
    public String toSummaryString() {
        return shapeType + (hollow ? " (hollow)" : "") + " " + shapeParameters + " axis=" + axis + " " + blockState;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ShapeObjectRecipe)) return false;
        ShapeObjectRecipe r = (ShapeObjectRecipe) o;
        return hollow == r.hollow && shapeType.equals(r.shapeType) && shapeParameters.equals(r.shapeParameters)
            && axis.equals(r.axis) && blockState.equals(r.blockState);
    }

    @Override
    public int hashCode() {
        return Objects.hash(shapeType, shapeParameters, hollow, axis, blockState);
    }

    @Override
    public String toString() {
        return toSummaryString();
    }
}
