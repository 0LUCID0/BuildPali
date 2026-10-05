package dev.buildpali.core.logic.command.worldedit;

/**
 * Initializes and populates shape and selection command registries.
 */
public final class WorldEditRegistryInitializer {

    private WorldEditRegistryInitializer() {}

    /**
     * Initializes the shape command registry with all available procedural and geometric commands.
     */
    public static ShapeCommandRegistry initializeShapeCommandRegistry() {
        ShapeCommandRegistry registry = new ShapeCommandRegistry();

        // Basic shapes
        registry.register(new CuboidShapeCommand());
        registry.register(new SphereShapeCommand());
        registry.register(new BlobShapeCommand());
        registry.register(new CylinderShapeCommand());

        // Intermediate shapes
        registry.register(new PyramidShapeCommand());
        registry.register(new ConeShapeCommand());
        registry.register(new TorusShapeCommand());
        registry.register(new DomeShapeCommand());

        // Advanced shapes
        registry.register(new EllipsoidShapeCommand());
        registry.register(new CircleShapeCommand());

        // Procedural generation shapes
        registry.register(new TreeShapeCommand());

        return registry;
    }

    /**
     * Initializes the selection command registry with all available selection commands.
     */
    public static SelectionCommandRegistry initializeSelectionCommandRegistry() {
        SelectionCommandRegistry registry = new SelectionCommandRegistry();

        // Selection-based edits
        registry.register(new SetSelectionCommand());
        registry.register(new ReplaceSelectionCommand());
        registry.register(new HollowSelectionCommand());
        registry.register(new WallsSelectionCommand());
        registry.register(new FacesSelectionCommand());
        registry.register(new OutlineSelectionCommand());
        registry.register(new LineSelectionCommand());
        registry.register(new CenterSelectionCommand());
        registry.register(new SwapSelectionCommand());
        registry.register(new RemapSelectionCommand());

        // Naturalization, generation, and environment commands
        registry.register(new FillSelectionCommand());
        registry.register(new ThawSelectionCommand());
        registry.register(new NaturalizeSelectionCommand());
        registry.register(new OverlaySelectionCommand());
        registry.register(new GreenSelectionCommand());
        registry.register(new SnowSelectionCommand());
        registry.register(new SmoothSelectionCommand());
        registry.register(new LightSelectionCommand());
        registry.register(new MoveSelectionCommand());
        registry.register(new StackSelectionCommand());
        registry.register(new CloneSelectionCommand());
        registry.register(new CountSelectionCommand());
        registry.register(new DistrSelectionCommand());
        registry.register(new DeformSelectionCommand());
        registry.register(new LaySelectionCommand());
        registry.register(new OresSelectionCommand());
        registry.register(new FallSelectionCommand());
        registry.register(new FloraSelectionCommand());
        registry.register(new MazeSelectionCommand());
        registry.register(new GenerateSelectionCommand());
        registry.register(new LayersSelectionCommand());
        registry.register(new NoiseSelectionCommand());
        registry.register(new OreSelectionCommand());
        registry.register(new CavesSelectionCommand());

        return registry;
    }
}
