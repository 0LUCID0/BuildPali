package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.concurrent.CompletableFuture;
import java.util.function.IntFunction;

/**
 * Helper class containing common logic for shape commands.
 * Extracted from WorldEditCommands to reduce coupling.
 */
public class WorldEditCommandsHelper {

    /**
     * Parse result holder.
     */
    public static class ParseResult {
        private final boolean ok;
        private final Block pattern;
        private final String error;

        public ParseResult(Block pattern) {
            this.ok = true;
            this.pattern = pattern;
            this.error = null;
        }

        public ParseResult(String error) {
            this.ok = false;
            this.pattern = null;
            this.error = error;
        }

        public boolean ok() {
            return ok;
        }

        public Block pattern() {
            return pattern;
        }

        public CompletableFuture<CommandResult> error() {
            return CompletableFuture.completedFuture(new CommandResult(false, error));
        }
    }

    /**
     * Parse a block pattern string safely.
     * @param blockPatternStr pattern string (e.g., "stone", "50%stone,50%dirt")
     * @return ParseResult with pattern or error message
     * @deprecated This helper is no longer used. Use PatternParser directly in SelectionCommand implementations.
     */
    @Deprecated
    public static ParseResult parsePatternSafe(String blockPatternStr) {
        try {
            // TODO: Implement proper pattern parsing
            // For now, assume single block
            return new ParseResult((Block) null); // Should parse to Block
        } catch (Exception e) {
            return new ParseResult("Invalid block pattern: " + blockPatternStr);
        }
    }

    /**
     * Apply a shape to the world with a given block pattern.
     * @param context command context
     * @param shape the shape to apply
     * @param pattern the block pattern to use
     * @param successMessageFn function to generate success message
     * @return future that completes when shape is applied
     */
    public static CompletableFuture<CommandResult> applyShape(
            ShapeCommandContext context,
            Shape shape,
            Block pattern,
            IntFunction<String> successMessageFn) {

        // TODO: Implement shape application logic
        // This should iterate through the shape's blocks and set them in the world
        return CompletableFuture.completedFuture(
            new CommandResult(true, "Shape applied")
        );
    }
}
