package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.core.logic.texture.FaceFeatures;
import dev.buildpali.core.logic.texture.TextureFeatures;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.accessor.SpriteContentsAccessor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.ColorFilterSystem;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Arrays;

/**
 * What each face of each block state looks like in the loaded resource pack: the measures of
 * {@link TextureFeatures}, per block state × world direction. A face is what the model draws facing that
 * way — every quad turned that way, outermost on top, overlays laid over in model order, tinted as with no
 * world around (plains-like grass and leaves) — sampled in the face's own picture orientation, so model
 * rotation, uvlock and partial quads (a slab's side) come out as the world shows them. Faces drawn alike
 * share one result.
 *
 * <p>Measured on first use and kept until the resources reload (a pack change), when everything is dropped.
 */
public final class BlockFaceTable {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-gui");
    private static final Direction[] DIRS = Direction.values();
    /** Pictures are sampled at their sprite's width, up to this. */
    private static final int MAX_SIZE = 256;
    /** Animated faces average at most this many frames. */
    private static final int MAX_FRAMES = 32;
    private static final FaceFeatures NONE = TextureFeatures.compute(new int[][]{new int[256]}, 16);

    private static final Map<BlockState, FaceFeatures[]> BY_STATE = new ConcurrentHashMap<>();
    private static final Map<String, FaceFeatures> BY_LOOK = new ConcurrentHashMap<>();
    private static volatile int generation;

    private BlockFaceTable() {}

    /** Drops everything when the client's resources reload. Called once from the client initializer. */
    public static void register() {
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return Identifier.of("buildpali", "block_face_table");
            }

            @Override
            public void reload(ResourceManager manager) {
                clear();
            }
        });
    }

    /** Forgets every face (and the colour caches built on them). */
    public static void clear() {
        BY_STATE.clear();
        BY_LOOK.clear();
        ColorFilterSystem.clearCache();
        generation++;
    }

    /** Bumped on every {@link #clear()}: callers caching their own results compare it. */
    public static int generation() {
        return generation;
    }

    /** How many differently drawn faces have been measured so far. */
    public static int measuredLooks() {
        return BY_LOOK.size();
    }

    /** The face of {@code state} turned towards {@code dir}, or null when the model draws nothing that way. */
    public static FaceFeatures face(BlockState state, Direction dir) {
        if (state == null || dir == null) return null;
        FaceFeatures[] faces = BY_STATE.computeIfAbsent(state, s -> new FaceFeatures[DIRS.length]);
        FaceFeatures f = faces[dir.ordinal()];
        if (f == null) {
            f = measure(state, dir);
            faces[dir.ordinal()] = f;
        }
        return f == NONE ? null : f;
    }

    /** Whether the block gives light; kept apart from the colour measures. */
    public static boolean emits(BlockState state) {
        return state != null && state.getLuminance() > 0;
    }

    private static FaceFeatures measure(BlockState state, Direction dir) {
        try {
            List<Layer> layers = layers(state, dir);
            if (layers.isEmpty()) return NONE;
            StringBuilder key = new StringBuilder();
            for (Layer l : layers) key.append(l.key()).append(';');
            return BY_LOOK.computeIfAbsent(key.toString(), k -> picture(layers));
        } catch (RuntimeException e) {
            LOGGER.debug("Face of {} towards {} not measured", state, dir, e);
            return NONE;
        }
    }

    /** One quad facing the direction, placed on the face picture. */
    private record Layer(Sprite sprite, NativeImage image, int tint, double depth,
                         double[] fu, double[] fv, double[] tu, double[] tv) {

        /** Sprite, tint, depth and the four corners (picture point and texture point), in sorted order: a
         *  quad drawn the same from another starting corner gives the same key. */
        String key() {
            String[] corners = new String[4];
            for (int k = 0; k < 4; k++) {
                corners[k] = Math.round(fu[k] * 1e4) + "," + Math.round(fv[k] * 1e4) + ","
                    + Math.round(tu[k] * 1e4) + "," + Math.round(tv[k] * 1e4);
            }
            Arrays.sort(corners);
            return sprite.getContents().getId() + "|" + tint + "|" + Math.round(depth * 1e4) + "|" + String.join("|", corners);
        }

        int frameWidth() {
            return sprite.getContents().getWidth();
        }

        int frameCount() {
            return (int) sprite.getContents().getDistinctFrameCount().count();
        }
    }

    private static List<Layer> layers(BlockState state, Direction dir) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BakedModel model = mc.getBlockRenderManager().getModel(state);
        List<BakedQuad> quads = new ArrayList<>(model.getQuads(state, dir, Random.create(42L)));
        for (BakedQuad q : model.getQuads(state, null, Random.create(42L))) if (q.getFace() == dir) quads.add(q);
        List<Layer> out = new ArrayList<>();
        for (BakedQuad q : quads) {
            Sprite sprite = q.getSprite();
            NativeImage image = ((SpriteContentsAccessor) sprite.getContents()).buildpali$getImage();
            if (image == null) continue;
            int tint = -1;
            if (q.hasColor()) tint = BlockTintHelper.resolveTint(mc, state, q.getTintIndex());
            int[] v = q.getVertexData();
            int stride = v.length / 4;
            double[] fu = new double[4], fv = new double[4], tu = new double[4], tv = new double[4];
            double depth = 0;
            float u0 = sprite.getMinU(), u1 = sprite.getMaxU(), v0 = sprite.getMinV(), v1 = sprite.getMaxV();
            for (int k = 0; k < 4; k++) {
                double x = Float.intBitsToFloat(v[k * stride]), y = Float.intBitsToFloat(v[k * stride + 1]);
                double z = Float.intBitsToFloat(v[k * stride + 2]);
                double[] f = facePoint(dir, x, y, z);
                fu[k] = f[0];
                fv[k] = f[1];
                depth += f[2] / 4;
                tu[k] = (Float.intBitsToFloat(v[k * stride + 4]) - u0) / (u1 - u0);
                tv[k] = (Float.intBitsToFloat(v[k * stride + 5]) - v0) / (v1 - v0);
            }
            out.add(new Layer(sprite, image, tint, depth, fu, fv, tu, tv));
        }
        // inner quads first, so the outermost ends on top; equal depths keep model order (overlays after)
        out.sort((a, b) -> Double.compare(a.depth(), b.depth()));
        return out;
    }

    /**
     * Block-space point → {u, v, depth} on the face picture of {@code dir}, in the game's default face UVs
     * (u to the right and v down as seen from outside, sides upright); depth grows outwards, 1 on the block's face.
     */
    public static double[] facePoint(Direction dir, double x, double y, double z) {
        return switch (dir) {
            case DOWN -> new double[]{x, 1 - z, 1 - y};
            case UP -> new double[]{x, z, y};
            case NORTH -> new double[]{1 - x, 1 - y, 1 - z};
            case SOUTH -> new double[]{x, 1 - y, z};
            case WEST -> new double[]{z, 1 - y, 1 - x};
            case EAST -> new double[]{1 - z, 1 - y, x};
        };
    }

    private static FaceFeatures picture(List<Layer> layers) {
        int size = 16, frames = 1;
        for (Layer l : layers) {
            size = Math.max(size, Math.min(MAX_SIZE, l.frameWidth()));
            frames = Math.max(frames, Math.min(MAX_FRAMES, l.frameCount()));
        }
        int[][] out = new int[frames][size * size];
        for (int f = 0; f < frames; f++) {
            for (Layer l : layers) draw(l, f, out[f], size);
        }
        return TextureFeatures.compute(out, size);
    }

    /** Lays one quad over the picture (alpha over), frame {@code frame} of its sprite. */
    private static void draw(Layer l, int frame, int[] px, int size) {
        // the quad as a parallelogram: corner 0 plus s along edge 0→1 and t along edge 0→3
        double e1u = l.fu()[1] - l.fu()[0], e1v = l.fv()[1] - l.fv()[0];
        double e2u = l.fu()[3] - l.fu()[0], e2v = l.fv()[3] - l.fv()[0];
        double det = e1u * e2v - e2u * e1v;
        if (Math.abs(det) < 1e-9) return;
        int w = l.frameWidth(), h = l.sprite().getContents().getHeight();
        int columns = Math.max(1, l.image().getWidth() / w);
        int count = l.frameCount();
        int fi = count <= 1 ? 0 : frame % count;
        int ox = (fi % columns) * w, oy = (fi / columns) * h;
        int tr = l.tint() == -1 ? 255 : (l.tint() >> 16) & 0xFF;
        int tg = l.tint() == -1 ? 255 : (l.tint() >> 8) & 0xFF;
        int tb = l.tint() == -1 ? 255 : l.tint() & 0xFF;
        for (int j = 0; j < size; j++) {
            for (int i = 0; i < size; i++) {
                double pu = (i + 0.5) / size - l.fu()[0], pv = (j + 0.5) / size - l.fv()[0];
                double s = (pu * e2v - e2u * pv) / det, t = (e1u * pv - pu * e1v) / det;
                if (s < -1e-6 || s > 1 + 1e-6 || t < -1e-6 || t > 1 + 1e-6) continue;
                double u = l.tu()[0] + s * (l.tu()[1] - l.tu()[0]) + t * (l.tu()[3] - l.tu()[0]);
                double v = l.tv()[0] + s * (l.tv()[1] - l.tv()[0]) + t * (l.tv()[3] - l.tv()[0]);
                int sx = Math.min(w - 1, Math.max(0, (int) Math.floor(u * w)));
                int sy = Math.min(h - 1, Math.max(0, (int) Math.floor(v * h)));
                int abgr = l.image().getColor(ox + sx, oy + sy);
                int a = abgr >>> 24;
                if (a == 0) continue;
                // the game multiplies the texel by the tint as it draws
                int r = (abgr & 0xFF) * tr / 255, g = ((abgr >> 8) & 0xFF) * tg / 255, b = ((abgr >> 16) & 0xFF) * tb / 255;
                int k = j * size + i;
                px[k] = a == 255 ? 0xFF000000 | (r << 16) | (g << 8) | b : over(px[k], a, r, g, b);
            }
        }
    }

    private static int over(int dst, int a, int r, int g, int b) {
        int da = dst >>> 24;
        int outA = a + da * (255 - a) / 255;
        if (outA == 0) return 0;
        int dr = (dst >> 16) & 0xFF, dg = (dst >> 8) & 0xFF, db = dst & 0xFF;
        int rr = (r * a + dr * da * (255 - a) / 255) / outA;
        int gg = (g * a + dg * da * (255 - a) / 255) / outA;
        int bb = (b * a + db * da * (255 - a) / 255) / outA;
        return (outA << 24) | (rr << 16) | (gg << 8) | bb;
    }
}
