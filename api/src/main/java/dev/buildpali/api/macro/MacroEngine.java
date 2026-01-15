// dev/buildpali/api/macro/MacroEngine.java
package dev.buildpali.api.macro;

import dev.buildpali.api.annotations.SPI;

/**
 * SPI for macro execution and validation.
 *
 * Implementations define how macro scripts are interpreted
 * (DSL interpreter, JS engine, function pipeline, etc.)
 */
@SPI
public interface MacroEngine {

    /**
     * Executes a macro with the given context.
     *
     * @param macro   the macro definition (id, owner, script body, etc.)
     * @param context execution context (player, world, scheduler, variables)
     * @return a MacroExecutionResult describing success/failure and any output.
     */
    MacroExecutionResult execute(MacroDefinition macro, MacroContext context);

    /**
     * Validates a macro definition.
     *
     * Implementations may:
     *  - return true if valid
     *  - return false for soft validation failures
     *  - OR throw a specialized exception for detailed validation errors
     *
     * @param macro the macro to validate
     * @return true if valid, false if invalid
     */
    boolean validate(MacroDefinition macro);
}