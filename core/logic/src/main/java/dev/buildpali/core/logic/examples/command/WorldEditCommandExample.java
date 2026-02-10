package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.util.ExampleLogger;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Examples demonstrating WorldEdit-style command usage.
 */
public class WorldEditCommandExample {

    /**
     * Example 1: Basic sphere command.
     */
    @SuppressWarnings("deprecation")
    public static void exampleSphere() {
        // Setup
        AsyncEditSession session = createSession();
        dev.buildpali.core.logic.command.worldedit.BlockProvider blockProvider = createBlockProvider();
        WorldEditCommands commands = new WorldEditCommands(session, blockProvider, createWorldAccess());

        // Set player position
        commands.setPosition(BlockPos3i.of(0, 64, 0));

        // Execute command
        commands.execute("//sphere stone 10")
            .thenAccept(result -> ExampleLogger.info(String.valueOf(result)));

        // Hollow sphere
        commands.execute("//hsphere glass 15")
            .thenAccept(result -> ExampleLogger.info(String.valueOf(result)));
    }

    /**
     * Example 2: Cylinder commands.
     */
    @SuppressWarnings("deprecation")
    public static void exampleCylinder() {
        AsyncEditSession session = createSession();
        dev.buildpali.core.logic.command.worldedit.BlockProvider blockProvider = createBlockProvider();
        WorldEditCommands commands = new WorldEditCommands(session, blockProvider, createWorldAccess());

        commands.setPosition(BlockPos3i.of(100, 64, 0));

        // Solid cylinder: radius 5, height 20
        commands.execute("//cylinder stone 5 20")
            .thenAccept(result -> ExampleLogger.info(String.valueOf(result)));

        // Hollow cylinder
        commands.execute("//hcylinder glass 8 30")
            .thenAccept(result -> ExampleLogger.info(String.valueOf(result)));

        // Short form
        commands.execute("//cyl oak_planks 3 10")
            .thenAccept(result -> ExampleLogger.info(String.valueOf(result)));
    }

    /**
     * Example 3: Pyramid commands.
     */
    @SuppressWarnings("deprecation")
    public static void examplePyramid() {
        AsyncEditSession session = createSession();
        dev.buildpali.core.logic.command.worldedit.BlockProvider blockProvider = createBlockProvider();
        WorldEditCommands commands = new WorldEditCommands(session, blockProvider, createWorldAccess());

        commands.setPosition(BlockPos3i.of(200, 64, 0));

        // Solid pyramid
        commands.execute("//pyramid sandstone 30")
            .thenAccept(result -> ExampleLogger.info(String.valueOf(result)));

        // Hollow pyramid
        commands.execute("//hpyramid stone_bricks 20")
            .thenAccept(result -> ExampleLogger.info(String.valueOf(result)));
    }

    /**
     * Example 4: Cone commands.
     */
    @SuppressWarnings("deprecation")
    public static void exampleCone() {
        AsyncEditSession session = createSession();
        dev.buildpali.core.logic.command.worldedit.BlockProvider blockProvider = createBlockProvider();
        WorldEditCommands commands = new WorldEditCommands(session, blockProvider, createWorldAccess());

        commands.setPosition(BlockPos3i.of(300, 64, 0));

        // Solid cone
        commands.execute("//cone stone 10 20")
            .thenAccept(result -> ExampleLogger.info(String.valueOf(result)));

        // Hollow cone
        commands.execute("//hcone glass 8 15")
            .thenAccept(result -> ExampleLogger.info(String.valueOf(result)));
    }

    /**
     * Example 5: Torus command.
     */
    @SuppressWarnings("deprecation")
    public static void exampleTorus() {
        AsyncEditSession session = createSession();
        dev.buildpali.core.logic.command.worldedit.BlockProvider blockProvider = createBlockProvider();
        WorldEditCommands commands = new WorldEditCommands(session, blockProvider, createWorldAccess());

        commands.setPosition(BlockPos3i.of(400, 64, 0));

        // Torus: major radius 20, minor radius 5
        commands.execute("//torus prismarine 20 5")
            .thenAccept(result -> ExampleLogger.info(String.valueOf(result)));

        // Hollow torus
        commands.execute("//torus gold_block 15 3 h")
            .thenAccept(result -> ExampleLogger.info(String.valueOf(result)));
    }

    /**
     * Example 6: Command chaining.
     */
    @SuppressWarnings("deprecation")
    public static void exampleChaining() {
        AsyncEditSession session = createSession();
        dev.buildpali.core.logic.command.worldedit.BlockProvider blockProvider = createBlockProvider();
        WorldEditCommands commands = new WorldEditCommands(session, blockProvider, createWorldAccess());

        BlockPos3i basePos = BlockPos3i.of(0, 64, 0);

        // Build a tower structure
        commands.setPosition(basePos);
        commands.execute("//cylinder stone_bricks 10 5")
            .thenCompose(r1 -> {
                ExampleLogger.info("Base: " + r1);
                commands.setPosition(basePos.add(0, 5, 0));
                return commands.execute("//hcylinder stone_bricks 8 30");
            })
            .thenCompose(r2 -> {
                ExampleLogger.info("Tower: " + r2);
                commands.setPosition(basePos.add(0, 35, 0));
                return commands.execute("//cone stone_bricks 10 15");
            })
            .thenAccept(r3 -> {
                ExampleLogger.info("Roof: " + r3);
                ExampleLogger.info("Tower complete!");
            });
    }

    /**
     * Example 7: Batch execution with progress.
     */
    @SuppressWarnings("deprecation")
    public static void exampleBatchExecution() {
        AsyncEditSession session = createSession();
        dev.buildpali.core.logic.command.worldedit.BlockProvider blockProvider = createBlockProvider();
        WorldEditCommands commands = new WorldEditCommands(session, blockProvider, createWorldAccess());

        String[] commandList = {
            "//sphere stone 10",
            "//cylinder glass 5 20",
            "//pyramid sandstone 15",
            "//cone oak_planks 8 12",
            "//torus prismarine 15 4"
        };

        BlockPos3i startPos = BlockPos3i.of(0, 64, 0);

        CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);

        for (int i = 0; i < commandList.length; i++) {
            final int index = i;
            final String cmd = commandList[i];

            chain = chain.thenCompose(v -> {
                commands.setPosition(startPos.add(index * 50, 0, 0));
                return commands.execute(cmd);
            }).thenAccept(result -> {
                ExampleLogger.info("[" + (index + 1) + "/" + commandList.length + "] " + result);
            });
        }

        chain.thenRun(() -> {
            ExampleLogger.info("All commands executed!");
            session.commit().thenAccept(editResult -> {
                ExampleLogger.info("Total: " + editResult.getSuccessCount() + " blocks placed");
            });
        });
    }

    /**
     * Example 8: Error handling.
     */
    @SuppressWarnings("deprecation")
    public static void exampleErrorHandling() {
        AsyncEditSession session = createSession();
        dev.buildpali.core.logic.command.worldedit.BlockProvider blockProvider = createBlockProvider();
        WorldEditCommands commands = new WorldEditCommands(session, blockProvider, createWorldAccess());

        commands.setPosition(BlockPos3i.of(0, 64, 0));

        // Invalid commands
        commands.execute("/bp sphere unknown_block 10")
            .thenAccept(result -> {
                if (!result.isSuccess()) {
                    ExampleLogger.error("Error: " + result.getMessage());
                }
            });

        commands.execute("/bp sphere stone abc")
            .thenAccept(result -> {
                if (!result.isSuccess()) {
                    ExampleLogger.error("Error: " + result.getMessage());
                }
            });

        commands.execute("/bp unknowncommand")
            .thenAccept(result -> {
                if (!result.isSuccess()) {
                    ExampleLogger.error("Error: " + result.getMessage());
                }
            });
    }

    // Helper methods

    private static AsyncEditSession createSession() {
        // Placeholder - actual implementation would get real instances
        return null;
    }

    private static WorldAccess createWorldAccess() {
        return new SimpleWorldAccess();
    }

    private static dev.buildpali.core.logic.command.worldedit.BlockProvider createBlockProvider() {
        return new SimpleBlockProvider();
    }

    /**
     * Simple block provider implementation.
     */
    private static class SimpleBlockProvider implements dev.buildpali.core.logic.command.worldedit.BlockProvider {
        private final Map<String, Block> blocks = new HashMap<>();

        SimpleBlockProvider() {
            // Register common blocks
            registerBlock("stone");
            registerBlock("glass");
            registerBlock("oak_planks");
            registerBlock("stone_bricks");
            registerBlock("sandstone");
            registerBlock("prismarine");
            registerBlock("gold_block");
            registerBlock("dirt");
            registerBlock("grass_block");
        }

        private void registerBlock(String name) {
            blocks.put(name, SimpleBlock.of("minecraft:" + name));
        }

        @Override
        public Block getBlock(String blockName) {
            return blocks.get(blockName);
        }
    }

    /**
     * Minimal WorldAccess stub for examples.
     */
    private static class SimpleWorldAccess implements WorldAccess {
        private final Map<BlockPos3i, Block> world = new HashMap<>();

        @Override
        public Block getBlock(BlockPos3i pos) {
            return world.getOrDefault(pos, SimpleBlock.of("minecraft:air"));
        }

        @Override
        public void setBlock(BlockPos3i pos, Block block) {
            world.put(pos, block);
        }

        @Override
        public String getWorldName() {
            return "example";
        }

        @Override
        public void flush() {}
    }
}

