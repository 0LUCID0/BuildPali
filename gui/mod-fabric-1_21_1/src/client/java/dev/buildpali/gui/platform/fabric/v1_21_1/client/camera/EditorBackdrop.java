package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;

/**
 * Decides when the space round the loaded chunks is one plain colour, without distance fog or the sky's round edges:
 * with the editor open or its camera on, so that far builds are seen clearly.
 */
public final class EditorBackdrop {

    private EditorBackdrop() {}

    /** Whether the editor is what the player looks at the world through. */
    public static boolean isOn() {
        return EditorCameraManager.isActive()
            || MinecraftClient.getInstance().currentScreen instanceof BuildPaliEditorScreen;
    }

    /** As {@link #isOn()}, and the view isn't clouded by something else: water, lava, powder snow, blindness, darkness. */
    public static boolean isClear(Camera camera) {
        if (!isOn() || camera.getSubmersionType() != CameraSubmersionType.NONE) return false;
        return !(camera.getFocusedEntity() instanceof LivingEntity seer
            && (seer.hasStatusEffect(StatusEffects.BLINDNESS) || seer.hasStatusEffect(StatusEffects.DARKNESS)));
    }
}
