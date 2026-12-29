package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.buildpali.core.logic.command.macro.MacroStep;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandRecursionGuard;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager;
import dev.buildpali.core.platform.fabric.v1_21_1.command.MacroSync;
import dev.buildpali.core.platform.fabric.v1_21_1.command.NestedCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.MacroService;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * {@code /bp custom macro}: records the commands a player gives, plays them as one edit, and changes a macro's steps one
 * by one (their order too). The editor's macro window sends the same commands.
 *
 * <p>Parts: the command tree, recording, playing, changing steps, showing, {@code /name} for a macro.</p>
 */
public final class MacroCommands {

    private static final String PAGE = "custom macro";

    /** The macros this thread is playing: one that plays itself would never end. */
    private static final ThreadLocal<Set<String>> PLAYING = ThreadLocal.withInitial(HashSet::new);

    private static final SuggestionProvider<ServerCommandSource> NAMES = (ctx, builder) -> {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player != null) {
            MacroService macros = MacroService.getInstance();
            String id = player.getUuidAsString();
            Set<String> names = new HashSet<>(macros.own(id).keySet());
            names.addAll(macros.shared(id).keySet());
            String typed = builder.getRemainingLowerCase();
            names.stream().map(StringArgumentType::escapeIfRequired).filter(n -> n.toLowerCase().startsWith(typed)).sorted()
                .forEach(builder::suggest);
        }
        return builder.buildFuture();
    };

    private MacroCommands() {}

    /** A subcommand for a player: it gets them and the name it was given. */
    @FunctionalInterface
    private interface ForMacro {
        int run(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity player, String name);
    }

    /** What becomes of a macro's steps; null when it was refused, with the reason told. */
    @FunctionalInterface
    private interface Change {
        List<MacroStep> apply(CommandContext<ServerCommandSource> ctx, List<MacroStep> steps);
    }

    // ---- the command tree ----

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        var step = group("step")
            .then(group("step add").then(name().then(command().executes(change(true, (ctx, steps) -> {
                steps.add(typed(ctx));
                return steps;
            })))))
            .then(group("step insert").then(name().then(number("number").then(command().executes(change(false, (ctx, steps) -> {
                steps.add(at(ctx, "number"), typed(ctx));
                return steps;
            }))))))
            .then(group("step set").then(name().then(number("number").then(command().executes(change(false, (ctx, steps) -> {
                int at = at(ctx, "number");
                steps.set(at, typed(ctx).on(steps.get(at).enabled()));
                return steps;
            }))))))
            .then(group("step move").then(name().then(number("from").then(number("to").executes(change(false, (ctx, steps) ->
                MacroStep.moved(steps, at(ctx, "from"), at(ctx, "to"))))))))
            .then(group("step delete").then(name().then(number("number").executes(change(false, (ctx, steps) -> {
                steps.remove(at(ctx, "number"));
                return steps;
            })))))
            .then(group("step on").then(name().then(number("number").executes(change(false, (ctx, steps) -> turned(ctx, steps, true))))))
            .then(group("step off").then(name().then(number("number").executes(change(false, (ctx, steps) -> turned(ctx, steps, false))))));

        parent.then(CommandManager.literal("macro")
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), PAGE))
            .then(group("record").then(CommandManager.argument("name", StringArgumentType.string()).executes(forMacro(MacroCommands::record))))
            .then(CommandManager.literal("stop").executes(MacroCommands::stop))
            .then(CommandManager.literal("cancel").executes(MacroCommands::cancel))
            .then(group("play").then(name().executes(forMacro((ctx, player, name) -> play(ctx, player, name, -1)))
                .then(number("number").executes(forMacro((ctx, player, name) -> play(ctx, player, name, at(ctx, "number")))))))
            .then(CommandManager.literal("list").executes(MacroCommands::list))
            .then(group("info").then(name().executes(forMacro(MacroCommands::info))))
            .then(group("rename").then(name().then(CommandManager.argument("to", StringArgumentType.string())
                .executes(forMacro(MacroCommands::rename)))))
            .then(group("delete").then(name().executes(forMacro(MacroCommands::delete))))
            .then(step)
            // a /name: one word, as the game reads its own commands
            .then(group("root")
                .then(CommandManager.literal("add").then(word().executes(forMacro(MacroCommands::addRoot))))
                .then(CommandManager.literal("delete").then(word().executes(forMacro(MacroCommands::deleteRoot))))));
    }

    /** {@code path}'s last word, which shows its help when nothing follows it. */
    private static LiteralArgumentBuilder<ServerCommandSource> group(String path) {
        return CommandManager.literal(path.substring(path.lastIndexOf(' ') + 1))
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), PAGE, path));
    }

    private static RequiredArgumentBuilder<ServerCommandSource, String> name() {
        return CommandManager.argument("name", StringArgumentType.string()).suggests(NAMES);
    }

    private static RequiredArgumentBuilder<ServerCommandSource, String> word() {
        return CommandManager.argument("name", StringArgumentType.word()).suggests(NAMES);
    }

    private static RequiredArgumentBuilder<ServerCommandSource, Integer> number(String called) {
        return CommandManager.argument(called, IntegerArgumentType.integer(1, MacroService.MAX_STEPS));
    }

    private static RequiredArgumentBuilder<ServerCommandSource, String> command() {
        return CommandManager.argument("command", StringArgumentType.greedyString());
    }

    private static com.mojang.brigadier.Command<ServerCommandSource> forMacro(ForMacro what) {
        return ctx -> {
            ServerPlayerEntity player = player(ctx);
            return player == null ? 0 : what.run(ctx, player, StringArgumentType.getString(ctx, "name"));
        };
    }

    private static ServerPlayerEntity player(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) refuse(ctx, "error.player_only");
        return player;
    }

    private static int tell(CommandContext<ServerCommandSource> ctx, String key, String... args) {
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(key, (Object[]) args), false);
        return 1;
    }

    private static int refuse(CommandContext<ServerCommandSource> ctx, String key, String... args) {
        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg(key, (Object[]) args));
        return 0;
    }

    // ---- recording ----

    private static int record(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity player, String name) {
        MacroService macros = MacroService.getInstance();
        String id = player.getUuidAsString();
        MacroService.Recording now = macros.recording(id);
        if (now != null) return refuse(ctx, "msg.macro.already_recording", "name", now.name());
        if (name.isBlank() || name.indexOf('\t') >= 0) return refuse(ctx, "msg.macro.bad_name");
        macros.startRecording(id, name);
        MacroSync.sendRecording(player);
        tell(ctx, "msg.macro.recording.start", "name", name);
        if (macros.isOwn(id, name)) tell(ctx, "msg.macro.recording.replaces", "name", name);
        return tell(ctx, "msg.macro.recording.hint");
    }

    private static int stop(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = player(ctx);
        if (player == null) return 0;
        MacroService macros = MacroService.getInstance();
        String id = player.getUuidAsString();
        MacroService.Recording done = macros.recording(id);
        if (done == null) return refuse(ctx, "msg.macro.not_recording");
        if (!done.steps().isEmpty() && !macros.set(id, done.name(), done.steps())) return full(ctx);   // still recording: a macro can be deleted first
        macros.endRecording(id);
        MacroSync.sendChanged(player, done.name());
        if (done.steps().isEmpty()) return refuse(ctx, "msg.macro.recording.nothing");
        return tell(ctx, "msg.macro.recording.stop", "name", done.name(), "count", String.valueOf(done.steps().size()));
    }

    private static int cancel(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = player(ctx);
        if (player == null) return 0;
        if (MacroService.getInstance().endRecording(player.getUuidAsString()) == null) return refuse(ctx, "msg.macro.not_recording");
        MacroSync.sendRecording(player);
        return tell(ctx, "msg.macro.recording.cancel");
    }

    // ---- playing ----

    /** Plays the steps that are on, or only the one at {@code only} (from 0) whether it is on or not; one undo takes all back. */
    private static int play(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity player, String name, int only) {
        String id = player.getUuidAsString();
        List<MacroStep> steps = MacroService.getInstance().steps(id, name);
        if (steps == null) return refuse(ctx, "msg.macro.not_found", "name", name);
        if (only >= steps.size()) return noStep(ctx, only + 1, steps.size());
        List<MacroStep> playing = only >= 0 ? List.of(steps.get(only)) : steps.stream().filter(MacroStep::enabled).toList();
        if (playing.isEmpty()) return refuse(ctx, "msg.macro.play.empty", "name", name);
        if (!PLAYING.get().add(name)) return refuse(ctx, "msg.macro.play.itself", "name", name);
        try {
            if (!CommandRecursionGuard.checkAndPush()) {
                return refuse(ctx, "error.recursion_limit", "max", String.valueOf(CommandRecursionGuard.MAX_DEPTH));
            }
            try (var one = PlayerWorkQueue.getOrCreate(id).oneEdit("Macro: " + name)) {
                tell(ctx, "msg.macro.play.start", "name", name, "count", String.valueOf(playing.size()));
                for (MacroStep step : playing) NestedCommands.run(ctx.getSource(), "/bp " + step.command());
            } finally {
                CommandRecursionGuard.pop();
            }
        } finally {
            PLAYING.get().remove(name);
        }
        return playing.size();
    }

    // ---- changing steps ----

    private static MacroStep typed(CommandContext<ServerCommandSource> ctx) {
        return MacroStep.of(StringArgumentType.getString(ctx, "command"));
    }

    /** The step number typed, from 0. */
    private static int at(CommandContext<ServerCommandSource> ctx, String called) {
        return IntegerArgumentType.getInteger(ctx, called) - 1;
    }

    private static List<MacroStep> turned(CommandContext<ServerCommandSource> ctx, List<MacroStep> steps, boolean on) {
        int at = at(ctx, "number");
        steps.set(at, steps.get(at).on(on));
        return steps;
    }

    private static int noStep(CommandContext<ServerCommandSource> ctx, int number, int count) {
        return refuse(ctx, "msg.macro.step.none", "number", String.valueOf(number), "count", String.valueOf(count));
    }

    private static int full(CommandContext<ServerCommandSource> ctx) {
        return refuse(ctx, "msg.macro.no_room", "steps", String.valueOf(MacroService.MAX_STEPS), "macros", String.valueOf(MacroService.MAX_MACROS));
    }

    /**
     * Applies {@code what} to the macro named and saves it; a shared one becomes the player's own that way. With
     * {@code makes}, one that is not there yet is made.
     */
    private static com.mojang.brigadier.Command<ServerCommandSource> change(boolean makes, Change what) {
        return forMacro((ctx, player, name) -> {
            MacroService macros = MacroService.getInstance();
            String id = player.getUuidAsString();
            List<MacroStep> steps = macros.steps(id, name);
            if (steps == null && !makes) return refuse(ctx, "msg.macro.not_found", "name", name);
            if (name.isBlank() || name.indexOf('\t') >= 0) return refuse(ctx, "msg.macro.bad_name");
            int count = steps == null ? 0 : steps.size();
            for (String called : List.of("number", "from", "to")) {
                int number = numberIn(ctx, called);
                if (number > count) return noStep(ctx, number, count);
            }
            List<MacroStep> now = what.apply(ctx, steps == null ? new ArrayList<>() : new ArrayList<>(steps));
            if (now.stream().anyMatch(s -> s.command().isBlank())) return refuse(ctx, "msg.macro.step.blank");
            if (!macros.set(id, name, now)) return full(ctx);
            MacroSync.sendChanged(player, name);
            return tell(ctx, "msg.macro.step.changed", "name", name, "count", String.valueOf(now.size()));
        });
    }

    /** The number typed as {@code called}, 0 for a command without one. */
    private static int numberIn(CommandContext<ServerCommandSource> ctx, String called) {
        return ctx.getNodes().stream().anyMatch(n -> n.getNode().getName().equals(called))
            ? IntegerArgumentType.getInteger(ctx, called) : 0;
    }

    private static int rename(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity player, String name) {
        String to = StringArgumentType.getString(ctx, "to");
        MacroService macros = MacroService.getInstance();
        String id = player.getUuidAsString();
        if (!macros.isOwn(id, name)) return refuse(ctx, "msg.macro.not_own", "name", name);
        if (to.isBlank() || to.indexOf('\t') >= 0) return refuse(ctx, "msg.macro.bad_name");
        if (!macros.rename(id, name, to)) return refuse(ctx, "msg.macro.taken", "name", to);
        dropRoot(ctx, player, name);
        MacroSync.sendChanged(player, to);
        MacroSync.sendChanged(player, name);   // a shared one of the old name shows again
        return tell(ctx, "msg.macro.renamed", "name", name, "to", to);
    }

    private static int delete(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity player, String name) {
        if (!MacroService.getInstance().delete(player.getUuidAsString(), name)) return refuse(ctx, "msg.macro.not_own", "name", name);
        dropRoot(ctx, player, name);
        MacroSync.sendChanged(player, name);
        return tell(ctx, "msg.macro.deleted", "name", name);
    }

    // ---- showing ----

    private static int list(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = player(ctx);
        if (player == null) return 0;
        String id = player.getUuidAsString();
        var own = MacroService.getInstance().own(id);
        var shared = MacroService.getInstance().shared(id);
        if (own.isEmpty() && shared.isEmpty()) return tell(ctx, "msg.macro.list.empty");
        tell(ctx, "msg.macro.list.header", "count", String.valueOf(own.size() + shared.size()));
        own.forEach((name, steps) -> tell(ctx, "msg.macro.list.entry", "name", name, "count", String.valueOf(steps.size())));
        shared.forEach((name, steps) -> tell(ctx, "msg.macro.list.shared", "name", name, "count", String.valueOf(steps.size())));
        return own.size() + shared.size();
    }

    private static int info(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity player, String name) {
        List<MacroStep> steps = MacroService.getInstance().steps(player.getUuidAsString(), name);
        if (steps == null) return refuse(ctx, "msg.macro.not_found", "name", name);
        tell(ctx, "msg.macro.info.header", "name", name, "count", String.valueOf(steps.size()));
        for (int i = 0; i < steps.size(); i++) {
            tell(ctx, steps.get(i).enabled() ? "msg.macro.info.step" : "msg.macro.info.step_off",
                "number", String.valueOf(i + 1), "command", steps.get(i).command());
        }
        return steps.size();
    }

    // ---- /name for a macro ----

    private static int addRoot(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity player, String name) {
        if (MacroService.getInstance().steps(player.getUuidAsString(), name) == null) return refuse(ctx, "msg.macro.not_found", "name", name);
        var server = ctx.getSource().getServer();
        boolean mounted = DynamicRootCommandManager.registerRoot(server.getCommandManager().getDispatcher(), server, name,
            "bp custom macro play " + name, player.getUuidAsString(), true);
        return mounted ? tell(ctx, "alias.root.mounted", "name", name) : refuse(ctx, "alias.root.failed", "name", name);
    }

    private static int deleteRoot(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity player, String name) {
        return dropRoot(ctx, player, name) ? tell(ctx, "alias.root.unmounted", "name", name) : refuse(ctx, "alias.root.not_found", "name", name);
    }

    /** Takes the {@code /name} of the player's macro away; false when that name is none of theirs (an alias's, another player's). */
    private static boolean dropRoot(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity player, String name) {
        var root = DynamicRootCommandManager.getRegisteredRoots().get(name.toLowerCase(java.util.Locale.ROOT));
        if (root == null || !root.isMacro() || !player.getUuidAsString().equals(root.creatorId())) return false;
        var server = ctx.getSource().getServer();
        boolean gone = DynamicRootCommandManager.unregisterRoot(server.getCommandManager().getDispatcher(), server, name);
        CommandUtils.syncCommandTree(player);
        return gone;
    }
}
