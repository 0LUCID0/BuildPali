package dev.buildpali.core.platform.fabric.v1_21_1.command;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.buildpali.api.command.syntax.CommandValidation;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.FormReader;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushRecipes;
import java.util.List;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Runs the lines one {@code for=(...)} line stands for as one edit: all are checked first, and one undo takes all back.
 */
public final class LineRuns {

    /** Runs one filled line: through {@code CommandManager} for a typed one, the dispatcher for an alias's. */
    @FunctionalInterface
    public interface One {
        int run(String line) throws CommandSyntaxException;
    }

    /** For code that runs lines past the game's own command entry (an MCP client, the AI's plan). */
    public static final CommandValidation.LineRunner OUTSIDE = new CommandValidation.LineRunner() {
        @Override
        public List<String> lines(Object source, String line) {
            return source instanceof ServerCommandSource s && s.getServer() != null ? LineVariables.lines(s, line) : List.of(line);
        }

        @Override
        public int run(Object source, String line) throws CommandSyntaxException {
            return BrushRecipes.dispatch((ServerCommandSource) source, line);
        }
    };

    /** Set while the lines of one repeated line run: whether that line still has to go into a macro being recorded. */
    private static final ThreadLocal<Boolean> TO_RECORD = new ThreadLocal<>();

    private LineRuns() {}

    /** Runs {@code lines}, the ones {@code written} stands for; the sum of their results, 0 when one is refused and none ran. */
    public static int run(ServerCommandSource source, String written, List<String> lines, One one) throws CommandSyntaxException {
        if (lines.size() == 1) return one.run(lines.get(0));
        var dispatcher = source.getServer().getCommandManager().getDispatcher();
        for (String line : lines) {   // before the first one runs: a wrong value in the last must not leave the others placed
            CommandValidation.Result read = FormReader.validate(dispatcher, source, line);
            if (read.valid) continue;
            source.sendError(BuildPaliCoreFabricMod.msg("msg.repeat.refused", "line", line, "error", read.message));
            return 0;
        }
        ServerPlayerEntity player = source.getPlayer();
        Boolean outer = TO_RECORD.get();
        if (outer == null) TO_RECORD.set(Boolean.TRUE);
        int sum = 0;
        try (var group = player == null ? null : PlayerWorkQueue.getOrCreate(player.getUuidAsString()).oneEdit(written)) {
            for (String line : lines) sum += one.run(line);
        } finally {
            if (outer == null) TO_RECORD.remove();
        }
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.repeat.ran", "count", String.valueOf(lines.size())), false);
        return sum;
    }

    /** Whether a command that runs now goes into a macro being recorded: of a repeated line only the first, which stands for all. */
    static boolean recordsNow() {
        Boolean first = TO_RECORD.get();
        if (Boolean.TRUE.equals(first)) TO_RECORD.set(Boolean.FALSE);
        return !Boolean.FALSE.equals(first);
    }

    /** {@link #run} for a line that is not filled yet; a refusal is told to {@code source}. */
    public static int fillAndRun(ServerCommandSource source, String line, One one) throws CommandSyntaxException {
        List<String> lines;
        try {
            lines = LineVariables.lines(source, line);
        } catch (InputException refused) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", refused));
            return 0;
        }
        return run(source, line, lines, one);
    }
}
