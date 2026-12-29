package dev.buildpali.core.platform.fabric.v1_21_1.command;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;


import dev.buildpali.api.world.Block;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.parser.BlockArgumentParser;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import java.util.Locale;
import java.util.Set;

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
            source.sendError(BuildPaliCoreFabricMod.msg("error.no_selection"));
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

    public static final Set<String> RESERVED_COMMAND_NAMES = Set.of(
        "bp", "selection", "edit", "clipboard", "history", "generate", "schematic",
        "tool", "brush", "system", "navigate", "util", "near", "object", "entity", "world", "mask", "help", "alias", "args",
        "macro", "jobs", "run", "set", "replace", "undo", "redo", "copy", "paste"
    );

    /**
     * Checks if a command name is a reserved system keyword.
     */
    public static boolean isReservedCommandName(String name) {
        if (name == null || name.isBlank()) return true;
        return RESERVED_COMMAND_NAMES.contains(name.toLowerCase(Locale.ROOT));
    }

    /**
     * Resends command tree packet to the player.
     * Updates client Brigadier tree and suggestions immediately in real-time without /reload.
     */
    public static void syncCommandTree(ServerPlayerEntity player) {
        if (player != null && player.getServer() != null) {
            try {
                player.getServer().getPlayerManager().sendCommandTree(player);
            } catch (Throwable t) {
                // Ignore if called before player is fully connected
            }
        }
    }

    /**
     * Resends command tree packet to all online players.
     */
    public static void syncCommandTreeAll(MinecraftServer server) {
        if (server != null && server.getPlayerManager() != null) {
            try {
                for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                    server.getPlayerManager().sendCommandTree(p);
                }
            } catch (Throwable t) {
                // Ignore
            }
        }
    }

    /**
     * Gets player from source or sends error.
     * @return Optional containing player, or empty if not a player
     */
    public static Optional<ServerPlayerEntity> getPlayer(ServerCommandSource source) {
        try {
            return Optional.of(source.getPlayerOrThrow());
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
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
            Identifier id = BlockArgumentParser.parse(pattern);
            return new BlockParseResult(true, new FabricBlockWrapper(id.toString()), null);
        } catch (IllegalArgumentException e) {
            // Try with minecraft namespace
            if (!pattern.contains(":")) {
                try {
                    Identifier fallbackId = Identifier.of("minecraft", pattern);
                    if (Registries.BLOCK.containsId(fallbackId)) {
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
        private final Map<String, String> properties;

        public FabricBlockWrapper(String id) {
            this.id = id;
            this.properties = new HashMap<>();
        }

        public FabricBlockWrapper(String id, Map<String, String> properties) {
            this.id = id;
            this.properties = new HashMap<>(properties);
        }

        @Override
        public String getId() {
            return id;
        }

        @Override
        public Map<String, String> getProperties() {
            return Collections.unmodifiableMap(properties);
        }

        @Override
        public Block withProperty(String key, String value) {
            Map<String, String> newProps = new HashMap<>(properties);
            newProps.put(key, value);
            return new FabricBlockWrapper(id, newProps);
        }

        @Override
        public String toString() {
            return id;
        }
    }
}


