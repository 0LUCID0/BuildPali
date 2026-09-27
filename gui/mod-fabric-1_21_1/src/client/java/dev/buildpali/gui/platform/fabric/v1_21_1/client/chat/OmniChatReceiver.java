package dev.buildpali.gui.platform.fabric.v1_21_1.client.chat;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Handles parsing and classification of incoming chat messages (player chat, system/game notices, whispers, group messages).
 */
public class OmniChatReceiver {

    private static final Pattern COLOR_CODE_PATTERN = Pattern.compile("§[0-9a-fklmnorA-FK-NOR]");

    private final OmniChatManager manager;
    private final OmniChatRoomStorage storage;

    public OmniChatReceiver(OmniChatManager manager, OmniChatRoomStorage storage) {
        this.manager = manager;
        this.storage = storage;
    }

    public void onReceivePlayerChat(String raw, String verifiedSender) {
        if (raw == null || raw.isBlank()) return;
        String clean = COLOR_CODE_PATTERN.matcher(raw).replaceAll("").trim();

        String sender = (verifiedSender != null && !verifiedSender.isBlank()) ? verifiedSender : extractSenderFallback(clean);
        boolean isSelf = sender.equalsIgnoreCase(manager.getSelfName());

        String playerTitle = null;
        String content = clean;

        if (clean.contains(sender)) {
            int sIdx = clean.indexOf(sender);
            String prefixPart = clean.substring(0, sIdx).trim();
            if (prefixPart.startsWith("<")) prefixPart = prefixPart.substring(1).trim();
            if (prefixPart.endsWith(">")) prefixPart = prefixPart.substring(0, prefixPart.length() - 1).trim();

            String afterSender = clean.substring(sIdx + sender.length()).trim();

            if (afterSender.startsWith("[") && afterSender.contains("]")) {
                int closeIdx = afterSender.indexOf(']');
                String suffixTitle = afterSender.substring(0, closeIdx + 1).trim();
                afterSender = afterSender.substring(closeIdx + 1).trim();
                prefixPart = prefixPart.isEmpty() ? suffixTitle : (prefixPart + " " + suffixTitle);
            }

            if (afterSender.startsWith(":") || afterSender.startsWith("»") || afterSender.startsWith(">")) {
                afterSender = afterSender.substring(1).trim();
            }

            content = afterSender.isEmpty() ? clean : afterSender;
            if (!prefixPart.isEmpty()) {
                playerTitle = prefixPart;
            }
        }

        OmniChatManager.ChatMessage chatMsg = new OmniChatManager.ChatMessage(
                OmniChatManager.Channel.GLOBAL, OmniChatManager.MessageType.PLAYER_CHAT, sender, playerTitle, isSelf, content, null);
        storage.addGlobalMessage(chatMsg);
        manager.notifyChanged();
    }

    private String extractSenderFallback(String clean) {
        if (clean.startsWith("<")) {
            int close = clean.indexOf('>');
            if (close > 1) {
                return clean.substring(1, close).trim();
            }
        }
        return "Player";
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
