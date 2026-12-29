package dev.buildpali.core.platform.fabric.v1_21_1.event;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.SelCommands;


import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.service.CompassService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.WandItems;
import dev.buildpali.core.platform.fabric.v1_21_1.util.ActionTrace;
import net.minecraft.util.Identifier;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles wand (wooden axe) interactions for selection.
 * - Left click: set pos1
 * - Right click: set pos2
 * - Sneaking, into the air: the same at the far block looked at (the far wand, through
 *   {@link LongRangeClickHandler})
 */
public class WandEventHandler {

    /** Players who turned the wand off with /bp selection wand off. */
    private static final Set<String> WAND_OFF = ConcurrentHashMap.newKeySet();

    /** Enables or disables selection clicks without changing the player's tool bindings. */
    public static void setWandActive(ServerPlayerEntity player, boolean active) {
        String id = player.getUuidAsString();
        if (active) WAND_OFF.remove(id);
        else WAND_OFF.add(id);
    }

    /** Whether the wooden axe selects for {@code player} (on unless turned off). */
    public static boolean wandActive(ServerPlayerEntity player) {
        return !WAND_OFF.contains(player.getUuidAsString());
    }

    /**
     * WorldEdit's wand is the wooden axe too. Fabric runs listeners in registration order, and
     * which mod registers first changes from launch to launch, so in some launches WorldEdit took
     * every wooden-axe click and BuildPali's wand did nothing. BuildPali's wand listens in a phase
     * ahead of the default one: while it is on it gets the click first; turned off
     * (/bp selection wand off) it passes, and WorldEdit's wand works.
     */
    private static final Identifier WAND_PHASE = Identifier.of("buildpali", "wand");

    public static void register() {
        // Server-side: Left click (attack) = pos1
        AttackBlockCallback.EVENT.addPhaseOrdering(WAND_PHASE, net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE);
        AttackBlockCallback.EVENT.register(WAND_PHASE, WandEventHandler::onAttackBlock);
        // Server-side: Right click (use) = pos2 (on block)
        UseBlockCallback.EVENT.addPhaseOrdering(WAND_PHASE, net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE);
        UseBlockCallback.EVENT.register(WAND_PHASE, WandEventHandler::onUseBlock);
    }

    /**
     * Left click with wand = set pos1
     */
    private static ActionResult onAttackBlock(PlayerEntity player, World world, Hand hand, BlockPos pos, Direction direction) {
        if (world.isClient()) {
            return ActionResult.PASS;
        }

        if (!(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.PASS;
        }

        if (!PermissionService.mayUse(serverPlayer, "buildpali.selection")) return ActionResult.PASS;   // survival, or no permission: the plain item
        if (hand != Hand.MAIN_HAND) {
            return ActionResult.PASS;
        }

        // Only configured wand item or SEL_WAND-bound item acts as wand here
        if (!WandItems.isSelWand(serverPlayer, serverPlayer.getStackInHand(hand)) || !wandActive(serverPlayer)) {
            return ActionResult.PASS;
        }

        ActionTrace.note(serverPlayer, true, "wand pos1", pos);
        setPosition(serverPlayer, pos, true);
        return ActionResult.SUCCESS; // Prevent block breaking
    }

    /**
     * Sets pos1 ({@code first}) or pos2 at {@code pos} — or feeds an interactive shape
     * selection — and reports it. Block clicks and far (air) clicks both end here.
     */
    public static void setPosition(ServerPlayerEntity player, BlockPos pos, boolean first) {
        BlockPos3i newPos = BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ());
        String playerId = player.getUuidAsString();

        // ── Interactive selection mode (sphere/cylinder/ellipsoid) ──
        if (SelCommands.handleInteractiveClick(playerId, newPos, first, player)) return;

        // only notify if an actual change occurred
        boolean changed = first
                ? BuildPaliCoreFabricMod.setPlayerPos1(playerId, newPos)
                : BuildPaliCoreFabricMod.setPlayerPos2(playerId, newPos);
        if (changed) {
            CompassService.sendPosSet(player, first,
                pos.getX(), pos.getY(), pos.getZ(), false);
        }
    }

    /**
     * Right click with wand = set pos2 (on block)
     */
    private static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand, BlockHitResult hitResult) {
        if (world.isClient()) {
            return ActionResult.PASS;
        }

        if (!(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.PASS;
        }

        if (!PermissionService.mayUse(serverPlayer, "buildpali.selection")) return ActionResult.PASS;   // survival, or no permission: the plain item
        if (hand != Hand.MAIN_HAND) {
            return ActionResult.PASS;
        }

        // Only configured wand item or SEL_WAND-bound item acts as wand here
        if (!WandItems.isSelWand(serverPlayer, serverPlayer.getStackInHand(hand)) || !wandActive(serverPlayer)) {
            return ActionResult.PASS;
        }

        ActionTrace.note(serverPlayer, false, "wand pos2", hitResult.getBlockPos());
        setPosition(serverPlayer, hitResult.getBlockPos(), false);
        return ActionResult.SUCCESS; // Prevent block interaction
    }
}


