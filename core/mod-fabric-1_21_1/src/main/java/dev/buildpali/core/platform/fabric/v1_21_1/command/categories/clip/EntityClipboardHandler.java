package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.EntityClipboard;
import dev.buildpali.core.logic.clipboard.EntityClipboard.EntityEntry;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles capturing and pasting entities associated with clipboard operations.
 */
public final class EntityClipboardHandler {
    private EntityClipboardHandler() {}

    /**
     * Captures entities from the current selection into EntityClipboard.
     */
    public static void captureEntities(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return;
        String playerId = player.getUuidAsString();

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null || !sel.isComplete()) return;

        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();

        ServerWorld world = player.getServerWorld();
        Box box = new Box(
            min.getX(), min.getY(), min.getZ(),
            max.getX() + 1, max.getY() + 1, max.getZ() + 1);

        List<Entity> entities = world.getEntitiesByClass(Entity.class, box,
            e -> !(e instanceof PlayerEntity));

        List<EntityEntry> entries = new ArrayList<>();
        BlockPos3i origin = new BlockPos3i(
            player.getBlockX(), player.getBlockY(), player.getBlockZ());

        for (Entity e : entities) {
            String typeId = Registries.ENTITY_TYPE.getId(e.getType()).toString();
            double wx = e.getX(), wy = e.getY(), wz = e.getZ();
            int bx = (int)Math.floor(wx), by = (int)Math.floor(wy), bz = (int)Math.floor(wz);
            BlockPos3i rel = new BlockPos3i(bx - origin.getX(), by - origin.getY(), bz - origin.getZ());

            NbtCompound nbt = new NbtCompound();
            e.writeNbt(nbt);
            Map<String, Object> nbtMap = nbtToMap(nbt);

            entries.add(new EntityEntry(typeId, rel, wx - bx, wy - by, wz - bz, nbtMap));
        }

        EntityClipboard.set(playerId, entries);
    }

    /**
     * Spawns entities stored in EntityClipboard at the current paste position.
     */
    public static void pasteEntities(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return;
        String playerId = player.getUuidAsString();

        List<EntityEntry> entries = EntityClipboard.get(playerId);
        if (entries.isEmpty()) return;

        ServerWorld world = player.getServerWorld();
        BlockPos3i pasteOrigin = new BlockPos3i(
            player.getBlockX(), player.getBlockY(), player.getBlockZ());

        for (EntityEntry e : entries) {
            try {
                Identifier typeId = Identifier.of(e.typeId);
                EntityType<?> type = Registries.ENTITY_TYPE.get(typeId);
                if (type == null) continue;

                double wx = pasteOrigin.getX() + e.relativePos.getX() + e.offsetX;
                double wy = pasteOrigin.getY() + e.relativePos.getY() + e.offsetY;
                double wz = pasteOrigin.getZ() + e.relativePos.getZ() + e.offsetZ;

                Entity entity = type.create(world);
                if (entity == null) continue;
                entity.setPosition(wx, wy, wz);
                world.spawnEntity(entity);
            } catch (Exception ex) {
                // skip unknown entity types
            }
        }
    }

    /**
     * Converts a Minecraft NbtCompound to a plain Map (shallow).
     */
    private static Map<String, Object> nbtToMap(NbtCompound nbt) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (String key : nbt.getKeys()) {
            NbtElement el = nbt.get(key);
            if (el != null) map.put(key, el.asString());
        }
        return map;
    }
}