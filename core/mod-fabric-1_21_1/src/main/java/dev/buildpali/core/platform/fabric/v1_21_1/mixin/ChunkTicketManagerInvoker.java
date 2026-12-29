package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import net.minecraft.server.world.ChunkTicketManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Reads what keeps a chunk loaded, as text, for the stalled-unload log ({@link ChunkUnloadStallDebugMixin}). */
@Mixin(ChunkTicketManager.class)
public interface ChunkTicketManagerInvoker {

    @Invoker("getTicket")
    String buildpali$getTicket(long pos);
}
