package dev.buildpali.core.platform.fabric.v1_21_1.service.history;

import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.history.LiveBlocks;
import dev.buildpali.core.logic.history.PlatformChangeSet;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BiomeEdits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EntityHistory;
import dev.buildpali.core.platform.fabric.v1_21_1.service.LightEdits;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;

/**
 * What the undo steps kept over a restart need of Minecraft: the steps that are not blocks, and whether a block's data is
 * still what the edit put there.
 */
public final class KeptSteps {

    private KeptSteps() {}

    public static void register() {
        PlatformChangeSet.Kinds.register(EntityHistory.KIND, EntityHistory::read);
        PlatformChangeSet.Kinds.register(BiomeEdits.KIND, BiomeEdits::read);
        PlatformChangeSet.Kinds.register(LightEdits.KIND, LightEdits::read);
        LiveBlocks.setSameData(KeptSteps::sameData);
    }

    /** The dimension of that id; an IOException when the server has none. */
    public static ServerWorld world(String id) throws IOException {
        MinecraftServer server = BuildPaliCoreFabricMod.getServer();
        Identifier name = Identifier.tryParse(id);
        ServerWorld world = server == null || name == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, name));
        if (world == null) throw new IOException("There is no dimension " + id);
        return world;
    }

    /** Whether {@code live} holds what the game writes for a block placed with {@code recorded}'s data. */
    private static boolean sameData(Block recorded, Block live) {
        NbtCompound now = data(live);
        if (now == null) return false;
        BlockState state = FabricBlockStates.withProperties(
            Registries.BLOCK.get(Identifier.of(live.getId())).getDefaultState(), live.getProperties());
        MinecraftServer server = BuildPaliCoreFabricMod.getServer();
        if (server == null || !(state.getBlock() instanceof BlockEntityProvider kind)) return false;
        try {
            BlockEntity placed = kind.createBlockEntity(BlockPos.ORIGIN, state);
            if (placed == null) return false;
            NbtCompound given = data(recorded);
            if (given != null) placed.read(given, server.getRegistryManager());
            NbtCompound then = placed.createNbtWithId(server.getRegistryManager());
            ticking(then);
            ticking(now);
            return then.equals(now);
        } catch (RuntimeException e) {   // a mod's block entity that needs its world: not known to be the same
            return false;
        }
    }

    /** Counters that run by themselves. */
    private static void ticking(NbtCompound data) {
        data.remove("TransferCooldown");
        data.remove("Delay");
        data.remove("x");
        data.remove("y");
        data.remove("z");
    }

    private static NbtCompound data(Block block) {
        return block instanceof PlatformBlock p ? p.getBlockEntityNbt() : null;
    }
}
