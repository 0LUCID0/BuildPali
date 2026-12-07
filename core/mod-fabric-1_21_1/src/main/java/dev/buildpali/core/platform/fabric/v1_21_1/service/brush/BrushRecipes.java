package dev.buildpali.core.platform.fabric.v1_21_1.service.brush;

import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ScrollActions;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.buildpali.core.logic.brush.BrushManager;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.logic.edit.mask.WorldEditMasks;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.TreeMap;

/**
 * FastAsyncWorldEdit's //savebrush, //loadbrush and /listbrush. A brush is saved as the
 * {@code /bp tool brush} line that bound it, followed by what was set on it since (size, mask, source
 * mask, transform, scroll), as a file of brush commands in {@code buildpali/brushes}; loading runs
 * those lines as the loading player, so it binds to the item in their hand with their permissions,
 * and only brush commands run.
 *
 * <p>The binding line is caught as a command runs ({@code BrushRecipeCaptureMixin}): the player's
 * brush bindings before and after it are compared, and a changed binding gets the line.</p>
 */
public final class BrushRecipes {

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_.-]{1,48}");
    private static final String EXT = ".bpbrush";

    /** "player|item" → the brush line that bound what that item holds ("brush sphere stone 5"). */
    private static final Map<String, String> BOUND_BY = new ConcurrentHashMap<>();

    private record Pending(String playerId, Map<String, BrushTool> before, String line) {}

    /** One entry per command running on this thread, null for one that isn't a brush command. */
    private static final ThreadLocal<Deque<Pending>> RUNNING = ThreadLocal.withInitial(ArrayDeque::new);

    private BrushRecipes() {}

    private static String key(String playerId, String itemId) {
        return playerId + "|" + itemId;
    }

    /** "brush sphere stone 5" for "/bp tool brush sphere stone 5", or null for anything else (saved lines keep this form). */
    static String brushLine(String command) {
        if (command == null) return null;
        String c = command.trim();
        if (c.startsWith("/")) c = c.substring(1);
        if (!c.startsWith("bp tool ")) return null;
        c = c.substring(8).trim();
        return c.startsWith("brush ") ? c : null;
    }

    private static Map<String, BrushTool> bindings(String playerId) {
        BrushManager brushes = BuildPaliCoreFabricMod.getBrushManager();
        Map<String, BrushTool> out = new HashMap<>();
        if (brushes == null) return out;
        brushes.getPlayerBindings(playerId).forEach((item, binding) -> out.put(item, binding.getBrush()));
        return out;
    }

    /** A command is about to run (called for every command; cheap for anything but /bp tool brush). */
    public static void before(ServerCommandSource source, String command) {
        String line = brushLine(command);
        ServerPlayerEntity player = line == null ? null : source.getPlayer();
        // commands nest a few deep at most; more means an Error skipped some after(): start over
        if (RUNNING.get().size() > 64) RUNNING.get().clear();
        RUNNING.get().push(player == null ? new Pending(null, null, null)
            : new Pending(player.getUuidAsString(), bindings(player.getUuidAsString()), line));
    }

    /** The command {@link #before} saw has run: a binding it changed was made by its line. */
    public static void after() {
        Deque<Pending> running = RUNNING.get();
        if (running.isEmpty()) return;
        Pending p = running.pop();
        if (p.playerId() == null) return;
        Map<String, BrushTool> now = bindings(p.playerId());
        now.forEach((item, brush) -> {
            if (brush != p.before().get(item)) BOUND_BY.put(key(p.playerId(), item), p.line());
        });
        p.before().keySet().forEach(item -> {
            if (!now.containsKey(item)) BOUND_BY.remove(key(p.playerId(), item));
        });
    }

    /**
     * Runs {@code command} ("bp ...") through the dispatcher directly, as aliases and the
     * WorldEdit-style roots do, with its brush binding caught like a typed command's.
     */
    public static int dispatch(ServerCommandSource source, String command) throws CommandSyntaxException {
        before(source, command);
        try {
            return source.getServer().getCommandManager().getDispatcher().execute(command, source);
        } finally {
            after();
        }
    }

    public static Path dir() {
        return FabricLoader.getInstance().getGameDir().resolve("buildpali").resolve("brushes");
    }

    public static boolean validName(String name) {
        return name != null && NAME.matcher(name).matches();
    }

    /**
     * The lines that bring back the brush {@code itemId} holds: its binding line and what is set on
     * it now. Null when the brush wasn't bound by a command (nothing to replay).
     */
    public static List<String> recipe(ServerPlayerEntity player, String itemId, BrushTool brush) {
        String bind = BOUND_BY.get(key(player.getUuidAsString(), itemId));
        if (bind == null || brush == null) return null;
        List<String> lines = new ArrayList<>();
        lines.add(bind);
        lines.add("brush size " + brush.getSize());
        if (brush.getMask() != null && !brush.getMask().isBlank()) lines.add("brush mask " + brush.getMask());
        String smask = BrushExtras.ownSourceMask(brush);
        if (smask != null) lines.add("brush source " + smask);
        var transform = BrushExtras.ownTransform(brush);
        if (transform != null) lines.add("brush transform " + transform.spec());
        var scroll = ScrollActions.get(player, itemId);
        if (scroll != null && scroll != ScrollActions.Action.NONE) {
            lines.add("brush scroll " + scroll.name().toLowerCase(Locale.ROOT));
        }
        return lines;
    }

    public static void save(String name, String description, List<String> lines) throws IOException {
        Files.createDirectories(dir());
        List<String> out = new ArrayList<>();
        out.add("# " + description.replace('\n', ' ') + " (saved "
            + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + ")");
        out.addAll(lines);
        Path tmp = dir().resolve(name + EXT + ".tmp");
        Files.write(tmp, out, StandardCharsets.UTF_8);
        Files.move(tmp, dir().resolve(name + EXT), StandardCopyOption.REPLACE_EXISTING);
    }

    /** The saved brushes, by name, each with its description line. */
    public static Map<String, String> saved() {
        Map<String, String> out = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (!Files.isDirectory(dir())) return out;
        try (Stream<Path> files = Files.list(dir())) {
            files.filter(f -> f.getFileName().toString().endsWith(EXT)).forEach(f -> {
                String n = f.getFileName().toString();
                String desc = "";
                try {
                    List<String> first = Files.readAllLines(f, StandardCharsets.UTF_8);
                    if (!first.isEmpty() && first.get(0).startsWith("#")) desc = first.get(0).substring(1).trim();
                } catch (IOException ignored) {
                    // listed without its description
                }
                out.put(n.substring(0, n.length() - EXT.length()), desc);
            });
        } catch (IOException ignored) {
            // an unreadable folder lists nothing
        }
        return out;
    }

    /** Rewrites legacy masks and prefixes on {@code brush mask} / {@code brush source} lines without touching other lines. */
    static String migrateBrushLine(String line) {
        if (line == null) return null;
        String lower = line.toLowerCase(Locale.ROOT);
        String targetPrefix;
        int argStart;
        if (lower.startsWith("brush mask ")) {
            argStart = "brush mask ".length();
            targetPrefix = line.substring(0, argStart);
        } else if (lower.startsWith("brush source ")) {
            argStart = "brush source ".length();
            targetPrefix = line.substring(0, argStart);
        } else if (lower.startsWith("brush smask ")) {
            argStart = "brush smask ".length();
            targetPrefix = "brush source ";
        } else {
            return line;
        }
        String mask = line.substring(argStart).trim();
        if (mask.isEmpty() || mask.equalsIgnoreCase("none") || mask.equalsIgnoreCase("clear")) {
            return targetPrefix + mask;
        }
        String migrated = WorldEditMasks.migrate(mask);
        return targetPrefix + migrated;
    }

    /**
     * Runs saved brush {@code name}'s brush lines as {@code source}.
     *
     * @return lines that ran, or -1 when there is no such brush
     */
    public static int load(ServerCommandSource source, String name) throws IOException {
        Path file = dir().resolve(name + EXT);
        if (!validName(name) || !Files.isRegularFile(file)) return -1;
        int ran = 0;
        for (String raw : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (!line.startsWith("brush ")) continue;   // a saved brush only sets up a brush
            String migrated = migrateBrushLine(line);
            if (!migrated.equals(line)) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.saved.migrated_mask",
                    "old", line, "now", migrated), false);
            }
            try {
                dispatch(source, "bp tool " + migrated);
                ran++;
            } catch (CommandSyntaxException e) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", migrated + ": " + e.getMessage()));
            }
        }
        return ran;
    }
}
