package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.SuggestionContext;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.VariableInput;
import net.minecraft.client.MinecraftClient;
import net.minecraft.command.CommandSource;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.server.command.CommandManager;

/**
 * What the palette says under a command being typed ("/bp edit replace gr"): the arguments still to come, the next one
 * marked, and what is wrong with it so far - from the command tree the client has, as chat's own suggestions use.
 */
public final class CommandAssist {

    /** How many subcommand names the hint lists before "…". */
    private static final int CHOICES_SHOWN = 4;

    /**
     * @param typed   the command as typed, up to the arguments shown
     * @param next    the argument being typed or next ("<to>"), the subcommands to pick from ("(set|replace|…)"), or ""
     *                when nothing more is taken
     * @param rest    the arguments after it
     * @param error   what is wrong so far, or null
     * @param choices each subcommand that can come here, with the arguments it takes after its name ("" for none)
     */
    public record Hint(String typed, String next, String rest, String error, Map<String, String> choices) {}

    private CommandAssist() {}

    /** The hint for {@code input} (starting with "/"), or null without a command tree. */
    public static Hint of(String input) {
        var handler = MinecraftClient.getInstance().getNetworkHandler();
        if (handler == null || input == null || !input.startsWith("/")) return null;
        CommandDispatcher<CommandSource> dispatcher = handler.getCommandDispatcher();
        CommandSource source = handler.getCommandSource();
        String cmd = input.substring(1);
        ParseResults<CommandSource> parse = VariableInput.parse(dispatcher, cmd, source);
        // the node the last word hangs from: its children are what can come there
        SuggestionContext<CommandSource> at = parse.getContext().findSuggestionContext(cmd.length());
        CommandNode<CommandSource> parent = at.parent;
        Map<CommandNode<CommandSource>, String> usage = dispatcher.getSmartUsage(parent, source);
        Map<String, String> choices = new LinkedHashMap<>();
        String argument = null;
        for (var e : usage.entrySet()) {
            String u = e.getValue();
            if (e.getKey() instanceof LiteralCommandNode<CommandSource> lit) {
                String name = lit.getLiteral();
                // "[name] <args>" when the parent runs on its own too, else "name <args>"
                String self = u.startsWith("[" + name + "]") ? "[" + name + "]" : u.startsWith(name) ? name : null;
                choices.put(name, self == null ? "" : u.substring(self.length()).trim());
            } else if (argument == null || u.length() < argument.length()) {
                argument = u;
            }
        }
        String next = "", rest = "";
        if (choices.size() + (argument != null ? 1 : 0) > 1) {
            // more than one way on: name a few subcommands (and the argument), the completions list has them all
            StringBuilder sb = new StringBuilder("(");
            int n = 0;
            for (String name : choices.keySet()) {
                if (n == CHOICES_SHOWN) {
                    sb.append("|…");
                    break;
                }
                sb.append(n++ == 0 ? "" : "|").append(name);
            }
            if (argument != null) sb.append('|').append(argument.split(" ")[0]);
            next = sb.append(')').toString();
        } else {
            String one = argument != null ? argument
                : choices.isEmpty() ? "" : (choices.keySet().iterator().next() + " " + choices.values().iterator().next()).trim();
            int sp = one.indexOf(' ');
            next = sp < 0 ? one : one.substring(0, sp);
            rest = sp < 0 ? "" : one.substring(sp + 1);
        }
        String error = null;
        if (!cmd.isBlank() && !cmd.endsWith(" ")) {
            // as chat reports it: an argument that doesn't parse, an unknown word
            var ex = CommandManager.getException(parse);
            if (ex != null) error = ex.getRawMessage().getString();
        }
        String typed = "/" + cmd.substring(0, Math.min(cmd.length(), at.startPos));
        return new Hint(typed, next, rest, error, choices);
    }
}
