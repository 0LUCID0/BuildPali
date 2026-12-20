package dev.buildpali.api.object;

/**
 * How an object built from blocks is turned by an angle that is not a quarter turn, which decides whether it stays lossless.
 *
 * @since 0.5.0
 */
public enum RotationMode {
    /**
     * Three shears per axis: every row moves by whole blocks, so no block is lost or doubled and turning back by the
     * same angle restores the object exactly. The default.
     */
    SHEAR,
    /**
     * Every target block takes the nearest source block: smoother edges, but blocks can be doubled or dropped, so an
     * object with block entities is refused.
     */
    NEAREST
}
