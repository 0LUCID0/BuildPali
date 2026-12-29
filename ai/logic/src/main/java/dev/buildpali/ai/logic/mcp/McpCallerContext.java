package dev.buildpali.ai.logic.mcp;

import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Who makes an MCP call: an outside program ({@link #getId}, the source of its edits, selection and clipboard), the
 * player it works for, how much it may do alone, and that player's rights, asked at each call.
 */
public final class McpCallerContext {

    private final String id;
    private final String name;
    private final String ownerId;
    private final AccessLevel level;
    private final Predicate<String> ownerMay;
    private final Supplier<String> refusal;

    /**
     * @param ownerMay whether the owner has a permission node now
     * @param refusal  why the program may do nothing at all now (its owner is not in the game), or null
     */
    public McpCallerContext(String id, String name, String ownerId, AccessLevel level, Predicate<String> ownerMay,
                            Supplier<String> refusal) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.level = Objects.requireNonNull(level, "level");
        this.ownerMay = Objects.requireNonNull(ownerMay, "ownerMay");
        this.refusal = Objects.requireNonNull(refusal, "refusal");
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public AccessLevel getLevel() {
        return level;
    }

    /** Why nothing may be done now, or null. */
    public String refusal() {
        return refusal.get();
    }

    public boolean hasPermission(String node) {
        return node == null || node.isEmpty() || ownerMay.test(node);
    }
}
