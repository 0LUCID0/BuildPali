package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.core.logic.command.worldedit.selection.CavesSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.CenterSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.CloneSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.CountSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.DeformSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.DistrSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.FacesSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.FallSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.FillSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.FloraSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.GenerateSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.GreenSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.HollowSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.LaySelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.TerrainRaiseSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.LayersSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.LightSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.LineSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.MazeSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.MoveSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.NaturalizeSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.NoiseSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.OreSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.OresSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.OutlineSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.OverlaySelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.RemapSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.ReplaceSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandRegistry;
import dev.buildpali.core.logic.command.worldedit.selection.SetSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.SmoothSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.SnowSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.StackSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.SwapSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.ThawSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.selection.WallsSelectionCommand;
import dev.buildpali.core.logic.command.worldedit.shape.BlobShapeCommand;
import dev.buildpali.core.logic.command.worldedit.shape.CircleShapeCommand;
import dev.buildpali.core.logic.command.worldedit.shape.ConeShapeCommand;
import dev.buildpali.core.logic.command.worldedit.shape.CuboidShapeCommand;
import dev.buildpali.core.logic.command.worldedit.shape.CylinderShapeCommand;
import dev.buildpali.core.logic.command.worldedit.shape.DomeShapeCommand;
import dev.buildpali.core.logic.command.worldedit.shape.EllipsoidShapeCommand;
import dev.buildpali.core.logic.command.worldedit.shape.PyramidShapeCommand;
import dev.buildpali.core.logic.command.worldedit.shape.ShapeCommandRegistry;
import dev.buildpali.core.logic.command.worldedit.shape.SphereShapeCommand;
import dev.buildpali.core.logic.command.worldedit.shape.TorusShapeCommand;
import dev.buildpali.core.logic.command.worldedit.shape.TreeShapeCommand;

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
        registry.register(new TerrainRaiseSelectionCommand());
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
