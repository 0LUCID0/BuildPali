package dev.buildpali.gui.platform.fabric.v1_21_1.client.chat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bounded storage and unread-counter tracker for global, whisper, group, and unified Minecraft chat rooms.
 */
public class OmniChatRoomStorage {

    public static final int MAX_GLOBAL_MESSAGES = 200;
    public static final int MAX_ALL_MESSAGES = 400;
    public static final int MAX_ROOM_MESSAGES = 150;

    private final Deque<OmniChatManager.ChatMessage> globalMessages = new ArrayDeque<>();
    private final Deque<OmniChatManager.ChatMessage> allMessages = new ArrayDeque<>();
    private final Map<String, Deque<OmniChatManager.ChatMessage>> whisperRooms = new LinkedHashMap<>();
    private final Map<String, Deque<OmniChatManager.ChatMessage>> groupRooms = new LinkedHashMap<>();

    private final Map<String, Integer> unreadWhispers = new ConcurrentHashMap<>();
    private final Map<String, Integer> unreadGroupMessages = new ConcurrentHashMap<>();

    public synchronized List<OmniChatManager.ChatMessage> getGlobalMessages() {
        return Collections.unmodifiableList(new ArrayList<>(globalMessages));
    }

    public synchronized List<OmniChatManager.ChatMessage> getAllMessages() {
        return Collections.unmodifiableList(new ArrayList<>(allMessages));
    }

    public synchronized Map<String, List<OmniChatManager.ChatMessage>> getWhisperRooms() {
        Map<String, List<OmniChatManager.ChatMessage>> snapshot = new LinkedHashMap<>();
        for (Map.Entry<String, Deque<OmniChatManager.ChatMessage>> entry : whisperRooms.entrySet()) {
            snapshot.put(entry.getKey(), Collections.unmodifiableList(new ArrayList<>(entry.getValue())));
        }
        return Collections.unmodifiableMap(snapshot);
    }

    public synchronized List<OmniChatManager.ChatMessage> getWhisperMessages(String playerName) {
        if (playerName == null) return Collections.emptyList();
        Deque<OmniChatManager.ChatMessage> deque = whisperRooms.get(playerName);
        return deque != null ? Collections.unmodifiableList(new ArrayList<>(deque)) : Collections.emptyList();
    }

    public synchronized List<OmniChatManager.ChatMessage> getGroupMessages(String groupId) {
        if (groupId == null) return Collections.emptyList();
        Deque<OmniChatManager.ChatMessage> deque = groupRooms.get(groupId);
        return deque != null ? Collections.unmodifiableList(new ArrayList<>(deque)) : Collections.emptyList();
    }

    public int getUnreadCount(String playerName) {
        return playerName == null ? 0 : unreadWhispers.getOrDefault(playerName, 0);
    }

    public int getGroupUnreadCount(String groupId) {
        return groupId == null ? 0 : unreadGroupMessages.getOrDefault(groupId, 0);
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

    public synchronized void addGlobalMessage(OmniChatManager.ChatMessage msg) {
        if (msg == null) return;
        appendCapped(globalMessages, msg, MAX_GLOBAL_MESSAGES);
        appendCapped(allMessages, msg, MAX_ALL_MESSAGES);
    }

    public synchronized void addGroupMessage(String groupId, OmniChatManager.ChatMessage msg) {
        if (groupId == null || msg == null) return;
        Deque<OmniChatManager.ChatMessage> room = groupRooms.computeIfAbsent(groupId, k -> new ArrayDeque<>());
        appendCapped(room, msg, MAX_ROOM_MESSAGES);
        appendCapped(allMessages, msg, MAX_ALL_MESSAGES);
    }

    public void incrementGroupUnread(String groupId) {
        if (groupId != null) {
            unreadGroupMessages.merge(groupId, 1, Integer::sum);
        }
    }

    public synchronized void addWhisperMessage(String roomPlayer, OmniChatManager.ChatMessage msg) {
        if (roomPlayer == null || msg == null) return;
        Deque<OmniChatManager.ChatMessage> room = whisperRooms.computeIfAbsent(roomPlayer, k -> new ArrayDeque<>());
        appendCapped(room, msg, MAX_ROOM_MESSAGES);
        appendCapped(allMessages, msg, MAX_ALL_MESSAGES);
    }

    public void incrementWhisperUnread(String roomPlayer) {
        if (roomPlayer != null) {
            unreadWhispers.merge(roomPlayer, 1, Integer::sum);
        }
    }

    public synchronized void clearGlobal() {
        globalMessages.clear();
    }

    public synchronized void clearAll() {
        allMessages.clear();
    }

    public synchronized void clearWhisperRoom(String playerName) {
        if (playerName != null) {
            Deque<OmniChatManager.ChatMessage> room = whisperRooms.get(playerName);
            if (room != null) room.clear();
            unreadWhispers.put(playerName, 0);
        }
    }

    public synchronized void clearGroupRoom(String groupId) {
        if (groupId != null) {
            Deque<OmniChatManager.ChatMessage> room = groupRooms.get(groupId);
            if (room != null) room.clear();
            unreadGroupMessages.put(groupId, 0);
        }
    }

    public synchronized void clearEverything() {
        globalMessages.clear();
        allMessages.clear();
        whisperRooms.clear();
        groupRooms.clear();
        unreadWhispers.clear();
        unreadGroupMessages.clear();
    }

    public synchronized List<String> getWhisperCandidates(String selfName) {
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

    private static void appendCapped(Deque<OmniChatManager.ChatMessage> deque, OmniChatManager.ChatMessage msg, int max) {
        while (deque.size() >= max) {
            deque.removeFirst();
        }
        deque.addLast(msg);
    }
}
