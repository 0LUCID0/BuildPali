/**
 * Handlers behind /bp schematic: schematic file save, load, paste, list, delete and share codes, and the multi-schematic pool.
 *
 * <p>The command tree itself is registered by {@code SchemCommands} in the parent package; schematic formats and
 * clipboard data live in core logic, not here.
 *
 * <p>Entry points: {@link SchemIOCommandHandler}, {@link SchemPoolCommandHandler}.
 */
package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.schem;
