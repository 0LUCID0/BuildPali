package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * High-level bridge and facade between GUI and Core command system.
 * Inherits all domain-specific command handlers via CreationCommandBridge -> EditCommandBridge -> SystemCommandHelper.
 */
public class CommandBuilder extends CreationCommandBridge {

    public static BlockPos getCrosshairTarget() {
        return CommandContextHelper.getCrosshairTarget();
    }

    public static void sendCommand(String command) {
        CommandContextHelper.sendCommand(command);
    }

    // ═══════════════ AI COMMANDS ═══════════════

    public static void sendAiCommand(String style, String prompt) {
        String fullPrompt = (style != null && !style.isBlank())
            ? "[" + style + "] " + prompt
            : prompt;
        sendCommand("ai agent " + fullPrompt);
    }

    // ═══════════════ UTILITIES & SCREEN MODES ═══════════════

    public static void sendFastModeCommand(boolean on) {
        sendCommand("util fast " + (on ? "on" : "off"));
        EditorState.get().fastMode = on;
        EditorState.get().showToast(Text.translatable(on ? "gui.toast.fast_on" : "gui.toast.fast_off").getString(), false);
    }

    public static void sendFastModeToggle() {
        sendFastModeCommand(!EditorState.get().fastMode);
    }

    public static void sendLimitCommand(int limit) {
        if (limit <= 0) {
            sendCommand("util limit unlimited");
            EditorState.get().showToast(Text.translatable("gui.toast.limit_unlimited").getString(), false);
        } else {
            sendCommand("util limit " + limit);
            EditorState.get().showToast(Text.translatable("gui.toast.limit", limit).getString(), false);
        }
    }

    public static void sendSculptToggle() {
        SculptModeHandler.toggle();
    }
}
