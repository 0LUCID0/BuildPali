package dev.buildpali.gui.platform.fabric.v1_21_1.client.chat;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 통합 옴니채팅 세션 및 1:1 귓속말 / 그룹 단톡방(길드, 파티, 마을) / 칭호 관리자 (OmniChatManager)
 * Storage, Receiver, Dispatcher로 책임이 분리된 조율자 클래스입니다.
 */
public final class OmniChatManager {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-gui");

    private static final OmniChatManager INSTANCE = new OmniChatManager();

    public enum Channel {
        AI,
        GLOBAL,
        WHISPER,
        ALL
    }

    public enum MessageType {
        PLAYER_CHAT,
        WHISPER,
        COMMAND_INPUT,
        COMMAND_OUTPUT,
        SYSTEM_NOTICE,
        ADVANCEMENT,
        TEAM_CHAT,
        GROUP_CHAT
    }

    public static class GroupChannelInfo {
        public final String id;
        public final String nameKey;
        public final String icon;
        public final String commandPrefix;
        public final Pattern pattern;

        public GroupChannelInfo(String id, String nameKey, String icon, String commandPrefix, Pattern pattern) {
            this.id = id;
            this.nameKey = nameKey;
            this.icon = icon;
            this.commandPrefix = commandPrefix;
            this.pattern = pattern;
        }
    }

    public static class ChatMessage {
        public final Channel channel;
        public final MessageType type;
        public final String senderName;
        public final String playerTitle;
        public final boolean isSelf;
        public final String content;
        public final String timestamp;
        public final String whisperTarget;

        public ChatMessage(Channel channel, MessageType type, String senderName, String playerTitle, boolean isSelf, String content, String whisperTarget) {
            this.channel = channel;
            this.type = type != null ? type : MessageType.PLAYER_CHAT;
            this.senderName = senderName != null ? senderName : "System";
            this.playerTitle = (playerTitle != null && !playerTitle.isBlank()) ? playerTitle.trim() : null;
            this.isSelf = isSelf;
            this.content = content != null ? content : "";
            this.whisperTarget = whisperTarget;
            this.timestamp = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        }

        public ChatMessage(Channel channel, MessageType type, String senderName, boolean isSelf, String content, String whisperTarget) {
            this(channel, type, senderName, null, isSelf, content, whisperTarget);
        }
    }

    public static final List<GroupChannelInfo> GROUP_CHANNELS = List.of(
            new GroupChannelInfo("guild", "gui.omni_chat.group.guild", "[G]", "/g ",
                    Pattern.compile("^(?:\\[(?:Guild|길드|G|Clan|클랜)\\])\\s*(?:<([a-zA-Z0-9_]{2,16})>|([a-zA-Z0-9_]{2,16})(?:\\s*[:»>→]\\s*|\\s+))\\s*(.+)$", Pattern.CASE_INSENSITIVE)),
            new GroupChannelInfo("party", "gui.omni_chat.group.party", "[P]", "/p ",
                    Pattern.compile("^(?:\\[(?:Party|파티|P|Team|팀)\\]|->\\s*\\[(?:Team|Party)\\])\\s*(?:<([a-zA-Z0-9_]{2,16})>|([a-zA-Z0-9_]{2,16})(?:\\s*[:»>→]\\s*|\\s+))\\s*(.+)$", Pattern.CASE_INSENSITIVE)),
            new GroupChannelInfo("town", "gui.omni_chat.group.town", "[T]", "/tc ",
                    Pattern.compile("^(?:\\[(?:Town|마을|TC|Nation|국가)\\])\\s*(?:<([a-zA-Z0-9_]{2,16})>|([a-zA-Z0-9_]{2,16})(?:\\s*[:»>→]\\s*|\\s+))\\s*(.+)$", Pattern.CASE_INSENSITIVE))
    );

    private final OmniChatRoomStorage storage = new OmniChatRoomStorage();
    private final OmniChatReceiver receiver = new OmniChatReceiver(this, storage);
    private final OmniChatDispatcher dispatcher = new OmniChatDispatcher(this, storage);

    private final Map<String, String> customGroupPrefixes = new ConcurrentHashMap<>();

    private Channel activeChannel = Channel.AI;
    private String selectedWhisperPlayer = null;
    private String selectedGroupId = null;
    private boolean showCommandFeedback = true;
    private String prefilledText = null;
    private boolean requestFocus = false;

    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    private OmniChatManager() {}

    public static OmniChatManager getInstance() {
        return INSTANCE;
    }

    public Channel getActiveChannel() {
        return activeChannel;
    }

    public void setActiveChannel(Channel channel) {
        this.activeChannel = channel;
        notifyChanged();
    }

    public boolean isShowCommandFeedback() {
        return showCommandFeedback;
    }

    public void toggleCommandFeedback() {
        this.showCommandFeedback = !this.showCommandFeedback;
        notifyChanged();
    }

    public String getSelectedWhisperPlayer() {
        return selectedWhisperPlayer;
    }

    public void setSelectedWhisperPlayer(String playerName) {
        this.selectedWhisperPlayer = playerName;
        if (playerName != null) {
            this.selectedGroupId = null;
            storage.clearWhisperUnread(playerName);
        }
        notifyChanged();
    }

    public String getSelectedGroupId() {
        return selectedGroupId;
    }

    public void setSelectedGroupId(String groupId) {
        this.selectedGroupId = groupId;
        if (groupId != null) {
            this.selectedWhisperPlayer = null;
            storage.clearGroupUnread(groupId);
        }
        notifyChanged();
    }

    public String consumePrefilledText() {
        String t = prefilledText;
        prefilledText = null;
        return t;
    }

    public void setPrefilledText(String text) {
        this.prefilledText = text;
        this.requestFocus = true;
        notifyChanged();
    }

    public boolean consumeRequestFocus() {
        boolean req = requestFocus;
        requestFocus = false;
        return req;
    }

    public void requestFocus() {
        this.requestFocus = true;
        notifyChanged();
    }

    public void addListener(Runnable listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    public void notifyChanged() {
        for (Runnable r : listeners) {
            try {
                r.run();
            } catch (Exception failure) {
                LOG.debug("A chat listener failed", failure);
            }
        }
    }

    // ========== Storage Queries Delegation ==========

    public List<ChatMessage> getGlobalMessages() {
        return storage.getGlobalMessages();
    }

    public List<ChatMessage> getAllMessages() {
        return storage.getAllMessages();
    }

    public Map<String, List<ChatMessage>> getWhisperRooms() {
        return storage.getWhisperRooms();
    }

    public List<ChatMessage> getWhisperMessages(String playerName) {
        return storage.getWhisperMessages(playerName);
    }

    public List<ChatMessage> getGroupMessages(String groupId) {
        return storage.getGroupMessages(groupId);
    }

    public int getUnreadCount(String playerName) {
        return storage.getUnreadCount(playerName);
    }

    public int getGroupUnreadCount(String groupId) {
        return storage.getGroupUnreadCount(groupId);
    }

    public int getTotalUnreadWhispers() {
        return storage.getTotalUnreadWhispers();
    }

    public List<String> getWhisperCandidates() {
        return storage.getWhisperCandidates(getSelfName());
    }

    // ========== Receiver Delegation ==========

    public void onReceivePlayerChat(String raw, String verifiedSender) {
        receiver.onReceivePlayerChat(raw, verifiedSender);
    }

    public void onReceiveGameMessage(String raw) {
        onReceiveGameMessage(raw, false);
    }

    public void onReceiveGameMessage(String raw, boolean isGameMessage) {
        receiver.onReceiveGameMessage(raw, isGameMessage, GROUP_CHANNELS);
    }

    // ========== Dispatcher Delegation ==========

    public void sendMessage(String text) {
        dispatcher.sendMessage(text);
    }

    // ========== Group Prefix Helpers ==========

    public GroupChannelInfo getGroupInfo(String groupId) {
        return OmniChatPrefixHelper.getGroupInfo(groupId);
    }

    public String getEffectiveGroupPrefix(String groupId) {
        return OmniChatPrefixHelper.getEffectiveGroupPrefix(groupId, customGroupPrefixes);
    }

    public void setCustomGroupPrefix(String groupId, String prefix) {
        if (groupId == null) return;
        if (prefix == null || prefix.isBlank()) {
            customGroupPrefixes.remove(groupId.toLowerCase());
        } else {
            customGroupPrefixes.put(groupId.toLowerCase(), prefix.trim());
        }
        notifyChanged();
    }

    public String detectServerGroupPrefix(String groupId) {
        return OmniChatPrefixHelper.detectServerGroupPrefix(groupId);
    }

    public void sendGroupMessage(String groupId, String text) {
        OmniChatPrefixHelper.sendGroupMessage(getEffectiveGroupPrefix(groupId), text);
    }

    public String getSelfName() {
        return OmniChatPrefixHelper.getSelfName();
    }
}
