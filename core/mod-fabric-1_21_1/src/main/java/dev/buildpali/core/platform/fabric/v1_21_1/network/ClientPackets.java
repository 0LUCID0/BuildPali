package dev.buildpali.core.platform.fabric.v1_21_1.network;

import dev.buildpali.core.logic.util.HeldInOrder;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionFilter;
import dev.buildpali.core.logic.network.RateLimiter;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.ToIntFunction;

/**
 * The one way in for what clients send: each packet is registered with who may send it and how many, so a handler never
 * runs for a player without permission or for a flood. A receiver registered elsewhere fails staticAudit.
 */
public final class ClientPackets {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-packets");
    private static final long WARN_EVERY_MS = 60_000L;

    /**
     * Who may send a packet.
     *
     * @param node the permission node it takes (else operator level 2), or null when {@code reason} says why there is none
     */
    public record Access(String node, String reason) {
        /** Only a player with {@code node}; the handler isn't called for others. */
        public static Access needs(String node) {
            return new Access(node, "");
        }

        /** The packet carries several actions: {@code owner} names the class that asks for a node for each. */
        public static Access perAction(String owner) {
            return new Access(null, "each action's node: " + owner);
        }

        /** Anybody: it changes nothing but what the server keeps for the sender. */
        public static Access own(String what) {
            return new Access(null, "the sender's own " + what);
        }
    }

    /** One registered packet and its limits, for the check that every packet has them. */
    public record Registered(CustomPayload.Id<?> id, Access access, int burst, double perSecond) {}

    private static final Map<String, Registered> ALL = new LinkedHashMap<>();
    private static final Map<String, RateLimiter> LIMITS = new LinkedHashMap<>();
    /** When each player was last logged as sending too many. Server thread only. */
    private static final Map<UUID, Long> WARNED = new LinkedHashMap<>();

    /** What players sent after a question whose answer changes their selection: an edit sent next means the new one. */
    private static final HeldInOrder<UUID> HELD = new HeldInOrder<>(200);

    private ClientPackets() {}

    /** From now on {@code player}'s packets wait, until {@link #answered}; server thread only. */
    public static void awaitAnswer(UUID player) {
        HELD.begin(player);
    }

    /** The awaited selection was applied: what waited is done now. */
    public static void answered(UUID player) {
        HELD.settled(player);
    }

    /** A failed selection must not release edits onto the original region. */
    public static boolean answerFailed(UUID player) {
        return HELD.failed(player);
    }

    /** The packets registered so far. */
    public static Collection<Registered> all() {
        return ALL.values();
    }

    /** Registers {@code id}: at most {@code burst} at once and {@code perSecond} after that, for each player. */
    public static <T extends CustomPayload> void register(CustomPayload.Id<T> id, PacketCodec<? super RegistryByteBuf, T> codec,
                                                   Access access, int burst, double perSecond,
                                                   BiConsumer<ServerPlayerEntity, T> handler) {
        register(id, codec, access, burst, perSecond, payload -> 1, handler);
    }

    /** As above; {@code cost} says how much of the limit one packet takes (a heavy request more than 1). */
    public static <T extends CustomPayload> void register(CustomPayload.Id<T> id, PacketCodec<? super RegistryByteBuf, T> codec,
                                                   Access access, int burst, double perSecond, ToIntFunction<T> cost,
                                                   BiConsumer<ServerPlayerEntity, T> handler) {
        String name = id.id().toString();
        RateLimiter limit = new RateLimiter(burst, perSecond);
        ALL.put(name, new Registered(id, access, burst, perSecond));
        LIMITS.put(name, limit);
        PayloadTypeRegistry.playC2S().register(id, codec);
        ServerPlayNetworking.registerGlobalReceiver(id, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            if (player == null || player.getServer() == null) return;
            player.getServer().execute(() -> {
                if (player.isDisconnected()) return;
                if (!limit.take(player.getUuid(), cost.applyAsInt(payload), System.nanoTime() / 1_000_000L)) {
                    tooMany(player, name);
                    return;
                }
                if (access.node() != null && !PermissionService.mayUse(player, access.node())) {
                    LOG.debug("{} from {} refused: no {}", name, player.getName().getString(), access.node());
                    return;
                }
                if (HELD.isFull(player.getUuid())) {
                    tooMany(player, name);
                    return;
                }
                Runnable handle = () -> {
                    try {
                        handler.accept(player, payload);
                    } catch (Exception e) {
                        LOG.warn("Could not handle {} from {}", name, player.getName().getString(), e);
                    }
                };
                if (payload instanceof EditorActionPayload asked && SelectionFilter.ACTION.equals(asked.action())
                    && HELD.mayReplace(player.getUuid())) handle.run();
                else HELD.run(player.getUuid(), handle);
            });
        });
    }

    /** Forgets a player who left when they leave. */
    public static void registerForgetting() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.getPlayer().getUuid();
            for (RateLimiter limit : LIMITS.values()) limit.forget(id);
            WARNED.remove(id);
            HELD.forget(id);
            dev.buildpali.core.platform.fabric.v1_21_1.service.ServerEditorActionHandler.forgetPlayer(id);
        });
    }

    private static void tooMany(ServerPlayerEntity player, String name) {
        long now = System.currentTimeMillis();
        Long last = WARNED.get(player.getUuid());
        if (last != null && now - last < WARN_EVERY_MS) return;
        WARNED.put(player.getUuid(), now);
        LOG.warn("{} sends {} faster than allowed; the ones over the limit are dropped", player.getName().getString(), name);
    }
}
