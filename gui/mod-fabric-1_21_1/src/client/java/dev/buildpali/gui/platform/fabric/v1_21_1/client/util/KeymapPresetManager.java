package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Keymap Preset Manager for Blender / WorldEdit & Axiom / VS Code / BuildPali.
 */
public final class KeymapPresetManager {

    public enum Preset {
        BUILDPALI("gui.keymap.preset.buildpali.title", "gui.keymap.preset.buildpali.desc"),
        BLENDER("gui.keymap.preset.blender.title", "gui.keymap.preset.blender.desc"),
        WORLDEDIT_AXIOM("gui.keymap.preset.worldedit_axiom.title", "gui.keymap.preset.worldedit_axiom.desc"),
        VS_CODE("gui.keymap.preset.vs_code.title", "gui.keymap.preset.vs_code.desc");

        public final String titleKey;
        public final String descKey;

        Preset(String titleKey, String descKey) {
            this.titleKey = titleKey;
            this.descKey = descKey;
        }

        public Text getTitleText() {
            return Text.translatable(titleKey);
        }

        public Text getDescText() {
            return Text.translatable(descKey);
        }
    }

    public static void applyPreset(Preset preset) {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();

        switch (preset) {
            case BLENDER -> {
                km.rebind("command_palette", true, false, false, GLFW.GLFW_KEY_K);  // Ctrl + K (avoid vanilla F3 debug)
                km.rebind("undo", true, false, false, GLFW.GLFW_KEY_Z);             // Ctrl + Z
                km.rebind("redo", true, true, false, GLFW.GLFW_KEY_Z);              // Ctrl + Shift + Z
                km.rebind("redo_alt", true, false, false, GLFW.GLFW_KEY_Y);         // Ctrl + Y (no conflict with redo)
                km.rebind("rotate", false, false, false, GLFW.GLFW_KEY_R);          // R
                km.rebind("flip", false, false, false, GLFW.GLFW_KEY_M);            // M (Mirror)
                km.rebind("pivot_focus", false, false, false, GLFW.GLFW_KEY_PERIOD); // .
                km.rebind("deselect", false, false, true, GLFW.GLFW_KEY_A);         // Alt + A
            }
            case WORLDEDIT_AXIOM -> {
                km.rebind("command_palette", true, false, false, GLFW.GLFW_KEY_P);  // Ctrl + P
                km.rebind("undo", true, false, false, GLFW.GLFW_KEY_Z);             // Ctrl + Z
                km.rebind("redo", true, false, false, GLFW.GLFW_KEY_Y);             // Ctrl + Y
                km.rebind("redo_alt", true, true, false, GLFW.GLFW_KEY_Z);          // Ctrl + Shift + Z
                km.rebind("rotate", false, false, false, GLFW.GLFW_KEY_R);          // R
                km.rebind("flip", false, false, false, GLFW.GLFW_KEY_F);            // F
                km.rebind("pivot_focus", false, false, false, GLFW.GLFW_KEY_PERIOD);
                km.rebind("deselect", true, false, false, GLFW.GLFW_KEY_D);         // Ctrl + D
            }
            case VS_CODE -> {
                km.rebind("command_palette", true, true, false, GLFW.GLFW_KEY_P);   // Ctrl + Shift + P
                km.rebind("undo", true, false, false, GLFW.GLFW_KEY_Z);             // Ctrl + Z
                km.rebind("redo", true, true, false, GLFW.GLFW_KEY_Z);              // Ctrl + Shift + Z
                km.rebind("redo_alt", true, false, false, GLFW.GLFW_KEY_Y);         // Ctrl + Y (no conflict with redo)
                km.rebind("rotate", false, false, false, GLFW.GLFW_KEY_R);          // R
                km.rebind("flip", false, false, false, GLFW.GLFW_KEY_F);            // F
                km.rebind("pivot_focus", false, false, false, GLFW.GLFW_KEY_PERIOD);
                km.rebind("deselect", true, false, false, GLFW.GLFW_KEY_D);         // Ctrl + D
            }
            default -> { // BUILDPALI
                km.rebind("command_palette", true, false, false, GLFW.GLFW_KEY_P);  // Ctrl + P
                km.rebind("undo", true, false, false, GLFW.GLFW_KEY_Z);             // Ctrl + Z
                km.rebind("redo", true, false, false, GLFW.GLFW_KEY_Y);             // Ctrl + Y
                km.rebind("redo_alt", true, true, false, GLFW.GLFW_KEY_Z);          // Ctrl + Shift + Z
                km.rebind("rotate", false, false, false, GLFW.GLFW_KEY_R);          // R
                km.rebind("flip", false, false, false, GLFW.GLFW_KEY_F);            // F
                km.rebind("pivot_focus", false, false, false, GLFW.GLFW_KEY_PERIOD);
                km.rebind("deselect", true, false, false, GLFW.GLFW_KEY_D);         // Ctrl + D
            }
        }
    }
}
