package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;

/**
 * The GUI commands that don't belong to one domain helper: AI prompt, fast mode, limit, sculpt toggle.
 * Domain commands are sent from their own helpers ({@link EditCommandHelper}, {@link SelectionCommandHelper},
 * {@link ClipboardCommandHelper}, {@link GenCommandHelper}, {@link ShapeCommandHelper}, {@link BrushCommandHelper},
 * {@link SystemCommandHelper}); a raw line goes through {@link CommandContextHelper#sendCommand}. This class used
 * to inherit them all through two bridge classes that only forwarded.
 */
public final class CommandBuilder {

    private CommandBuilder() {}

    // ═══════════════ AI COMMANDS ═══════════════

    public static void sendAiCommand(String style, String prompt) {
        String fullPrompt = (style != null && !style.isBlank())
            ? "[" + style + "] " + prompt
            : prompt;
        CommandContextHelper.sendCommand("ai agent " + fullPrompt);
    }

    // ═══════════════ UTILITIES & SCREEN MODES ═══════════════

    public static void sendFastModeCommand(boolean on) {
        CommandContextHelper.sendCommand("util fast " + (on ? "on" : "off"));
        EditorState.get().fastMode = on;
        EditorState.get().showToast(Text.translatable(on ? "gui.toast.fast_on" : "gui.toast.fast_off").getString(), false);
    }

    public static void sendFastModeToggle() {
        sendFastModeCommand(!EditorState.get().fastMode);
    }

    public static void sendLimitCommand(int limit) {
        if (limit <= 0) {
            CommandContextHelper.sendCommand("util limit unlimited");
            EditorState.get().showToast(Text.translatable("gui.toast.limit_unlimited").getString(), false);
        } else {
            CommandContextHelper.sendCommand("util limit " + limit);
            EditorState.get().showToast(Text.translatable("gui.toast.limit", limit).getString(), false);
        }
    }

    public static void sendSculptToggle() {
        SculptModeHandler.toggle();
    }
}
