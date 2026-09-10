package dev.buildpali.core.logic.brush;

/**
 * Base brush with common size handling.
 */
public abstract class AbstractBrush {
    protected int size = 1;

    /** Optional mask expression ("stone", "!air", …); null / empty = affect everything. */
    protected String mask;

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        if (size <= 0) {
            throw new IllegalArgumentException("Brush size must be positive");
        }
        this.size = size;
    }

    public String getMask() {
        return mask;
    }

    public void setMask(String mask) {
        String m = mask == null ? null : mask.trim();
        this.mask = (m == null || m.isEmpty()) ? null : m;
    }
}
