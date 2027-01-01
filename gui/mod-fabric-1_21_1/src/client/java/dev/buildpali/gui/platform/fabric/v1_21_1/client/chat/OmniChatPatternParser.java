package dev.buildpali.gui.platform.fabric.v1_21_1.client.chat;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.Channel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.ChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.GroupChannelInfo;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.MessageType;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Single source of truth for stripping Minecraft color codes and classifying incoming player and game chat messages.
 */
public final class OmniChatPatternParser {

    private OmniChatPatternParser() {}

    public static final Pattern COLOR_CODE_PATTERN = Pattern.compile("§[0-9a-fklmnorA-FK-NOR]");

    public static final Pattern[] INCOMING_WHISPER_PATTERNS = {
            Pattern.compile("^([a-zA-Z0-9_]{2,16}) whispers to you:\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^([a-zA-Z0-9_]{2,16})님이 당신에게 귓속말:\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^\\[([a-zA-Z0-9_]{2,16})\\s*(?:->|»|→)\\s*(?:me|you|나|당신)\\]\\s*:?\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^[\\[\\(](?:From|보낸사람)\\s*([a-zA-Z0-9_]{2,16})[\\]\\)]\\s*:?\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^([a-zA-Z0-9_]{2,16})\\s*(?:->|»|→)\\s*(?:me|you|나|당신):\\s*(.+)$", Pattern.CASE_INSENSITIVE)
    };

    public static final Pattern[] OUTGOING_WHISPER_PATTERNS = {
            Pattern.compile("^(?:You whisper to)\\s*([a-zA-Z0-9_]{2,16}):\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^(?:당신이)\\s*([a-zA-Z0-9_]{2,16})(?:님에게 귓속말)?:\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^\\[(?:me|you|나|당신)\\s*(?:->|»|→)\\s*([a-zA-Z0-9_]{2,16})\\]\\s*:?\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^[\\[\\(](?:To|받는사람)\\s*([a-zA-Z0-9_]{2,16})[\\]\\)]\\s*:?\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^(?:me|you|나|당신)\\s*(?:->|»|→)\\s*([a-zA-Z0-9_]{2,16}):\\s*(.+)$", Pattern.CASE_INSENSITIVE)
    };

    public static final Pattern[] ADVANCEMENT_PATTERNS = {
            Pattern.compile("^([a-zA-Z0-9_]{2,16}) (?:has made the advancement|has completed the challenge|has reached the goal) \\[(.+)\\]$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^([a-zA-Z0-9_]{2,16})님이 \\[(.+)\\] (?:발전 과제를 달성했습니다|도전 과제를 달성했습니다|목표를 달성했습니다)$", Pattern.CASE_INSENSITIVE)
    };

    public static final Pattern NOTICE_PATTERNS = Pattern.compile(
            ".*(joined the game|left the game|접속했습니다|퇴장했습니다|참여했습니다|나갔습니다|fell from|was slain by|drowned|blew up|hit the ground|suffocated|burned|살해당했습니다|낙사했습니다|폭사했습니다|익사했습니다).*",
            Pattern.CASE_INSENSITIVE);

    public record ParsedResult(
            Kind kind,
            ChatMessage message,
            String whisperTarget,
            String groupId
    ) {
        public enum Kind {
            WHISPER_IN,
            WHISPER_OUT,
            GROUP,
            ADVANCEMENT,
            PLAYER_CHAT,
            SYSTEM_OR_COMMAND,
            IGNORED
        }
    }

    public static String stripColorCodes(String raw) {
        if (raw == null) return "";
        return COLOR_CODE_PATTERN.matcher(raw).replaceAll("").trim();
    }

    /**
     * Parses a verified player chat line, extracting optional rank/title prefix or suffix and the clean message body.
     */
    public static ChatMessage parsePlayerChat(String raw, String verifiedSender, String selfName) {
        String clean = stripColorCodes(raw);
        if (clean.isEmpty()) return null;

        if ((verifiedSender == null || verifiedSender.isBlank()) && clean.startsWith("[")) {
            int close = clean.indexOf(']');
            if (close > 1 && close + 1 < clean.length()) {
                String tag = clean.substring(1, close).trim();
                String body = clean.substring(close + 1).trim();
                if (!body.isEmpty()) {
                    MessageType type = "Server".equalsIgnoreCase(tag) ? MessageType.SYSTEM_NOTICE : MessageType.PLAYER_CHAT;
                    return new ChatMessage(Channel.GLOBAL, type, tag, null, false, body, null);
                }
            }
        }

        String sender = (verifiedSender != null && !verifiedSender.isBlank()) ? verifiedSender : extractSenderFallback(clean);
        boolean isSelf = selfName != null && sender.equalsIgnoreCase(selfName);

        String playerTitle = null;
        String content = clean;

        if (clean.contains(sender)) {
            int sIdx = clean.indexOf(sender);
            String prefixPart = clean.substring(0, sIdx).trim();
            if (prefixPart.startsWith("<")) prefixPart = prefixPart.substring(1).trim();
            if (prefixPart.endsWith(">")) prefixPart = prefixPart.substring(0, prefixPart.length() - 1).trim();

            String afterSender = clean.substring(sIdx + sender.length()).trim();
            if (afterSender.startsWith(">")) afterSender = afterSender.substring(1).trim();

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

        return new ChatMessage(Channel.GLOBAL, MessageType.PLAYER_CHAT, sender, playerTitle, isSelf, content, null);
    }

    private static String extractSenderFallback(String clean) {
        if (clean.startsWith("<")) {
            int close = clean.indexOf('>');
            if (close > 1) {
                return clean.substring(1, close).trim();
            }
        }
        return "Player";
    }

    public static ParsedResult parseGameMessage(String clean, boolean isGameMessage, String selfName, List<GroupChannelInfo> groups) {
        if (clean == null || clean.isBlank()) return null;

        // 1. Incoming whisper
        for (Pattern p : INCOMING_WHISPER_PATTERNS) {
            Matcher m = p.matcher(clean);
            if (m.find()) {
                String sender = m.group(1).trim();
                String msg = m.group(2).trim();
                ChatMessage chatMsg = new ChatMessage(Channel.WHISPER, MessageType.WHISPER, sender, false, msg, sender);
                return new ParsedResult(ParsedResult.Kind.WHISPER_IN, chatMsg, sender, null);
            }
        }

        // 2. Outgoing whisper
        for (Pattern p : OUTGOING_WHISPER_PATTERNS) {
            Matcher m = p.matcher(clean);
            if (m.find()) {
                String target = m.group(1).trim();
                String msg = m.group(2).trim();
                ChatMessage chatMsg = new ChatMessage(Channel.WHISPER, MessageType.WHISPER, selfName, true, msg, target);
                return new ParsedResult(ParsedResult.Kind.WHISPER_OUT, chatMsg, target, null);
            }
        }

        // 3. Group channels (Guild, Party, Town)
        if (groups != null) {
            for (GroupChannelInfo group : groups) {
                Matcher m = group.pattern.matcher(clean);
                if (m.find()) {
                    String sender = m.group(1) != null ? m.group(1).trim() : (m.group(2) != null ? m.group(2).trim() : "Member");
                    String msg = m.group(3).trim();
                    boolean isSelf = selfName != null && sender.equalsIgnoreCase(selfName);
                    ChatMessage groupMsg = new ChatMessage(Channel.WHISPER, MessageType.GROUP_CHAT, sender, "[" + group.id.toUpperCase() + "]", isSelf, msg, group.id);
                    return new ParsedResult(ParsedResult.Kind.GROUP, groupMsg, null, group.id);
                }
            }
        }

        // 4. Advancement
        for (Pattern p : ADVANCEMENT_PATTERNS) {
            Matcher m = p.matcher(clean);
            if (m.find()) {
                String player = m.group(1).trim();
                String title = m.group(2).trim();
                ChatMessage advMsg = new ChatMessage(Channel.GLOBAL, MessageType.ADVANCEMENT, player, false, title, null);
                return new ParsedResult(ParsedResult.Kind.ADVANCEMENT, advMsg, null, null);
            }
        }

        // 5. Fallback player chat
        if (!isGameMessage && clean.startsWith("<")) {
            int close = clean.indexOf('>');
            if (close > 1) {
                String sender = clean.substring(1, close).trim();
                String msg = clean.substring(close + 1).trim();
                boolean isSelf = selfName != null && sender.equalsIgnoreCase(selfName);
                ChatMessage chatMsg = new ChatMessage(Channel.GLOBAL, MessageType.PLAYER_CHAT, sender, isSelf, msg, null);
                return new ParsedResult(ParsedResult.Kind.PLAYER_CHAT, chatMsg, null, null);
            }
        }

        // 6. System notice or command feedback (AI lines stay in AiSessionManager)
        if (!clean.startsWith("[AI]") && !clean.startsWith("AI ")) {
            boolean isNotice = NOTICE_PATTERNS.matcher(clean).matches()
                    || clean.startsWith("[공지]") || clean.startsWith("[Notice]") || clean.startsWith("[Server]")
                    || clean.startsWith("[Broadcast]") || clean.startsWith("[알림]");

            MessageType type = isNotice ? MessageType.SYSTEM_NOTICE : MessageType.COMMAND_OUTPUT;
            String sender = type == MessageType.COMMAND_OUTPUT ? "Command" : "System";
            ChatMessage noticeMsg = new ChatMessage(Channel.GLOBAL, type, sender, false, clean, null);
            return new ParsedResult(ParsedResult.Kind.SYSTEM_OR_COMMAND, noticeMsg, null, null);
        }

        return new ParsedResult(ParsedResult.Kind.IGNORED, null, null, null);
    }
}
