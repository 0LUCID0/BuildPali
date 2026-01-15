package dev.buildpali.core.logic.clipboard.transform;

/**
 * Simple bootstrap helper to register built-in transforms.
 * Call TransformRegistryBootstrap.init() during module startup where appropriate.
 */
public final class TransformRegistryBootstrap {
    private TransformRegistryBootstrap() {}

    public static void init() {
        TransformRegistry r = TransformRegistry.getInstance();
        r.register("rotate", new RotateParser());
        r.register("mirror", new MirrorParser());
        r.register("flip", new FlipParser());
        r.register("scale", new ScaleParser());
        r.register("shear", new ShearParser());
        r.register("offset", new OffsetParser());
    }
}
