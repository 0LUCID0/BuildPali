package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;

/**
 * Scores the golden set by running each saved model reply in the world its case describes and reading the AI runner's
 * result (roadmap 1, step 5): a reply counts when every command it ran succeeded, not when its text matches a form.
 *
 * <p>Replies come from {@code goldenBaseline}'s JSONL ({@code -PgoldenReplies=<file>}); without one the case is SOFT.
 * Each case is set up at the world origin, as its context says: the player at 0 64 0 facing north, the selection, a
 * 10x7x10 house in the clipboard, the last actions. The area around the origin (x and z -24..33, y 50..100) is reset
 * to a stone floor below y 64 and air above before every case. Writes {@code golden-run-report.txt} beside the harness
 * report.</p>
 *
 * <p>Parts: loading cases and replies; setting a case's world up from its context; running and judging; the report.</p>
 */
public final class GoldenRunCases {

    private GoldenRunCases() {}

    private static final int REGION = 369;
    private static final int LO = -24, HI = 33, Y_LO = 50, Y_HI = 100, FLOOR = 63;
    private static final Pattern SELECTION = Pattern.compile("pos1 (-?\\d+),(-?\\d+),(-?\\d+) pos2 (-?\\d+),(-?\\d+),(-?\\d+)");
    private static final Pattern LAST_ACTION = Pattern.compile("Last action: (/bp [^.(]+)");
    private static final Pattern RESULT = Pattern.compile("(\\d+)/(\\d+) succeeded");

    private record GoldenCase(String id, String category, String context, List<String> commands, boolean textAccepted) {}

    private record Outcome(GoldenCase c, String verdict, String note) {}

    private static final List<String> problems = new ArrayList<>();
    private static final List<Outcome> outcomes = new ArrayList<>();
    private static volatile String note;

    /** The golden cases (from the ai mod's resource) joined with the saved replies; empty without a replies file. */
    private static List<GoldenCase> load() throws Exception {
        String file = System.getProperty("buildpali.golden.replies");
        if (file == null || file.isBlank()) return List.of();
        Map<String, JsonObject> replies = new LinkedHashMap<>();
        for (String line : Files.readAllLines(Path.of(file), StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            JsonObject o = JsonParser.parseString(line).getAsJsonObject();
            replies.put(o.get("id").getAsString(), o);
        }
        JsonObject set;
        try (InputStream in = GoldenRunCases.class.getResourceAsStream("/ai/golden/intent-commands.json")) {
            if (in == null) throw new IllegalStateException("the golden set resource is not on the classpath (run all mods)");
            set = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        String defaultContext = set.get("defaultContext").getAsString();
        List<GoldenCase> out = new ArrayList<>();
        for (JsonElement e : set.getAsJsonArray("cases")) {
            JsonObject c = e.getAsJsonObject();
            JsonObject r = replies.get(c.get("id").getAsString());
            if (r == null) continue;
            List<String> cmds = new ArrayList<>();
            for (JsonElement x : r.getAsJsonArray("commands")) cmds.add(x.getAsString());
            out.add(new GoldenCase(c.get("id").getAsString(), c.get("category").getAsString(),
                c.has("context") ? c.get("context").getAsString() : defaultContext, cmds,
                r.has("accepted") && r.get("accepted").getAsBoolean()));
        }
        return out;
    }

    private static ServerPlayerEntity player(MinecraftServer server) {
        return server.getPlayerManager().getPlayer(MC.player.getUuid());
    }

    private static void run(MinecraftServer server, String command) {
        String c = command.startsWith("/") ? command.substring(1) : command;
        server.getCommandManager().executeWithPrefix(player(server).getCommandSource(), c);
    }

    /** Stone below y 64, air above, across the origin area; only cells that differ are written. */
    private static void resetArea(ServerWorld w) {
        BlockState stone = Blocks.STONE.getDefaultState(), air = Blocks.AIR.getDefaultState();
        int flags = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS;
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int x = LO; x <= HI; x++) {
            for (int z = LO; z <= HI; z++) {
                for (int y = Y_LO; y <= Y_HI; y++) {
                    BlockState want = y <= FLOOR ? stone : air;
                    p.set(x, y, z);
                    if (w.getBlockState(p) != want) w.setBlockState(p, want, flags);
                }
            }
        }
    }

    /** A 10x7x10 house of planks (glass windows, a door gap) with its corner at {@code o}. */
    private static void buildHouse(ServerWorld w, BlockPos o) {
        for (BlockPos p : BlockPos.iterate(o, o.add(9, 6, 9))) {
            int x = p.getX() - o.getX(), y = p.getY() - o.getY(), z = p.getZ() - o.getZ();
            boolean shell = x == 0 || x == 9 || z == 0 || z == 9 || y == 0 || y == 6;
            BlockState s = !shell ? Blocks.AIR.getDefaultState()
                : y == 6 ? Blocks.SPRUCE_PLANKS.getDefaultState()
                : (y == 3 && (x == 4 || z == 4)) ? Blocks.GLASS.getDefaultState()
                : (z == 0 && x == 4 && (y == 1 || y == 2)) ? Blocks.AIR.getDefaultState()
                : Blocks.OAK_PLANKS.getDefaultState();
            w.setBlockState(p, s, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
        }
    }

    /** The world, player, selection, clipboard and history the case's context describes. Server thread. */
    private static void setUp(MinecraftServer server, GoldenCase c) {
        ServerWorld w = server.getOverworld();
        ServerPlayerEntity sp = player(server);
        sp.teleport(w, 0.5, 64, 0.5, 180f, 0f);
        resetArea(w);
        run(server, "/bp history clear");
        run(server, "/bp clip clear");
        String ctx = c.context();
        if (ctx.contains("Clipboard: a 10x7x10 house")) {
            BlockPos o = new BlockPos(-22, 64, 12);
            buildHouse(w, o);
            sp.teleport(w, o.getX() + 0.5, 64, o.getZ() + 0.5, 180f, 0f);   // the copy keeps the offset to the player
            run(server, "/bp selection pos1 " + o.getX() + " " + o.getY() + " " + o.getZ());
            run(server, "/bp selection pos2 " + (o.getX() + 9) + " " + (o.getY() + 6) + " " + (o.getZ() + 9));
            run(server, "/bp clip copy");
            sp.teleport(w, 0.5, 64, 0.5, 180f, 0f);
        }
        Matcher m = SELECTION.matcher(ctx);
        boolean selection = m.find();
        if (selection) {
            run(server, "/bp selection pos1 " + m.group(1) + " " + m.group(2) + " " + m.group(3));
            run(server, "/bp selection pos2 " + m.group(4) + " " + m.group(5) + " " + m.group(6));
        } else {
            run(server, "/bp selection clear");
        }
        // the last actions the context names, so an undo or a "do that again" has something to act on
        Matcher last = LAST_ACTION.matcher(ctx);
        List<String> before = new ArrayList<>();
        if (last.find()) {
            String a = last.group(1).trim();
            if (a.startsWith("/bp history undo")) {
                before.add("/bp edit set stone");
                before.add(a);
            } else {
                before.add(a);
            }
        } else if (ctx.contains("Last actions: three /bp edit commands")) {
            before.add("/bp edit set stone");
            before.add("/bp edit set cobblestone");
            before.add("/bp edit set stone_bricks");
        }
        if (!before.isEmpty()) {
            if (!selection) {   // an earlier set worked on a selection; 10x7x10 is the context's 700 blocks
                run(server, "/bp selection pos1 0 64 0");
                run(server, "/bp selection pos2 9 70 9");
            }
            for (String a : before) run(server, a);
            if (!selection) run(server, "/bp selection clear");
        }
    }

    private static int activeJobs() {
        return onServer(server -> {
            try {
                Object q = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod")
                    .getMethod("getOrCreatePlayerWorkQueue", String.class).invoke(null, MC.player.getUuidAsString());
                return (Integer) q.getClass().getMethod("getActiveCount").invoke(q);
            } catch (ReflectiveOperationException e) {
                return 0;
            }
        }, 0);
    }

    private static Object session(MinecraftServer server) throws ReflectiveOperationException {
        Object rt = Class.forName("dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod").getMethod("getRuntime").invoke(null);
        return rt.getClass().getMethod("getSession", String.class).invoke(rt, MC.player.getUuidAsString());
    }

    /** Runs the reply through the AI runner as the AI would. */
    private static void runAsAi(List<String> cmds) {
        MC.getServer().submitAndJoin(() -> {
            try {
                ServerPlayerEntity sp = player(MC.getServer());
                Object rt = Class.forName("dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod").getMethod("getRuntime").invoke(null);
                Object s = session(MC.getServer());
                s.getClass().getMethod("noteForNextTurn", String.class).invoke(s, (Object) null);
                Class<?> runner = Class.forName("dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiCommandRunner");
                runner.getMethod("executeCommandsSequentially", net.minecraft.server.command.ServerCommandSource.class,
                        List.class, String.class, rt.getClass(), boolean.class)
                    .invoke(null, sp.getCommandSource(), cmds, sp.getUuidAsString(), rt, true);
            } catch (ReflectiveOperationException e) {
                problems.add("! " + e);
            }
        });
    }

    private static String readNote() {
        return onServer(server -> {
            try {
                Object s = session(server);
                return (String) s.getClass().getMethod("pendingNote").invoke(s);
            } catch (ReflectiveOperationException e) {
                return "! " + e;
            }
        }, "! query failed");
    }

    /** ran: every command succeeded; failed: one did not (or the run never reported); none: the reply had no command. */
    static String verdict(List<String> commands, String note) {
        if (commands.isEmpty()) return "none";
        if (note == null) return "failed";
        if (note.startsWith("[Results of your last commands: all ")) return "ran";
        Matcher m = RESULT.matcher(note);
        return m.find() && m.group(1).equals(m.group(2)) ? "ran" : "failed";
    }

    private static void writeReport() {
        Map<String, int[]> byCategory = new TreeMap<>();
        int ran = 0, textAccepted = 0, both = 0, ranNotAccepted = 0, acceptedNotRan = 0, none = 0;
        StringBuilder rows = new StringBuilder();
        for (Outcome o : outcomes) {
            boolean r = o.verdict().equals("ran");
            int[] cat = byCategory.computeIfAbsent(o.c().category(), k -> new int[3]);
            cat[2]++;
            if (r) { ran++; cat[0]++; }
            if (o.c().textAccepted()) { textAccepted++; cat[1]++; }
            if (r && o.c().textAccepted()) both++;
            if (r && !o.c().textAccepted()) ranNotAccepted++;
            if (!r && o.c().textAccepted()) acceptedNotRan++;
            if (o.verdict().equals("none")) none++;
            rows.append(String.format("%-14s %-6s text=%-5s %s | %s%n", o.c().id(), o.verdict(), o.c().textAccepted(),
                String.join(" ; ", o.c().commands()), o.note() == null ? "" : o.note().replace('\n', ' ')));
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Golden set, scored by running the replies (roadmap 1, step 5)\n");
        sb.append("replies: ").append(System.getProperty("buildpali.golden.replies")).append('\n');
        sb.append(String.format("ran (every command succeeded) %d/%d, text accepted %d, both %d, ran but text not accepted %d,"
            + " text accepted but did not run %d, no command %d%n", ran, outcomes.size(), textAccepted, both, ranNotAccepted,
            acceptedNotRan, none));
        byCategory.forEach((k, v) -> sb.append(String.format("  %-11s ran %d, text %d, of %d%n", k, v[0], v[1], v[2])));
        sb.append('\n').append(rows);
        try (Writer w = Files.newBufferedWriter(MC.runDirectory.toPath().resolve("golden-run-report.txt"), StandardCharsets.UTF_8)) {
            w.write(sb.toString());
        } catch (Exception e) {
            problems.add("report not written: " + e);
        }
        MouseCases.seen.append(String.format(" ran %d/%d (text %d)", ran, outcomes.size(), textAccepted));
    }

    public static void add(List<Case> CASES) {
        CASES.add(new Case("ai.golden_runs", REGION,
            () -> { },
            () -> {
                begin();
                problems.clear();
                outcomes.clear();
                List<GoldenCase> cases;
                try {
                    cases = load();
                } catch (Exception e) {
                    problems.add("could not load: " + e);
                    cases = List.of();
                }
                if (cases.isEmpty()) {
                    step(1, () -> MouseCases.seen.append(" no replies"));
                    return;
                }
                // each case waits a few seconds at most: let the whole run past the usual gate
                EditorInteractionTestHarness.act2GateTimeout = 20 * 20 * cases.size() + 2000;
                for (GoldenCase c : cases) {
                    step(2, () -> MC.getServer().submitAndJoin(() -> setUp(MC.getServer(), c)));
                    stepUntil(5, 120, () -> activeJobs() == 0);
                    step(2, () -> {
                        note = null;
                        if (!c.commands().isEmpty()) runAsAi(c.commands());
                    });
                    stepUntil(5, 240, () -> c.commands().isEmpty() || (note = readNote()) != null);
                    step(1, () -> outcomes.add(new Outcome(c, verdict(c.commands(), note), note)));
                    stepUntil(5, 240, () -> activeJobs() == 0);
                }
                step(1, () -> {
                    MC.getServer().submitAndJoin(() -> resetArea(MC.getServer().getOverworld()));
                    writeReport();
                    MouseCases.seen.append(" done");
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                String steps = MouseCases.seen.toString();
                if (steps.contains("threw")) problems.add("a step threw:" + steps);
                if (steps.contains(" no replies") && problems.isEmpty()) {
                    return "SOFT no replies file (-PgoldenReplies=<goldenBaseline jsonl>) ||" + steps;
                }
                if (!steps.contains(" done")) problems.add("the run did not finish");
                return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + steps;
            }, 0));
    }
}
