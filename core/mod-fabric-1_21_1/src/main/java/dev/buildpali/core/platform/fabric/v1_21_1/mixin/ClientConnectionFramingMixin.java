package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import io.netty.channel.ChannelInboundHandler;
import io.netty.channel.ChannelOutboundHandler;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.handler.PacketSizeLogger;
import net.minecraft.network.handler.SizePrepender;
import net.minecraft.network.handler.SplitterHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Forces real length-prefix framing on integrated (local) server connections.
 *
 * <p>Vanilla optimises local connections by skipping packet framing: {@code getPrepender(true)}
 * returns a {@code NoopOutboundHandler} (no length prefix) and {@code getSplitter(logger, true)}
 * returns a no-op, relying purely on Netty {@code LocalChannel} message boundaries to separate
 * packets. In this dev/mod runtime those message boundaries get coalesced — multiple packets
 * arrive in a single {@code ByteBuf} — and because there is no splitter to re-frame them,
 * {@code DecoderHandler} receives multi-packet buffers. Vanilla's decoder asserts exactly one
 * packet per buffer and throws
 * {@code "Packet ... was larger than I expected, found N bytes extra"}, dropping the connection.
 * On a single-player integrated server that disconnect stops the server and races the render
 * thread's GLFW teardown, crashing the JVM (the {@code runAllModsClient} exit-1 failure).
 *
 * <p>By always returning the real {@link SizePrepender} / {@link SplitterHandler} (as used by
 * genuine network connections), every packet is length-prefixed on send and re-framed one-by-one
 * on receive, so the decoder always sees exactly one packet — eliminating the overflow at its
 * source. Real network connections already use these handlers, so only the local path changes.
 */
@Mixin(ClientConnection.class)
public class ClientConnectionFramingMixin {
    @Unique
    private static final Logger LOGGER = LogManager.getLogger("buildpali-connection-framing");
    @Unique
    private static volatile boolean loggedOnce = false;

    @Unique
    private static void buildpali$logOnce() {
        if (!loggedOnce) {
            loggedOnce = true;
            LOGGER.debug("Forcing length-prefix packet framing on local connections "
                + "(NoopOutboundHandler/no-split replaced with SizePrepender/SplitterHandler).");
        }
    }

    @Inject(method = "getPrepender", at = @At("HEAD"), cancellable = true, require = 0)
    private static void buildpali$forcePrepender(boolean local, CallbackInfoReturnable<ChannelOutboundHandler> cir) {
        if (local) {
            buildpali$logOnce();
            cir.setReturnValue(new SizePrepender());
        }
    }

    @Inject(method = "getSplitter", at = @At("HEAD"), cancellable = true, require = 0)
    private static void buildpali$forceSplitter(PacketSizeLogger logger, boolean local,
                                                CallbackInfoReturnable<ChannelInboundHandler> cir) {
        if (local) {
            buildpali$logOnce();
            cir.setReturnValue(new SplitterHandler(logger));
        }
    }
}
