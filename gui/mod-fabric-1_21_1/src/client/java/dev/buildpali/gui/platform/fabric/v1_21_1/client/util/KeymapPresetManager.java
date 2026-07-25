package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import org.lwjgl.glfw.GLFW;

/**
 * 🎨 Blender / WorldEdit & Axiom / VS Code / BuildPali 키셋 프리셋 매니저
 */
public final class KeymapPresetManager {

    public enum Preset {
        BUILDPALI("⚡ BuildPali 기본", "BuildPali 표준 키셋"),
        BLENDER("🎨 Blender 3D", "Blender 3D 아티스트 단축키 (R: 회전, G: 이동, S: 스케일)"),
        WORLDEDIT_AXIOM("🛠️ WorldEdit & Axiom", "WorldEdit / Axiom 빌더 익숙한 키셋"),
        VS_CODE("💻 VS Code", "개발자 표준 커맨드 팔레트 키셋 (Ctrl+Shift+P)");

        public final String title;
        public final String desc;

        Preset(String title, String desc) {
            this.title = title;
            this.desc = desc;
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
                km.rebind("pivot_focus", false, false, false, GLFW.GLFW_KEY_G);     // G
                km.rebind("deselect", true, false, false, GLFW.GLFW_KEY_D);         // Ctrl + D
                km.rebind("noclip", false, false, false, GLFW.GLFW_KEY_N);          // N
            }
            case VS_CODE -> {
                km.rebind("command_palette", true, true, false, GLFW.GLFW_KEY_P);   // Ctrl + Shift + P
                km.rebind("undo", true, false, false, GLFW.GLFW_KEY_Z);             // Ctrl + Z
                km.rebind("redo", true, true, false, GLFW.GLFW_KEY_Z);              // Ctrl + Shift + Z
                km.rebind("rotate", false, false, false, GLFW.GLFW_KEY_R);          // R
                km.rebind("flip", false, false, false, GLFW.GLFW_KEY_F);            // F
                km.rebind("pivot_focus", false, false, false, GLFW.GLFW_KEY_G);     // G
                km.rebind("deselect", true, false, false, GLFW.GLFW_KEY_D);         // Ctrl + D
                km.rebind("noclip", false, false, false, GLFW.GLFW_KEY_N);          // N
            }
            default -> { // BUILDPALI
                km.rebind("command_palette", true, false, false, GLFW.GLFW_KEY_P);  // Ctrl + P
                km.rebind("undo", true, false, false, GLFW.GLFW_KEY_Z);             // Ctrl + Z
                km.rebind("redo", true, false, false, GLFW.GLFW_KEY_Y);             // Ctrl + Y
                km.rebind("rotate", false, false, false, GLFW.GLFW_KEY_R);          // R
                km.rebind("flip", false, false, false, GLFW.GLFW_KEY_F);            // F
                km.rebind("pivot_focus", false, false, false, GLFW.GLFW_KEY_G);     // G
                km.rebind("deselect", true, false, false, GLFW.GLFW_KEY_D);         // Ctrl + D
                km.rebind("noclip", false, false, false, GLFW.GLFW_KEY_N);          // N
            }
        }
    }
}
