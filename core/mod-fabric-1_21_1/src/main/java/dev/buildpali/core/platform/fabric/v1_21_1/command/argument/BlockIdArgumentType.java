package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.command.parser.BlockArgumentParser;
import dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion.BlockSuggestionProvider;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.util.Identifier;

import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Brigadier argument type for block identifiers that supports optional namespaces.
 */
public class BlockIdArgumentType implements ArgumentType<Identifier> {

    private static final BlockIdArgumentType INSTANCE = new BlockIdArgumentType();
    private static final Set<String> EXAMPLES = Set.of("stone", "minecraft:stone", "mod:block");

    public static BlockIdArgumentType blockId() {
        return INSTANCE;
    }

    public static Identifier getIdentifier(CommandContext<ServerCommandSource> context, String name) {
        return context.getArgument(name, Identifier.class);
    }

    @Override
    public Identifier parse(StringReader reader) throws CommandSyntaxException {
        String token = reader.readString();
        try {
            return BlockArgumentParser.parse(token);
        } catch (IllegalArgumentException ex) {
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.literalIncorrect().create(ex.getMessage());
        }
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        if (context.getSource() instanceof ServerCommandSource serverSource) {
            return BlockSuggestionProvider.suggestBlocks(serverSource, builder);
        }
        return builder.buildFuture();
    }

    @Override
    public Set<String> getExamples() {
        return EXAMPLES;
    }
}

