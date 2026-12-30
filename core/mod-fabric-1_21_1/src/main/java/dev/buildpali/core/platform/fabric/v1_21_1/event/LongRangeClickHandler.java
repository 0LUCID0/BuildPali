package dev.buildpali.core.platform.fabric.v1_21_1.event;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushApplyExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace;
import dev.buildpali.core.platform.fabric.v1_21_1.service.WandItems;
import dev.buildpali.core.platform.fabric.v1_21_1.util.ActionTrace;
import net.minecraft.registry.Registries;

/**
 * Clicks into the air, which WorldEdit's long-range tools act on. The server only hears a
 * block click within reach, so a left click in air (a hand swing that hit nothing near, via
 * {@code HandSwingMixin}) or a right click in air (item use) is traced up to {@link #RANGE}
 * blocks and handed to the tools that work at a distance: the compass (jump to / pass
 * through), the wand while sneaking (far pos1 / pos2), lrbuild, and — right click — a brush
 * bound to the item (WorldEdit's brushes work at range). How far, and which blocks stop the
 * trace, is the player's {@code /bp tool range} / {@code tracemask} ({@link ToolTrace}).
 */
public final class LongRangeClickHandler {

    /** How far an air click reaches, in blocks (WorldEdit's default trace distance is 300). */
    public static final double RANGE = 256.0;
    private static final long COOLDOWN_MS = 250L;
    private static final Map<String, Long> LAST_CLICK = new ConcurrentHashMap<>();
    /** When each player last used an item: the client swings its arm right after a use. */
    private static final Map<String, Long> LAST_USE = new ConcurrentHashMap<>();
    /** A swing this soon after a use is that use's swing, not a left click. */
    private static final long USE_SWING_MS = 300L;

    private LongRangeClickHandler() {}

    public static void register() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (world.isClient() || hand != Hand.MAIN_HAND || !(player instanceof ServerPlayerEntity sp)) {
                return TypedActionResult.pass(stack);
            }
            LAST_USE.put(sp.getUuidAsString(), System.currentTimeMillis());
            // the configured compass and wand have their own right-click-in-air packets from the client
            if (WandItems.isConfiguredNavWand(stack) || WandItems.isConfiguredSelWand(stack)) {
                return TypedActionResult.pass(stack);
            }
            return onAirClick(sp, false) ? TypedActionResult.success(stack) : TypedActionResult.pass(stack);
        });
    }

    /**
     * A hand swing, from the network handler. A swing that hit a block within reach came with
     * a block click, which the block callbacks already handled; only a swing into the air is a
     * long-range left click.
     */
    public static void onSwing(ServerPlayerEntity player, Hand hand) {
        if (player == null || hand != Hand.MAIN_HAND) return;
        // the arm swing that follows a right click (vanilla swings after a successful use)
        // would otherwise run the tool's left action right after its right one
        Long used = LAST_USE.get(player.getUuidAsString());
        if (used != null && System.currentTimeMillis() - used < USE_SWING_MS) return;
        // tick delta 1: the rotation now, not interpolated from the last tick's
        HitResult near = player.raycast(player.getBlockInteractionRange(), 1f, false);
        if (near.getType() == HitResult.Type.BLOCK) return;
        onAirClick(player, true);
    }

    private static BrushTool boundBrush(ServerPlayerEntity player, ItemStack held) {
        var manager = BuildPaliCoreFabricMod.getBrushManager();
        return manager == null ? null : manager.getPlayerBrush(player.getUuidAsString(),
            Registries.ITEM.getId(held.getItem()).toString());
    }

    /** @return whether a long-range tool took the click */
    private static boolean onAirClick(ServerPlayerEntity player, boolean left) {
        ItemStack held = player.getMainHandStack();
        if (held.isEmpty()) return false;
        boolean compass = WandItems.isNavWand(player, held);
        boolean farWand = WandItems.isSelWand(player, held) && player.isSneaking() && WandEventHandler.wandActive(player);
        BrushTool brush = left || compass || (WandItems.isSelWand(player, held) && WandEventHandler.wandActive(player))
            ? null : boundBrush(player, held);
        if (!compass && !farWand && brush == null && !ToolEventHandler.hasLongRangeTool(player, left)) return false;
        String node = brush != null ? "buildpali.brush" : compass ? PermissionService.NAVIGATE_NODE
            : farWand ? "buildpali.selection" : "buildpali.brush";
        if (!PermissionService.mayUse(player, node)) return false;   // survival, or no permission: the plain item

        String key = player.getUuidAsString() + (left ? "|L" : "|R");
        long now = System.currentTimeMillis();
        Long last = LAST_CLICK.get(key);
        if (last != null && now - last < COOLDOWN_MS) return true;
        LAST_CLICK.put(key, now);

        BlockHitResult bhr = ToolTrace.trace(player);
        ActionTrace.note(player, left,
            "long-range " + (brush != null ? "brush " + brush.getBrushId() : compass ? "compass" : farWand ? "wand" : "tool"),
            bhr == null ? null : bhr.getBlockPos());
        if (bhr == null) return false;
        if (brush != null) {
            var p = ToolTrace.brushTarget(player, bhr);
            int placed = BrushApplyExecutor.applyAt(
                player, brush, BlockPos3i.of(p.getX(), p.getY(), p.getZ()));
            if (placed > 0) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.brush.applied",
                    "count", String.valueOf(placed)), false);
            }
        } else if (compass) {
            CompassEventHandler.navigate(player, bhr.getBlockPos(), left);
        } else if (farWand) {
            WandEventHandler.setPosition(player, bhr.getBlockPos(), left);
        } else {
            ToolEventHandler.farClick(player, bhr, left);
        }
        return true;
    }
}
