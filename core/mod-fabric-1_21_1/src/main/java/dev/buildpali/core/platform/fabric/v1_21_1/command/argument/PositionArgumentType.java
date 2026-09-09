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
    private static final SimpleCommandExceptionType NO_SELECTION =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.no_selection"));

    private static final SimpleCommandExceptionType INCOMPLETE_SELECTION =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.selection_incomplete"));

    private static final DynamicCommandExceptionType UNKNOWN_SELECTOR =
        new DynamicCommandExceptionType(selector -> BuildPaliCoreFabricMod.msg("arg.unknown_position_selector", "selector", String.valueOf(selector)));

    private static final DynamicCommandExceptionType INVALID_ARGUMENT =
        new DynamicCommandExceptionType(arg -> BuildPaliCoreFabricMod.msg("arg.invalid_argument", "arg", String.valueOf(arg)));

    private static final SimpleCommandExceptionType NO_BLOCK_IN_RANGE =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.no_block_in_range"));

    private static final SimpleCommandExceptionType INVALID_COORDS =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.invalid_coords_pos"));

    private static final DynamicCommandExceptionType SELECTOR_REQUIRES_PLAYER =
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

    /**
     * Position from selector syntax.
     * Supports @selector:playername format for console/command block usage.
     */
    private static class SelectorParsedPosition implements ParsedPosition {
        private final String identifier;
        private final String targetPlayer; // null = use command source, non-null = find specific player
        private final Map<String, String> args;

        SelectorParsedPosition(String identifier, String targetPlayer, Map<String, String> args) {
            this.identifier = identifier;
            this.targetPlayer = targetPlayer;
            this.args = args;
        }

        @Override
        public BlockPos3i resolve(ServerCommandSource source) throws CommandSyntaxException {
            ServerPlayerEntity player = resolveTargetPlayer(source);


            switch (identifier) {
                case "me":
                case "here":
                case "h":
                case "feet":
                case "f":
                    return resolvePlayerFeet(player);

                case "eye":
                case "head":
                case "e":
                    return resolvePlayerEye(player);

                case "look":
                case "l":
                    return resolveLook(player);

                case "pos1":
                case "p1":
                case "1":
                    return resolvePos1(player);

                case "pos2":
                case "p2":
                case "2":
                    return resolvePos2(player);

                case "center":
                case "c":
                case "mid":
                    return resolveCenter(player);

                default:
                    throw UNKNOWN_SELECTOR.create(identifier);
            }
        }

        /**
         * @me, @here, @feet - Player's feet position
         */
        private BlockPos3i resolvePlayerFeet(ServerPlayerEntity player) {
            BlockPos pos = player.getBlockPos();
            return new BlockPos3i(pos.getX(), pos.getY(), pos.getZ());
        }

        /**
         * @eye, @head - Player's eye level
         */
        private BlockPos3i resolvePlayerEye(ServerPlayerEntity player) {
            Vec3d eyePos = player.getEyePos();
            return new BlockPos3i((int) eyePos.x, (int) eyePos.y, (int) eyePos.z);
        }

        /**
         * @look[dist=50] - Block player is looking at
         */
        private BlockPos3i resolveLook(ServerPlayerEntity player) throws CommandSyntaxException {
            int distance = getIntArg("dist", 50);
            distance = getIntArg("d", distance); // Alias

            World world = player.getWorld();
            Vec3d start = player.getEyePos();
            Vec3d direction = player.getRotationVector();
            Vec3d end = start.add(direction.multiply(distance));

            BlockHitResult hitResult = world.raycast(new RaycastContext(
                start, end,
                RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,
                player
            ));

            if (hitResult.getType() == HitResult.Type.MISS) {
                throw NO_BLOCK_IN_RANGE.create();
            }

            BlockPos hit = hitResult.getBlockPos();
            
            // Check for offset arguments
            int offsetX = getIntArg("x", 0);
            int offsetY = getIntArg("y", 0);
            int offsetZ = getIntArg("z", 0);
            
            return new BlockPos3i(hit.getX() + offsetX, hit.getY() + offsetY, hit.getZ() + offsetZ);
        }

        /**
         * @pos1 - First selection point
         */
        private BlockPos3i resolvePos1(ServerPlayerEntity player) throws CommandSyntaxException {
            String playerId = player.getUuidAsString();
            var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);

            if (selection == null || selection.getPos1() == null) {
                throw NO_SELECTION.create();
            }

            return selection.getPos1();
        }

        /**
         * @pos2 - Second selection point
         */
        private BlockPos3i resolvePos2(ServerPlayerEntity player) throws CommandSyntaxException {
            String playerId = player.getUuidAsString();
            var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);

            if (selection == null || selection.getPos2() == null) {
                throw NO_SELECTION.create();
            }

            return selection.getPos2();
        }

        /**
         * @center - Center of selection
         */
        private BlockPos3i resolveCenter(ServerPlayerEntity player) throws CommandSyntaxException {
            String playerId = player.getUuidAsString();
            var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);

            if (selection == null) {
                throw NO_SELECTION.create();
            }

            if (!selection.isComplete()) {
                throw INCOMPLETE_SELECTION.create();
            }

            BlockPos3i pos1 = selection.getPos1();
            BlockPos3i pos2 = selection.getPos2();

            // Calculate center
            int centerX = (pos1.getX() + pos2.getX()) / 2;
            int centerY = (pos1.getY() + pos2.getY()) / 2;
            int centerZ = (pos1.getZ() + pos2.getZ()) / 2;

            return new BlockPos3i(centerX, centerY, centerZ);
        }

        /**
         * Get integer argument with default value.
         */
        private int getIntArg(String key, int defaultValue) throws CommandSyntaxException {
            String value = args.get(key);
            if (value == null || value.isEmpty()) {
                return defaultValue;
            }
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException e) {
                throw INVALID_ARGUMENT.create(key + "=" + value + " (expected integer)");
            }
        }

        /**
         * Resolve the target player from either:
         * 1. Explicit player name (@selector:playername) - works from console/command block
         * 2. Command source (if source is a player)
         */
        private ServerPlayerEntity resolveTargetPlayer(ServerCommandSource source) throws CommandSyntaxException {
            if (targetPlayer != null) {
                // Find player by name
                var server = source.getServer();
                if (server != null) {
                    ServerPlayerEntity player = server.getPlayerManager().getPlayer(targetPlayer);
                    if (player != null) {
                        return player;
                    }
                }
                throw INVALID_ARGUMENT.create("Player not found: " + targetPlayer);
            }

            // No explicit target - try to use command source
            try {
                return source.getPlayerOrThrow();
            } catch (CommandSyntaxException e) {
                // Provide clearer error message for console/command blocks
                throw SELECTOR_REQUIRES_PLAYER.create(identifier);
            }
        }
    }
}



