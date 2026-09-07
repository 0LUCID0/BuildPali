package dev.buildpali.core.logic.examples.shape;

import dev.buildpali.core.logic.shape.*;

import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.shape.ShapeRegistry;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.SimpleBatchOperation;
import dev.buildpali.core.logic.examples.util.ExampleLogger;

import java.util.concurrent.CompletableFuture;

/**
 * Examples demonstrating shape generation commands.
 */
public class ShapeCommandExample {

    /**
     * Example 1: Generate a sphere.
     */
    public static CompletableFuture<Void> generateSphere(
            BlockPos3i center,
            double radius,
            boolean hollow,
            Block block,
            AsyncEditSession session) {

        Shape sphere = new SphereShape(radius, hollow, center);

        sphere.generatePositions().forEach(pos -> {
            session.setBlock(pos, block);
        });

        return session.flush();
    }

    /**
     * Example 2: Generate multiple shapes using ShapeRegistry.
     */
    public static void generateShapesWithRegistry(
            ShapeRegistry registry,
            AsyncEditSession session,
            Block block) {

        // Sphere
        ShapeRegistryImpl.SimpleShapeParameters sphereParams = new ShapeRegistryImpl.SimpleShapeParameters()
            .set("radius", 10.0)
            .set("hollow", false);
        Shape sphere = registry.getGenerator("sphere").generate(sphereParams);

        // Cylinder
        ShapeRegistryImpl.SimpleShapeParameters cylinderParams = new ShapeRegistryImpl.SimpleShapeParameters()
            .set("radius", 5.0)
            .set("height", 20)
            .set("hollow", true);
        Shape cylinder = registry.getGenerator("cylinder").generate(cylinderParams);

        // Pyramid
        ShapeRegistryImpl.SimpleShapeParameters pyramidParams = new ShapeRegistryImpl.SimpleShapeParameters()
            .set("base", 15)
            .set("height", 10)
            .set("hollow", false);
        Shape pyramid = registry.getGenerator("pyramid").generate(pyramidParams);

        // Generate all shapes
        sphere.generatePositions().forEach(pos -> session.setBlock(pos, block));
        cylinder.generatePositions().forEach(pos -> session.setBlock(pos.add(30, 0, 0), block));
        pyramid.generatePositions().forEach(pos -> session.setBlock(pos.add(60, 0, 0), block));
    }

    /**
     * Example 3: Generate complex structure combining multiple shapes.
     */
    public static void generateTower(
            BlockPos3i base,
            Block stoneBlock,
            Block glassBlock,
            AsyncEditSession session) {

        // Base - hollow cuboid
        Shape cuboidBase = new CuboidShape(20, 5, 20, true, base);
        cuboidBase.generateSurface().forEach(pos -> session.setBlock(pos, stoneBlock));

        // Tower body - hollow cylinder
        Shape tower = new CylinderShape(8, 30, true, base.add(0, 5, 0));
        tower.generateSurface().forEach(pos -> session.setBlock(pos, stoneBlock));

        // Roof - hollow cone
        Shape roof = new ConeShape(10, 15, false, base.add(0, 35, 0));
        roof.generatePositions().forEach(pos -> session.setBlock(pos, stoneBlock));

        // Windows - small spheres
        for (int y = 10; y < 35; y += 5) {
            for (int angle = 0; angle < 360; angle += 90) {
                double rad = Math.toRadians(angle);
                int x = (int) (Math.cos(rad) * 8);
                int z = (int) (Math.sin(rad) * 8);

                Shape window = new SphereShape(2, false, base.add(x, y, z));
                window.generatePositions().forEach(pos -> session.setBlock(pos, glassBlock));
            }
        }
    }

    /**
     * Example 4: Generate decorative torus.
     */
    public static void generateTorusRing(
            BlockPos3i center,
            double majorRadius,
            double minorRadius,
            Block block,
            AsyncEditSession session) {

        Shape torus = new TorusShape(majorRadius, minorRadius, false, center);

        ExampleLogger.info("Generating torus with ~" + torus.estimateBlockCount() + " blocks");

        torus.generatePositions().forEach(pos -> session.setBlock(pos, block));
    }

    /**
     * Example 5: Generate pyramid temple.
     */
    public static void generatePyramidTemple(
            BlockPos3i base,
            Block sandstoneBlock,
            Block goldBlock,
            AsyncEditSession session) {

        // Main pyramid
        Shape mainPyramid = new PyramidShape(50, 30, false, base);
        mainPyramid.generatePositions().forEach(pos -> session.setBlock(pos, sandstoneBlock));

        // Hollow out entrance
        Shape entrance = new CuboidShape(8, 6, 12, false, base.add(0, 0, 15));
        entrance.generatePositions().forEach(pos -> session.setBlock(pos, null)); // Air

        // Gold cap
        Shape cap = new PyramidShape(10, 5, false, base.add(0, 30, 0));
        cap.generatePositions().forEach(pos -> session.setBlock(pos, goldBlock));

        // Small pyramids at corners
        int[] offsets = {-20, 20};
        for (int x : offsets) {
            for (int z : offsets) {
                Shape smallPyramid = new PyramidShape(8, 6, false, base.add(x, 0, z));
                smallPyramid.generatePositions().forEach(pos -> session.setBlock(pos, sandstoneBlock));
            }
        }
    }

    /**
     * Example 6: Using BatchQueue directly for large shapes.
     */
    public static CompletableFuture<BatchQueue.BatchResult> generateLargeSphere(
            BlockPos3i center,
            double radius,
            Block block,
            BatchQueue batchQueue,
            String playerId) {

        Shape sphere = new SphereShape(radius, false, center);

        SimpleBatchOperation.Builder builder = new SimpleBatchOperation.Builder(
            "large-sphere-" + System.currentTimeMillis(),
            playerId
        ).priority(5);

        sphere.generatePositions().forEach(pos -> {
            builder.addChange(pos, block);
        });

        return batchQueue.submit(builder.build());
    }

    /**
     * Example 7: Generate shape with progress tracking.
     */
    public static CompletableFuture<AsyncEditSession.EditResult> generateShapeWithProgress(
            Shape shape,
            Block block,
            AsyncEditSession session,
            ProgressCallback callback) {

        long totalBlocks = shape.estimateBlockCount();
        final long[] processedBlocks = {0};

        shape.generatePositions().forEach(pos -> {
            session.setBlock(pos, block);
            processedBlocks[0]++;

            if (processedBlocks[0] % 1000 == 0) {
                double progress = (processedBlocks[0] * 100.0) / totalBlocks;
                callback.onProgress(progress, processedBlocks[0], totalBlocks);
            }
        });

        return session.commit();
    }

    @FunctionalInterface
    public interface ProgressCallback {
        void onProgress(double percentComplete, long blocksProcessed, long totalBlocks);
    }

    /**
     * Example 8: Validate shape before generation.
     */
    public static boolean validateShape(Shape shape, int maxBlocks) {
        long estimated = shape.estimateBlockCount();

        if (estimated > maxBlocks) {
            ExampleLogger.error("Shape too large: " + estimated + " blocks (max: " + maxBlocks + ")");
            return false;
        }

        Shape.ShapeBounds bounds = shape.getBounds();
        int width = bounds.getWidth();
        int height = bounds.getHeight();
        int depth = bounds.getDepth();

        if (width > 256 || height > 256 || depth > 256) {
            ExampleLogger.error("Shape dimensions too large: " + width + "x" + height + "x" + depth);
            return false;
        }

        return true;
    }
}


