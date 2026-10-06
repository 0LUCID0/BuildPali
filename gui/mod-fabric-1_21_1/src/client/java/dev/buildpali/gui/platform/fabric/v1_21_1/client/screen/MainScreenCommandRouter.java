package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.text.Text;

/**
 * Handles chat opening, palette command execution, and command dropdown routing for BuildPali screen.
 */
public class MainScreenCommandRouter {

    public static void openChatWithPrefill(MinecraftClient client, String prefill) {
        if (client == null) return;
        client.setScreen(new ChatScreen(prefill == null ? "" : prefill));
    }

    public static void sendPaletteCommand(MinecraftClient client, String command) {
        if (client == null || client.player == null || client.player.networkHandler == null) return;
        String normalized = command == null ? "" : command.trim();
        if (normalized.startsWith("/")) normalized = normalized.substring(1);
        if (normalized.isEmpty()) return;
        if (normalized.startsWith("bp ")) {
            GuiEditorPackets.bpCommand(normalized.substring(3));
        } else {
            client.player.networkHandler.sendChatCommand(normalized);
        }
        client.player.sendMessage(GuiText.tr("gui.command.ran", normalized), true);
    }
}
