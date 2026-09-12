package dev.buildpali.core.platform.fabric.v1_21_1.event;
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

/**
 * Handles wand (wooden axe) interactions for selection.
 * - Left click: set pos1
 * - Right click: set pos2
 * - Sneaking, into the air: the same at the far block looked at (the far wand, through
 *   {@link LongRangeClickHandler})
 */
public class WandEventHandler {

    /** Players who turned the wand off with /bp sel toggleeditwand (WorldEdit's //toggleeditwand). */
    private static final java.util.Set<String> WAND_OFF = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Toggles the wand for {@code player}; @return whether it is on now. */
    public static boolean toggleWand(ServerPlayerEntity player) {
        String id = player.getUuidAsString();
        if (WAND_OFF.remove(id)) return true;
        WAND_OFF.add(id);
        return false;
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
     * (/bp sel toggleeditwand) it passes, and WorldEdit's wand works.
     */
    private static final net.minecraft.util.Identifier WAND_PHASE = net.minecraft.util.Identifier.of("buildpali", "wand");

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

        if (hand != Hand.MAIN_HAND) {
            return ActionResult.PASS;
        }

        // Only wooden axe acts as wand here (compass handled by CompassEventHandler)
        if (!serverPlayer.getStackInHand(hand).isOf(Items.WOODEN_AXE) || !wandActive(serverPlayer)) {
            return ActionResult.PASS;
        }

        dev.buildpali.core.platform.fabric.v1_21_1.util.ActionTrace.note(serverPlayer, true, "wand pos1", pos);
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
            BuildPaliCoreFabricMod.sendCompassMessage(player, first ? "msg.pos1.set" : "msg.pos2.set",
                "x", String.valueOf(pos.getX()), "y", String.valueOf(pos.getY()), "z", String.valueOf(pos.getZ()));
            showSelectionInfo(player, playerId);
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

        if (hand != Hand.MAIN_HAND) {
            return ActionResult.PASS;
        }

        // Only wooden axe acts as wand here (compass handled by CompassEventHandler)
        if (!serverPlayer.getStackInHand(hand).isOf(Items.WOODEN_AXE) || !wandActive(serverPlayer)) {
            return ActionResult.PASS;
        }

        dev.buildpali.core.platform.fabric.v1_21_1.util.ActionTrace.note(serverPlayer, false, "wand pos2", hitResult.getBlockPos());
        setPosition(serverPlayer, hitResult.getBlockPos(), false);
        return ActionResult.SUCCESS; // Prevent block interaction
    }

    /**
     * Show selection info (detailed) if selection is complete
     */
    private static void showSelectionInfo(ServerPlayerEntity player, String playerId) {
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (selection != null && selection.isComplete()) {
            BlockPos3i p1 = selection.getPos1();
            BlockPos3i p2 = selection.getPos2();
            if (p1 != null && p2 != null) {
                int sizeX = Math.abs(p2.getX() - p1.getX()) + 1;
                int sizeY = Math.abs(p2.getY() - p1.getY()) + 1;
                int sizeZ = Math.abs(p2.getZ() - p1.getZ()) + 1;
                long blocks = (long) sizeX * sizeY * sizeZ;
                // Send detailed selection info: coordinates, sizes, block count
                BuildPaliCoreFabricMod.sendCompassMessage(player, "msg.sel.info",
                    "x1", String.valueOf(p1.getX()), "y1", String.valueOf(p1.getY()), "z1", String.valueOf(p1.getZ()),
                    "x2", String.valueOf(p2.getX()), "y2", String.valueOf(p2.getY()), "z2", String.valueOf(p2.getZ()),
                    "sizeX", String.valueOf(sizeX), "sizeY", String.valueOf(sizeY), "sizeZ", String.valueOf(sizeZ),
                    "blocks", String.valueOf(blocks));
             }
         }
     }
 }


