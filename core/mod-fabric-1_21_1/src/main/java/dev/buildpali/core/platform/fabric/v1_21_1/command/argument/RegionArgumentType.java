package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.api.region.Region;
import net.minecraft.server.command.ServerCommandSource;

import java.util.*;
import java.util.concurrent.CompletableFuture;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.argument.RegionArgumentExceptions.*;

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
            return parseSelector(reader);
        } else {
            return parseCoordinates(reader);
        }
    }

    private ParsedRegion parseSelector(StringReader reader) throws CommandSyntaxException {
        reader.skip(); // Consume '@'

        int idStart = reader.getCursor();
        while (reader.canRead() && isIdentifierChar(reader.peek())) {
            reader.skip();
        }
        String identifier = reader.getString().substring(idStart, reader.getCursor()).toLowerCase(Locale.ROOT);

        if (identifier.isEmpty()) {
            throw UNKNOWN_SELECTOR.create("");
        }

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

        Map<String, String> args = new HashMap<>();
        if (reader.canRead() && reader.peek() == '[') {
            args = parseArguments(reader);
        }

        if (!VALID_SELECTORS.contains(identifier)) {
            throw UNKNOWN_SELECTOR.create(identifier);
        }

        return new SelectorParsedRegion(identifier, targetPlayer, args);
    }

    private ParsedRegion parseCoordinates(StringReader reader) throws CommandSyntaxException {
        try {
            List<Integer> coords = new ArrayList<>();

            while (reader.canRead() && coords.size() < 6) {
                while (reader.canRead() && (reader.peek() == ' ' || reader.peek() == ',')) {
                    reader.skip();
                }

                if (!reader.canRead()) break;
                coords.add(reader.readInt());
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

    private Map<String, String> parseArguments(StringReader reader) throws CommandSyntaxException {
        Map<String, String> args = new HashMap<>();
        reader.skip(); // Consume '['

        while (reader.canRead() && reader.peek() != ']') {
            while (reader.canRead() && reader.peek() == ' ') {
                reader.skip();
            }

            if (reader.peek() == ']') break;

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
                int valueStart = reader.getCursor();
                while (reader.canRead() && reader.peek() != ',' && reader.peek() != ']') {
                    reader.skip();
                }
                value = reader.getString().substring(valueStart, reader.getCursor()).trim();
            }

            args.put(key, value);

            if (reader.canRead() && reader.peek() == ',') {
                reader.skip();
            }
        }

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
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') ||
               (c >= '0' && c <= '9') || c == '_';
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        String remaining = builder.getRemaining().toLowerCase(Locale.ROOT);

        if (remaining.isEmpty() || remaining.startsWith("@")) {
            String prefix = remaining.startsWith("@") ? remaining.substring(1) : "";

            suggestIfMatches(builder, "@selection", prefix);
            suggestIfMatches(builder, "@here[r=5]", prefix);
            suggestIfMatches(builder, "@chunk", prefix);
            suggestIfMatches(builder, "@look[dist=50]", prefix);
        }

        return builder.buildFuture();
    }

    private void suggestIfMatches(SuggestionsBuilder builder, String suggestion, String prefix) {
        String selectorPart = suggestion.substring(1);
        if (prefix.isEmpty() || selectorPart.startsWith(prefix)) {
            builder.suggest(suggestion);
        }
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("@selection", "@here[r=10]", "@chunk", "0,64,0,100,128,100");
    }

    /**
     * Represents a parsed but not yet resolved region.
     * Resolution requires CommandContext to access player data.
     */
    public interface ParsedRegion {
        Region resolve(ServerCommandSource source) throws CommandSyntaxException;
    }
}
