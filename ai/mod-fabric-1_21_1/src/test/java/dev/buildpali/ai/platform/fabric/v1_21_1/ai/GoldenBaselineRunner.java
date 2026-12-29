package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.ai.logic.golden.GoldenCase;
import dev.buildpali.ai.logic.golden.GoldenScorer;
import dev.buildpali.ai.logic.golden.GoldenSet;

import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Measures a local model's first-try success on the golden set with the production prompt and today's command tree
 * (golden-set baseline); a tool run by {@code ./gradlew :ai:mod-fabric-1_21_1:goldenBaseline}, not a test.
 *
 * <p>The command reference comes from {@code docs/spec/command-tree.txt}: its paths are rebuilt into a brigadier tree
 * and read by {@link BpCommandReference}, so the prompt holds exactly the lines a server would give. Each case is one
 * fresh chat (no history) through {@link AiService}; the reply's commands are scored by {@link GoldenScorer}. Commands
 * are not executed. Arguments: {@code model=}, {@code url=}, {@code limit=}, {@code out=}, {@code categories=} (a comma list of bp categories for the prompt), {@code tree=} (another command tree dump, to compare an older command set), and {@code rescore=<jsonl>}, which scores the replies saved by an earlier run again (after an accept form is corrected) without calling the model.</p>
 *
 * <p>Parts: argument parsing; tree rebuild from the dump; the case loop and per-case JSON lines; the summary.</p>
 */
public final class GoldenBaselineRunner {

    private GoldenBaselineRunner() {}

    public static void main(String[] argv) throws Exception {
        String model = arg(argv, "model", "qwen3.5:9b");
        String url = arg(argv, "url", "http://localhost:11434/api/chat");
        int limit = Integer.parseInt(arg(argv, "limit", "0"));
        String rescore = arg(argv, "rescore", "");
        boolean grammar = Boolean.parseBoolean(arg(argv, "grammar", "false"));
        String thinkArg = arg(argv, "think", "");
        File tree = findUp("docs/spec/command-tree.txt");
        String treeArg = arg(argv, "tree", "");
        File out = new File(arg(argv, "out", new File(tree.getParentFile().getParentFile().getParentFile(),
                "build/golden/" + model.replaceAll("[^A-Za-z0-9.]+", "_") + "-" + LocalDate.now() + ".jsonl").getPath()));

        List<String> treeLines = Files.readAllLines((treeArg.isEmpty() ? tree : new File(treeArg)).toPath(), StandardCharsets.UTF_8);
        String categories = arg(argv, "categories", "");
        if (categories.isEmpty()) BpCommandReference.learnFrom(dispatcherFrom(treeLines));
        else BpCommandReference.learnFrom(dispatcherFrom(treeLines), new java.util.HashSet<>(Arrays.asList(categories.split(","))));
        // the reply filter knows the bp subcommands in game (learned at server start); empty, it lets prose through
        BpCommandSet.learnFrom(dispatcherFrom(treeLines));
        List<String> reference = BpCommandReference.lines();
        GoldenScorer scorer = new GoldenScorer(GoldenScorer.pathsFromReference(reference));
        GoldenSet set = GoldenSet.loadDefault();

        AiConfig config = new AiConfig();  // production defaults; only the local endpoint and model are set
        config.setUseLocalLlm(true);
        config.setLocalLlmUrl(url);
        config.setLocalLlmModel(model);
        config.setUseConstrainedGrammar(grammar);
        if (!thinkArg.isEmpty()) config.setLocalLlmThink(Boolean.parseBoolean(thinkArg));
        AiService service = new AiService();
        Map<String, JsonObject> previous = new java.util.HashMap<>();
        if (!rescore.isEmpty()) {
            for (String l : Files.readAllLines(new File(rescore).toPath(), StandardCharsets.UTF_8)) {
                if (l.trim().isEmpty()) continue;
                JsonObject o = com.google.gson.JsonParser.parseString(l).getAsJsonObject();
                previous.put(o.get("id").getAsString(), o);
            }
        }

        System.out.println("golden set v" + set.version() + ", " + set.cases().size() + " cases; reference "
                + reference.size() + " lines; model " + model + "; grammar " + grammar
                + "; think " + (thinkArg.isEmpty() ? "default" : thinkArg)
                + "; temperature " + config.getTemperature()
                + ", max tokens " + config.getMaxTokens());
        out.getParentFile().mkdirs();
        List<GoldenScorer.CaseResult> results = new ArrayList<>();
        // the same reply scored on only the lines the model wrote as commands (starting with "/"), because the
        // production extractor also turns prose lines into commands
        List<GoldenScorer.CaseResult> ownResults = new ArrayList<>();
        int proseRun = 0;
        Gson gson = new Gson();
        long started = System.currentTimeMillis();
        try (Writer w = Files.newBufferedWriter(out.toPath(), StandardCharsets.UTF_8)) {
            for (GoldenCase c : set.cases()) {
                if (limit > 0 && results.size() >= limit) break;
                long t0 = System.currentTimeMillis();
                List<String> commands;
                String raw;
                String error = null;
                JsonObject before = previous.get(c.id());
                try {
                    if (before != null) {  // rescore: the saved reply, not a new model call, read as the game reads it
                        raw = before.get("raw").getAsString();
                        commands = AiService.extractCommands(raw);
                    } else if (!previous.isEmpty()) {
                        continue;  // a case the saved run does not have
                    } else {
                        AiResponse r = service.chat(config, Collections.<AiSessionMessage>emptyList(), c.intent(), c.context(), null);
                        commands = r.commands();
                        raw = r.rawMessage();
                    }
                } catch (Exception e) {
                    commands = Collections.emptyList();
                    raw = "";
                    error = e.getClass().getSimpleName() + ": " + e.getMessage();
                }
                GoldenScorer.CaseResult res = scorer.score(c, commands);
                results.add(res);
                List<String> slash = slashLines(raw);
                GoldenScorer.CaseResult own = scorer.score(c, slash);
                ownResults.add(own);
                proseRun += Math.max(0, commands.size() - slash.size());
                JsonObject line = new JsonObject();
                line.addProperty("id", c.id());
                line.addProperty("category", c.category());
                line.addProperty("accepted", res.accepted());
                line.addProperty("ms", System.currentTimeMillis() - t0);
                JsonArray cmds = new JsonArray();
                for (String cmd : commands) cmds.add(cmd);
                line.add("commands", cmds);
                JsonArray inv = new JsonArray();
                for (String cmd : res.invalid()) inv.add(cmd);
                line.add("invalid", inv);
                line.addProperty("ownAccepted", own.accepted());
                JsonArray ownInv = new JsonArray();
                for (String cmd : own.invalid()) ownInv.add(cmd);
                line.add("ownInvalid", ownInv);
                if (error != null) line.addProperty("error", error);
                line.addProperty("raw", raw);
                w.write(gson.toJson(line));
                w.write('\n');
                w.flush();
                System.out.println((res.accepted() ? "PASS " : "FAIL ") + c.id() + "  "
                        + (commands.isEmpty() ? (error != null ? error : "(no command)") : commands.get(0)));
            }
        }
        GoldenScorer.Summary s = GoldenScorer.summarize(results);
        GoldenScorer.Summary o = GoldenScorer.summarize(ownResults);
        System.out.printf("first-try accepted %d/%d (%.1f%%), no command %d, run lines not written as commands %d, %.0f s%n",
                s.accepted(), s.total(), 100 * s.rate(), s.noCommand(), proseRun,
                (System.currentTimeMillis() - started) / 1000.0);
        System.out.printf("model's own / lines: accepted %d/%d, no / line %d, cases with an invented /bp path %d%n",
                o.accepted(), o.total(), o.noCommand(), o.withInvalid());
        for (Map.Entry<String, int[]> e : s.byCategory().entrySet()) {
            System.out.println("  " + e.getKey() + " " + e.getValue()[0] + "/" + e.getValue()[1]);
        }
        System.out.println("details: " + out.getPath());
    }

    /** The reply lines the model wrote as commands: starting with {@code /} after list markers and backticks. */
    static List<String> slashLines(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null) return out;
        List<String> structured = dev.buildpali.core.logic.command.form.CommandGrammar.parseStructuredCommands(raw);
        if (structured != null) {
            for (String s : structured) out.add(s.startsWith("/") ? s : "/" + s);
            return out;
        }
        for (String l : raw.split("\\R")) {
            String t = l.trim();
            while (t.startsWith("-") || t.startsWith("*") || t.startsWith("`")) t = t.substring(1).trim();
            while (t.endsWith("`")) t = t.substring(0, t.length() - 1).trim();
            if (!t.startsWith("/")) continue;
            String word = t.substring(1).split("\\s+")[0].toLowerCase(java.util.Locale.ROOT);
            // the runner prefixes "bp" to a command that is not bp or vanilla, so "/selection clear" runs as /bp
            boolean asIs = word.equals("bp") || word.equals("setblock") || word.equals("fill") || word.equals("clone");
            out.add(asIs ? t : "/bp " + t.substring(1));
        }
        return out;
    }

    /** Rebuilds a {@code bp} tree from dump lines; every listed path runs, redirects are skipped (they are aliases). */
    static CommandDispatcher<Object> dispatcherFrom(List<String> lines) {
        CommandDispatcher<Object> d = new CommandDispatcher<>();
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || line.contains("redirect")) continue;
            String[] tokens = line.split("\\s+");
            CommandNode<Object> node = null;
            for (int i = tokens.length - 1; i >= 0; i--) {
                ArgumentBuilder<Object, ?> b = tokens[i].startsWith("<")
                        ? RequiredArgumentBuilder.argument(tokens[i].substring(1, tokens[i].length() - 1), StringArgumentType.word())
                        : LiteralArgumentBuilder.literal(tokens[i]);
                if (node == null) b.executes(ctx -> 1);
                else b.then(node);
                node = b.build();
            }
            d.getRoot().addChild(node);  // merges with what is there, keeping the run flag
        }
        return d;
    }

    private static String arg(String[] argv, String key, String def) {
        for (String a : argv) {
            if (a.startsWith(key + "=")) return a.substring(key.length() + 1);
        }
        return def;
    }

    private static File findUp(String relative) throws IOException {
        File dir = new File("").getAbsoluteFile();
        while (dir != null) {
            File f = new File(dir, relative);
            if (f.isFile()) return f;
            dir = dir.getParentFile();
        }
        throw new IOException(relative + " not found above " + new File("").getAbsolutePath());
    }
}
