package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;

/**
 * AND, OR, XOR and NOT over other masks. It passes a bound world down to its parts, so a
 * world-aware mask inside a combination ("#surface &amp; stone", "!#region") gets the world
 * too — lambdas used to swallow the binding and leave those parts on their pass-all default.
 */
public final class CompositeMask implements WorldAwareMask {

    public enum Kind { AND, OR, XOR, NOT }

    private final Kind kind;
    private final Mask[] parts;
    private boolean bound;

    private CompositeMask(Kind kind, Mask... parts) {
        this.kind = kind;
        this.parts = parts;
    }

    public static Mask and(Mask... parts) {
        if (parts.length == 0) return Mask.ALLOW_ALL;
        if (parts.length == 1) return parts[0];
        return new CompositeMask(Kind.AND, parts.clone());
    }

    public static Mask or(Mask... parts) {
        if (parts.length == 0) return Mask.DENY_ALL;
        if (parts.length == 1) return parts[0];
        return new CompositeMask(Kind.OR, parts.clone());
    }

    /** True where an odd number of the parts match (a ^ b: one or the other, not both). */
    public static Mask xor(Mask... parts) {
        if (parts.length == 0) return Mask.DENY_ALL;
        if (parts.length == 1) return parts[0];
        return new CompositeMask(Kind.XOR, parts.clone());
    }

    public static Mask not(Mask part) {
        return new CompositeMask(Kind.NOT, part);
    }

    @Override
    public int readDistance() {
        int d = 0;
        for (Mask m : parts) d = ReadDistance.max(d, m.readDistance());
        return d;
    }

    @Override
    public int horizontalReadDistance() {
        int d = 0;
        for (Mask m : parts) d = ReadDistance.max(d, m.horizontalReadDistance());
        return d;
    }

    @Override
    public boolean readsCurrentBlock() {
        for (Mask m : parts) if (m.readsCurrentBlock()) return true;
        return false;
    }

    @Override
    public boolean needsOnlyTheBlockId() {
        for (Mask m : parts) if (!m.needsOnlyTheBlockId()) return false;
        return true;
    }

    @Override
    public boolean isPositionIndependent() {
        for (Mask m : parts) if (!m.isPositionIndependent()) return false;
        return true;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        switch (kind) {
            case AND:
                for (Mask m : parts) if (!m.test(pos, currentBlockId)) return false;
                return true;
            case OR:
                for (Mask m : parts) if (m.test(pos, currentBlockId)) return true;
                return false;
            case XOR: {
                boolean odd = false;
                for (Mask m : parts) if (m.test(pos, currentBlockId)) odd = !odd;
                return odd;
            }
            default:
                return !parts[0].test(pos, currentBlockId);
        }
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        for (Mask m : parts) WorldAwareMask.bindIfAware(m, accessor);
        bound = accessor != null;
    }

    @Override
    public boolean isWorldBound() {
        return bound;
    }

    @Override
    public String toString() {
        if (kind == Kind.NOT) return "!" + grouped(parts[0], "|^&");
        String sign = kind == Kind.AND ? "&" : kind == Kind.XOR ? "^" : "|";
        String weaker = kind == Kind.AND ? "|^" : kind == Kind.XOR ? "|" : "";   // ! & ^ | bind in that order
        List<String> written = new ArrayList<>();
        for (Mask m : parts) written.add(grouped(m, weaker));
        return String.join(sign, written);
    }

    /** {@code mask} written out, in brackets when it joins masks with one of {@code signs}. */
    private static String grouped(Mask mask, String signs) {
        String text = mask.toString();
        boolean joined = signs.indexOf('|') >= 0 && MaskParser.splitTop(text, '|', true).size() > 1
            || signs.indexOf('^') >= 0 && MaskParser.splitXor(text).size() > 1
            || signs.indexOf('&') >= 0 && MaskParser.splitTop(text, '&', true).size() > 1;
        return joined ? "(" + text + ")" : text;
    }
}
