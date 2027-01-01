package dev.buildpali.gui.platform.fabric.v1_21_1.client.chat;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

/**
 * Single outgoing entry point for the unified chat composer: dispatches slash commands, @ai prompts, whispers, group chats, and global chat.
 */
public class OmniChatDispatcher {

    private final OmniChatManager manager;
    private final OmniChatRoomStorage storage;

    public OmniChatDispatcher(OmniChatManager manager, OmniChatRoomStorage storage) {
        this.manager = manager;
        this.storage = storage;
    }

    public void sendMessage(String text) {
        if (text == null || text.isBlank()) return;
        text = text.trim();
        manager.recordInputHistory(text);

        // 1. Direct slash command (/...)
        if (text.startsWith("/")) {
            runCommand(text);
            return;
        }

        // 2. Inline @ai mention from any channel
        if ((text.startsWith("@ai ") || text.startsWith("@AI ")) && text.length() > 4) {
            String prompt = text.substring(4).trim();
            if (!prompt.isEmpty()) {
                AiSessionManager.getInstance().submitPrompt(prompt);
            }
            return;
        }

        // 3. Channel-scoped dispatch
        MinecraftClient client = MinecraftClient.getInstance();
        switch (manager.getActiveChannel()) {
            case AI -> AiSessionManager.getInstance().submitPrompt(text);
            case WHISPER -> {
                String groupId = manager.getSelectedGroupId();
                String whisperPlayer = manager.getSelectedWhisperPlayer();
                if (groupId != null) {
                    manager.sendGroupMessage(groupId, text);
                } else if (whisperPlayer != null && !whisperPlayer.isBlank()) {
                    if (client != null && client.player != null && client.player.networkHandler != null) {
                        client.player.networkHandler.sendChatCommand("msg " + whisperPlayer + " " + text);
                    }
                } else if (client != null && client.player != null) {
                    client.player.sendMessage(Text.translatable("gui.omni_chat.whisper.select_target_first"), true);
                }
            }
            case GLOBAL, ALL -> OmniChatPrefixHelper.sendGlobalChat(text);
        }
    }

    /**
     * Records a slash command in the command log and dispatches it to the server.
     */
    public void runCommand(String rawCommand) {
        if (rawCommand == null || rawCommand.isBlank()) return;
        String trimmed = rawCommand.trim();
        String withoutSlash = trimmed.startsWith("/") ? trimmed.substring(1).trim() : trimmed;
        if (withoutSlash.isEmpty()) return;

        OmniChatManager.ChatMessage cmdMsg = new OmniChatManager.ChatMessage(
                OmniChatManager.Channel.GLOBAL,
                OmniChatManager.MessageType.COMMAND_INPUT,
                manager.getSelfName(),
                true,
                "/" + withoutSlash,
                null);
        storage.addGlobalMessage(cmdMsg);
        manager.notifyChanged();

        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null && client.player.networkHandler != null) {
            client.player.networkHandler.sendChatCommand(withoutSlash);
        }
    }
}
