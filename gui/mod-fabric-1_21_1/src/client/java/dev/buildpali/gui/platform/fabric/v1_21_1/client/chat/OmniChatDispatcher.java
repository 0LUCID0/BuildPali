package dev.buildpali.gui.platform.fabric.v1_21_1.client.chat;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

/**
 * Handles dispatching outgoing messages from the chat input box to appropriate handlers
 * (Commands, AI session, whispers, group chat, or global chat).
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

        MinecraftClient client = MinecraftClient.getInstance();

        // 1. 명령어 직접 실행 (/...)
        if (text.startsWith("/")) {
            String cmd = text.substring(1).trim();
            OmniChatManager.ChatMessage cmdMsg = new OmniChatManager.ChatMessage(
                    OmniChatManager.Channel.GLOBAL, OmniChatManager.MessageType.COMMAND_INPUT, manager.getSelfName(), true, text, null);
            storage.addGlobalMessage(cmdMsg);
            manager.notifyChanged();

            if (client != null && client.player != null && client.player.networkHandler != null) {
                client.player.networkHandler.sendChatCommand(cmd);
            }
            return;
        }

        // 2. AI 멘션 프롬프트 (@ai ...)
        if (text.startsWith("@ai ") || text.startsWith("@AI ")) {
            String prompt = text.substring(4).trim();
            AiSessionManager.getInstance().submitPrompt(prompt);
            return;
        }

        // 3. 현재 활성화된 채널별 전송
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
                } else {
                    if (client != null && client.player != null) {
                        client.player.sendMessage(Text.translatable("gui.omni_chat.whisper.select_target_first"), true);
                    }
                }
            }
            case GLOBAL, ALL -> OmniChatPrefixHelper.sendGlobalChat(text);
        }
    }
}
