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
                km.rebind("command_palette", false, false, false, GLFW.GLFW_KEY_F3); // F3
                km.rebind("undo", true, false, false, GLFW.GLFW_KEY_Z);             // Ctrl + Z
                km.rebind("redo", true, true, false, GLFW.GLFW_KEY_Z);              // Ctrl + Shift + Z
                km.rebind("rotate", false, false, false, GLFW.GLFW_KEY_R);          // R
                km.rebind("flip", false, false, false, GLFW.GLFW_KEY_M);            // M (Mirror)
                km.rebind("pivot_focus", false, false, false, GLFW.GLFW_KEY_PERIOD); // .
                km.rebind("deselect", false, false, true, GLFW.GLFW_KEY_A);         // Alt + A
                km.rebind("noclip", false, true, false, GLFW.GLFW_KEY_GRAVE_ACCENT); // Shift + ~
            }
            case WORLDEDIT_AXIOM -> {
                km.rebind("command_palette", true, false, false, GLFW.GLFW_KEY_P);  // Ctrl + P
                km.rebind("undo", true, false, false, GLFW.GLFW_KEY_Z);             // Ctrl + Z
                km.rebind("redo", true, false, false, GLFW.GLFW_KEY_Y);             // Ctrl + Y
                km.rebind("rotate", false, false, false, GLFW.GLFW_KEY_R);          // R
                km.rebind("flip", false, false, false, GLFW.GLFW_KEY_F);            // F
                km.rebind("pivot_focus", false, false, false, GLFW.GLFW_KEY_PERIOD);     // G
                km.rebind("deselect", true, false, false, GLFW.GLFW_KEY_D);         // Ctrl + D
                km.rebind("noclip", false, false, false, GLFW.GLFW_KEY_N);          // N
            }
            case VS_CODE -> {
                km.rebind("command_palette", true, true, false, GLFW.GLFW_KEY_P);   // Ctrl + Shift + P
                km.rebind("undo", true, false, false, GLFW.GLFW_KEY_Z);             // Ctrl + Z
                km.rebind("redo", true, true, false, GLFW.GLFW_KEY_Z);              // Ctrl + Shift + Z
                km.rebind("rotate", false, false, false, GLFW.GLFW_KEY_R);          // R
                km.rebind("flip", false, false, false, GLFW.GLFW_KEY_F);            // F
                km.rebind("pivot_focus", false, false, false, GLFW.GLFW_KEY_PERIOD);     // G
                km.rebind("deselect", true, false, false, GLFW.GLFW_KEY_D);         // Ctrl + D
                km.rebind("noclip", false, false, false, GLFW.GLFW_KEY_N);          // N
            }
            default -> { // BUILDPALI
                km.rebind("command_palette", true, false, false, GLFW.GLFW_KEY_P);  // Ctrl + P
                km.rebind("undo", true, false, false, GLFW.GLFW_KEY_Z);             // Ctrl + Z
                km.rebind("redo", true, false, false, GLFW.GLFW_KEY_Y);             // Ctrl + Y
                km.rebind("rotate", false, false, false, GLFW.GLFW_KEY_R);          // R
                km.rebind("flip", false, false, false, GLFW.GLFW_KEY_F);            // F
                km.rebind("pivot_focus", false, false, false, GLFW.GLFW_KEY_PERIOD);     // G
                km.rebind("deselect", true, false, false, GLFW.GLFW_KEY_D);         // Ctrl + D
                km.rebind("noclip", false, false, false, GLFW.GLFW_KEY_N);          // N
            }
        }
    }
}
