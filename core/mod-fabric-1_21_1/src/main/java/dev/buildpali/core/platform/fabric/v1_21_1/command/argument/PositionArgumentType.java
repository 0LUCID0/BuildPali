package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Argument type for parsing position/center point selectors.
 * 
 * Supported formats:
 * - @me or @here - Player's current position
 * - @feet - Player's feet position (same as @me)
 * - @eye or @head - Player's eye level
 * - @look[dist=50] - Block the player is looking at (raytrace)
 * - @pos1 - First selection point
 * - @pos2 - Second selection point
 * - @center - Center of current selection
 * - x,y,z or x y z - Explicit coordinates
 */
public class PositionArgumentType implements ArgumentType<PositionArgumentType.ParsedPosition> {

    // Exception types (i18n via BuildPaliCoreFabricMod.msg)
    static final SimpleCommandExceptionType NO_SELECTION =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.no_selection"));

    static final SimpleCommandExceptionType INCOMPLETE_SELECTION =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.selection_incomplete"));

    static final DynamicCommandExceptionType UNKNOWN_SELECTOR =
        new DynamicCommandExceptionType(selector -> BuildPaliCoreFabricMod.msg("arg.unknown_position_selector", "selector", String.valueOf(selector)));

    static final DynamicCommandExceptionType INVALID_ARGUMENT =
        new DynamicCommandExceptionType(arg -> BuildPaliCoreFabricMod.msg("arg.invalid_argument", "arg", String.valueOf(arg)));

    static final SimpleCommandExceptionType NO_BLOCK_IN_RANGE =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.no_block_in_range"));

    static final SimpleCommandExceptionType INVALID_COORDS =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.invalid_coords_pos"));

    static final DynamicCommandExceptionType SELECTOR_REQUIRES_PLAYER =
        new DynamicCommandExceptionType(selector -> BuildPaliCoreFabricMod.msg("arg.selector_requires_player_pos", "selector", String.valueOf(selector)));

    // Valid selector identifiers
    private static final Set<String> VALID_SELECTORS = Set.of(
        "me", "here", "h",        // Player position
        "feet", "f",              // Player feet
        "eye", "head", "e",       // Player eye level
        "look", "l",              // Raytrace target
        "pos1", "p1", "1",        // First selection point
        "pos2", "p2", "2",        // Second selection point
        "center", "c", "mid"      // Center of selection
    );

    public static PositionArgumentType position() {
        return new PositionArgumentType();
    }

    public static BlockPos3i getPosition(CommandContext<ServerCommandSource> context, String name) throws CommandSyntaxException {
        ParsedPosition parsed = context.getArgument(name, ParsedPosition.class);
        return parsed.resolve(context.getSource());
    }

    @Override
    public ParsedPosition parse(StringReader reader) throws CommandSyntaxException {
        if (reader.canRead() && reader.peek() == '@') {
            // Selector syntax: @identifier[args]
            return parseSelector(reader);
        } else {
            // Coordinate syntax: x,y,z or x y z
            return parseCoordinates(reader);
        }
    }

    /**
     * Parse selector syntax: @identifier[:playername][key=value,key=value]
     * Examples: @me, @look:Steve, @center:PlayerName[dist=50]
     */
    private ParsedPosition parseSelector(StringReader reader) throws CommandSyntaxException {
        // Consume '@'
        reader.skip();

        // Read identifier (until '[', ':', space, or end)
        int idStart = reader.getCursor();
        while (reader.canRead() && isIdentifierChar(reader.peek())) {
            reader.skip();
        }
        String identifier = reader.getString().substring(idStart, reader.getCursor()).toLowerCase(Locale.ROOT);

        if (identifier.isEmpty()) {
            throw UNKNOWN_SELECTOR.create("");
        }

        // Check for player target (:playername)
        String targetPlayer = null;
        if (reader.canRead() && reader.peek() == ':') {
            reader.skip(); // Consume ':'
            int playerStart = reader.getCursor();
            while (reader.canRead() && isPlayerNameChar(reader.peek())) {
                reader.skip();
            }
            targetPlayer = reader.getString().substring(playerStart, reader.getCursor());
            if (targetPlayer.isEmpty()) {
                throw INVALID_ARGUMENT.create("empty player name after ':'");
            }
        }

        // Parse arguments if present
        Map<String, String> args = new HashMap<>();
        if (reader.canRead() && reader.peek() == '[') {
            args = parseArguments(reader);
        }

        // Validate selector
        if (!VALID_SELECTORS.contains(identifier)) {
            throw UNKNOWN_SELECTOR.create(identifier);
        }

        // Return parsed selector (resolution happens later with context)
        return new SelectorParsedPosition(identifier, targetPlayer, args);
    }

    /**
     * Parse coordinate syntax: x,y,z or x y z
     */
    private ParsedPosition parseCoordinates(StringReader reader) throws CommandSyntaxException {
        try {
            List<Integer> coords = new ArrayList<>();

            while (reader.canRead() && coords.size() < 3) {
                // Skip whitespace and commas
                while (reader.canRead() && (reader.peek() == ' ' || reader.peek() == ',')) {
                    reader.skip();
                }

                if (!reader.canRead()) break;

                // Check for negative sign or digit
                if (reader.peek() == '-' || Character.isDigit(reader.peek())) {
                    int value = reader.readInt();
                    coords.add(value);
                } else {
                    break;
                }
            }

            if (coords.size() != 3) {
                throw INVALID_COORDS.create();
            }

            return new CoordinateParsedPosition(coords.get(0), coords.get(1), coords.get(2));
        } catch (Exception e) {
            throw INVALID_COORDS.create();
        }
    }

    /**
     * Parse arguments inside brackets: [key=value,key=value]
     */
    private Map<String, String> parseArguments(StringReader reader) throws CommandSyntaxException {
        Map<String, String> args = new HashMap<>();

        // Consume '['
        reader.skip();

        while (reader.canRead() && reader.peek() != ']') {
            // Skip whitespace
            while (reader.canRead() && reader.peek() == ' ') {
                reader.skip();
            }

            if (reader.peek() == ']') break;

            // Read key
            int keyStart = reader.getCursor();
            while (reader.canRead() && reader.peek() != '=' && reader.peek() != ']' && reader.peek() != ',') {
                reader.skip();
            }
            String key = reader.getString().substring(keyStart, reader.getCursor()).trim().toLowerCase(Locale.ROOT);

            if (key.isEmpty()) {
                throw INVALID_ARGUMENT.create("empty key");
            }

            String value = "";
            if (reader.canRead() && reader.peek() == '=') {
                reader.skip(); // Consume '='

                // Read value
                int valueStart = reader.getCursor();
                while (reader.canRead() && reader.peek() != ',' && reader.peek() != ']') {
                    reader.skip();
                }
                value = reader.getString().substring(valueStart, reader.getCursor()).trim();
            }

            args.put(key, value);

            // Skip comma if present
            if (reader.canRead() && reader.peek() == ',') {
                reader.skip();
            }
        }

        // Consume ']'
        if (reader.canRead() && reader.peek() == ']') {
            reader.skip();
        }

        return args;
    }

    private boolean isIdentifierChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') ||
               (c >= '0' && c <= '9') || c == '_';
    }

    private boolean isPlayerNameChar(char c) {
        // Minecraft player names: letters, numbers, underscores (3-16 chars)
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') ||
               (c >= '0' && c <= '9') || c == '_';
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);

        if (remaining.isEmpty() || remaining.startsWith("@")) {
            // Suggest selectors
            String prefix = remaining.startsWith("@") ? remaining.substring(1) : "";

            suggestIfMatches(builder, "@me", prefix);
            suggestIfMatches(builder, "@feet", prefix);
            suggestIfMatches(builder, "@eye", prefix);
            suggestIfMatches(builder, "@look[dist=50]", prefix);
            suggestIfMatches(builder, "@pos1", prefix);
            suggestIfMatches(builder, "@pos2", prefix);
            suggestIfMatches(builder, "@center", prefix);
        }

        return builder.buildFuture();
    }

    private void suggestIfMatches(SuggestionsBuilder builder, String suggestion, String prefix) {
        String selectorPart = suggestion.substring(1); // Remove @
        if (prefix.isEmpty() || selectorPart.startsWith(prefix)) {
            builder.suggest(suggestion);
        }
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("@me", "@look", "@pos1", "@center", "100,64,200");
    }

    // ============== Parsed Position Classes ==============

    /**
     * Represents a parsed but not yet resolved position.
     * Resolution requires CommandContext to access player data.
     */
    public interface ParsedPosition {
        BlockPos3i resolve(ServerCommandSource source) throws CommandSyntaxException;
    }

    /**
     * Position from explicit coordinates.
     */
    private static class CoordinateParsedPosition implements ParsedPosition {
        private final int x, y, z;

        CoordinateParsedPosition(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public BlockPos3i resolve(ServerCommandSource source) {
            return new BlockPos3i(x, y, z);
        }
    }
}



