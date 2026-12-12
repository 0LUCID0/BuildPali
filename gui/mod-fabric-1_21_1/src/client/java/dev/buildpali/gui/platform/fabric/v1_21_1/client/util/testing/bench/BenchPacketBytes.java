package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.bench;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.NetworkState;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.BundlePacket;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.state.PlayStateFactories;
import net.minecraft.registry.DynamicRegistryManager;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Counts the bytes the server sends to players while the speed bench measures, by encoding each play packet with the
 * game's own codec: the integrated server's local connection never encodes, so this is the size a real client would get
 * (before compression). Roadmap 1, step 2; only active in a bench run.
 */
public final class BenchPacketBytes {

    private BenchPacketBytes() {}

    private static volatile boolean counting;
    private static volatile NetworkState<ClientPlayPacketListener> state;
    private static final AtomicLong BYTES = new AtomicLong();
    private static final AtomicLong PACKETS = new AtomicLong();
    private static final AtomicLong FAILED = new AtomicLong();

    /** Starts counting from zero; {@code registries} binds the codec (the server's registry manager). */
    public static void start(DynamicRegistryManager registries) {
        if (state == null) state = PlayStateFactories.S2C.bind(RegistryByteBuf.makeFactory(registries));
        BYTES.set(0);
        PACKETS.set(0);
        FAILED.set(0);
        counting = true;
    }

    /** Stops counting; returns bytes, packets and packets that could not be encoded. */
    public static long[] stop() {
        counting = false;
        return new long[]{BYTES.get(), PACKETS.get(), FAILED.get()};
    }

    /** Called for every packet the server sends a player (from the mixin); does nothing unless counting. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void sent(Packet<?> packet) {
        if (!counting || packet == null) return;
        if (packet instanceof BundlePacket<?> bundle) {
            for (Packet<?> p : bundle.getPackets()) sent(p);
            return;
        }
        NetworkState<ClientPlayPacketListener> s = state;
        if (s == null) return;
        ByteBuf buf = Unpooled.buffer();
        try {
            s.codec().encode(buf, (Packet) packet);
            BYTES.addAndGet(buf.readableBytes());
            PACKETS.incrementAndGet();
        } catch (RuntimeException e) {
            FAILED.incrementAndGet();
        } finally {
            buf.release();
        }
    }
}
