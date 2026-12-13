package dev.buildpali.ai.logic.mcp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Runs a /bp command line as the MCP caller through the game's own command parser, so a tool call gets the same
 * type, range and permission checks as a typed command (ROADMAP item 1 step 2b); the platform supplies it.
 */
public interface McpCommandLineRunner {

    /** Runs {@code line} (no leading slash) as {@code caller}; never throws for a refused command. */
    Result run(McpCallerContext caller, String line);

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
