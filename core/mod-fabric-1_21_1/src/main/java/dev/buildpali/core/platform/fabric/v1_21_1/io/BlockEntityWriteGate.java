package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.core.logic.blockentity.BlockEntityActor;
import dev.buildpali.core.logic.blockentity.BlockEntityPolicy;
import dev.buildpali.core.logic.blockentity.BlockEntityWriteScope;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Puts {@link BlockEntityPolicy} between NBT and a block entity on the platform: the actor of a player, and the NBT
 * converted to the policy's plain tree and back, so every block-entity write asks the one policy the same way.
 */
public final class BlockEntityWriteGate {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-world-io");

    private BlockEntityWriteGate() {}

    /** The actor {@code player} writes as now: an operator with the node, else a player; the AI during an AI run. */
    public static BlockEntityActor actorOf(ServerPlayerEntity player) {
        if (player == null) return BlockEntityActor.PLAYER;
        return BlockEntityWriteScope.actorFor(player.getUuidAsString(), baseActorOf(player));
    }

    /** The player's own standing, without the AI or restore scope: operator with the node, else player. */
    public static BlockEntityActor baseActorOf(ServerPlayerEntity player) {
        if (player == null) return BlockEntityActor.PLAYER;
        boolean privileged = PermissionService.hasPermission(player.getCommandSource(), BlockEntityPolicy.PRIVILEGED_NODE, 2);
        return privileged ? BlockEntityActor.OPERATOR : BlockEntityActor.PLAYER;
    }

    /** What the gate let through: the NBT to read into the block entity, and the parts it took out. */
    public record Admitted(NbtCompound nbt, List<String> blocked) {}

    /**
     * The part of {@code nbt} that {@code actor} may write into a block entity of {@code type} (a registry id such as
     * "minecraft:sign"). {@code nbt} is not changed; when nothing is blocked the same object comes back.
     */
    public static Admitted admit(String type, NbtCompound nbt, BlockEntityActor actor) {
        if (nbt == null || actor == null || actor.trusted()) return new Admitted(nbt, List.of());
        @SuppressWarnings("unchecked")
        Map<String, Object> tree = (Map<String, Object>) toTree(nbt);
        BlockEntityPolicy.Result r = BlockEntityPolicy.filter(type, tree, actor);
        if (!r.changed()) return new Admitted(nbt, List.of());
        LOG.info("Block-entity data blocked for {} ({}): {}", type, actor, r.blocked());
        return new Admitted((NbtCompound) fromTree(r.data()), r.blocked());
    }

    /** The part of an entity's data {@code actor} may place from a clipboard; {@code nbt} null when none of it. */
    public static Admitted admitEntity(NbtCompound nbt, BlockEntityActor actor, boolean fromFile) {
        if (nbt == null || actor == null || actor.trusted()) return new Admitted(nbt, List.of());
        @SuppressWarnings("unchecked")
        Map<String, Object> tree = (Map<String, Object>) toTree(nbt);
        BlockEntityPolicy.Result r = BlockEntityPolicy.filterEntity(tree, actor, fromFile);
        if (!r.changed()) return new Admitted(nbt, List.of());
        LOG.info("Entity data blocked ({}): {}", actor, r.blocked());
        return new Admitted(r.data() == null ? null : (NbtCompound) fromTree(r.data()), r.blocked());
    }

    /**
     * Whether {@code actor} may write data into {@code e} or place it: an entity that can run commands or hold any block's
     * data (a command block minecart, a spawner minecart, a falling block), itself or riding on it, takes a trusted actor.
     */
    public static boolean mayWrite(Entity e, BlockEntityActor actor) {
        return (actor != null && actor.trusted()) || e.streamSelfAndPassengers().noneMatch(Entity::entityDataRequiresOperator);
    }

    static Object toTree(NbtElement e) {
        if (e instanceof NbtCompound c) {
            Map<String, Object> m = new LinkedHashMap<>();
            for (String k : c.getKeys()) m.put(k, toTree(c.get(k)));
            return m;
        }
        if (e instanceof NbtList l) {
            List<Object> out = new ArrayList<>(l.size());
            for (NbtElement x : l) out.add(toTree(x));
            return out;
        }
        if (e instanceof NbtString s) return s.asString();
        return e;
    }

    static NbtElement fromTree(Object o) {
        if (o instanceof Map<?, ?> m) {
            NbtCompound c = new NbtCompound();
            for (Map.Entry<?, ?> e : m.entrySet()) c.put(String.valueOf(e.getKey()), fromTree(e.getValue()));
            return c;
        }
        if (o instanceof List<?> l) {
            NbtList out = new NbtList();
            for (Object x : l) out.add(fromTree(x));
            return out;
        }
        if (o instanceof String s) return NbtString.of(s);
        return ((NbtElement) o).copy();
    }
}
