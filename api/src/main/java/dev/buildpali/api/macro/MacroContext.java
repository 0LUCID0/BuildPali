// dev/buildpali/api/macro/MacroContext.java
package dev.buildpali.api.macro;

import dev.buildpali.api.command.model.CommandRegistry;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.identity.Player;
import dev.buildpali.api.world.WorldView;

import java.util.Map;

/**
 * Context passed to macro execution.
 *
 * Provides access to:
 * - The player who invoked the macro
 * - The world in which it runs
 * - The scheduler for async work
 * - The command registry to invoke commands programmatically
 * - A variable map for macro-local state
 */
public interface MacroContext {

    /**
     * Returns the player who invoked the macro.
     */
    Player getInvoker();

    /**
     * Returns the world in which the macro is being executed.
     */
    WorldView getWorld();

    /**
     * Returns the scheduler used to schedule CPU/IO/main-thread tasks.
     */
    Scheduler getScheduler();

    /**
     * Returns the command registry to resolve and execute commands
     * from within the macro.
     */
    CommandRegistry getCommandRegistry();

    /**
     * Returns a mutable map of variables that can be used by the macro
     * implementation to store temporary state.
     */
    Map<String, Object> getVariables();
}