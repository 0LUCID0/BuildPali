package dev.buildpali.ai.logic.mcp;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Outside programs for the MCP tests: their level, and their owner's rights. */
final class TestCallers {

    private TestCallers() {}

    /** One whose owner has every right. */
    static McpCallerContext at(String id, AccessLevel level) {
        return new McpCallerContext(id, "Steve." + id, "owner-of-" + id, level, node -> true, () -> null);
    }

    static McpCallerContext withRights(String id, AccessLevel level, String... nodes) {
        Set<String> has = new HashSet<>(Arrays.asList(nodes));
        return new McpCallerContext(id, "Steve." + id, "owner-of-" + id, level, has::contains, () -> null);
    }
}
