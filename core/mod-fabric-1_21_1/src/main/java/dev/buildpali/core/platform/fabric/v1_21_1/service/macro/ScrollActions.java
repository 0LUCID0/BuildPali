package dev.buildpali.core.platform.fabric.v1_21_1.service.macro;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace;

import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FastAsyncWorldEdit's /scroll: with a brush tool in hand, the mouse wheel changes the tool
 * instead of the hotbar slot — the brush's size, the tool range, the target mode or its offset.
 * The server sees the wheel as a one-slot hotbar change; that change is taken back. A number
 * key (a jump of more than one slot) still switches items. Wheel up grows, wheel down shrinks.
 */
public final class ScrollActions {

    public enum Action { NONE, SIZE, RANGE, TARGET, TARGETOFFSET }

    /** "player|item" → what the wheel does with that item in hand. */
    private static final Map<String, Action> ACTIONS = new ConcurrentHashMap<>();

    private ScrollActions() {}

    private static String key(ServerPlayerEntity player, String itemId) {
        return key(player.getUuidAsString(), itemId);
    }

    private static String key(String playerId, String itemId) {
        return playerId + "|" + itemId;
    }

    /** @return the action, or null for a name that isn't one */
    public static Action parse(String name) {
        try {
            return Action.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** What the wheel does with {@code itemId} in hand, or null for nothing. */
    public static Action get(ServerPlayerEntity player, String itemId) {
        return get(player.getUuidAsString(), itemId);
    }

    /** What the wheel does with {@code itemId} for {@code playerId}, or null for nothing. */
    public static Action get(String playerId, String itemId) {
        return ACTIONS.get(key(playerId, itemId));
    }

    public static void set(ServerPlayerEntity player, String itemId, Action action) {
        set(player.getUuidAsString(), itemId, action);
    }

    /** Sets or clears the scroll action for {@code playerId} on {@code itemId}. */
    public static void set(String playerId, String itemId, Action action) {
        if (action == null || action == Action.NONE) ACTIONS.remove(key(playerId, itemId));
        else ACTIONS.put(key(playerId, itemId), action);
    }

    /**
     * A hotbar change from slot {@code from} to {@code to}: when it's one slot and the item in
     * {@code from} has a scroll action, the action takes it.
     *
     * @return true when the change was taken (the caller sends the player back to {@code from})
     */
    public static boolean onSlotChange(ServerPlayerEntity player, int from, int to) {
        if (from == to || from < 0 || from > 8 || to < 0 || to > 8) return false;
        int delta = Math.floorMod(to - from + 4, 9) - 4;   // 8 → 0 is one slot on
        if (Math.abs(delta) != 1) return false;
        ItemStack held = player.getInventory().getStack(from);
        if (held.isEmpty() || !PermissionService.mayUse(player, "buildpali.brush")) return false;
        String itemId = Registries.ITEM.getId(held.getItem()).toString();
        Action action = ACTIONS.get(key(player, itemId));
        if (action == null || action == Action.NONE) return false;
        int step = -delta;   // the wheel's up is the slot before
        switch (action) {
            case SIZE -> {
                var manager = BuildPaliCoreFabricMod.getBrushManager();
                BrushTool brush = manager == null ? null : manager.getPlayerBrush(player.getUuidAsString(), itemId);
                if (brush == null) return false;
                brush.setSize(Math.max(0, Math.min(EditLimits.of(player).maxBrushRadius(), brush.getSize() + step)));
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.scroll.size", "size", String.valueOf(brush.getSize())), true);
            }
            case RANGE -> {
                int range = Math.max(1, Math.min(ToolTrace.MAX_RANGE, ToolTrace.range(player) + step * 8));
                ToolTrace.setRange(player, range);
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.scroll.range", "range", String.valueOf(range)), true);
            }
            case TARGET -> {
                ToolTrace.Target[] all = ToolTrace.Target.values();
                ToolTrace.Target next = all[Math.floorMod(ToolTrace.target(player).ordinal() + step, all.length)];
                ToolTrace.setTarget(player, next, ToolTrace.offset(player));
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.scroll.target", "target", next.name().toLowerCase(Locale.ROOT)), true);
            }
            case TARGETOFFSET -> {
                int offset = Math.max(-64, Math.min(64, ToolTrace.offset(player) + step));
                ToolTrace.setTarget(player, ToolTrace.target(player), offset);
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.scroll.offset", "offset", String.valueOf(offset)), true);
            }
            default -> {
                return false;
            }
        }
        return true;
    }
}
