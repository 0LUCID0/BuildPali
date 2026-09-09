package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.api.region.CuboidRegion;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Argument type for parsing region selectors.
 *
 * Supported formats:
 * - @selection - Player's current pos1/pos2 selection
 * - @here[r=5] or @me[r=5] - Cuboid centered on player with radius
 * - @chunk - The chunk where player stands (full height)
 * - @look[dist=50] - Single block at raytrace target
 * - x1,y1,z1,x2,y2,z2 - Explicit coordinates (comma-separated)
 */
public class RegionArgumentType implements ArgumentType<RegionArgumentType.ParsedRegion> {

    // Exception types - using i18n via BuildPaliCoreFabricMod
    private static final SimpleCommandExceptionType NO_SELECTION =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.no_selection"));

    private static final SimpleCommandExceptionType INCOMPLETE_SELECTION =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.selection_incomplete"));

    private static final DynamicCommandExceptionType UNKNOWN_SELECTOR =
        new DynamicCommandExceptionType(selector -> BuildPaliCoreFabricMod.msg("arg.unknown_region_selector", "selector", String.valueOf(selector)));

    private static final DynamicCommandExceptionType INVALID_ARGUMENT =
        new DynamicCommandExceptionType(arg -> BuildPaliCoreFabricMod.msg("arg.invalid_argument", "arg", String.valueOf(arg)));

    private static final SimpleCommandExceptionType NO_BLOCK_IN_RANGE =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.no_block_in_range"));

    private static final SimpleCommandExceptionType INVALID_COORDS =
        new SimpleCommandExceptionType(BuildPaliCoreFabricMod.msg("arg.invalid_coords_region"));

    private static final DynamicCommandExceptionType SELECTOR_REQUIRES_PLAYER =
        new DynamicCommandExceptionType(selector -> BuildPaliCoreFabricMod.msg("arg.selector_requires_player_region", "selector", String.valueOf(selector)));

    // Valid selector identifiers
    private static final Set<String> VALID_SELECTORS = Set.of(
        "selection", "sel", "s",  // Current selection
        "here", "me", "h",        // Player-centered
        "chunk", "c",             // Current chunk
        "look", "l"               // Raytrace target
    );

    public static RegionArgumentType region() {
        return new RegionArgumentType();
    }

    public static Region getRegion(CommandContext<ServerCommandSource> context, String name) throws CommandSyntaxException {
        ParsedRegion parsed = context.getArgument(name, ParsedRegion.class);
        return parsed.resolve(context.getSource());
    }

    @Override
    public ParsedRegion parse(StringReader reader) throws CommandSyntaxException {
        if (reader.canRead() && reader.peek() == '@') {
            // Selector syntax: @identifier[args]
            return parseSelector(reader);
        } else {
            // Coordinate syntax: x1,y1,z1,x2,y2,z2
            return parseCoordinates(reader);
        }
    }

    /**
     * Parse selector syntax: @identifier[key=value,key=value]
     */
    private ParsedRegion parseSelector(StringReader reader) throws CommandSyntaxException {
        // Consume '@'
        reader.skip();

        // Read identifier (until '[', space, or end)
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
        return new SelectorParsedRegion(identifier, targetPlayer, args);
    }

    /**
     * Parse coordinate syntax: x1,y1,z1,x2,y2,z2 or x1 y1 z1 x2 y2 z2
     */
    private ParsedRegion parseCoordinates(StringReader reader) throws CommandSyntaxException {
        try {
            List<Integer> coords = new ArrayList<>();

            while (reader.canRead() && coords.size() < 6) {
                // Skip whitespace and commas
                while (reader.canRead() && (reader.peek() == ' ' || reader.peek() == ',')) {
                    reader.skip();
                }

                if (!reader.canRead()) break;

                // Read integer
                int value = reader.readInt();
                coords.add(value);
            }

            if (coords.size() != 6) {
                throw INVALID_COORDS.create();
            }

            return new CoordinateParsedRegion(
                coords.get(0), coords.get(1), coords.get(2),
                coords.get(3), coords.get(4), coords.get(5)
            );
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

            suggestIfMatches(builder, "@selection", prefix);
            suggestIfMatches(builder, "@here[r=5]", prefix);
            suggestIfMatches(builder, "@chunk", prefix);
            suggestIfMatches(builder, "@look[dist=50]", prefix);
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
        return List.of("@selection", "@here[r=10]", "@chunk", "0,64,0,100,128,100");
    }

    // ============== Parsed Region Classes ==============

    /**
     * Represents a parsed but not yet resolved region.
     * Resolution requires CommandContext to access player data.
     */
    public interface ParsedRegion {
        Region resolve(ServerCommandSource source) throws CommandSyntaxException;
    }

    /**
     * Region from explicit coordinates.
     */
    private static class CoordinateParsedRegion implements ParsedRegion {
        private final int x1, y1, z1, x2, y2, z2;

        CoordinateParsedRegion(int x1, int y1, int z1, int x2, int y2, int z2) {
            this.x1 = x1; this.y1 = y1; this.z1 = z1;
            this.x2 = x2; this.y2 = y2; this.z2 = z2;
        }

        @Override
        public Region resolve(ServerCommandSource source) {
            return new CuboidRegion(
                new BlockPos3i(x1, y1, z1),
                new BlockPos3i(x2, y2, z2)
            );
        }
    }

    /**
     * Region from selector syntax.
     * Supports @selector:playername format for console/command block usage.
     */
    private static class SelectorParsedRegion implements ParsedRegion {
        private final String identifier;
        private final String targetPlayer; // null = use command source, non-null = find specific player
        private final Map<String, String> args;

        SelectorParsedRegion(String identifier, String targetPlayer, Map<String, String> args) {
            this.identifier = identifier;
            this.targetPlayer = targetPlayer;
            this.args = args;
        }

        @Override
        public Region resolve(ServerCommandSource source) throws CommandSyntaxException {
            ServerPlayerEntity player = resolveTargetPlayer(source);

            switch (identifier) {
                case "selection":
                case "sel":
                case "s":
                    return resolveSelection(player);

                case "here":
                case "me":
                case "h":
                    return resolveHere(player);

                case "chunk":
                case "c":
                    return resolveChunk(player);

                case "look":
                case "l":
                    return resolveLook(player);

                default:
                    throw UNKNOWN_SELECTOR.create(identifier);
            }
        }

        /**
         * @selection - Get player's current pos1/pos2 selection
         */
        private Region resolveSelection(ServerPlayerEntity player) throws CommandSyntaxException {
            String playerId = player.getUuidAsString();
            var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);

            if (selection == null) {
                throw NO_SELECTION.create();
            }

            if (!selection.isComplete()) {
                throw INCOMPLETE_SELECTION.create();
            }

            return new CuboidRegion(selection.getPos1(), selection.getPos2());
        }

        /**
         * @here[r=5] or @me[r=5] - Cuboid centered on player
         */
        private Region resolveHere(ServerPlayerEntity player) throws CommandSyntaxException {
            int radius = getIntArg("r", 5);
            int height = getIntArg("h", radius); // Optional separate height

            BlockPos pos = player.getBlockPos();

            return new CuboidRegion(
                new BlockPos3i(pos.getX() - radius, pos.getY() - height, pos.getZ() - radius),
                new BlockPos3i(pos.getX() + radius, pos.getY() + height, pos.getZ() + radius)
            );
        }

        /**
         * @chunk - Current chunk, full height
         */
        private Region resolveChunk(ServerPlayerEntity player) {
            ChunkPos chunkPos = player.getChunkPos();
            int minY = player.getWorld().getBottomY();
            int maxY = player.getWorld().getTopY();

            return new CuboidRegion(
                new BlockPos3i(chunkPos.getStartX(), minY, chunkPos.getStartZ()),
                new BlockPos3i(chunkPos.getEndX(), maxY, chunkPos.getEndZ())
            );
        }

        /**
         * @look[dist=50] - Single block at raytrace target
         */
        private Region resolveLook(ServerPlayerEntity player) throws CommandSyntaxException {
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
            int expand = getIntArg("r", 0); // Optional expand radius

            return new CuboidRegion(
                new BlockPos3i(hit.getX() - expand, hit.getY() - expand, hit.getZ() - expand),
                new BlockPos3i(hit.getX() + expand, hit.getY() + expand, hit.getZ() + expand)
            );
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



