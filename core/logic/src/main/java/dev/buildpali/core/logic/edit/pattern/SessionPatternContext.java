package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.identity.Player;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;
import dev.buildpali.api.world.Vector3f;
import java.nio.charset.StandardCharsets;

/**
 * The context an edit session hands its patterns: the world (for patterns that look around), the player, by id
 * (for #clipboard and hand, which are bound per player), and the command's seed (random patterns pick from it).
 */
public final class SessionPatternContext implements PatternContext {

    private final WorldAccess world;
    private final Player player;
    private final LongSupplier seed;
    private final Map<String, Object> parameters = new HashMap<>();

    private SessionPatternContext(WorldAccess world, Player player, LongSupplier seed) {
        this.world = world;
        this.player = player;
        this.seed = seed;
    }

    /** {@code playerId} is the player's UUID string (a session's source id); the seed is drawn fresh. */
    public static SessionPatternContext of(WorldAccess world, String playerId) {
        return of(world, playerId, PositionRandom.freshSeed());
    }

    /** The same with a given seed: the command's {@code seed=}, or one replayed from its record. */
    public static SessionPatternContext of(WorldAccess world, String playerId, long seed) {
        return of(world, playerId, () -> seed);
    }

    /** Reads the seed lazily so a deterministic pattern need never request it. */
    public static SessionPatternContext of(WorldAccess world, String playerId, LongSupplier seed) {
        return new SessionPatternContext(world, playerId == null ? null : new IdOnlyPlayer(playerId), seed);
    }

    @Override public WorldAccess getWorld() { return world; }
    @Override public Region getRegion() { return null; }
    @Override public Player getPlayer() { return player; }
    @Override public long getSeed() { return seed.getAsLong(); }
    @Override public Map<String, Object> getParameters() { return parameters; }

    /** A player known only by id — what per-player pattern bindings are keyed on. */
    private static final class IdOnlyPlayer implements Player {
        private final UUID id;
        private final String name;

        IdOnlyPlayer(String playerId) {
            UUID parsed;
            try {
                parsed = UUID.fromString(playerId);
            } catch (IllegalArgumentException e) {
                parsed = UUID.nameUUIDFromBytes(playerId.getBytes(StandardCharsets.UTF_8));
            }
            this.id = parsed;
            this.name = playerId;
        }

        @Override public UUID getUniqueId() { return id; }
        @Override public String getName() { return name; }
        @Override public Vector3f getPosition() { return null; }
        @Override public BlockPos3i getBlockPosition() { return null; }
        @Override public void sendMessage(String message) { }
        @Override public boolean hasPermission(String permission) { return false; }
    }
}
