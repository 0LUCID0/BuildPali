package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FirstPersonToolMode;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.util.ActionResult;

/**
 * While a click tool of the editor is on (sculpt mode, the eyedropper, click-replace, the
 * selection-point, mesh-deform, biome and tree tools), a left or right click on a block is the
 * tool's and not also a vanilla break or place: {@link SculptModeHandler} and
 * {@link ClickInteractionHandler} read the mouse buttons each tick and send their commands.
 */
public final class ToolClickGuard {

    private ToolClickGuard() {}

    public static void register() {
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) ->
            world.isClient && clickToolOn() ? ActionResult.FAIL : ActionResult.PASS);
        UseBlockCallback.EVENT.register((player, world, hand, hit) ->
            world.isClient && clickToolOn() ? ActionResult.FAIL : ActionResult.PASS);
    }

    /** Whether a tool that takes the clicks is on. */
    public static boolean clickToolOn() {
        if (ClientPermissionStore.modeLocked()) return false;
        EditorState f = EditorState.get();
        return SculptModeHandler.isActive() || f.eyedropperActive || f.clickReplaceActive
            || f.biomeToolActive || f.treePlantToolActive
            || FirstPersonToolMode.isActionClickMode();
    }
}
