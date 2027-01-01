package dev.buildpali.gui.platform.fabric.v1_21_1.client.chat;

import java.util.List;

/**
 * Routes incoming player and game chat events into bounded OmniChat rooms and updates unread counters.
 */
public class OmniChatReceiver {

    private final OmniChatManager manager;
    private final OmniChatRoomStorage storage;

    public OmniChatReceiver(OmniChatManager manager, OmniChatRoomStorage storage) {
        this.manager = manager;
        this.storage = storage;
    }

    public void onReceivePlayerChat(String raw, String verifiedSender) {
        OmniChatManager.ChatMessage chatMsg = OmniChatPatternParser.parsePlayerChat(raw, verifiedSender, manager.getSelfName());
        if (chatMsg == null) return;
        storage.addGlobalMessage(chatMsg);
        manager.notifyChanged();
    }

    public void onReceiveGameMessage(String raw, boolean isGameMessage, List<OmniChatManager.GroupChannelInfo> groupChannels) {
        if (raw == null || raw.isBlank()) return;
        String clean = OmniChatPatternParser.stripColorCodes(raw);
        var result = OmniChatPatternParser.parseGameMessage(clean, isGameMessage, manager.getSelfName(), groupChannels);
        if (result == null || result.kind() == OmniChatPatternParser.ParsedResult.Kind.IGNORED) return;

        switch (result.kind()) {
            case WHISPER_IN -> addWhisperMessage(result.whisperTarget(), result.message().senderName, false, result.message().content);
            case WHISPER_OUT -> addWhisperMessage(result.whisperTarget(), manager.getSelfName(), true, result.message().content);
            case GROUP -> {
                String gId = result.groupId();
                storage.addGroupMessage(gId, result.message());
                if (!result.message().isSelf && (manager.getActiveChannel() != OmniChatManager.Channel.WHISPER || !gId.equals(manager.getSelectedGroupId()))) {
                    storage.incrementGroupUnread(gId);
                }
                manager.notifyChanged();
            }
            case ADVANCEMENT, PLAYER_CHAT, SYSTEM_OR_COMMAND -> {
                storage.addGlobalMessage(result.message());
                manager.notifyChanged();
            }
        }
    }

    private void addWhisperMessage(String roomPlayer, String sender, boolean isSelf, String text) {
        OmniChatManager.ChatMessage msg = new OmniChatManager.ChatMessage(
                OmniChatManager.Channel.WHISPER, OmniChatManager.MessageType.WHISPER, sender, isSelf, text, roomPlayer);
        storage.addWhisperMessage(roomPlayer, msg);

        if (!isSelf && (manager.getActiveChannel() != OmniChatManager.Channel.WHISPER || !roomPlayer.equalsIgnoreCase(manager.getSelectedWhisperPlayer()))) {
            storage.incrementWhisperUnread(roomPlayer);
        }

        manager.notifyChanged();
    }
}
