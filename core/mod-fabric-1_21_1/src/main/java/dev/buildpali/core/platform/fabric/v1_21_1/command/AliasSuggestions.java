package dev.buildpali.core.platform.fabric.v1_21_1.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.core.logic.command.alias.AliasArgs;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ArgsService;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Suggestions for an alias's arguments by the placeholder the cursor is on: a pattern gets block ids and $variables, a
 * player the players online, a number or anything with a default its default, and each named argument not given yet
 * its {@code name=}. (They came from the filled-in command run through the game's completion: at the first argument
 * nothing said what went there.) A template without placeholders still completes as the command it runs.
 */
public final class AliasSuggestions {

    private AliasSuggestions() {}

    /**
     * @param typed what follows the alias name ("stone 1" or "stone ")
     * @param builder offset at the start of {@code typed}
     */
    public static CompletableFuture<Suggestions> suggest(ServerCommandSource source, String template, String typed,
                                                         SuggestionsBuilder builder, CommandDispatcher<ServerCommandSource> dispatcher) {
        if (!AliasArgs.hasPlaceholders(template)) return asCommand(source, template, typed, builder, dispatcher);

        List<AliasArgs.Param> params = AliasArgs.params(template);
        boolean fresh = typed.isEmpty() || Character.isWhitespace(typed.charAt(typed.length() - 1));
        List<String> words = AliasArgs.split(typed);
        String partial = fresh || words.isEmpty() ? "" : words.remove(words.size() - 1);
        int start = builder.getStart() + typed.length() - partial.length();
        SuggestionsBuilder b = builder.createOffset(start);

        // which places are filled: by name, then the rest in order
        Set<AliasArgs.Param> filled = new HashSet<>();
        List<String> loose = new ArrayList<>();
        for (String w : words) {
            AliasArgs.Param p = byName(params, w);
            if (p != null) filled.add(p);
            else loose.add(w);
        }
        int n = 0;
        AliasArgs.Param at = null;
        for (AliasArgs.Param p : params) {
            if (filled.contains(p)) continue;
            if (n < loose.size()) {
                n++;
                filled.add(p);
            } else if (at == null) {
                at = p;
            }
        }

        // name=value being typed: that argument's values after the "="
        int eq = partial.indexOf('=');
        if (eq > 0) {
            AliasArgs.Param named = byName(params, partial);
            if (named != null) {
                SuggestionsBuilder vb = builder.createOffset(start + eq + 1);
                values(source, named, partial.substring(eq + 1), vb);
                return vb.buildFuture();
            }
        }
        if (at != null) values(source, at, partial, b);
        String lower = partial.toLowerCase(Locale.ROOT);
        for (AliasArgs.Param p : params) {
            if (p.position >= 0 || filled.contains(p)) continue;
            String key = p.name + "=";
            if (key.toLowerCase(Locale.ROOT).startsWith(lower)) b.suggest(key);
        }
        return b.buildFuture();
    }

    static AliasArgs.Param byName(List<AliasArgs.Param> params, String word) {
        int eq = word.indexOf('=');
        if (eq <= 0) return null;
        String name = word.substring(0, eq);
        for (AliasArgs.Param p : params) if (p.position < 0 && p.name.equalsIgnoreCase(name)) return p;
        return null;
    }

    /** The values that fit {@code p}, starting with {@code partial}. */
    static void values(ServerCommandSource source, AliasArgs.Param p, String partial, SuggestionsBuilder b) {
        String lower = partial.toLowerCase(Locale.ROOT);
        if (p.defaultValue != null && p.defaultValue.toLowerCase(Locale.ROOT).startsWith(lower)) b.suggest(p.defaultValue);
        switch (p.type) {
            case BOOLEAN:
                for (String v : new String[]{"true", "false"}) if (v.startsWith(lower)) b.suggest(v);
                break;
            case PLAYER: {
                var server = source.getServer();
                if (server != null) {
                    for (var pl : server.getPlayerManager().getPlayerList()) {
                        String name = pl.getName().getString();
                        if (name.toLowerCase(Locale.ROOT).startsWith(lower)) b.suggest(name);
                    }
                }
                break;
            }
            case WEPATTERN:
            case PATTERN: {
                // the last part of a list ("stone,gl" -> glass), $variables too
                int cut = Math.max(partial.lastIndexOf(','), partial.lastIndexOf('%'));
                String head = partial.substring(0, cut + 1), part = partial.substring(cut + 1).toLowerCase(Locale.ROOT);
                if (part.startsWith("$")) {
                    var player = source.getPlayer();
                    String pid = player == null ? "" : player.getUuidAsString();
                    for (String v : ArgsService.getInstance().listArgs(pid).keySet()) {
                        if (("$" + v).startsWith(part)) b.suggest(head + "$" + v);
                    }
                    break;
                }
                int shown = 0;
                for (var id : Registries.BLOCK.getIds()) {
                    String s = "minecraft".equals(id.getNamespace()) ? id.getPath() : id.toString();
                    if (s.startsWith(part) && shown++ < 200) b.suggest(head + s);
                }
                break;
            }
            default:
                break;
        }
    }

    /** No placeholders: the typed words go after the command, so the command's own completion applies. */
    static CompletableFuture<Suggestions> asCommand(ServerCommandSource source, String template, String typed,
                                                    SuggestionsBuilder builder, CommandDispatcher<ServerCommandSource> dispatcher) {
        if (dispatcher == null) return builder.buildFuture();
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
        }
    }
}
