package dev.buildpali.core.logic.brush;

import dev.buildpali.api.edit.pattern.Pattern;

/**
 * Backwards-compatible alias for {@link SphereBrush} with a {@link Pattern}.
 *
 * @deprecated Use {@link SphereBrush#SphereBrush(int, Pattern, boolean)} directly.
 */
@Deprecated
public class PatternSphereBrush extends SphereBrush {

    public PatternSphereBrush(int radius, Pattern pattern, boolean hollow) {
        super(radius, pattern, hollow);
    }

    public PatternSphereBrush(int radius, Pattern pattern) {
        super(radius, pattern, false);
    }

    @Override
    public String getBrushId() {
        return isHollow() ? "hollow_pattern_sphere" : "pattern_sphere";
    }

    @Override
    public String getDisplayName() {
        return "Pattern Sphere Brush";
    }

    @Override
    public BrushTool copy() {
        return new PatternSphereBrush(getSize(), getPattern(), isHollow());
    }
}
