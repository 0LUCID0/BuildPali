package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.ServerSelectionCoordinator;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PlayerOutput;
import java.util.concurrent.Executors;
import net.minecraft.server.MinecraftServer;


import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.text.Text;
import java.util.Arrays;
import java.util.Locale;

/**
 * Sends wand, compass and hpos feedback per player: a run's first line to chat, the rest to the action bar, then the last.
 */
public final class CompassService {

    private static final Map<UUID, Boolean> compassEnabled = new ConcurrentHashMap<>();

    /**
     * Tool feedback, per player. A held wand, compass or hpos key says the same kind of thing many times a second:
     * the first of such a run goes to chat, the ones after it show on the action bar as they come, and the run's last
     * reaches chat when it stops. Before anything else is said — another message here, any command, an edit ending —
     * a held line goes out first, so chat never shows a position after what was done with it.
     * (Every message used to wait out 1 s after the one before, in a queue of one: "Pos2 set" came after the box it
     * made and after the edit run on it, and a newer message replaced a waiting one of another kind — preflight's
     * first line never showed. A line the same as the last was dropped for good: a second paste of the same size
     * said nothing.)
     */
    private static final class Feed {
        String lastKey;          // the kind of the last message, and when: a run is one kind, each inside the window
        long lastAt;
        String lastSig;          // the last line chat got, and when: the same one again inside the window is dropped
        long lastSigAt;
        List<Line> held;         // a run's latest lines, not in chat yet
        String heldSig;
        ScheduledFuture<?> timer;
    }

    /** A message: its key and {@code name, value} arguments. */
    private record Line(String key, Object[] args) {}

    private static final Map<UUID, Feed> feeds = new ConcurrentHashMap<>();

    // a run's last line, once it has stopped
    private static final ScheduledExecutorService messageScheduler =
        Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "bp-msg-scheduler");
            t.setDaemon(true);
            return t;
        });

    private CompassService() {}

    public static boolean isCompassEnabled(UUID playerId) {
        return compassEnabled.getOrDefault(playerId, Boolean.FALSE);
    }

    /** Clears per-player compass state and cancels any pending feedback timer on disconnect. */
    public static void forget(UUID playerId) {
        if (playerId == null) return;
        compassEnabled.remove(playerId);
        Feed feed = feeds.remove(playerId);
        if (feed != null) {
            synchronized (feed) {
                if (feed.timer != null) feed.timer.cancel(false);
            }
        }
    }

    /** Feedback from a tool or a jump, which a held button repeats (see {@link Feed}). */
    public static void sendCompassMessage(ServerPlayerEntity player, String key, Object... args) {
        if (player == null) return;
        feedback(player, key, List.of(new Line(key, args)), false);
    }

    /**
     * "Pos1 set", and the box it makes once both are set, as one message. {@code typed}: a command's, which goes out
     * at once (a command isn't repeated many times a second); a tool click's may be part of a run.
     */
    public static void sendPosSet(ServerPlayerEntity player, boolean first, int x, int y, int z, boolean typed) {
        if (player == null) return;
        String key = first ? "msg.pos1.set" : "msg.pos2.set";
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(key, new Object[]{"x", String.valueOf(x), "y", String.valueOf(y), "z", String.valueOf(z)}));
        Object[] box = ServerSelectionCoordinator.selectionInfoArgs(player);
        if (box != null) lines.add(new Line("msg.sel.info", box));
        feedback(player, key, lines, typed);
    }

    /** A held line goes to chat now: before a command runs, and before an edit says it has ended. */
    public static void flushHeld(ServerPlayerEntity player) {
        if (player == null) return;
        Feed f = feeds.get(player.getUuid());
        if (f == null) return;
        synchronized (f) {
            flushLocked(player, f);
        }
    }

    private static void feedback(ServerPlayerEntity player, String key, List<Line> lines, boolean typed) {
        try {
            long now = System.currentTimeMillis();
            long window = window();
            String sig = signature(lines);
            Feed f = feeds.computeIfAbsent(player.getUuid(), k -> new Feed());
            synchronized (f) {
                boolean coalesce = PlayerOutput.of(player.getUuidAsString()).coalesce();
                boolean inRun = coalesce && !typed && key.equals(f.lastKey) && now - f.lastAt < window;
                f.lastKey = typed ? null : key;
                f.lastAt = now;
                if (coalesce && !typed && (sig.equals(f.heldSig) || sig.equals(f.lastSig) && now - f.lastSigAt < window)) return;
                if (inRun) {
                    f.held = lines;
                    f.heldSig = sig;
                    player.sendMessage(barText(lines), true);
                    if (f.timer != null) f.timer.cancel(false);
                    UUID id = player.getUuid();
                    f.timer = messageScheduler.schedule(() -> {
                        MinecraftServer srv = BuildPaliCoreFabricMod.getServer();
                        if (srv != null) srv.execute(() -> flushHeld(srv.getPlayerManager().getPlayer(id)));
                    }, window, TimeUnit.MILLISECONDS);
                    return;
                }
                flushLocked(player, f);   // an earlier run's last line first
                send(player, f, lines, sig);
            }
        } catch (Throwable ignored) {}
    }

    private static void flushLocked(ServerPlayerEntity player, Feed f) {
        if (f.timer != null) {
            f.timer.cancel(false);
            f.timer = null;
        }
        if (f.held == null) return;
        List<Line> lines = f.held;
        String sig = f.heldSig;
        f.held = null;
        f.heldSig = null;
        if (!sig.equals(f.lastSig)) send(player, f, lines, sig);   // a run that ended where it began: chat has it
    }

    private static void send(ServerPlayerEntity player, Feed f, List<Line> lines, String sig) {
        for (Line l : lines) player.sendMessage(LocalizationService.msg(l.key(), l.args()), false);
        f.lastSig = sig;
        f.lastSigAt = System.currentTimeMillis();
    }

    /** The lines on one action-bar line, without the chat prefix. */
    private static Text barText(List<Line> lines) {
        StringBuilder sb = new StringBuilder();
        for (Line l : lines) {
            Object[] args = Arrays.copyOf(l.args(), l.args().length + 2);
            args[args.length - 2] = "prefix";
            args[args.length - 1] = "";
            if (sb.length() > 0) sb.append(" §7| ");
            sb.append(LocalizationService.getLocalizedString(l.key(), args).trim());
        }
        return Text.literal(sb.toString());
    }

    private static String signature(List<Line> lines) {
        StringBuilder sb = new StringBuilder();
        for (Line l : lines) {
            sb.append(l.key());
            Object[] args = l.args();
            if (args != null) {
                for (int i = 0; i + 1 < args.length; i += 2) {
                    sb.append('|').append(Objects.toString(args[i], "")).append('=').append(Objects.toString(args[i + 1], ""));
                }
            }
            sb.append(';');
        }
        return sb.toString();
    }

    /** How close together a run's messages come (bp.nav.cooldown_ms, 1 s). */
    private static long window() {
        try {
            return Long.parseLong(System.getProperty("bp.nav.cooldown_ms", "1000"));
        } catch (Throwable t) {
            return 1000L;
        }
    }

    public static void toggleCompassForPlayer(ServerPlayerEntity player) {
        UUID id = player.getUuid();
        boolean enabled = compassEnabled.getOrDefault(id, Boolean.FALSE);
        enabled = !enabled;
        compassEnabled.put(id, enabled);
        sendCompassMessage(player, "msg.compass.toggle", "state", LocalizationService.getLocalizedString(enabled ? "msg.compass.on" : "msg.compass.off"));
        if (enabled) {
            SelectionService s = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
            if (s != null && s.isComplete()) {
                BlockPos3i b1 = s.getPos1();
                BlockPos3i b2 = s.getPos2();
                if (b1 != null && b2 != null) {
                    int cx = (b1.getX() + b2.getX()) / 2;
                    int cy = (b1.getY() + b2.getY()) / 2;
                    int cz = (b1.getZ() + b2.getZ()) / 2;
                    BlockPos center = new BlockPos(cx, cy, cz);
                    BlockPos p = player.getBlockPos();
                    double dx = center.getX() - p.getX();
                    double dz = center.getZ() - p.getZ();
                    double dist = Math.sqrt(dx*dx + dz*dz);
                    String dir = dx == 0 && dz == 0 ? "here" : dev.buildpali.core.logic.type.Direction.toward(dx, 0, dz).word();
                    sendCompassMessage(player, "msg.compass.selection_center", "x", String.valueOf(cx), "y", String.valueOf(cy), "z", String.valueOf(cz), "dir", LocalizationService.getLocalizedString("msg.compass.dir." + dir), "dist", String.format(Locale.ROOT, "%.1f", dist));
                }
            }
        }
    }

    public static void shutdown() {
        try {
            messageScheduler.shutdownNow();
        } catch (Throwable ignored) {}
    }
}
