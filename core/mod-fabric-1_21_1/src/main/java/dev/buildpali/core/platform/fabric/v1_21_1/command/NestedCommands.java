package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.core.platform.fabric.v1_21_1.mixin.CommandContextAccessor;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Runs a command from inside another one at once. The game puts a command issued while one runs behind it, so code
 * around the call (an undo step, a recording) would be over before the command began.
 */
public final class NestedCommands {

    /** How many {@link #run}s this thread is in. */
    private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

    private NestedCommands() {}

    /** Whether a command that starts now is run by another one. */
    public static boolean inside() {
        return DEPTH.get() > 0 || CommandContextAccessor.buildpali$current().get() != null;
    }

    /** Runs {@code line} as {@code source}, to its end; its result, 0 when it failed. */
    public static int run(ServerCommandSource source, String line) {
        var current = CommandContextAccessor.buildpali$current();
        var outer = current.get();
        int[] result = {0};
        current.remove();
        DEPTH.set(DEPTH.get() + 1);
        try {
            source.getServer().getCommandManager().executeWithPrefix(
                source.withReturnValueConsumer((ok, value) -> result[0] = ok ? value : 0), line);
        } finally {
            DEPTH.set(DEPTH.get() - 1);
            if (outer == null) current.remove();
            else current.set(outer);
        }
        return result[0];
    }
}
