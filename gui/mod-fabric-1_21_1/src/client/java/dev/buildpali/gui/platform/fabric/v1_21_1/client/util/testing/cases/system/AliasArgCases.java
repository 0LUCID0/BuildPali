package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandOutput;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AliasListStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Alias arguments, run as the player types them: the same alias the same both ways (/bp name and /name), defaults,
 * name=value, the errors naming the missing or wrong argument with the usage line, {@code $pos}, and the
 * suggestions for the argument under the cursor.
 */
public final class AliasArgCases {

    private AliasArgCases() {}

    public static final StringBuilder seen = new StringBuilder();
    public static final List<String> problems = new ArrayList<>();

    /** One command as the player, on the server thread; its chat lines. */
    public static List<String> run(String command) {
        MinecraftServer server = MC.getServer();
        List<String> got = new ArrayList<>();
        server.submitAndJoin(() -> {
            ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
            var out = new CommandOutput() {
                @Override public void sendMessage(Text message) { got.add(message.getString()); }
                @Override public boolean shouldReceiveFeedback() { return true; }
                @Override public boolean shouldTrackOutput() { return true; }
                @Override public boolean shouldBroadcastConsoleToOps() { return false; }
            };
            server.getCommandManager().executeWithPrefix(sp.getCommandSource().withOutput(out), command);
        });
        org.slf4j.LoggerFactory.getLogger("buildpali-editor-test").info("[EditorTest] {} -> {}", command, got);
        return got;
    }

    /** The suggestions the game offers for {@code input} (no leading slash) at its end. */
    public static List<String> suggest(String input) {
        MinecraftServer server = MC.getServer();
        List<String> got = new ArrayList<>();
        server.submitAndJoin(() -> {
            ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
            var d = server.getCommandManager().getDispatcher();
            try {
                for (var s : d.getCompletionSuggestions(d.parse(input, sp.getCommandSource())).get().getList()) got.add(s.getText());
            } catch (Exception e) {
                got.add("! " + e);
            }
        });
        return got;
    }

    /** The player's pos1 as "x y z" (core's selection, by reflection: not on this module's compile path). */
    public static String pos1() {
        MinecraftServer server = MC.getServer();
        String[] out = {null};
        server.submitAndJoin(() -> {
            try {
                Object sel = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod")
                    .getMethod("getPlayerSelection", String.class).invoke(null, MC.player.getUuidAsString());
                Object p = sel.getClass().getMethod("getPos1").invoke(sel);
                if (p != null) {
                    out[0] = p.getClass().getMethod("getX").invoke(p) + " " + p.getClass().getMethod("getY").invoke(p) + " "
                        + p.getClass().getMethod("getZ").invoke(p);
                }
            } catch (ReflectiveOperationException e) {
                out[0] = "! " + e;
            }
        });
        return out[0];
    }

    /** An alias name the last root mount found another mod's (core's RootAliasCommands.notMounted, by reflection). */
    @SuppressWarnings("unchecked")
    public static String takenName() {
        try {
            var m = (Map<String, ?>) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.RootAliasCommands")
                .getField("notMounted").get(null);
            for (var e : m.entrySet()) if (String.valueOf(e.getValue()).equals("TAKEN")) return e.getKey();
        } catch (ReflectiveOperationException ignored) { }
        return null;
    }

    public static void expectPos(String label, String command, String want) {
        List<String> chat = run(command);
        String got = pos1();
        seen.append(' ').append(label).append('=').append(got);
        if (!want.equals(got)) problems.add(label + ": " + command + " set pos1 to " + got + ", not " + want + " " + chat);
    }

    /** {@code command} refused: pos1 untouched, and the chat names each of {@code mentions}. */
    public static void expectRefused(String label, String command, String... mentions) {
        String before = pos1();
        List<String> chat = run(command);
        String all = String.join(" | ", chat);
        seen.append(' ').append(label).append("=[").append(all).append(']');
        if (!Objects.equals(before, pos1())) problems.add(label + ": " + command + " still ran (pos1 " + pos1() + ")");
        for (String m : mentions) if (!all.contains(m)) problems.add(label + ": the message lacks '" + m + "': " + all);
    }

    public static void expectSuggest(String label, String input, List<String> want, List<String> not) {
        List<String> got = suggest(input);
        seen.append(' ').append(label).append('=').append(got.size() > 12 ? got.subList(0, 12) + "..." : got);
        for (String w : want) if (!got.contains(w)) problems.add(label + ": '" + input + "' does not suggest " + w + " " + got);
        for (String n : not) if (got.contains(n)) problems.add(label + ": '" + input + "' suggests " + n);
    }

    public static void add(List<Case> CASES) {
        CASES.add(new Case("commands.alias_args_one_way", 245,
            () -> { },
            () -> {
                begin();
                step(2, () -> {
                    seen.setLength(0);
                    problems.clear();
                    for (String n : new String[]{"bpt_n", "bpt_s", "bpt_h", "bpt_p", "bpt_bad"}) run("/bp custom alias delete " + n);
                    for (String add : new String[]{"bpt_n bp selection pos1", "bpt_s 'bp selection pos1 $x $y $z' x=integer y=integer z=integer(default=5)",
                            "bpt_h bp selection pos1 $pos", "bpt_p 'bp edit set $b' b=pattern"}) {
                        seen.append(" add ").append(add, 0, 5).append('=').append(run("/bp custom alias add " + add));
                    }
                });
                step(4, () -> {
                    // no placeholders: the words go after it, both ways (/bp dropped them)
                    expectPos("bp_words", "/bp bpt_n 10 64 -3", "10 64 -3");
                    expectPos("root_words", "/bpt_n 11 65 -4", "11 65 -4");
                    // defaults, by name, the same both ways
                    expectPos("bp_default", "/bp bpt_s 1 2", "1 2 5");
                    expectPos("root_default", "/bpt_s 1 2", "1 2 5");
                    expectPos("by_name", "/bpt_s z=9 3 4", "3 4 9");
                    // refused, naming the argument and the usage
                    String usage = "/bp bpt_s <x:integer> <y:integer> [z:integer=5]";
                    expectRefused("missing", "/bp bpt_s 1", "<y:integer>", usage);
                    expectRefused("missing_root", "/bpt_s 1", "<y:integer>", "/bpt_s <x:integer> <y:integer> [z:integer=5]");
                    expectRefused("type", "/bp bpt_s a 2", "x", "integer", usage);
                    expectRefused("extra", "/bp bpt_s 1 2 3 4", "4", usage);
                    // the player's situation
                    var b = MC.player.getBlockPos();
                    expectPos("at_pos", "/bp bpt_h", b.getX() + " " + b.getY() + " " + b.getZ());
                    // suggestions for the place under the cursor
                    expectSuggest("sug_default", "bp bpt_s 1 2 ", List.of("5", "z="), List.of("x=", "y="));
                    expectSuggest("sug_names", "bp bpt_s ", List.of("x=", "y=", "z="), List.of());
                    expectSuggest("sug_pattern", "bp bpt_p gla", List.of("glass", "glass_pane"), List.of("stone"));
                    expectSuggest("sug_root", "bpt_s 1 2 ", List.of("5"), List.of());
                    // a pattern that is no block
                    expectRefused("bad_pattern", "/bp bpt_p notablock_xyz", "pattern");
                    // a type that is none is refused when the alias is made
                    List<String> bad = run("/bp custom alias add bpt_bad 'bp edit set $b' b=myBlocks");
                    seen.append(" bad_type=").append(bad);
                    if (!String.join(" ", bad).toLowerCase(Locale.ROOT).contains("myblocks")) problems.add("bad_type: not refused: " + bad);
                    if (!run("/bp bpt_bad stone").toString().contains("bpt_bad")) problems.add("bad_type: the alias was made");
                    // the place in braces is answered with the $ one
                    List<String> braces = run("/bp custom alias add bpt_bad bp edit set {b:pattern}");
                    seen.append(" braces=").append(braces);
                    if (!String.join(" ", braces).contains("$b")) problems.add("braces: not answered with $b: " + braces);
                });
                step(2, () -> {
                    for (String n : new String[]{"bpt_n", "bpt_s", "bpt_h", "bpt_p", "bpt_bad"}) run("/bp custom alias delete " + n);
                });
            },
            () -> { },
            MouseCases::run,
            () -> (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen, 0));

        // an alias that runs an alias, one that would run itself, explain, places that look alike, a list, completion of
        // every place the next word may take, and directions read from the player's facing
        CASES.add(new Case("commands.alias_explain_nested", 388,
            () -> { },
            () -> {
                begin();
                String[] names = {"bpt_in", "bpt_out", "bpt_a", "bpt_b", "bpt_mix", "bpt_go", "bpt_back"};
                step(2, () -> {
                    seen.setLength(0);
                    problems.clear();
                    for (String n : names) run("/bp custom alias delete " + n);
                    String alike = String.join(" ", run("/bp custom alias add bpt_in 'bp selection pos1 $x $y $z' x=integer y=integer z=integer(default=5)"));
                    if (!alike.contains("$x $y $z") || !alike.contains("x=… y=… z=…")) problems.add("alike places not named: " + alike);
                    run("/bp custom alias add bpt_out bpt_in $x 70");
                    run("/bp custom alias add bpt_a bp bpt_b $...");
                    String loop = String.join(" ", run("/bp custom alias add bpt_b /bp bpt_a 1"));
                    if (!loop.contains("bpt_b → bpt_a → bpt_b")) problems.add("loop not refused: " + loop);
                    run("/bp custom alias add bpt_mix 'bp edit set $b' b=list(pattern)");
                    run("/bp custom alias add bpt_go 'bp selection shift $n $...' n=integer(default=1)");
                    run("/bp custom alias add bpt_back 'bp selection shift $n $d.opposite' n=integer d=direction");
                });
                step(4, () -> {
                    expectPos("nested", "/bp bpt_out 12", "12 70 5");
                    expectPos("nested_root", "/bpt_out 13", "13 70 5");
                    expectRefused("explain", "/bp custom alias explain bpt_out 40", "bpt_out 40", "/bp bpt_in 40 70", "/bp selection pos1 40 70 5",
                        "[z:integer=5]");
                    expectRefused("explain_wrong", "/bp custom alias explain bpt_in 1 up", "<y:integer>");
                    expectRefused("explain_list", "/bp custom alias explain bpt_mix stone dirt", "/bp edit set stone,dirt");
                    expectSuggest("sug_skip", "bp bpt_go ", List.of("1", "n=", "left", "up"), List.of("stone"));
                    expectSuggest("sug_rest", "bp bpt_go 3 l", List.of("left"), List.of("1", "right"));
                    expectSuggest("sug_nested", "bp bpt_out 1", List.of(), List.of("stone"));
                    expectSuggest("sug_list", "bp bpt_mix stone gla", List.of("glass"), List.of("stone"));
                    expectSuggest("sug_explain", "bp custom alias explain bpt_mix gla", List.of("glass"), List.of("stone"));
                    // the player's left, however the case's player is turned
                    var left = net.minecraft.util.math.Direction.fromRotation(MC.player.getYaw()).rotateYCounterclockwise();
                    run("/bp selection pos2 0 70 0");
                    run("/bp selection pos1 0 70 0");
                    expectPos("left", "/bp selection shift 3 left", 3 * left.getOffsetX() + " 70 " + 3 * left.getOffsetZ());
                    expectPos("opposite", "/bp bpt_back 3 left", "0 70 0");
                    expectPos("forward_alias", "/bp bpt_go 2 back", -2 * MC.player.getHorizontalFacing().getOffsetX() + " 70 "
                        + -2 * MC.player.getHorizontalFacing().getOffsetZ());
                    String usage = String.join(" ", run("/bp custom alias explain"));
                    if (!usage.contains("custom alias explain")) problems.add("explain alone shows no page: " + usage);
                });
                step(2, () -> {
                    for (String n : names) run("/bp custom alias delete " + n);
                });
            },
            () -> { },
            MouseCases::run,
            () -> (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen, 0));

        // /bp custom alias info (usage, root status, context values, the macro hint), listroot's names that are not roots,
        // export to a file and the clipboard line, import from either, and the editor's palette list
        CASES.add(new Case("commands.alias_info_transfer_palette", 246,
            () -> { },
            () -> {
                begin();
                step(2, () -> {
                    seen.setLength(0);
                    problems.clear();
                    for (String n : new String[]{"bpt_t", "bpt_u", "bpt_v"}) run("/bp custom alias delete " + n);
                    run("/bp custom alias add bpt_t 'bp generate sphere $b $r $hand' b=pattern r=integer(default=4)");
                });
                step(10, () -> {
                    String info = String.join(" | ", run("/bp custom alias info bpt_t"));
                    seen.append(" info=[").append(info).append(']');
                    for (String want : new String[]{"/bp bpt_t <b:pattern> [r:integer=4]", "$hand", "/bp custom macro", "/bpt_t <b:pattern>"}) {
                        if (!info.contains(want)) problems.add("info lacks " + want);
                    }
                    // a name another mod has: info and listroot say to run it as /bp <name>
                    String taken = takenName();
                    boolean hasWorldEdit = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("worldedit");
                    if (taken == null) {
                        if (hasWorldEdit) {
                            seen.append(" taken=null");
                            problems.add("no alias name was taken by another mod (WorldEdit is in the dev run)");
                        } else {
                            seen.append(" taken=none(no-worldedit)");
                        }
                    } else {
                        seen.append(" taken=").append(taken);
                        String ti = String.join(" | ", run("/bp custom alias info " + taken));
                        if (!ti.contains("/bp " + taken)) problems.add("info of " + taken + " does not say /bp " + taken + ": " + ti);
                        String lr = String.join(" | ", run("/bp custom alias root list"));
                        if (!lr.contains(taken)) problems.add("root list does not name " + taken);
                    }
                    // the palette list came to the editor with the usage
                    var a = AliasListStore.get();
                    boolean listed = false;
                    for (var x : a) if (x.name().equals("bpt_t") && x.usage().equals("/bp bpt_t <b:pattern> [r:integer=4]")) listed = true;
                    seen.append(" palette=").append(a.size());
                    if (!listed) problems.add("the editor's alias list lacks bpt_t with its usage (" + a.size() + " rows)");
                });
                step(2, () -> {
                    // export, then import it back from the file; import a line; a bad type is skipped
                    long before = System.currentTimeMillis() / 1000;
                    String ex = String.join(" | ", run("/bp custom alias export bpt_t"));
                    seen.append(" export=[").append(ex).append(']');
                    Path dir = MC.runDirectory.toPath().resolve("config/buildpali/alias_exports");
                    Path file = null;
                    try (var files = Files.list(dir)) {
                        file = files.filter(f -> f.getFileName().toString().startsWith("aliases-"))
                            .max(Comparator.comparingLong(f -> f.toFile().lastModified())).orElse(null);
                    } catch (Exception e) {
                        problems.add("no export folder: " + e);
                    }
                    String json = "";
                    try { json = file == null ? "" : Files.readString(file); } catch (Exception ignored) { }
                    if (!json.contains("bpt_t") || !json.contains("r=integer(default=4)")) problems.add("the export file lacks the alias: " + json);
                    run("/bp custom alias delete bpt_t");
                    String im = String.join(" | ", run("/bp custom alias import " + (file == null ? "nofile" : file.getFileName())));
                    seen.append(" import_file=[").append(im).append(']');
                    if (!String.join(" ", run("/bp custom alias info bpt_t")).contains("r=integer(default=4)")) problems.add("not back from the file: " + im);
                    String line = "{\"buildpali_aliases\":1,\"aliases\":{\"bpt_u\":\"bp selection pos1\",\"bpt_v\":\"'bp edit set $b' b=nosuchtype\"}}";
                    String il = String.join(" | ", run("/bp custom alias import " + line));
                    seen.append(" import_line=[").append(il).append(']');
                    expectPos("imported_runs", "/bp bpt_u 7 70 -7", "7 70 -7");
                    if (!il.contains("bpt_v")) problems.add("the bad type was not reported skipped: " + il);
                    if (String.join(" ", run("/bp custom alias info bpt_v")).contains("nosuchtype")) problems.add("the bad type was imported");
                });
                step(2, () -> {
                    for (String n : new String[]{"bpt_t", "bpt_u", "bpt_v"}) run("/bp custom alias delete " + n);
                });
            },
            () -> { },
            MouseCases::run,
            () -> (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen, 0));

        // the built-in we_compat pack: //set in WorldEdit's spelling runs the /bp command and shows it, the pack's root
        // commands go when it is switched off and come back; beside WorldEdit the pack starts off and says why
        CASES.add(new Case("commands.we_compat_built_in", 389,
            () -> { },
            () -> {
                begin();
                BlockPos a1 = regionMin(389).add(1, 1, 1), a2 = regionMin(389).add(4, 4, 4);
                BlockPos[] box = {a1, a2};
                boolean beside = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("worldedit");
                Path state = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("buildpali/presets/preset_state.json");
                boolean chosenBefore = Files.exists(state);
                step(2, () -> {
                    seen.setLength(0);
                    problems.clear();
                    String list = String.join("|", run("/bp custom preset list"));
                    seen.append(" list=").append(list);
                    if (!list.contains("we_compat")) problems.add("the pack is not in the list");
                    if (beside != list.contains("worldedit")) problems.add("the list " + (beside ? "does not say why it is off" : "names WorldEdit, not installed"));
                });
                if (beside) return;
                step(2, () -> {
                    for (String n : List.of("set", "replace", "undo", "redo", "copy", "paste", "brush", "stack")) {
                        if (!rootCommand("/" + n)) problems.add("no //" + n);
                    }
                    // the names are for //name: after /bp they would bury the categories
                    expectSuggest("bp", "bp s", List.of("selection", "schematic", "system"), List.of("set", "stack", "sphere", "smooth"));
                    expectSuggest("bp_all", "bp ", List.of("edit", "selection"), List.of("walls", "hsphere"));
                    run("/bp system configuration output.alias_expand always");
                    run("//pos1 " + a1.getX() + "," + a1.getY() + "," + a1.getZ());
                    run("//pos2 " + a2.getX() + "," + a2.getY() + "," + a2.getZ());
                    String set = String.join("|", run("//set 50%stone,50%dirt"));
                    seen.append(" set=").append(set);
                    if (!set.contains("/bp edit set weight(50,stone),weight(50,dirt)")) problems.add("//set did not show the command it ran: " + set);
                });
                stepUntil(2, 100, () -> HarnessWorld.countIn(box, "minecraft:stone") + HarnessWorld.countIn(box, "minecraft:dirt") == 64);
                step(2, () -> {
                    int n = HarnessWorld.countIn(box, "minecraft:stone") + HarnessWorld.countIn(box, "minecraft:dirt");
                    if (n != 64) problems.add("//set filled " + n + " of 64");
                    run("//undo");
                });
                stepUntil(2, 100, () -> HarnessWorld.countIn(box, "minecraft:stone") + HarnessWorld.countIn(box, "minecraft:dirt") == 0);
                step(2, () -> {
                    int n = HarnessWorld.countIn(box, "minecraft:stone") + HarnessWorld.countIn(box, "minecraft:dirt");
                    if (n != 0) problems.add("//undo left " + n);
                    run("/bp system configuration output.alias_expand first");
                    run("/bp custom preset off we_compat");
                });
                step(10, () -> {
                    if (rootCommand("set") || rootCommand("/set")) problems.add("/set stayed after the pack was switched off");
                    run("/bp custom preset on we_compat");
                });
                step(10, () -> {
                    if (!rootCommand("set") || !rootCommand("/set")) problems.add("/set did not come back");
                    try {
                        if (!chosenBefore) Files.deleteIfExists(state);   // the choice made here is not the run folder's
                    } catch (java.io.IOException e) {
                        problems.add("preset_state.json: " + e);
                    }
                });
            },
            () -> { },
            MouseCases::run,
            () -> (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen, 2));

        // End-to-end verification of the we_compat pack's alias templates (wepattern, wemask, rest).
        CASES.add(new Case("commands.we_compat_aliases", 247,
            () -> { },
            () -> {
                begin();
                BlockPos min = regionMin(247);
                BlockPos p1 = min.add(1, 1, 1);
                BlockPos p2 = min.add(4, 4, 4);
                BlockPos[] box = {p1, p2};
                BlockPos floorEnd = min.add(4, 1, 4);
                BlockPos upperStart = min.add(1, 2, 1);

                step(2, () -> {
                    seen.setLength(0);
                    problems.clear();
                    for (String n : new String[]{"bpt_we_set", "bpt_we_replace", "bpt_we_gmask"}) {
                        run("/bp custom alias delete " + n);
                    }
                    run("/bp custom alias add bpt_we_set 'bp edit set $pattern $...' pattern=wepattern");
                    run("/bp custom alias add bpt_we_replace 'bp edit replace $from $to' from=wemask(default=!air) to=wepattern");
                    run("/bp custom alias add bpt_we_gmask 'bp mask set $mask' mask=wemask(default=none)");
                    run("/bp bpt_we_gmask");
                    run("/bp selection pos1 " + p1.getX() + " " + p1.getY() + " " + p1.getZ());
                    run("/bp selection pos2 " + p2.getX() + " " + p2.getY() + " " + p2.getZ());
                    seen.append(" set50=").append(run("/bp bpt_we_set 50%stone,50%dirt"));
                });
                stepUntil(2, 60, () -> HarnessWorld.bpJobs() == 0);
                step(2, () -> {
                    int stone = HarnessWorld.countIn(box, "minecraft:stone");
                    int dirt = HarnessWorld.countIn(box, "minecraft:dirt");
                    seen.append(" box=(").append(stone).append(',').append(dirt).append(')');
                    if (stone <= 0 || dirt <= 0 || stone + dirt != 64) {
                        problems.add("we_set 50%stone,50%dirt expected mixed 64, got stone=" + stone + " dirt=" + dirt);
                    }
                    run("/bp selection pos2 " + floorEnd.getX() + " " + floorEnd.getY() + " " + floorEnd.getZ());
                    run("/bp bpt_we_set 100%stone");
                });
                stepUntil(2, 60, () -> HarnessWorld.bpJobs() == 0);
                step(2, () -> {
                    run("/bp selection pos1 " + upperStart.getX() + " " + upperStart.getY() + " " + upperStart.getZ());
                    run("/bp selection pos2 " + p2.getX() + " " + p2.getY() + " " + p2.getZ());
                    run("/bp bpt_we_set air");
                });
                stepUntil(2, 60, () -> HarnessWorld.bpJobs() == 0);
                step(2, () -> {
                    seen.append(" gmask=").append(run("/bp bpt_we_gmask >stone"));
                    run("/bp selection pos1 " + p1.getX() + " " + p1.getY() + " " + p1.getZ());
                    run("/bp selection pos2 " + p2.getX() + " " + p2.getY() + " " + p2.getZ());
                    run("/bp bpt_we_set 100%gold_block");
                });
                stepUntil(2, 60, () -> HarnessWorld.bpJobs() == 0);
                step(2, () -> {
                    int gold = HarnessWorld.countIn(box, "minecraft:gold_block");
                    int stone = HarnessWorld.countIn(box, "minecraft:stone");
                    seen.append(" masked=(gold=").append(gold).append(",stone=").append(stone).append(')');
                    if (gold != 16 || stone != 16) {
                        problems.add("gmask >stone + we_set expected gold=16,stone=16, got gold=" + gold + " stone=" + stone);
                    }
                    seen.append(" gmask_clr=").append(run("/bp bpt_we_gmask"));
                    seen.append(" rep=").append(run("/bp bpt_we_replace gold_block 50%diamond_block,50%emerald_block"));
                });
                stepUntil(2, 60, () -> HarnessWorld.bpJobs() == 0);
                step(2, () -> {
                    int gold = HarnessWorld.countIn(box, "minecraft:gold_block");
                    int diamond = HarnessWorld.countIn(box, "minecraft:diamond_block");
                    int emerald = HarnessWorld.countIn(box, "minecraft:emerald_block");
                    int stone = HarnessWorld.countIn(box, "minecraft:stone");
                    seen.append(" replaced=(gold=").append(gold).append(",dia=").append(diamond)
                        .append(",eme=").append(emerald).append(",stone=").append(stone).append(')');
                    if (gold != 0 || diamond <= 0 || emerald <= 0 || diamond + emerald != 16 || stone != 16) {
                        problems.add("we_replace expected mixed 16 diamond+emerald & 16 stone, got gold="
                            + gold + " dia=" + diamond + " eme=" + emerald + " stone=" + stone);
                    }
                    run("/bp bpt_we_gmask");
                    for (String n : new String[]{"bpt_we_set", "bpt_we_replace", "bpt_we_gmask"}) {
                        run("/bp custom alias delete " + n);
                    }
                });
            },
            () -> { },
            MouseCases::run,
            () -> (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen, 7));
    }

    /** Whether the client has this top-level command ("/set" is what {@code //set} types). */
    private static boolean rootCommand(String name) {
        return MC.getNetworkHandler() != null && MC.getNetworkHandler().getCommandDispatcher().getRoot().getChild(name) != null;
    }
}
