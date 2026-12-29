package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.logic.util.InputDepth;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;

import dev.buildpali.core.platform.fabric.v1_21_1.io.BlockEntityWriteGate;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.network.NbtEditPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.NbtViewPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The GUI's NBT editor on the server: sends a block entity's or entity's NBT, and merges an edit
 * into it the way vanilla's /data merge does (keys given replace, others stay; a block entity
 * keeps its type and place, an entity its UUID). Needs buildpali.edit. Not in the edit history,
 * as /data isn't.
 */
public final class NbtEdit {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-editor-actions");

    private NbtEdit() {}

    public static void handle(ServerPlayerEntity player, String target, String snbt) {
        if (player == null) return;
        String t = target == null ? "" : target.trim();
        if (!PermissionService.hasPermission(player.getCommandSource(), "buildpali.edit", 2)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_permission"), false);
            reply(player, t, "");
            return;
        }
        boolean edit = snbt != null && !snbt.isBlank();
        ServerWorld world = (ServerWorld) player.getWorld();
        try {
            NbtCompound shown;
            if (t.startsWith("block:")) {
                String[] c = t.substring(6).split(",");
                BlockPos pos = new BlockPos(Integer.parseInt(c[0].trim()), Integer.parseInt(c[1].trim()), Integer.parseInt(c[2].trim()));
                BlockEntity be = world.isChunkLoaded(pos) ? world.getBlockEntity(pos) : null;
                if (be == null) {
                    player.sendMessage(BuildPaliCoreFabricMod.msg("msg.nbt.no_block_entity"), false);
                    reply(player, t, "");
                    return;
                }
                var registries = world.getRegistryManager();
                if (edit && isProtected(player, world, pos)) edit = false;
                if (edit) {
                    NbtCompound now = be.createNbtWithIdentifyingData(registries);
                    NbtCompound keep = now.copy();
                    now.copyFrom(StringNbtReader.parse(InputDepth.checkNbt(snbt)));
                    for (String k : new String[]{"id", "x", "y", "z"}) {
                        if (keep.contains(k)) now.put(k, keep.get(k));
                    }
                    // the block-entity policy sees the whole merged result, as placing it would
                    BlockEntityWriteGate.Admitted admitted = BlockEntityWriteGate.admit(
                        String.valueOf(Registries.BLOCK_ENTITY_TYPE.getId(be.getType())), now,
                        BlockEntityWriteGate.actorOf(player));
                    if (!admitted.blocked().isEmpty()) {
                        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.nbt.blocked",
                            "count", String.valueOf(admitted.blocked().size()),
                            "first", admitted.blocked().get(0)), false);
                    }
                    be.read(admitted.nbt(), registries);
                    be.markDirty();
                    BlockState st = world.getBlockState(pos);
                    world.updateListeners(pos, st, st, Block.NOTIFY_ALL);
                }
                shown = be.createNbt(registries);
            } else if (t.startsWith("entity:")) {
                Entity e = world.getEntity(UUID.fromString(t.substring(7).trim()));
                if (e == null || e instanceof PlayerEntity) {
                    player.sendMessage(BuildPaliCoreFabricMod.msg(e == null ? "msg.nbt.no_entity" : "msg.nbt.player"), false);
                    reply(player, t, "");
                    return;
                }
                if (edit && !BlockEntityWriteGate.mayWrite(e, BlockEntityWriteGate.actorOf(player))) {
                    player.sendMessage(BuildPaliCoreFabricMod.msg("msg.nbt.blocked", "count", "1",
                        "first", String.valueOf(Registries.ENTITY_TYPE.getId(e.getType()))), false);
                    edit = false;
                }
                if (edit && isProtected(player, world, e.getBlockPos())) edit = false;
                if (edit) {
                    UUID id = e.getUuid();
                    NbtCompound now = e.writeNbt(new NbtCompound());
                    now.copyFrom(StringNbtReader.parse(InputDepth.checkNbt(snbt)));
                    now.putUuid("UUID", id);
                    e.readNbt(now);
                }
                shown = e.writeNbt(new NbtCompound());
                shown.remove("UUID");
            } else {
                return;
            }
            String text = shown.toString();
            if (text.length() > NbtEditPayload.MAX_SNBT) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.nbt.too_big", "length", String.valueOf(text.length())), false);
                text = "";
            }
            if (edit) player.sendMessage(BuildPaliCoreFabricMod.msg("msg.nbt.applied"), false);
            reply(player, t, text);
        } catch (Exception ex) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", ex), false);
            reply(player, t, "");
        }
    }

    /** Whether land protection keeps {@code player} from changing {@code pos}; they are told. */
    private static boolean isProtected(ServerPlayerEntity player, ServerWorld world, BlockPos pos) {
        if (FabricLandProtectionService.checkerFor(world, player).canModify(pos.getX(), pos.getY(), pos.getZ())) return false;
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.protection.skipped_blocks", "count", "1"), false);
        return true;
    }

    private static void reply(ServerPlayerEntity player, String target, String snbt) {
        try {
            ServerPlayNetworking.send(player, new NbtViewPayload(target, snbt));
        } catch (Exception failure) {
            LOG.debug("Could not send the NBT view", failure);
        }
    }
}
