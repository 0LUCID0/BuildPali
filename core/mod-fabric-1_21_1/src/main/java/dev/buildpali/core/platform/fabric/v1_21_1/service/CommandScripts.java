package dev.buildpali.core.platform.fabric.v1_21_1.service;

import com.mojang.brigadier.CommandDispatcher;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * WorldEdit's CraftScripts (/cs, /.s), as scripts of /bp commands rather than JavaScript:
 * {@code buildpali/scripts/<name>.bps} holds one /bp command a line ("/bp" optional, "#" starts
 * a comment). {@code $1}..{@code $9} are the arguments, {@code $*} all of them, {@code $x $y $z}
 * where you stand. The lines run in order as you, each an edit in your queue like any other; a
 * script can't run a script.
 */
public final class CommandScripts {

    /** Most lines one script runs. */
    public static final int MAX_LINES = 256;

    private static final java.util.regex.Pattern NAME = java.util.regex.Pattern.compile("[A-Za-z0-9_-]{1,48}");
    private static final Map<String, String[]> LAST = new ConcurrentHashMap<>();   // player → {name, args}

    private CommandScripts() {}

    public static Path dir() {
        return FabricLoader.getInstance().getGameDir().resolve("buildpali").resolve("scripts");
    }

    public static List<String> list() {
        List<String> out = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir())) {
            files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".bps"))
                .map(n -> n.substring(0, n.length() - 4)).sorted().forEach(out::add);
        } catch (IOException ignored) {
            // no folder yet
        }
        return out;
    }

    /** The lines of script {@code name} with its arguments in (comments and blanks dropped). */
    static List<String> expand(List<String> raw, String[] args, int x, int y, int z) {
        List<String> out = new ArrayList<>();
        for (String line : raw) {
            String l = line.strip();
            if (l.isEmpty() || l.startsWith("#")) continue;
            if (l.startsWith("/")) l = l.substring(1);
            if (l.startsWith("bp ")) l = l.substring(3).strip();
            l = l.replace("$*", String.join(" ", args))
                .replace("$x", String.valueOf(x)).replace("$y", String.valueOf(y)).replace("$z", String.valueOf(z));
            for (int i = 9; i >= 1; i--) l = l.replace("$" + i, i <= args.length ? args[i - 1] : "");
            out.add(l.strip());
        }
        return out;
    }

    /** @return lines run, or -1 when the script couldn't start (the player was told why) */
    public static int run(ServerPlayerEntity player, CommandDispatcher<ServerCommandSource> dispatcher, String name, String[] args) {
        if (name == null || !NAME.matcher(name).matches()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.script.bad_name", "name", String.valueOf(name)), false);
            return -1;
        }
        Path file = dir().resolve(name + ".bps");
        List<String> lines;
        try {
            lines = expand(Files.readAllLines(file, StandardCharsets.UTF_8), args,
                player.getBlockX(), player.getBlockY(), player.getBlockZ());
        } catch (IOException e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.script.not_found", "name", name), false);
            return -1;
        }
        if (lines.size() > MAX_LINES) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.script.too_long", "name", name, "max", String.valueOf(MAX_LINES)), false);
            return -1;
        }
        LAST.put(player.getUuidAsString(), new String[]{name, String.join(" ", args)});
        int ran = 0;
        for (String line : lines) {
            if (line.startsWith("sys cs")) {   // no script from a script: a loop would never end
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.script.nested", "line", line), false);
                continue;
            }
            try {
                dispatcher.execute("bp " + line, player.getCommandSource());
                ran++;
            } catch (Exception e) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.script.line_failed",
                    "line", line, "error", String.valueOf(e.getMessage())), false);
                break;   // later lines may count on this one
            }
        }
        int done = ran;
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.script.done", "name", name, "count", String.valueOf(done)), false);
        return done;
    }

    /** WorldEdit's /.s: the last script again, with new arguments if any. */
    public static int again(ServerPlayerEntity player, CommandDispatcher<ServerCommandSource> dispatcher, String[] args) {
        String[] last = LAST.get(player.getUuidAsString());
        if (last == null) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.script.none_yet"), false);
            return -1;
        }
        String[] use = args.length > 0 ? args : (last[1].isEmpty() ? new String[0] : last[1].split(" "));
        return run(player, dispatcher, last[0], use);
    }
}
