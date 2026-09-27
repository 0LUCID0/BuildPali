package dev.buildpali.gui.platform.fabric.v1_21_1.client.chat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Storage and unread state tracker for global, whisper, and group chat rooms.
 */
public class OmniChatRoomStorage {

    private final List<OmniChatManager.ChatMessage> globalMessages = new CopyOnWriteArrayList<>();
    private final List<OmniChatManager.ChatMessage> allMessages = new CopyOnWriteArrayList<>();
    private final Map<String, List<OmniChatManager.ChatMessage>> whisperRooms = new ConcurrentHashMap<>();
    private final Map<String, List<OmniChatManager.ChatMessage>> groupRooms = new ConcurrentHashMap<>();

    private final Map<String, Integer> unreadWhispers = new ConcurrentHashMap<>();
    private final Map<String, Integer> unreadGroupMessages = new ConcurrentHashMap<>();

    public List<OmniChatManager.ChatMessage> getGlobalMessages() {
        return Collections.unmodifiableList(new ArrayList<>(globalMessages));
    }

    public List<OmniChatManager.ChatMessage> getAllMessages() {
        return Collections.unmodifiableList(new ArrayList<>(allMessages));
    }

    public Map<String, List<OmniChatManager.ChatMessage>> getWhisperRooms() {
        return Collections.unmodifiableMap(whisperRooms);
    }

    public List<OmniChatManager.ChatMessage> getWhisperMessages(String playerName) {
        if (playerName == null) return Collections.emptyList();
        List<OmniChatManager.ChatMessage> list = whisperRooms.get(playerName);
        return list != null ? Collections.unmodifiableList(new ArrayList<>(list)) : Collections.emptyList();
    }

    public List<OmniChatManager.ChatMessage> getGroupMessages(String groupId) {
        if (groupId == null) return Collections.emptyList();
        List<OmniChatManager.ChatMessage> list = groupRooms.get(groupId);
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

    public void clearWhisperUnread(String playerName) {
        if (playerName != null) {
            unreadWhispers.put(playerName, 0);
        }
    }

    public void clearGroupUnread(String groupId) {
        if (groupId != null) {
            unreadGroupMessages.put(groupId, 0);
        }
    }

    public void addGlobalMessage(OmniChatManager.ChatMessage msg) {
        globalMessages.add(msg);
        allMessages.add(msg);
    }

    public void addGroupMessage(String groupId, OmniChatManager.ChatMessage msg) {
        groupRooms.computeIfAbsent(groupId, k -> new CopyOnWriteArrayList<>()).add(msg);
        allMessages.add(msg);
    }

    public void incrementGroupUnread(String groupId) {
        unreadGroupMessages.put(groupId, unreadGroupMessages.getOrDefault(groupId, 0) + 1);
    }

    public void addWhisperMessage(String roomPlayer, OmniChatManager.ChatMessage msg) {
        whisperRooms.computeIfAbsent(roomPlayer, k -> new CopyOnWriteArrayList<>()).add(msg);
        allMessages.add(msg);
    }

    public void incrementWhisperUnread(String roomPlayer) {
        unreadWhispers.put(roomPlayer, unreadWhispers.getOrDefault(roomPlayer, 0) + 1);
    }

    public List<String> getWhisperCandidates(String selfName) {
        Set<String> set = new LinkedHashSet<>(whisperRooms.keySet());
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.getNetworkHandler() != null) {
            for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
                if (entry.getProfile() != null && entry.getProfile().getName() != null) {
                    String name = entry.getProfile().getName();
                    if (!name.equalsIgnoreCase(selfName)) {
                        set.add(name);
                    }
                }
            }
        }
        return new ArrayList<>(set);
    }
}
