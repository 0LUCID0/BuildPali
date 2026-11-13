package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import dev.buildpali.core.platform.fabric.v1_21_1.util.ChunkRefDebug;
import net.minecraft.server.world.ChunkHolder;
import net.minecraft.server.world.ServerChunkLoadingManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.world.ChunkTicketManager;
import net.minecraft.util.math.ChunkPos;

/**
 * DEBUG: a chunk whose unload is retried over and over (vanilla retries until the holder is savable: reference count 0
 * and its saving future done) is logged once, with its reference count, saving future, level, tickets and its last
 * loads and releases ({@link ChunkRefDebug}). Written to find the livelock that sometimes hangs the server at
 * "Saving worlds".
 */
@Mixin(ServerChunkLoadingManager.class)
public abstract class ChunkUnloadStallDebugMixin {

    @Unique
    private static final Logger BUILDPALI$LOG = LoggerFactory.getLogger("buildpali-chunkref");
    @Unique
    private static final Map<Long, Integer> BUILDPALI$RETRIES = new ConcurrentHashMap<>();

    @Inject(method = "tryUnloadChunk", at = @At("HEAD"))
    private void buildpali$countRetry(long pos, ChunkHolder holder, CallbackInfo ci) {
        if (!ChunkRefDebug.ON) return;
        int n = BUILDPALI$RETRIES.merge(pos, 1, Integer::sum);
        if (n != 2000) return;
        String tickets;
        try {
            var tm = ((ServerChunkLoadingManager) (Object) this).getTicketManager();
            var m = ChunkTicketManager.class.getDeclaredMethod("getTicket", long.class);
            m.setAccessible(true);
            tickets = String.valueOf(m.invoke(tm, pos));
        } catch (Throwable t) {
            tickets = "? " + t;
        }
        boolean savingDone = false;
        try {
            var f = ChunkHolder.class.getDeclaredField("savingFuture");
            f.setAccessible(true);
            savingDone = ((CompletableFuture<?>) f.get(holder)).isDone();
        } catch (Throwable ignored) { }
        BUILDPALI$LOG.warn("[chunkref] unload of chunk {} retried {} times: refCount={} savingFutureDone={} level={} tickets={}",
            new ChunkPos(pos), n, holder.getRefCount(), savingDone, holder.getLevel(), tickets);
        var events = ChunkRefDebug.events(pos);
        if (events.isEmpty()) BUILDPALI$LOG.warn("[chunkref]   no recorded loads");
        for (String s : events) BUILDPALI$LOG.warn("[chunkref]   {}", s);
    }
}
