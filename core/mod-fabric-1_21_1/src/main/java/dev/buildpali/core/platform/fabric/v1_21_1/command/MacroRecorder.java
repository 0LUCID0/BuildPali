package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.core.logic.command.macro.MacroStep;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.MacroService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Decides which lines a player gives go into the macro they record: every one that does something, once and as it was
 * written. What a line runs in turn (an alias's commands, a macro's steps) is not a line of the player's.
 */
public final class MacroRecorder {

    /** Lines that only look, or that are about the edits themselves: an undo in a macro would take back what was there before it. */
    private static final Pattern LEFT_OUT = Pattern.compile(
        "(?:help|system|history|custom macro (?!play\\b))\\b.*|custom macro|.*\\b(?:list|info|find)\\b(?: \\S+)?|");

    private MacroRecorder() {}

    /** Whether a step is one a recording would keep. */
    static boolean belongs(MacroStep step) {
        return !LEFT_OUT.matcher(step.command().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ")).matches();
    }

    /** {@code source} gave {@code line}, which reads as a command. */
    public static void given(ServerCommandSource source, String line) {
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) return;
        String id = player.getUuidAsString();
        MacroService macros = MacroService.getInstance();
        if (macros.recording(id) == null) return;
        MacroStep step = MacroStep.of("/" + withoutRoot(line));
        if (!belongs(step)) return;
        if (macros.record(id, step)) MacroSync.sendRecording(player);
        else source.sendError(BuildPaliCoreFabricMod.msg("msg.macro.full", "max", String.valueOf(MacroService.MAX_STEPS)));
    }

    /** A {@code /name} of ours is written as the {@code /bp} command it stands for: it may be gone when the macro plays. */
    private static String withoutRoot(String line) {
        String[] words = line.split(" ", 2);
        String name = (words[0].startsWith("/") ? words[0].substring(1) : words[0]).toLowerCase(Locale.ROOT);
        var root = DynamicRootCommandManager.getRegisteredRoots().get(name);
        if (root == null) return line;
        String target = root.isMacro() ? root.targetCommand() : "bp " + name;
        return words.length == 1 || root.isMacro() ? target : target + " " + words[1];
    }
}
