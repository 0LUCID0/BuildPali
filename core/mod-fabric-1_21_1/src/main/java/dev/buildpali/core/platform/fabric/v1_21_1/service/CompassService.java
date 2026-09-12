package dev.buildpali.core.platform.fabric.v1_21_1.service;
import java.util.concurrent.Executors;
import net.minecraft.server.MinecraftServer;


import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class CompassService {

    private static final Map<UUID, Boolean> compassEnabled = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> compassLastMessageAt = new ConcurrentHashMap<>();
    private static final Map<UUID, String> compassLastMessageContent = new ConcurrentHashMap<>();
    private static final Map<UUID, PendingMessage> compassPendingMessages = new ConcurrentHashMap<>();
    private static final Map<UUID, ScheduledFuture<?>> compassPendingFutures = new ConcurrentHashMap<>();

    private static final class PendingMessage {
        final String key;
        final Object[] args;
        PendingMessage(String key, Object... args) {
            this.key = key;
            this.args = args;
        }
    }

    // Scheduled executor to debounce rapid messages per-player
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

    public static void sendCompassMessage(ServerPlayerEntity player, String key, Object... args) {
        if (player == null) return;
        try {
            StringBuilder sbc = new StringBuilder();
            sbc.append(key);
            if (args != null) {
                for (int i = 0; i + 1 < args.length; i += 2) {
                    sbc.append('|').append(Objects.toString(args[i], "")).append('=').append(Objects.toString(args[i+1], ""));
                }
            }
            String contentSig = sbc.toString();
            long now = System.currentTimeMillis();
            long cooldown = 1000L; // default 1s
            try {
                cooldown = Long.parseLong(System.getProperty("bp.nav.cooldown_ms", "1000"));
            } catch (Throwable ignored) {}
            UUID id = player.getUuid();
            String lastContent = compassLastMessageContent.get(id);
            if (lastContent != null && lastContent.equals(contentSig)) return;
            PendingMessage pending = compassPendingMessages.get(id);
            if (pending != null) {
                StringBuilder pbs = new StringBuilder();
                pbs.append(pending.key);
                if (pending.args != null) {
                    for (int i = 0; i + 1 < pending.args.length; i += 2) {
                        pbs.append('|').append(Objects.toString(pending.args[i], "")).append('=').append(Objects.toString(pending.args[i+1], ""));
                    }
                }
                if (pbs.toString().equals(contentSig)) return;
            }
            long last = compassLastMessageAt.getOrDefault(id, 0L);
            if (last > 0 && now - last < cooldown) {
                compassPendingMessages.put(id, new PendingMessage(key, args));
                ScheduledFuture<?> prev = compassPendingFutures.get(id);
                if (prev != null) prev.cancel(false);
                long delay = cooldown - (now - last);
                long scheduleDelay = Math.max(20L, delay);
                ScheduledFuture<?> fut = messageScheduler.schedule(() -> {
                    try {
                        PendingMessage pm = compassPendingMessages.remove(id);
                        compassPendingFutures.remove(id);
                        if (pm == null) return;
                        StringBuilder sb = new StringBuilder();
                        sb.append(pm.key);
                        if (pm.args != null) {
                            for (int i = 0; i + 1 < pm.args.length; i += 2) {
                                sb.append('|').append(Objects.toString(pm.args[i], "")).append('=').append(Objects.toString(pm.args[i+1], ""));
                            }
                        }
                        String pmContent = sb.toString();
                        try {
                            MinecraftServer srv = BuildPaliCoreFabricMod.getServer();
                            if (srv != null) {
                                srv.execute(() -> {
                                    try {
                                        ServerPlayerEntity p = srv.getPlayerManager().getPlayer(id);
                                        if (p != null) {
                                            p.sendMessage(LocalizationService.msg(pm.key, pm.args), false);
                                            compassLastMessageAt.put(id, System.currentTimeMillis());
                                            compassLastMessageContent.put(id, pmContent);
                                        }
                                    } catch (Throwable ignored) {}
                                });
                            } else {
                                ServerPlayerEntity fallbackPlayer = player;
                                if (fallbackPlayer != null) {
                                    fallbackPlayer.sendMessage(LocalizationService.msg(pm.key, pm.args), false);
                                    compassLastMessageAt.put(id, System.currentTimeMillis());
                                    compassLastMessageContent.put(id, pmContent);
                                }
                            }
                        } catch (Throwable t) {
                            try {
                                if (player != null) {
                                    player.sendMessage(LocalizationService.msg(pm.key, pm.args), false);
                                    compassLastMessageAt.put(id, System.currentTimeMillis());
                                    compassLastMessageContent.put(id, pmContent);
                                }
                            } catch (Throwable ignored) {}
                        }
                    } catch (Throwable ignored) {}
                }, scheduleDelay, TimeUnit.MILLISECONDS);
                compassPendingFutures.put(id, fut);
                return;
            }
            compassLastMessageAt.put(id, now);
            compassLastMessageContent.put(id, contentSig);
            player.sendMessage(LocalizationService.msg(key, args), false);
        } catch (Throwable ignored) {}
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
                    String dir = dx == 0 && dz == 0 ? "here" : (Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "east" : "west") : (dz > 0 ? "south" : "north"));
                    sendCompassMessage(player, "msg.compass.selection_center", "x", String.valueOf(cx), "y", String.valueOf(cy), "z", String.valueOf(cz), "dir", LocalizationService.getLocalizedString("msg.compass.dir." + dir), "dist", String.format(java.util.Locale.ROOT, "%.1f", dist));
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
