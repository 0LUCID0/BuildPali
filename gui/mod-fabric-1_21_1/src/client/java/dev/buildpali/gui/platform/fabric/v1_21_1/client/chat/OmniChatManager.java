package dev.buildpali.gui.platform.fabric.v1_21_1.client.chat;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.text.Text;

/**
 * 통합 옴니채팅 세션 및 1:1 귓속말 / 그룹 단톡방(길드, 파티, 마을) / 칭호 관리자 (OmniChatManager)
 */
public final class OmniChatManager {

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
        public final String playerTitle; // 칭호 / 플러그인 랭크 (예: [VIP], [Admin], [길드] 등)
        public final boolean isSelf;
        public final String content;
        public final String timestamp;
        public final String whisperTarget; // 귓속말 상대 플레이어 이름 또는 그룹 ID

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

    // 그룹 채널 정보 정의 (길드, 파티, 마을)
    public static final List<GroupChannelInfo> GROUP_CHANNELS = List.of(
            new GroupChannelInfo("guild", "gui.omni_chat.group.guild", "🛡️", "/g ",
                    Pattern.compile("^(?:\\[(?:Guild|길드|G|Clan|클랜)\\])\\s*(?:<([a-zA-Z0-9_]{2,16})>|([a-zA-Z0-9_]{2,16})(?:\\s*[:»>→]\\s*|\\s+))\\s*(.+)$", Pattern.CASE_INSENSITIVE)),
            new GroupChannelInfo("party", "gui.omni_chat.group.party", "⚔️", "/p ",
                    Pattern.compile("^(?:\\[(?:Party|파티|P|Team|팀)\\]|->\\s*\\[(?:Team|Party)\\])\\s*(?:<([a-zA-Z0-9_]{2,16})>|([a-zA-Z0-9_]{2,16})(?:\\s*[:»>→]\\s*|\\s+))\\s*(.+)$", Pattern.CASE_INSENSITIVE)),
            new GroupChannelInfo("town", "gui.omni_chat.group.town", "🏰", "/tc ",
                    Pattern.compile("^(?:\\[(?:Town|마을|TC|Nation|국가)\\])\\s*(?:<([a-zA-Z0-9_]{2,16})>|([a-zA-Z0-9_]{2,16})(?:\\s*[:»>→]\\s*|\\s+))\\s*(.+)$", Pattern.CASE_INSENSITIVE))
    );

    private static final Pattern COLOR_CODE_PATTERN = Pattern.compile("§[0-9a-fklmnorA-FK-NOR]");

    // 그룹별 사용자 커스텀 송신 접두사: Map<groupId, prefix>
    private final Map<String, String> customGroupPrefixes = new ConcurrentHashMap<>();

    // 전체/서버 채팅 스트림
    private final List<ChatMessage> globalMessages = new CopyOnWriteArrayList<>();
    // 통합 스트림 (AI + 전체 + 귓속말 + 그룹)
    private final List<ChatMessage> allMessages = new CopyOnWriteArrayList<>();
    // 플레이어별 1:1 귓속말 방: Map<상대 플레이어 닉네임, 메시지 리스트>
    private final Map<String, List<ChatMessage>> whisperRooms = new ConcurrentHashMap<>();
    // 그룹 채널 대화방: Map<그룹 ID(guild, party, town), 메시지 리스트>
    private final Map<String, List<ChatMessage>> groupRooms = new ConcurrentHashMap<>();

    // 플레이어별 읽지 않은 귓속말 수
    private final Map<String, Integer> unreadWhispers = new ConcurrentHashMap<>();
    // 그룹별 읽지 않은 메시지 수
    private final Map<String, Integer> unreadGroupMessages = new ConcurrentHashMap<>();

    // 현재 활성화된 채널
    private Channel activeChannel = Channel.AI;
    // 귓속말 채널에서 현재 선택된 상대 플레이어 이름 (null이면 대화 상대 목록 표시)
    private String selectedWhisperPlayer = null;
    // 귓속말/그룹 탭에서 현재 선택된 그룹 ID (null이면 1:1 선택 또는 목록 표시)
    private String selectedGroupId = null;

    // 명령어 피드백(cmdoutput) 표시 여부 토글 (기본값 true)
    private boolean showCommandFeedback = true;

    private String prefilledText = null;
    private boolean requestFocus = false;

    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    // ── 귓속말 정규식 패턴 (바닐라 및 Essentials, Paper, Spigot 플러그인 전면 지원) ──
    private static final Pattern[] INCOMING_WHISPER_PATTERNS = {
            Pattern.compile("^([a-zA-Z0-9_]{2,16}) whispers to you:\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^([a-zA-Z0-9_]{2,16})님이 당신에게 귓속말:\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^\\[([a-zA-Z0-9_]{2,16})\\s*(?:->|»|→)\\s*(?:me|you|나|당신)\\]\\s*:?\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^[\\[\\(](?:From|보낸사람)\\s*([a-zA-Z0-9_]{2,16})[\\]\\)]\\s*:?\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^([a-zA-Z0-9_]{2,16})\\s*(?:->|»|→)\\s*(?:me|you|나|당신):\\s*(.+)$", Pattern.CASE_INSENSITIVE)
    };

    private static final Pattern[] OUTGOING_WHISPER_PATTERNS = {
            Pattern.compile("^(?:You whisper to)\\s*([a-zA-Z0-9_]{2,16}):\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^(?:당신이)\\s*([a-zA-Z0-9_]{2,16})(?:님에게 귓속말)?:\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^\\[(?:me|you|나|당신)\\s*(?:->|»|→)\\s*([a-zA-Z0-9_]{2,16})\\]\\s*:?\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^[\\[\\(](?:To|받는사람)\\s*([a-zA-Z0-9_]{2,16})[\\]\\)]\\s*:?\\s*(.+)$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^(?:me|you|나|당신)\\s*(?:->|»|→)\\s*([a-zA-Z0-9_]{2,16}):\\s*(.+)$", Pattern.CASE_INSENSITIVE)
    };

    // 발전과제 / 도전과제 패턴
    private static final Pattern[] ADVANCEMENT_PATTERNS = {
            Pattern.compile("^([a-zA-Z0-9_]{2,16}) (?:has made the advancement|has completed the challenge|has reached the goal) \\[(.+)\\]$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^([a-zA-Z0-9_]{2,16})님이 \\[(.+)\\] (?:발전 과제를 달성했습니다|도전 과제를 달성했습니다|목표를 달성했습니다)$", Pattern.CASE_INSENSITIVE)
    };

    // 시스템 공지 / 입장 / 퇴장 / 사망 패턴
    private static final Pattern NOTICE_PATTERNS = Pattern.compile(
            ".*(joined the game|left the game|접속했습니다|퇴장했습니다|참여했습니다|나갔습니다|fell from|was slain by|drowned|blew up|hit the ground|suffocated|burned|살해당했습니다|낙사했습니다|폭사했습니다|익사했습니다).*",
            Pattern.CASE_INSENSITIVE);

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
            this.selectedGroupId = null; // 그룹 선택 해제
            unreadWhispers.put(playerName, 0);
        }
        notifyChanged();
    }

    public String getSelectedGroupId() {
        return selectedGroupId;
    }

    public void setSelectedGroupId(String groupId) {
        this.selectedGroupId = groupId;
        if (groupId != null) {
            this.selectedWhisperPlayer = null; // 1:1 선택 해제
            unreadGroupMessages.put(groupId, 0);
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

    private void notifyChanged() {
        for (Runnable r : listeners) {
            try {
                r.run();
            } catch (Exception ignored) {}
        }
    }

    public List<ChatMessage> getGlobalMessages() {
        return Collections.unmodifiableList(new ArrayList<>(globalMessages));
    }

    public List<ChatMessage> getAllMessages() {
        return Collections.unmodifiableList(new ArrayList<>(allMessages));
    }

    public Map<String, List<ChatMessage>> getWhisperRooms() {
        return Collections.unmodifiableMap(whisperRooms);
    }

    public List<ChatMessage> getWhisperMessages(String playerName) {
        if (playerName == null) return Collections.emptyList();
        List<ChatMessage> list = whisperRooms.get(playerName);
        return list != null ? Collections.unmodifiableList(new ArrayList<>(list)) : Collections.emptyList();
    }

    public List<ChatMessage> getGroupMessages(String groupId) {
        if (groupId == null) return Collections.emptyList();
        List<ChatMessage> list = groupRooms.get(groupId);
        return list != null ? Collections.unmodifiableList(new ArrayList<>(list)) : Collections.emptyList();
    }

    public int getUnreadCount(String playerName) {
        return unreadWhispers.getOrDefault(playerName, 0);
    }

    public int getGroupUnreadCount(String groupId) {
        return unreadGroupMessages.getOrDefault(groupId, 0);
    }

    public int getTotalUnreadWhispers() {
        int sum = 0;
        for (int v : unreadWhispers.values()) sum += v;
        for (int v : unreadGroupMessages.values()) sum += v;
        return sum;
    }

    /**
     * 귓속말 가능한 플레이어 목록 반환 (기존 대화 상대 + 현재 접속자)
     */
    public List<String> getWhisperCandidates() {
        Set<String> set = new LinkedHashSet<>(whisperRooms.keySet());
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.getNetworkHandler() != null) {
            String self = getSelfName();
            for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
                if (entry.getProfile() != null && entry.getProfile().getName() != null) {
                    String name = entry.getProfile().getName();
                    if (!name.equalsIgnoreCase(self)) {
                        set.add(name);
                    }
                }
            }
        }
        return new ArrayList<>(set);
    }

    /**
     * Fabric ALLOW_CHAT 이벤트에서 플레이어 서명된 채팅 수신 (칭호 및 접두사 추출)
     */
    public void onReceivePlayerChat(String raw, String verifiedSender) {
        if (raw == null || raw.isBlank()) return;
        String clean = COLOR_CODE_PATTERN.matcher(raw).replaceAll("").trim();

        String sender = (verifiedSender != null && !verifiedSender.isBlank()) ? verifiedSender : extractSenderFallback(clean);
        boolean isSelf = sender.equalsIgnoreCase(getSelfName());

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

        ChatMessage chatMsg = new ChatMessage(Channel.GLOBAL, MessageType.PLAYER_CHAT, sender, playerTitle, isSelf, content, null);
        globalMessages.add(chatMsg);
        allMessages.add(chatMsg);
        notifyChanged();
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

    public void onReceiveGameMessage(String raw) {
        onReceiveGameMessage(raw, false);
    }

    /**
     * 마인크래프트 서버에서 수신된 게임/시스템 메시지 파싱 및 정밀 분류 적재
     */
    public void onReceiveGameMessage(String raw, boolean isGameMessage) {
        if (raw == null || raw.isBlank()) return;
        String clean = COLOR_CODE_PATTERN.matcher(raw).replaceAll("").trim();

        // 1. 수신된 귓속말 검사 (바닐라 + 플러그인 전 패턴)
        for (Pattern p : INCOMING_WHISPER_PATTERNS) {
            Matcher m = p.matcher(clean);
            if (m.find()) {
                String sender = m.group(1).trim();
                String msg = m.group(2).trim();
                addWhisperMessage(sender, sender, false, msg);
                return;
            }
        }

        // 2. 내가 보낸 귓속말 검사 (바닐라 + 플러그인 전 패턴)
        for (Pattern p : OUTGOING_WHISPER_PATTERNS) {
            Matcher m = p.matcher(clean);
            if (m.find()) {
                String target = m.group(1).trim();
                String msg = m.group(2).trim();
                addWhisperMessage(target, getSelfName(), true, msg);
                return;
            }
        }

        // 3. 그룹 대화방 검사 (길드, 파티, 마을)
        for (GroupChannelInfo group : GROUP_CHANNELS) {
            Matcher m = group.pattern.matcher(clean);
            if (m.find()) {
                String sender = m.group(1) != null ? m.group(1).trim() : (m.group(2) != null ? m.group(2).trim() : "Member");
                String msg = m.group(3).trim();
                boolean isSelf = sender.equalsIgnoreCase(getSelfName());

                ChatMessage groupMsg = new ChatMessage(Channel.WHISPER, MessageType.GROUP_CHAT, sender, "[" + group.id.toUpperCase() + "]", isSelf, msg, group.id);
                groupRooms.computeIfAbsent(group.id, k -> new CopyOnWriteArrayList<>()).add(groupMsg);
                allMessages.add(groupMsg);

                if (!isSelf && (activeChannel != Channel.WHISPER || !group.id.equals(selectedGroupId))) {
                    unreadGroupMessages.put(group.id, unreadGroupMessages.getOrDefault(group.id, 0) + 1);
                }

                notifyChanged();
                return;
            }
        }

        // 4. 발전과제 / 도전과제 달성 검사
        for (Pattern p : ADVANCEMENT_PATTERNS) {
            Matcher m = p.matcher(clean);
            if (m.find()) {
                String player = m.group(1).trim();
                String title = m.group(2).trim();
                ChatMessage advMsg = new ChatMessage(Channel.GLOBAL, MessageType.ADVANCEMENT, player, false, title, null);
                globalMessages.add(advMsg);
                allMessages.add(advMsg);
                notifyChanged();
                return;
            }
        }

        // 5. 일반 유저 채팅 검사 (<Player> message - 게임메시지로 온 경우의 대비)
        if (!isGameMessage && clean.startsWith("<")) {
            int close = clean.indexOf('>');
            if (close > 1) {
                String sender = clean.substring(1, close).trim();
                String msg = clean.substring(close + 1).trim();
                boolean isSelf = sender.equalsIgnoreCase(getSelfName());
                ChatMessage chatMsg = new ChatMessage(Channel.GLOBAL, MessageType.PLAYER_CHAT, sender, isSelf, msg, null);
                globalMessages.add(chatMsg);
                allMessages.add(chatMsg);
                notifyChanged();
                return;
            }
        }

        // 6. 시스템 공지 및 명령어 출력 피드백 (cmdoutput / sendcmdfeedback)
        if (!clean.startsWith("[AI]") && !clean.startsWith("AI ")) {
            boolean isNotice = NOTICE_PATTERNS.matcher(clean).matches()
                    || clean.startsWith("[공지]") || clean.startsWith("[Notice]") || clean.startsWith("[Server]")
                    || clean.startsWith("[Broadcast]") || clean.startsWith("[알림]");

            MessageType type = isNotice ? MessageType.SYSTEM_NOTICE : MessageType.COMMAND_OUTPUT;
            String sender = type == MessageType.COMMAND_OUTPUT ? "Command" : "System";

            ChatMessage sysMsg = new ChatMessage(Channel.GLOBAL, type, sender, false, clean, null);
            globalMessages.add(sysMsg);
            allMessages.add(sysMsg);
            notifyChanged();
        }
    }

    private void addWhisperMessage(String roomPlayer, String sender, boolean isSelf, String text) {
        ChatMessage msg = new ChatMessage(Channel.WHISPER, MessageType.WHISPER, sender, isSelf, text, roomPlayer);
        whisperRooms.computeIfAbsent(roomPlayer, k -> new CopyOnWriteArrayList<>()).add(msg);
        allMessages.add(msg);

        // 현재 그 방을 보고 있지 않으면 안 읽은 카운트 증가
        if (!isSelf && (activeChannel != Channel.WHISPER || !roomPlayer.equalsIgnoreCase(selectedWhisperPlayer))) {
            unreadWhispers.put(roomPlayer, unreadWhispers.getOrDefault(roomPlayer, 0) + 1);
        }

        notifyChanged();
    }

    /**
     * 사용자가 하단 입력창에서 메시지 전송 시
     */
    public void sendMessage(String text) {
        if (text == null || text.isBlank()) return;
        text = text.trim();

        MinecraftClient client = MinecraftClient.getInstance();

        // 1. 명령어 직접 실행 (/...)
        if (text.startsWith("/")) {
            String cmd = text.substring(1).trim();
            ChatMessage cmdMsg = new ChatMessage(Channel.GLOBAL, MessageType.COMMAND_INPUT, getSelfName(), true, text, null);
            globalMessages.add(cmdMsg);
            allMessages.add(cmdMsg);
            notifyChanged();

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
        switch (activeChannel) {
            case AI -> {
                AiSessionManager.getInstance().submitPrompt(text);
            }
            case WHISPER -> {
                if (selectedGroupId != null) {
                    // 그룹 채널 전송 (스마트 커맨드/접두어 및 커스텀 지원)
                    sendGroupMessage(selectedGroupId, text);
                } else if (selectedWhisperPlayer != null && !selectedWhisperPlayer.isBlank()) {
                    // 1:1 귓속말 전송
                    if (client != null && client.player != null && client.player.networkHandler != null) {
                        client.player.networkHandler.sendChatCommand("msg " + selectedWhisperPlayer + " " + text);
                    }
                } else {
                    // 대화 상대나 그룹이 선택되지 않은 로비 상태에서는 전체 채팅으로 잘못 유출되지 않도록 차단하고 액션바 안내 출력
                    if (client != null && client.player != null) {
                        client.player.sendMessage(Text.translatable("gui.omni_chat.whisper.select_target_first"), true);
                    }
                }
            }
            case GLOBAL, ALL -> {
                sendGlobalChat(text);
            }
        }
    }

    public GroupChannelInfo getGroupInfo(String groupId) {
        for (GroupChannelInfo g : GROUP_CHANNELS) {
            if (g.id.equalsIgnoreCase(groupId)) return g;
        }
        return null;
    }

    public String getEffectiveGroupPrefix(String groupId) {
        if (groupId == null) return "/g ";
        String custom = customGroupPrefixes.get(groupId.toLowerCase());
        if (custom != null && !custom.isBlank()) {
            return custom;
        }

        String detected = detectServerGroupPrefix(groupId);
        if (detected != null && !detected.isBlank()) {
            return detected;
        }

        GroupChannelInfo group = getGroupInfo(groupId);
        return group != null ? group.commandPrefix : "/g ";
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
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getNetworkHandler() == null) return null;
        var dispatcher = client.getNetworkHandler().getCommandDispatcher();
        if (dispatcher == null || dispatcher.getRoot() == null) return null;
        var root = dispatcher.getRoot();

        if ("guild".equalsIgnoreCase(groupId)) {
            if (root.getChild("g") != null) return "/g ";
            if (root.getChild("gc") != null) return "/gc ";
            if (root.getChild("guild") != null) return "/guild chat ";
            if (root.getChild("clan") != null) return "/clan chat ";
            if (root.getChild("c") != null) return "/c ";
        } else if ("party".equalsIgnoreCase(groupId)) {
            if (root.getChild("p") != null) return "/p ";
            if (root.getChild("pc") != null) return "/pc ";
            if (root.getChild("party") != null) return "/party chat ";
        } else if ("town".equalsIgnoreCase(groupId)) {
            if (root.getChild("tc") != null) return "/tc ";
            if (root.getChild("t") != null) return "/t c ";
            if (root.getChild("town") != null) return "/town chat ";
        }
        return null;
    }

    public void sendGroupMessage(String groupId, String text) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.player.networkHandler == null) return;

        String prefix = getEffectiveGroupPrefix(groupId).trim();

        if (prefix.startsWith("/")) {
            String cmd = prefix.substring(1).trim();
            client.player.networkHandler.sendChatCommand(cmd + " " + text);
        } else if (isWordStart(prefix)) {
            client.player.networkHandler.sendChatCommand(prefix + " " + text);
        } else {
            client.player.networkHandler.sendChatMessage(prefix + text);
        }
    }

    private static boolean isWordStart(String s) {
        if (s.isEmpty()) return false;
        char c = s.charAt(0);
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_';
    }

    private void sendGlobalChat(String text) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null && client.player.networkHandler != null) {
            client.player.networkHandler.sendChatMessage(text);
        }
    }

    public String getSelfName() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) {
            return client.player.getName().getString();
        }
        return "Player";
    }
}
