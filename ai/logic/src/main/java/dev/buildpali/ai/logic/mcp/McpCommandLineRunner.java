package dev.buildpali.ai.logic.mcp;

import dev.buildpali.ai.logic.command.CommandAstValidator;
import dev.buildpali.api.command.syntax.CommandValidation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Runs a /bp command line as the MCP caller through the game's own command parser, so a tool call gets the same
 * type, range and permission checks as a typed command; the platform supplies it.
 */
public interface McpCommandLineRunner {

    /**
     * Runs {@code line} (no leading slash) as {@code caller}; never throws for a refused command.
     * {@code approved}: the caller's owner said yes to this line, so it reaches as far as the owner does.
     */
    Result run(McpCallerContext caller, String line, boolean approved);

    /** The commands {@code line} becomes once its variables are filled in: each is checked against the caller's level. */
    default List<String> lines(McpCallerContext caller, String line) {
        return Collections.singletonList(line);
    }

    /**
     * Validates {@code line} without executing or mutating the world. Platforms override this to check against the
     * live Brigadier dispatcher and option declarations.
     */
    default CommandValidation.Result validate(McpCallerContext caller, String line) {
        String clean = line == null ? "" : line.trim();
        if (clean.startsWith("/")) clean = clean.substring(1).trim();
        CommandAstValidator.ValidationReport report = new CommandAstValidator().validate(clean, "1.21.1");
        if (report.isValid()) {
            return CommandValidation.Result.ok(clean);
        }
        String why = report.getErrors().isEmpty() ? "Invalid command" : report.getErrors().get(0);
        String suggestion = report.getSuggestedCommand() != null ? report.getSuggestedCommand() : "";
        return CommandValidation.Result.fail(clean, 0, why, Collections.<String>emptyList(), suggestion);
    }

    /** What the command returned (above 0 is success, as the parser counts) and the messages it sent. */
    final class Result {
        public final int exitCode;
        public final List<String> messages;

        public Result(int exitCode, List<String> messages) {
            this.exitCode = exitCode;
            this.messages = Collections.unmodifiableList(new ArrayList<String>(messages));
        }
    }
}
