package dev.buildpali.core.logic.brush;

/**
 * Base brush with common size handling.
 */
public abstract class AbstractBrush {
    protected int size = 1;

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        if (size <= 0) {
            throw new IllegalArgumentException("Brush size must be positive");
        }
        this.size = size;
    }
}
