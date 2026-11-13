package dev.buildpali.core.platform.fabric.v1_21_1.service;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;

import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;

/**
 * Where a player's editor camera is, for the chunks the server sends them. While the camera flies away from the
 * player, the game would keep loading and sending only the chunks round the player, and the viewport showed empty
 * ground where the camera looked. With a camera here, the chunk loading manager (ServerChunkLoadingManagerCameraMixin)
 * centres the player's chunk tickets, their sent chunks and the client's chunk centre on the camera instead; a ticket
 * keeps the player's own chunk loaded meanwhile. No camera: everything is the player's again.
 */
public final class EditorCameraChunks {

    /** Keeps the player's own chunks loaded while their camera is elsewhere (removed when it comes back). */
    private static final ChunkTicketType<ChunkPos> PLAYER_KEPT =
        ChunkTicketType.create("buildpali_editor_player", Comparator.comparingLong(ChunkPos::toLong));
    private static final int PLAYER_KEPT_RADIUS = 2;

    private record Camera(ChunkPos chunk, ChunkPos keptAt) {}

    private static final Map<UUID, Camera> CAMERAS = new ConcurrentHashMap<>();

    private EditorCameraChunks() {}

    /** The chunk the player's editor camera is in, or null when they have none (or it is in their own chunk). */
    public static ChunkPos cameraChunk(ServerPlayerEntity player) {
        Camera c = CAMERAS.get(player.getUuid());
        return c == null ? null : c.chunk();
    }

    /** The camera's section (at the player's height), or null. */
    public static ChunkSectionPos cameraSection(ServerPlayerEntity player) {
        ChunkPos c = cameraChunk(player);
        return c == null ? null : ChunkSectionPos.from(c, ChunkSectionPos.getSectionCoord(player.getBlockY()));
    }

    /** The player's camera moved to {@code chunk} (null: it is gone); the chunks they get follow now. */
    public static void set(ServerPlayerEntity player, ChunkPos chunk) {
        if (!(player.getWorld() instanceof ServerWorld world)) return;
        var cm = world.getChunkManager();
        Camera old = CAMERAS.remove(player.getUuid());
        if (old != null) cm.removeTicket(PLAYER_KEPT, old.keptAt(), PLAYER_KEPT_RADIUS, old.keptAt());
        if (chunk != null && !chunk.equals(player.getChunkPos())) {
            ChunkPos kept = player.getChunkPos();
            cm.addTicket(PLAYER_KEPT, kept, PLAYER_KEPT_RADIUS, kept);
            CAMERAS.put(player.getUuid(), new Camera(chunk, kept));
        }
        cm.updatePosition(player);
    }

    /** Each tick: a player whose camera is away and who moved to another chunk has their kept chunks moved with them. */
    public static void followPlayers(MinecraftServer server) {
        if (CAMERAS.isEmpty()) return;
        for (var e : CAMERAS.entrySet()) {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(e.getKey());
            if (p == null || !(p.getWorld() instanceof ServerWorld world)) continue;
            Camera c = e.getValue();
            ChunkPos now = p.getChunkPos();
            if (now.equals(c.keptAt())) continue;
            var cm = world.getChunkManager();
            cm.removeTicket(PLAYER_KEPT, c.keptAt(), PLAYER_KEPT_RADIUS, c.keptAt());
            cm.addTicket(PLAYER_KEPT, now, PLAYER_KEPT_RADIUS, now);
            e.setValue(new Camera(c.chunk(), now));
        }
    }

    /** A player left: their camera goes, with its ticket. */
    public static void forget(ServerPlayerEntity player) {
        Camera old = CAMERAS.remove(player.getUuid());
        if (old != null && player.getWorld() instanceof ServerWorld world) {
            world.getChunkManager().removeTicket(PLAYER_KEPT, old.keptAt(), PLAYER_KEPT_RADIUS, old.keptAt());
            world.getChunkManager().updatePosition(player);   // the player's own chunks again
        }
    }
}
