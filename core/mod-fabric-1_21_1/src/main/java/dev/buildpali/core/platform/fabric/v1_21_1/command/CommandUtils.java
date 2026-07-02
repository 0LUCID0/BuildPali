package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.api.world.Block;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.parser.BlockArgumentParser;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Optional;

/**
 * Common utility methods for command execution.
 * Independent from BuildPaliCommandRegistry.
 */
public final class CommandUtils {
    private CommandUtils() {}

    /**
     * Checks if selection is incomplete and sends error message if so.
     * @return true if selection is missing (error sent), false if selection exists
     */
    public static boolean requireSelection(ServerCommandSource source, SelectionService sel) {
        if (sel == null || sel.getPos1() == null || sel.getPos2() == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.no.selection"));
            return false;
        }
        return true;
    }

    /**
     * Checks if selection is complete.
     * @return true if selection is complete, false otherwise
     */
    public static boolean requireCompleteSelection(ServerCommandSource source, SelectionService selection) {
        if (selection == null || !selection.isComplete()) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.selection.required"), false);
            return false;
        }
        return true;
    }

    /**
     * Gets player from source or sends error.
     * @return Optional containing player, or empty if not a player
     */
    public static Optional<ServerPlayerEntity> getPlayer(ServerCommandSource source) {
        try {
            return Optional.of(source.getPlayerOrThrow());
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player.only"));
            return Optional.empty();
        }
    }

    /**
     * Gets player ID from source.
     * @return player UUID string or null
     */
    public static String getPlayerId(ServerCommandSource source) {
        try {
            return source.getPlayerOrThrow().getUuidAsString();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Parses a block pattern string.
     * @return BlockParseResult with success/failure info
     */
    public static BlockParseResult parseBlockPattern(String pattern) {
        try {
            net.minecraft.util.Identifier id = BlockArgumentParser.parse(pattern);
            return new BlockParseResult(true, new FabricBlockWrapper(id.toString()), null);
        } catch (IllegalArgumentException e) {
            // Try with minecraft namespace
            if (!pattern.contains(":")) {
                try {
                    net.minecraft.util.Identifier fallbackId = net.minecraft.util.Identifier.of("minecraft", pattern);
                    if (net.minecraft.registry.Registries.BLOCK.containsId(fallbackId)) {
                        return new BlockParseResult(true, new FabricBlockWrapper(fallbackId.toString()), null);
                    }
                } catch (Exception ignored) {}
            }
            return new BlockParseResult(false, null, e.getMessage());
        }
    }

    /**
     * Parses block pattern and sends error if failed.
     * @return Block if successful, null if failed (error sent)
     */
    public static Block parseBlockPatternOrSendError(ServerCommandSource source, String pattern) {
        BlockParseResult result = parseBlockPattern(pattern);
        if (!result.success()) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.invalid.block", "block", pattern));
            return null;
        }
        return result.block();
    }

    /**
     * Result of block pattern parsing.
     */
    public record BlockParseResult(boolean success, Block block, String errorMessage) {}

    /**
     * Simple Block wrapper implementation.
     */
    public static class FabricBlockWrapper implements Block {
        private final String id;
        private final java.util.Map<String, String> properties;

        public FabricBlockWrapper(String id) {
            this.id = id;
            this.properties = new java.util.HashMap<>();
        }

        public FabricBlockWrapper(String id, java.util.Map<String, String> properties) {
            this.id = id;
            this.properties = new java.util.HashMap<>(properties);
        }

        @Override
        public String getId() {
            return id;
        }

        @Override
        public java.util.Map<String, String> getProperties() {
            return java.util.Collections.unmodifiableMap(properties);
        }

        @Override
        public Block withProperty(String key, String value) {
            java.util.Map<String, String> newProps = new java.util.HashMap<>(properties);
            newProps.put(key, value);
            return new FabricBlockWrapper(id, newProps);
        }

        @Override
        public String toString() {
            return id;
        }
    }
}


