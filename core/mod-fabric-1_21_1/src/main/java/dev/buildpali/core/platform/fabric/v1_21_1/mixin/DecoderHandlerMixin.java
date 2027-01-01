package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.NetworkState;
import net.minecraft.network.handler.DecoderHandler;
import net.minecraft.network.packet.Packet;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

/**
 * Universal safety net for {@link DecoderHandler} — see
 * {@code docs/guides/networking/PACKET_SPECIFICATION.md} §5.
 *
 * <p>Certain third-party mods or extended client protocols append trailing metadata/bytes to standard
 * packets (e.g. extended capabilities, registry remainders, or custom protocol headers). Vanilla's
 * {@code DecoderHandler.decode} fully decodes the packet, then — because unread bytes
 * remain — throws {@code "Packet ... was larger than I expected, found N bytes extra"}
 * and drops the connection.
 *
 * <p><b>Note:</b> the primary fix for the integrated-server packet-framing problem lives in
 * {@code ClientConnectionFramingMixin}, which forces length-prefix framing on local
 * connections so multi-packet buffers never reach this decoder. This mixin remains as a
 * defensive net for any residual per-packet mod overflow and should rarely, if ever, fire.
 *
 * <p>On a single-player integrated server that disconnect stops the server, and the
 * shutdown races the render thread's GLFW teardown: the server thread calls
 * {@code Util.getMeasuringTimeNano()} → {@code glfwGetTime()} after GLFW is gone, which
 * crashes the JVM (EXCEPTION_ACCESS_VIOLATION / NPE in {@code MinecraftServer.waitForTasks})
 * and fails {@code runAllModsClient} with exit value 1.
 *
 * <p>This mixin intercepts that exact {@code new IOException(...)}. It captures the
 * already-decoded {@code packet} local, drains the unread trailing bytes from the input
 * buffer, then forwards the packet via {@code out.add(packet)} — exactly what vanilla does
 * on the success path — and cancels the throw.
 *
 * <p>Both steps are required. Draining is essential because {@link DecoderHandler} is a
 * Netty {@code ByteToMessageDecoder}: any bytes left unread when {@code decode()} returns
 * are retained and prepended to the next frame, so a single un-drained overflow cascades
 * into runaway "N bytes extra" errors on every following packet and desyncs the whole
 * stream. Forwarding is equally essential: merely cancelling without re-adding the packet
 * drops it, which stalls the configuration/join handshake (client hangs at the
 * "Joining world 100%" screen).
 *
 * <p>The decoded packet object is complete regardless of how many trailing bytes remain,
 * so forwarding it is safe for every packet type. Packets that decode cleanly never reach
 * this throw site and are therefore untouched.
 */
@Mixin(value = DecoderHandler.class, priority = 10000)
public class DecoderHandlerMixin {
    @Shadow @Final
    private NetworkState<?> state;

    @Unique
    private static final Logger LOGGER = LogManager.getLogger("buildpali-decoder-handler-mixin");
    @Unique
    private static final Set<String> WARNED_PACKET_TYPES = ConcurrentHashMap.newKeySet();

    @Inject(
        method = "decode",
        at = @At(
            value = "NEW",
            target = "java/io/IOException",
            remap = false
        ),
        cancellable = true,
        locals = LocalCapture.CAPTURE_FAILHARD,
        remap = false
    )
    private void onThrowIOException(
        ChannelHandlerContext ctx, ByteBuf in, List<Object> out, CallbackInfo ci,
        int readableBytesBefore, Packet<?> packet
    ) {
        // Never suppress trailing-bytes disconnects on serverbound (C2S) packets:
        // malformed or oversized client frames must disconnect their sender rather than re-decode trailing bytes.
        if (this.state != null && this.state.side() == NetworkSide.SERVERBOUND) {
            return;
        }
        String packetName = packet.getClass().getSimpleName();
        int extraBytes = in.readableBytes();

        if (WARNED_PACKET_TYPES.add(packetName)) {
            LOGGER.warn(
                "Packet {} left {} unread byte(s) (buffer held {} bytes). Forwarding the decoded "
                    + "packet and letting the ByteToMessageDecoder re-decode the remainder instead "
                    + "of disconnecting. Further occurrences of this packet type are silent.",
                packetName, extraBytes, readableBytesBefore);
        }

        // Forward the fully-decoded packet WITHOUT draining the remainder.
        //
        // On the integrated (local) server connection, packets arrive to DecoderHandler as
        // multi-packet buffers — e.g. a zero-payload BundleDelimiterS2CPacket reports dozens of
        // "extra" bytes that are actually the *following* bundled packets. Draining those bytes
        // would silently discard real packets and desync the stream (server falls behind, chunks
        // never finish loading, eventual disconnect + GLFW shutdown-race crash).
        //
        // DecoderHandler is a Netty ByteToMessageDecoder: because the codec advanced the reader
        // index past this packet and we added an element to `out`, the framework's callDecode loop
        // re-invokes decode() on the leftover, decoding the next packet, and so on until the buffer
        // is empty. So we must NOT skip the remaining bytes — just hand off this packet and cancel
        // the throw.
        out.add(packet);
        ci.cancel();
    }
}
