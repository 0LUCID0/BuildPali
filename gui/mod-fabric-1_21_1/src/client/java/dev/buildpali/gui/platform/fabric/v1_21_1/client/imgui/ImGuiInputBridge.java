package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import imgui.ImGui;
import imgui.ImGuiIO;
import imgui.flag.ImGuiKey;
import org.lwjgl.glfw.GLFW;

/**
 * Translates Minecraft Screen GLFW key, char, mouse move/button/scroll events into {@link ImGuiIO},
 * and exposes text-input capture strictly via {@link ImGuiIO#getWantTextInput()}.
 */
public final class ImGuiInputBridge {

    private ImGuiInputBridge() {}

    public static void updateModifiers(ImGuiIO io, int modifiers) {
        io.addKeyEvent(ImGuiKey.ImGuiMod_Ctrl, (modifiers & GLFW.GLFW_MOD_CONTROL) != 0);
        io.addKeyEvent(ImGuiKey.ImGuiMod_Shift, (modifiers & GLFW.GLFW_MOD_SHIFT) != 0);
        io.addKeyEvent(ImGuiKey.ImGuiMod_Alt, (modifiers & GLFW.GLFW_MOD_ALT) != 0);
        io.addKeyEvent(ImGuiKey.ImGuiMod_Super, (modifiers & GLFW.GLFW_MOD_SUPER) != 0);
    }

    public static void onMouseMove(double mouseX, double mouseY) {
        if (!ImGuiContextManager.isInitialized()) return;
        ImGui.getIO().addMousePosEvent((float) mouseX, (float) mouseY);
    }

    public static void onMouseButton(int button, boolean down) {
        if (!ImGuiContextManager.isInitialized()) return;
        if (button >= 0 && button < 5) {
            ImGui.getIO().addMouseButtonEvent(button, down);
        }
    }

    public static void onMouseScroll(double horiz, double vert) {
        if (!ImGuiContextManager.isInitialized()) return;
        ImGui.getIO().addMouseWheelEvent((float) horiz, (float) vert);
    }

    public static void onKey(int glfwKey, boolean down, int modifiers) {
        if (!ImGuiContextManager.isInitialized()) return;
        ImGuiIO io = ImGui.getIO();
        updateModifiers(io, modifiers);
        int imKey = toImGuiKey(glfwKey);
        if (imKey != ImGuiKey.None) {
            io.addKeyEvent(imKey, down);
        }
    }

    public static void onChar(int codePoint) {
        if (!ImGuiContextManager.isInitialized()) return;
        ImGui.getIO().addInputCharacter(codePoint);
    }

    /**
     * Per {@code GUI_SCREEN_SPEC.md} §9.4: gate viewport shortcuts strictly on {@code WantTextInput},
     * never on {@code WantCaptureKeyboard}.
     */
    public static boolean isTextInputActive() {
        if (!ImGuiContextManager.isInitialized()) return false;
        return ImGui.getIO().getWantTextInput();
    }

    public static boolean wantsCaptureMouse() {
        if (!ImGuiContextManager.isInitialized()) return false;
        return ImGui.getIO().getWantCaptureMouse();
    }

    public static int toImGuiKey(int glfwKey) {
        return switch (glfwKey) {
            case GLFW.GLFW_KEY_TAB -> ImGuiKey.Tab;
            case GLFW.GLFW_KEY_LEFT -> ImGuiKey.LeftArrow;
            case GLFW.GLFW_KEY_RIGHT -> ImGuiKey.RightArrow;
            case GLFW.GLFW_KEY_UP -> ImGuiKey.UpArrow;
            case GLFW.GLFW_KEY_DOWN -> ImGuiKey.DownArrow;
            case GLFW.GLFW_KEY_PAGE_UP -> ImGuiKey.PageUp;
            case GLFW.GLFW_KEY_PAGE_DOWN -> ImGuiKey.PageDown;
            case GLFW.GLFW_KEY_HOME -> ImGuiKey.Home;
            case GLFW.GLFW_KEY_END -> ImGuiKey.End;
            case GLFW.GLFW_KEY_INSERT -> ImGuiKey.Insert;
            case GLFW.GLFW_KEY_DELETE -> ImGuiKey.Delete;
            case GLFW.GLFW_KEY_BACKSPACE -> ImGuiKey.Backspace;
            case GLFW.GLFW_KEY_SPACE -> ImGuiKey.Space;
            case GLFW.GLFW_KEY_ENTER -> ImGuiKey.Enter;
            case GLFW.GLFW_KEY_KP_ENTER -> ImGuiKey.KeypadEnter;
            case GLFW.GLFW_KEY_ESCAPE -> ImGuiKey.Escape;
            case GLFW.GLFW_KEY_APOSTROPHE -> ImGuiKey.Apostrophe;
            case GLFW.GLFW_KEY_COMMA -> ImGuiKey.Comma;
            case GLFW.GLFW_KEY_MINUS -> ImGuiKey.Minus;
            case GLFW.GLFW_KEY_PERIOD -> ImGuiKey.Period;
            case GLFW.GLFW_KEY_SLASH -> ImGuiKey.Slash;
            case GLFW.GLFW_KEY_SEMICOLON -> ImGuiKey.Semicolon;
            case GLFW.GLFW_KEY_EQUAL -> ImGuiKey.Equal;
            case GLFW.GLFW_KEY_LEFT_BRACKET -> ImGuiKey.LeftBracket;
            case GLFW.GLFW_KEY_BACKSLASH -> ImGuiKey.Backslash;
            case GLFW.GLFW_KEY_RIGHT_BRACKET -> ImGuiKey.RightBracket;
            case GLFW.GLFW_KEY_GRAVE_ACCENT -> ImGuiKey.GraveAccent;
            case GLFW.GLFW_KEY_LEFT_CONTROL -> ImGuiKey.LeftCtrl;
            case GLFW.GLFW_KEY_LEFT_SHIFT -> ImGuiKey.LeftShift;
            case GLFW.GLFW_KEY_LEFT_ALT -> ImGuiKey.LeftAlt;
            case GLFW.GLFW_KEY_LEFT_SUPER -> ImGuiKey.LeftSuper;
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> ImGuiKey.RightCtrl;
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> ImGuiKey.RightShift;
            case GLFW.GLFW_KEY_RIGHT_ALT -> ImGuiKey.RightAlt;
            case GLFW.GLFW_KEY_RIGHT_SUPER -> ImGuiKey.RightSuper;
            case GLFW.GLFW_KEY_0 -> ImGuiKey._0;
            case GLFW.GLFW_KEY_1 -> ImGuiKey._1;
            case GLFW.GLFW_KEY_2 -> ImGuiKey._2;
            case GLFW.GLFW_KEY_3 -> ImGuiKey._3;
            case GLFW.GLFW_KEY_4 -> ImGuiKey._4;
            case GLFW.GLFW_KEY_5 -> ImGuiKey._5;
            case GLFW.GLFW_KEY_6 -> ImGuiKey._6;
            case GLFW.GLFW_KEY_7 -> ImGuiKey._7;
            case GLFW.GLFW_KEY_8 -> ImGuiKey._8;
            case GLFW.GLFW_KEY_9 -> ImGuiKey._9;
            case GLFW.GLFW_KEY_A -> ImGuiKey.A;
            case GLFW.GLFW_KEY_B -> ImGuiKey.B;
            case GLFW.GLFW_KEY_C -> ImGuiKey.C;
            case GLFW.GLFW_KEY_D -> ImGuiKey.D;
            case GLFW.GLFW_KEY_E -> ImGuiKey.E;
            case GLFW.GLFW_KEY_F -> ImGuiKey.F;
            case GLFW.GLFW_KEY_G -> ImGuiKey.G;
            case GLFW.GLFW_KEY_H -> ImGuiKey.H;
            case GLFW.GLFW_KEY_I -> ImGuiKey.I;
            case GLFW.GLFW_KEY_J -> ImGuiKey.J;
            case GLFW.GLFW_KEY_K -> ImGuiKey.K;
            case GLFW.GLFW_KEY_L -> ImGuiKey.L;
            case GLFW.GLFW_KEY_M -> ImGuiKey.M;
            case GLFW.GLFW_KEY_N -> ImGuiKey.N;
            case GLFW.GLFW_KEY_O -> ImGuiKey.O;
            case GLFW.GLFW_KEY_P -> ImGuiKey.P;
            case GLFW.GLFW_KEY_Q -> ImGuiKey.Q;
            case GLFW.GLFW_KEY_R -> ImGuiKey.R;
            case GLFW.GLFW_KEY_S -> ImGuiKey.S;
            case GLFW.GLFW_KEY_T -> ImGuiKey.T;
            case GLFW.GLFW_KEY_U -> ImGuiKey.U;
            case GLFW.GLFW_KEY_V -> ImGuiKey.V;
            case GLFW.GLFW_KEY_W -> ImGuiKey.W;
            case GLFW.GLFW_KEY_X -> ImGuiKey.X;
            case GLFW.GLFW_KEY_Y -> ImGuiKey.Y;
            case GLFW.GLFW_KEY_Z -> ImGuiKey.Z;
            case GLFW.GLFW_KEY_F1 -> ImGuiKey.F1;
            case GLFW.GLFW_KEY_F2 -> ImGuiKey.F2;
            case GLFW.GLFW_KEY_F3 -> ImGuiKey.F3;
            case GLFW.GLFW_KEY_F4 -> ImGuiKey.F4;
            case GLFW.GLFW_KEY_F5 -> ImGuiKey.F5;
            case GLFW.GLFW_KEY_F6 -> ImGuiKey.F6;
            case GLFW.GLFW_KEY_F7 -> ImGuiKey.F7;
            case GLFW.GLFW_KEY_F8 -> ImGuiKey.F8;
            case GLFW.GLFW_KEY_F9 -> ImGuiKey.F9;
            case GLFW.GLFW_KEY_F10 -> ImGuiKey.F10;
            case GLFW.GLFW_KEY_F11 -> ImGuiKey.F11;
            case GLFW.GLFW_KEY_F12 -> ImGuiKey.F12;
            default -> ImGuiKey.None;
        };
    }
}
