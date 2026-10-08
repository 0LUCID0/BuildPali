package dev.buildpali.core.platform.fabric.v1_21_1.service.brush;

import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.logic.brush.BrushTransform;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FastAsyncWorldEdit's brush source mask (/smask) and transform (/transform), and their global
 * forms (//gsmask, //gtransform). The source mask is what a brush sees: blocks it doesn't match
 * read as air, so smooth, blend and the like take their shape and materials only from matching
 * blocks (the brush's own mask stays what it may change). The transform is where what a brush
 * writes goes. A brush's own setting wins over the player's global one.
 */
public final class BrushExtras {

    private static final Map<BrushTool, String> SOURCE_MASKS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<BrushTool, BrushTransform> TRANSFORMS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<String, String> GLOBAL_SOURCE_MASKS = new ConcurrentHashMap<>();
    private static final Map<String, BrushTransform> GLOBAL_TRANSFORMS = new ConcurrentHashMap<>();

    private BrushExtras() {}

    /** {@code mask} null (or blank) takes it off. */
    public static void setSourceMask(BrushTool brush, String mask) {
        if (mask == null || mask.isBlank()) SOURCE_MASKS.remove(brush);
        else SOURCE_MASKS.put(brush, mask.trim());
    }

    public static void setTransform(BrushTool brush, BrushTransform transform) {
        if (transform == null) TRANSFORMS.remove(brush);
        else TRANSFORMS.put(brush, transform);
    }

    public static void setGlobalSourceMask(String playerId, String mask) {
        if (mask == null || mask.isBlank()) GLOBAL_SOURCE_MASKS.remove(playerId);
        else GLOBAL_SOURCE_MASKS.put(playerId, mask.trim());
    }

    public static void setGlobalTransform(String playerId, BrushTransform transform) {
        if (transform == null) GLOBAL_TRANSFORMS.remove(playerId);
        else GLOBAL_TRANSFORMS.put(playerId, transform);
    }

    /** The source mask a dab of {@code brush} uses: its own, else the player's global one, else null. */
    public static String sourceMask(BrushTool brush, String playerId) {
        String own = brush == null ? null : SOURCE_MASKS.get(brush);
        return own != null ? own : GLOBAL_SOURCE_MASKS.get(playerId);
    }

    /** The transform a dab of {@code brush} uses: its own, else the player's global one, else null. */
    public static BrushTransform transform(BrushTool brush, String playerId) {
        BrushTransform own = brush == null ? null : TRANSFORMS.get(brush);
        return own != null ? own : GLOBAL_TRANSFORMS.get(playerId);
    }

    /** The brush's own source mask, not the global one (what a saved brush keeps). */
    public static String ownSourceMask(BrushTool brush) {
        return brush == null ? null : SOURCE_MASKS.get(brush);
    }

    /** The brush's own transform, not the global one. */
    public static BrushTransform ownTransform(BrushTool brush) {
        return brush == null ? null : TRANSFORMS.get(brush);
    }

    public static String globalSourceMask(String playerId) {
        return GLOBAL_SOURCE_MASKS.get(playerId);
    }

    public static BrushTransform globalTransform(String playerId) {
        return GLOBAL_TRANSFORMS.get(playerId);
    }
}
