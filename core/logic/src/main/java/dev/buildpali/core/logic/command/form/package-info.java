/**
 * The standard form of one command (docs/guides/COMMAND_FORM_DESIGN.md 1): its path, its slots each with a registry
 * type, and its options, printed back as one canonical line. Command text, the GUI and AI tool calls are to reach the
 * same form (ROADMAP item 1, 2b); the reader from a parsed command is {@code FormReader} in the platform module.
 * The typed command list other modules read is {@link dev.buildpali.core.logic.command.form.CommandCatalog}; grammars
 * for constrained decoding come from it ({@link dev.buildpali.core.logic.command.form.CommandGrammar}).
 * Entry: {@link dev.buildpali.core.logic.command.form.CommandForm}.
 */
package dev.buildpali.core.logic.command.form;
