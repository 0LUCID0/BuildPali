package dev.buildpali.core.platform.fabric.v1_21_1.util;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WorldEdit's /we trace for BuildPali's clicks: while on, every tool, brush and wand click says
 * in chat which handler took it and where it landed — for "why did my click do nothing".
 */
public final class ActionTrace {

    private static final Set<String> ON = ConcurrentHashMap.newKeySet();

    private ActionTrace() {}

    /** @return whether tracing is on after the toggle */
    public static boolean set(ServerPlayerEntity player, Boolean on) {
        String id = player.getUuidAsString();
        boolean now = on != null ? on : !ON.contains(id);
        if (now) ON.add(id); else ON.remove(id);
        return now;
    }

    public static boolean isOn(ServerPlayerEntity player) {
        return player != null && ON.contains(player.getUuidAsString());
    }

    /** "[trace] right click → brush sphere at 10 64 -3" when the player traces. */
    public static void note(ServerPlayerEntity player, boolean left, String handler, BlockPos at) {
        if (!isOn(player)) return;
        String where = at == null ? "nothing in range" : at.getX() + " " + at.getY() + " " + at.getZ();
        player.sendMessage(Text.literal("§8[trace] §7" + (left ? "left" : "right") + " click → §f" + handler + " §7at " + where), false);
    }
}
