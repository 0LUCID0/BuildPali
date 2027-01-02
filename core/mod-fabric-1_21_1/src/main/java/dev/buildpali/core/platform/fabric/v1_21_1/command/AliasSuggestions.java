package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.core.logic.command.CommandRecursionGuard;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PointArgumentType;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.type.BasicTypes;
import dev.buildpali.core.logic.command.alias.AliasArgs;
import dev.buildpali.core.logic.command.alias.AliasTemplate;
import dev.buildpali.core.logic.type.BuiltinTypes;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ArgsService;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Suggestions for an alias's arguments, for every place the word at the cursor may go to ({@link AliasArgs#next}): a
 * pattern gets block ids and $variables, a player the players online, a number or anything with a default its default, and
 * each named argument not given yet its {@code name=}. {@code $...} and an alias without places complete as the command.
 */
public final class AliasSuggestions {

    private AliasSuggestions() {}

    /**
     * @param typed what follows the alias name ("stone 1" or "stone ")
     * @param builder offset at the start of {@code typed}
     */
    public static CompletableFuture<Suggestions> suggest(ServerCommandSource source, String template, String typed,
                                                         SuggestionsBuilder builder, CommandDispatcher<ServerCommandSource> dispatcher) {
        AliasTemplate alias;
        try {
            alias = AliasTemplate.parse(template);
        } catch (InputException unreadable) {
            return builder.buildFuture();
        }
        if (!alias.hasPlaces()) return asCommand(source, alias.body, typed, builder, dispatcher);
        boolean fresh = typed.isEmpty() || Character.isWhitespace(typed.charAt(typed.length() - 1));
        List<String> words = AliasArgs.split(typed);
        String partial = fresh || words.isEmpty() ? "" : words.remove(words.size() - 1);
        int start = builder.getStart() + typed.length() - partial.length();
        SuggestionsBuilder b = builder.createOffset(start);

        AliasContext game = new AliasContext(source);
        List<AliasTemplate.Param> filled = AliasArgs.filled(alias, words, game);

        // name=value being typed: that argument's values after the "="
        int eq = partial.indexOf('=');
        if (eq > 0) {
            AliasTemplate.Param named = AliasArgs.byName(alias.params, partial);
            if (named != null) {
                SuggestionsBuilder vb = builder.createOffset(start + eq + 1);
                values(source, named, partial.substring(eq + 1), vb);
                return vb.buildFuture();
            }
        }
        List<CompletableFuture<Suggestions>> found = new ArrayList<>();
        for (AliasTemplate.Param p : AliasArgs.next(alias, words, game)) {
            if (p.kind == AliasTemplate.Kind.REST || p.kind == AliasTemplate.Kind.WE_LINE) found.add(rest(source, alias, p, template, words, partial, builder.createOffset(start), dispatcher));
            else values(source, p, partial, b);
        }
        String lower = partial.toLowerCase(Locale.ROOT);
        for (AliasTemplate.Param p : alias.params) {
            if (p.kind == AliasTemplate.Kind.REST || p.kind == AliasTemplate.Kind.WE_LINE || filled.contains(p)) continue;
            String key = p.name + "=";
            if (key.toLowerCase(Locale.ROOT).startsWith(lower)) b.suggest(key, Text.literal(p.label()));
        }
        found.add(b.buildFuture());
        return CompletableFuture.allOf(found.toArray(new CompletableFuture[0])).thenApply(done -> {
            List<Suggestions> all = new ArrayList<>();
            for (CompletableFuture<Suggestions> f : found) all.add(f.join());
            return Suggestions.merge(builder.getInput(), all);
        });
    }

    /** {@code $...} or a place for the rest of the line, when it ends the command: what the command filled so far would complete there. */
    private static CompletableFuture<Suggestions> rest(ServerCommandSource source, AliasTemplate alias, AliasTemplate.Param place, String template, List<String> words,
                                                       String partial, SuggestionsBuilder builder, CommandDispatcher<ServerCommandSource> dispatcher) {
        if (!alias.body.endsWith("$" + place.name)) return Suggestions.empty();
        AliasArgs.Result soFar = AliasArgs.apply("", template, words, new AliasContext(source));
        return soFar.ok() ? asCommand(source, soFar.command, partial, builder, dispatcher) : Suggestions.empty();
    }

    /** The values that fit {@code p}, starting with {@code partial}. */
    static void values(ServerCommandSource source, AliasTemplate.Param p, String partial, SuggestionsBuilder b) {
        AliasTemplate.Param item = p.element();
        if (item != null) {   // the last of "3,5,"
            int cut = partial.lastIndexOf(',') + 1;
            if (cut == 0 || item.type.isA(BuiltinTypes.PATTERN)) values(source, item, partial, b);
            else {
                SuggestionsBuilder after = b.createOffset(b.getStart() + cut);
                values(source, item, partial.substring(cut), after);
                b.add(after);
            }
            return;
        }
        String lower = partial.toLowerCase(Locale.ROOT);
        if (p.defaultValue != null && p.defaultValue.toLowerCase(Locale.ROOT).startsWith(lower)) b.suggest(p.defaultValue);
        if (p.type.isA(BasicTypes.BOOLEAN)) {
            for (String v : new String[]{"true", "false"}) if (v.startsWith(lower)) b.suggest(v);
        } else if (p.type.isA(BuiltinTypes.PLAYER)) {
            var server = source.getServer();
            if (server != null) {
                for (var pl : server.getPlayerManager().getPlayerList()) {
                    String name = pl.getName().getString();
                    if (name.toLowerCase(Locale.ROOT).startsWith(lower)) b.suggest(name);
                }
            }
        } else if (p.kind == AliasTemplate.Kind.WE_PATTERN || p.type.isA(BuiltinTypes.PATTERN)) {
            // the last part of a list ("stone,gl" -> glass), $variables too
            int cut = Math.max(partial.lastIndexOf(','), partial.lastIndexOf('%'));
            String head = partial.substring(0, cut + 1), part = partial.substring(cut + 1).toLowerCase(Locale.ROOT);
            if (part.startsWith("$")) {
                var player = source.getPlayer();
                String pid = player == null ? "" : player.getUuidAsString();
                for (String v : ArgsService.getInstance().listArgs(pid).keySet()) {
                    if (("$" + v).startsWith(part)) b.suggest(head + "$" + v);
                }
                return;
            }
            int shown = 0;
            for (var id : Registries.BLOCK.getIds()) {
                String s = "minecraft".equals(id.getNamespace()) ? id.getPath() : id.toString();
                if (s.startsWith(part) && shown++ < 200) b.suggest(head + s);
            }
        } else if (p.kind == AliasTemplate.Kind.WE_POINT) {
            for (String v : PointArgumentType.WORDS) if (v.startsWith(lower) && !v.equals(p.defaultValue)) b.suggest(v);
        } else {
            for (String v : p.type.suggestions(partial)) b.suggest(v);
        }
    }

    /** No places: the typed words go after the command, so the command's own completion applies. */
    static CompletableFuture<Suggestions> asCommand(ServerCommandSource source, String template, String typed,
                                                    SuggestionsBuilder builder, CommandDispatcher<ServerCommandSource> dispatcher) {
        // an alias that comes round to itself completes through itself
        if (dispatcher == null || !CommandRecursionGuard.checkAndPush()) return builder.buildFuture();
        String cmd = template.startsWith("/") ? template.substring(1) : template;
        if (!cmd.startsWith("bp ")) cmd = "bp " + cmd;
        String full = cmd + " " + typed;
        int shift = builder.getStart() - (cmd.length() + 1);
        try {
            var parse = dispatcher.parse(full, source);
            return dispatcher.getCompletionSuggestions(parse).thenApply(sug -> {
                // each at its own place in what the player typed
                List<com.mojang.brigadier.suggestion.Suggestion> list = new ArrayList<>();
                for (var s : sug.getList()) {
                    int at = s.getRange().getStart() + shift;
                    if (at < builder.getStart()) continue;
                    list.add(new com.mojang.brigadier.suggestion.Suggestion(
                        com.mojang.brigadier.context.StringRange.between(at, s.getRange().getEnd() + shift), s.getText(), s.getTooltip()));
                }
                return Suggestions.create(builder.getInput(), list);
            });
        } catch (Exception e) {
            return builder.buildFuture();
        } finally {
            CommandRecursionGuard.pop();
        }
    }
}
