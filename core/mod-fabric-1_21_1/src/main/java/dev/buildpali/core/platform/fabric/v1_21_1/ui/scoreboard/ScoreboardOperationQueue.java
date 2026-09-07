package dev.buildpali.core.platform.fabric.v1_21_1.ui.scoreboard;

import net.minecraft.server.MinecraftServer;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Manages player-specific sequential execution of scoreboard updates on Minecraft server main thread.
 */
public final class ScoreboardOperationQueue {
    private final MinecraftServer server;
    private final Map<String, ConcurrentLinkedQueue<Runnable>> playerOperationQueues = new ConcurrentHashMap<>();
    private final Map<String, AtomicBoolean> playerProcessingFlags = new ConcurrentHashMap<>();

    public ScoreboardOperationQueue(MinecraftServer server) {
        this.server = server;
    }

    public void queueScoreboardOperation(String playerId, Runnable operation) {
        ConcurrentLinkedQueue<Runnable> queue = playerOperationQueues.computeIfAbsent(
            playerId, k -> new ConcurrentLinkedQueue<>()
        );
        AtomicBoolean processing = playerProcessingFlags.computeIfAbsent(
            playerId, k -> new AtomicBoolean(false)
        );

        queue.offer(operation);

        if (processing.compareAndSet(false, true)) {
            processNextOperation(playerId);
        }
    }

    private void processNextOperation(String playerId) {
        server.execute(() -> {
            ConcurrentLinkedQueue<Runnable> queue = playerOperationQueues.get(playerId);
            AtomicBoolean processing = playerProcessingFlags.get(playerId);

            if (queue == null || processing == null) return;

            Runnable operation = queue.poll();
            if (operation != null) {
                try {
                    operation.run();
                } catch (Exception ignored) {
                }

                if (!queue.isEmpty()) {
                    processNextOperation(playerId);
                } else {
                    processing.set(false);
                }
            } else {
                processing.set(false);
            }
        });
    }

    public void removePlayer(String playerId) {
        playerOperationQueues.remove(playerId);
        playerProcessingFlags.remove(playerId);
    }

    public void clear() {
        playerOperationQueues.clear();
        playerProcessingFlags.clear();
    }
}