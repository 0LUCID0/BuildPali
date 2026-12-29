package dev.buildpali.core.platform.fabric.v1_21_1.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.command.syntax.CommandVariables;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.FormReader;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ArgsService;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.command.CommandSource;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * Joins {@link CommandVariables} to the game: a {@code /bp} line is filled with its player's variables before Brigadier
 * reads it, and a line being typed is read and completed with the places still in it.
 */
public final class LineVariables {

    /** The longest value shown beside a name in the completion list. */
    private static final int SHOWN_VALUE = 60;

    /** The filled line {@code CommandManager} is given again, so that it is not filled a second time. */
    private static final ThreadLocal<String> FILLED = new ThreadLocal<>();
    /** A line that runs a command of the game, up to that command. */
    private static final Pattern RUN = Pattern.compile("^/?(?:execute .*? run )?bp run ");
    /** The situation names, not after another {@code $} (that writes a plain one). */
    private static final Pattern SITUATION = Pattern.compile("(?<!\\$)\\$(pos1|pos2|pos|facing|hand|player)\\b");

    private LineVariables() {}

    /** Whether a word is a category of {@code /bp}; any other word there is an alias. */
    public static <S> Predicate<String> categories(CommandDispatcher<S> dispatcher) {
        return word -> {
            var bp = dispatcher.getRoot().getChild("bp");
            return bp != null && bp.getChild(word) instanceof LiteralCommandNode<?>;
        };
    }

    /** Where the command tree reads numbers: number arguments, coordinates, and the options declared as numbers. */
    public static <S> CommandVariables.NumberPlaces numberPlaces(CommandDispatcher<S> dispatcher, S source) {
        return (line, from) -> {
            // coordinates are one argument of three words
            for (String rest : new String[]{"", " 0", " 0 0"}) {
                for (var c = dispatcher.parse(line + rest, source).getContext(); c != null; c = c.getChild()) {
                    for (var node : c.getNodes()) {
                        if (node.getRange().getStart() > from || node.getRange().getEnd() <= from) continue;
                        CommandOptions.Kind kind = FormReader.numberKind(node.getNode(), line.substring(from));
                        if (kind != CommandOptions.Kind.VALUE) return kind;
                    }
                }
            }
            return CommandOptions.Kind.VALUE;
        };
    }

    /**
     * The lines {@code line} stands for (several with {@code for=(...)}), their places filled from the variables
     * {@code source} sees (without a player, the server's).
     *
     * @throws dev.buildpali.api.msg.InputException when a place cannot be filled
     */
    public static List<String> lines(ServerCommandSource source, String line) {
        ServerPlayerEntity player = source.getPlayer();
        String placed = withSituation(source, line);
        return ArgsService.getInstance().resolveLine(player == null ? "" : player.getUuidAsString(), placed,
            categories(source.getServer().getCommandManager().getDispatcher()),
            numberPlaces(source.getServer().getCommandManager().getDispatcher(), source));
    }

    /**
     * {@code line} with the names an alias knows too ({@code $pos1} ...) filled in when it runs a command of the game:
     * that takes coordinates as three words, which no variable may become.
     */
    private static String withSituation(ServerCommandSource source, String line) {
        Matcher run = RUN.matcher(line);
        if (!run.find()) return line;
        AliasContext situation = new AliasContext(source);
        return line.substring(0, run.end()) + SITUATION.matcher(line.substring(run.end())).replaceAll(name -> {
            String value = situation.value(name.group(1));
            if (value == null) {
                throw new InputException("msg.run.no_value", "There is no value for " + name.group() + " now", "name", name.group());
            }
            return Matcher.quoteReplacement(value);
        });
    }

    /** Marks {@code line} as filled for the {@code CommandManager} call that follows. */
    public static void passFilled(String line) {
        FILLED.set(line);
    }

    /** Whether this very line was passed by {@link #passFilled}; asking takes the mark off. */
    public static boolean takeFilled(String line) {
        boolean passed = FILLED.get() == line;
        FILLED.remove();
        return passed;
    }

    /** Reads the unfinished line in {@code reader} so that places, and a {@code for=(...)} at its end, do not stop it. */
    public static <S> ParseResults<S> read(CommandDispatcher<S> dispatcher, StringReader reader, S source) {
        String line = reader.getString();
        ParseResults<S> whole = read(dispatcher, line, reader.getCursor(), source);
        int repeat = whole.getReader().canRead() ? CommandVariables.repeatStart(line, categories(dispatcher)) : -1;
        if (repeat < reader.getCursor()) return whole;
        ParseResults<S> before = read(dispatcher, line.substring(0, repeat), reader.getCursor(), source);
        if (before.getReader().canRead()) return whole;
        StringReader end = new StringReader(line);
        end.setCursor(line.length());
        return new ParseResults<>(before.getContext(), end, before.getExceptions());
    }

    private static <S> ParseResults<S> read(CommandDispatcher<S> dispatcher, String line, int from, S source) {
        return CommandVariables.read(line, categories(dispatcher), shown -> {
            StringReader at = new StringReader(shown);
            at.setCursor(from);
            return dispatcher.parse(at, source);
        }, parse -> parse.getReader().getCursor());
    }

    /** Whether the text up to the cursor ends in a {@code $name}, which the server completes. */
    public static <S> boolean completesName(CommandDispatcher<S> dispatcher, String typed) {
        return CommandVariables.typed(typed, categories(dispatcher)) != null;
    }

    /** What the server answers a completion request with: names with their values in a place, else the arguments'. */
    public static CompletableFuture<Suggestions> complete(CommandDispatcher<ServerCommandSource> dispatcher,
                                                          ParseResults<ServerCommandSource> parse) {
        String typed = parse.getReader().getString();
        CommandVariables.Typed place = CommandVariables.typed(typed, categories(dispatcher));
        if (place == null) return dispatcher.getCompletionSuggestions(parse);
        ServerCommandSource source = parse.getContext().getSource();
        ServerPlayerEntity player = source.getPlayer();
        var scope = ArgsService.getInstance().scope(player == null ? "" : player.getUuidAsString());
        int slash = typed.startsWith("/") ? 1 : 0;
        boolean number = CommandVariables.needsNumber(typed, line -> {
            StringReader at = new StringReader(line);
            at.setCursor(slash);
            return read(dispatcher, at, source);
        }, read -> read.getReader().getCursor());
        SuggestionsBuilder builder = new SuggestionsBuilder(typed, place.start);
        for (String choice : place.choices(scope, number)) {
            String value = scope.value(choice.replaceAll("[$()]", ""));
            if (value == null) builder.suggest(choice);
            else builder.suggest(choice, Text.literal(value.length() > SHOWN_VALUE ? value.substring(0, SHOWN_VALUE) + "…" : value));
        }
        return builder.buildFuture();
    }

    /** Completes the line at {@code cursor} on the client: a name by asking the server with the line as typed. */
    public static <S extends CommandSource> CompletableFuture<Suggestions> complete(
            CommandDispatcher<S> dispatcher, ParseResults<S> parse, String line, int cursor) {
        String typed = line.substring(0, Math.min(cursor, line.length()));
        if (!completesName(dispatcher, typed)) return dispatcher.getCompletionSuggestions(parse, cursor);
        return parse.getContext().getSource().getCompletions(parse.getContext().build(typed));
    }
}
