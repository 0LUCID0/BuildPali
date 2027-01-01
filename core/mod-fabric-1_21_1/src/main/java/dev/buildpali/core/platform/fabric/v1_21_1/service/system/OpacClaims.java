package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;

/**
 * Asks Open Parties and Claims whose land a block is on, through its public API: it does not answer the Common Protection
 * API that {@link FabricLandProtectionService} asks the other claim mods with.
 *
 * <p>Checked against Open Parties and Claims 0.34.1 (LGPL-3.0). The calls only ask ("should this be prevented?") and keep
 * no rules of their own but one: on the server thread, like every block write they stand before. When a method is missing
 * the claims cannot be told apart, so nothing is guessed: {@link #connected()} is false and who manages the server is told.</p>
 */
public final class OpacClaims {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-protection");
    private static final String MOD = "openpartiesandclaims";
    private static final Calls CALLS = lookUp();

    private OpacClaims() {}

    private record Calls(Method api, Method protection, Method hasChunkAccess, Method onBreak, Method onPlace) {}

    private static Calls lookUp() {
        if (!FabricLoader.getInstance().isModLoaded(MOD)) return null;
        try {
            Class<?> api = Class.forName("xaero.pac.common.server.api.OpenPACServerAPI");
            Method protection = api.getMethod("getChunkProtection");
            Class<?> chunks = protection.getReturnType();
            return new Calls(api.getMethod("get", MinecraftServer.class), protection,
                returnsBoolean(chunks.getMethod("hasChunkAccess", Entity.class, Identifier.class, int.class, int.class)),
                returnsBoolean(chunks.getMethod("onBlockInteraction", Entity.class, Hand.class, ItemStack.class, ServerWorld.class,
                    BlockPos.class, Direction.class, boolean.class, boolean.class, boolean.class)),
                returnsBoolean(chunks.getMethod("onEntityPlaceBlock", BlockState.class, Entity.class, ServerWorld.class, BlockPos.class)));
        } catch (ReflectiveOperationException | LinkageError e) {
            LOG.warn("Open Parties and Claims is installed but its claims cannot be asked for: {}", e.toString());
            return null;
        }
    }

    private static Method returnsBoolean(Method m) throws NoSuchMethodException {
        if (m.getReturnType() != boolean.class) throw new NoSuchMethodException(m + " does not return boolean");
        return m;
    }

    /** Whether the mod is there and its claims can be asked for. */
    public static boolean connected() {
        return CALLS != null;
    }

    /** What {@code player} may change in {@code world}; null when the mod is not {@link #connected()}. */
    static Claims of(ServerWorld world, ServerPlayerEntity player) {
        return CALLS == null ? null : new Claims(world, player);
    }

    /** One player's answers in one world, the chunk asked last kept: an edit asks for its blocks chunk by chunk. */
    static final class Claims {
        private final ServerWorld world;
        private final ServerPlayerEntity player;
        private final Identifier dimension;
        private final Object protection;
        private Seen last;

        private record Seen(int x, int z, boolean open) {}

        private Claims(ServerWorld world, ServerPlayerEntity player) {
            this.world = world;
            this.player = player;
            this.dimension = world.getRegistryKey().getValue();
            this.protection = ask(CALLS.protection(), ask(CALLS.api(), null, world.getServer()));
        }

        /** Nothing in the chunk is kept from the player: it is theirs or shared with them, or protects nothing. */
        private boolean open(int chunkX, int chunkZ) {
            Seen seen = last;
            if (seen == null || seen.x() != chunkX || seen.z() != chunkZ) {
                last = seen = new Seen(chunkX, chunkZ, (boolean) ask(CALLS.hasChunkAccess(), protection, player, dimension, chunkX, chunkZ));
            }
            return seen.open();
        }

        boolean canModify(BlockPos pos) {
            return open(pos.getX() >> 4, pos.getZ() >> 4)
                || !(boolean) ask(CALLS.onBreak(), protection, player, Hand.MAIN_HAND, ItemStack.EMPTY, world, pos, Direction.UP, true, false, false)
                && !(boolean) ask(CALLS.onPlace(), protection, null, player, world, pos);
        }

        boolean mayProtect(int minX, int minZ, int maxX, int maxZ) {
            for (int x = minX >> 4; x <= maxX >> 4; x++)
                for (int z = minZ >> 4; z <= maxZ >> 4; z++) if (!open(x, z)) return true;
            return false;
        }

        private static Object ask(Method m, Object on, Object... with) {
            try {
                return m.invoke(on, with);
            } catch (ReflectiveOperationException e) {   // no answer is no permission: the edit ends with this error
                throw new IllegalStateException("Open Parties and Claims did not answer " + m.getName(), e.getCause() != null ? e.getCause() : e);
            }
        }
    }
}
