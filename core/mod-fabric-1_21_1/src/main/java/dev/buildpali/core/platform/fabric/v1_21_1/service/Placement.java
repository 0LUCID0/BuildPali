package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.MathHelper;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WorldEdit's //placement and //toggleplace: where a command given no coordinates places
 * what it makes — a shape's centre, a generated feature or structure. By default that is the
 * block the player stands in; it can be pos #1, the selection's minimum or maximum corner,
 * or the world origin, each with an offset.
 */
public final class Placement {

    public enum Type { PLAYER, POS1, MIN, MAX, WORLD }

    private record Setting(Type type, int dx, int dy, int dz) {}

    private static final Setting DEFAULT = new Setting(Type.PLAYER, 0, 0, 0);
    private static final Map<String, Setting> SETTINGS = new ConcurrentHashMap<>();
    /** WorldEdit's //timeout: ms an expression-driven edit may take (0: no limit), per player. */
    private static final Map<String, Long> TIMEOUTS = new ConcurrentHashMap<>();

    public static long timeout(String playerId) {
        return TIMEOUTS.getOrDefault(playerId, 0L);
    }

    public static void setTimeout(String playerId, long millis) {
        if (millis <= 0) TIMEOUTS.remove(playerId); else TIMEOUTS.put(playerId, millis);
    }

    private Placement() {}

    /** Where a coordinate-less command from {@code player} places things. */
    public static BlockPos3i resolve(ServerPlayerEntity player) {
        Setting s = SETTINGS.getOrDefault(player.getUuidAsString(), DEFAULT);
        BlockPos3i base = null;
        if (s.type() != Type.PLAYER && s.type() != Type.WORLD) {
            SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
            if (s.type() == Type.POS1 && sel != null) base = sel.getPos1();
            else if (sel != null && sel.isComplete()) base = s.type() == Type.MIN ? sel.getMin() : sel.getMax();
        }
        if (s.type() == Type.WORLD) base = BlockPos3i.of(0, 0, 0);
        if (base == null) {   // the player, or the selection point isn't set: fall back to the player
            base = BlockPos3i.of(MathHelper.floor(player.getX()), MathHelper.floor(player.getY()), MathHelper.floor(player.getZ()));
        }
        return BlockPos3i.of(base.getX() + s.dx(), base.getY() + s.dy(), base.getZ() + s.dz());
    }

    public static void set(ServerPlayerEntity player, Type type, int dx, int dy, int dz) {
        SETTINGS.put(player.getUuidAsString(), new Setting(type, dx, dy, dz));
    }

    /** //toggleplace: pos #1 when placing at the player, else the player; keeps the offset. */
    public static Type toggle(ServerPlayerEntity player) {
        Setting s = SETTINGS.getOrDefault(player.getUuidAsString(), DEFAULT);
        Type next = s.type() == Type.PLAYER ? Type.POS1 : Type.PLAYER;
        SETTINGS.put(player.getUuidAsString(), new Setting(next, s.dx(), s.dy(), s.dz()));
        return next;
    }

    public static String describe(ServerPlayerEntity player) {
        Setting s = SETTINGS.getOrDefault(player.getUuidAsString(), DEFAULT);
        String name = s.type().name().toLowerCase(Locale.ROOT);
        return s.dx() == 0 && s.dy() == 0 && s.dz() == 0 ? name : name + " + (" + s.dx() + ", " + s.dy() + ", " + s.dz() + ")";
    }

    public static Type parse(String s) {
        try {
            return Type.valueOf(s.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
