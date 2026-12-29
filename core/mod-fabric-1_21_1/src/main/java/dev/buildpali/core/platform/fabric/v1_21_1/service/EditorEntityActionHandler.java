package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;
import dev.buildpali.core.logic.util.InputDepth;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.network.EditorActionPayload;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.SummonCommand;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Handles editor entity operations (summon, count, remove).
 */
final class EditorEntityActionHandler {
    private EditorEntityActionHandler() {}

    private static boolean entityMatches(Entity e, String filter) {
        if (e instanceof PlayerEntity) return false;
        SpawnGroup group = e.getType().getSpawnGroup();
        return switch (filter) {
            case "monsters" -> group == SpawnGroup.MONSTER;
            case "animals" -> group == SpawnGroup.CREATURE
                || group == SpawnGroup.AMBIENT || group == SpawnGroup.AXOLOTLS
                || group == SpawnGroup.WATER_CREATURE || group == SpawnGroup.WATER_AMBIENT
                || group == SpawnGroup.UNDERGROUND_WATER_CREATURE;
            case "items" -> e instanceof ItemEntity;
            case "displays" -> e instanceof DisplayEntity;
            default -> true;
        };
    }

    static void handleEntity(ServerPlayerEntity player, String action, EditorActionPayload p) {
        var server = player.getServer();
        if (server == null) return;
        String kind = p.brushType() == null || p.brushType().isBlank() ? "all" : p.brushType().trim();
        BlockPos center = p.center() != null && !p.center().equals(BlockPos.ORIGIN) ? p.center() : player.getBlockPos();
        if ("entity_summon".equals(action)) {
            Identifier typeId = Identifier.tryParse(kind);
            if (typeId == null || !Registries.ENTITY_TYPE.containsId(typeId)
                    || !Registries.ENTITY_TYPE.get(typeId).isSummonable()) return;
            // the player's /summon, called rather than typed: the new entity is needed for the history
            if (!player.hasPermissionLevel(2)) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_permission"), false);
                return;
            }
            if (!FabricLandProtectionService.mayPlace(player, center)) return;
            String nbt = p.block() == null ? "" : p.block().trim();
            try {
                Entity e = SummonCommand.summon(player.getCommandSource(), Registries.ENTITY_TYPE.getEntry(typeId).orElseThrow(),
                    Vec3d.ofBottomCenter(center), nbt.isEmpty() ? new NbtCompound() : StringNbtReader.parse(InputDepth.checkNbt(nbt)), nbt.isEmpty());
                EntityHistory.Change placed = new EntityHistory.Change(e.getUuid(), null, EntityHistory.snapshot(e));
                if (placed.after() != null) EntityHistory.record(player, "Summon entity", List.of(placed));
                player.sendMessage(Text.translatable("commands.summon.success", e.getDisplayName()), false);
            } catch (CommandSyntaxException e) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", e), false);
            }
            return;
        }
        if (!Set.of("all", "monsters", "animals", "items", "displays").contains(kind)) return;
        Box box;
        Predicate<Entity> inside;
        boolean inSelection = "sel".equals(p.block());
        int radius = Math.max(1, Math.min(256, p.amount()));
        if (inSelection) {
            SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
            if (sel == null || !sel.isComplete()) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_selection"), false);
                return;
            }
            BlockPos3i mn = sel.getMin(), mx = sel.getMax();
            box = new Box(mn.getX(), mn.getY(), mn.getZ(), mx.getX() + 1, mx.getY() + 1, mx.getZ() + 1);
            inside = e -> true;
        } else {
            Vec3d c = Vec3d.ofCenter(center);
            box = new Box(center).expand(radius);
            inside = e -> e.squaredDistanceTo(c) <= (double) radius * radius;
        }
        List<Entity> found = ((ServerWorld) player.getWorld())
            .getOtherEntities(null, box, e -> inside.test(e) && entityMatches(e, kind));
        String filterName = BuildPaliCoreFabricMod.getLocalizedString("msg.entity.filter." + kind);
        String where = inSelection ? BuildPaliCoreFabricMod.getLocalizedString("msg.entity.where.sel")
            : BuildPaliCoreFabricMod.getLocalizedString("msg.entity.where.radius", "radius", String.valueOf(radius));
        if ("entity_remove".equals(action)) {
            int removed = EntityHistory.remove(player, found, "Remove entities");
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.entity.removed", "count", String.valueOf(removed),
                "filter", filterName, "where", where), false);
            return;
        }
        Map<EntityType<?>, Integer> byType = new HashMap<>();
        for (var e : found) byType.merge(e.getType(), 1, Integer::sum);
        MutableText out = BuildPaliCoreFabricMod.msg("msg.entity.count", "count", String.valueOf(found.size()),
            "filter", filterName, "where", where);
        byType.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(10).forEach(en -> out
            .append(Text.literal("\n §7" + en.getValue() + " × "))
            .append(Text.translatable(en.getKey().getTranslationKey()).formatted(Formatting.WHITE)));
        player.sendMessage(out, false);
    }
}
