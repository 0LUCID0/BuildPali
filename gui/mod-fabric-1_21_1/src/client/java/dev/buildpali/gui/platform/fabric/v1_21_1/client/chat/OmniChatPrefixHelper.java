package dev.buildpali.gui.platform.fabric.v1_21_1.client.chat;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.GroupChannelInfo;
import net.minecraft.client.MinecraftClient;

import java.util.Map;

/**
 * 옴니채팅 그룹 채널 접두사 감지 및 메시지 발송 헬퍼.
 */
public final class OmniChatPrefixHelper {

    private OmniChatPrefixHelper() {}

    public static GroupChannelInfo getGroupInfo(String groupId) {
        for (GroupChannelInfo g : OmniChatManager.GROUP_CHANNELS) {
            if (g.id.equalsIgnoreCase(groupId)) return g;
        }
        return null;
    }

    public static String getEffectiveGroupPrefix(String groupId, Map<String, String> customPrefixes) {
        if (groupId == null) return "/g ";
        String custom = customPrefixes.get(groupId.toLowerCase());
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

    public static String detectServerGroupPrefix(String groupId) {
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

    public static void sendGroupMessage(String prefix, String text) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.player.networkHandler == null) return;

        String p = prefix.trim();
        if (p.startsWith("/")) {
            String cmd = p.substring(1).trim();
            client.player.networkHandler.sendChatCommand(cmd + " " + text);
        } else if (isWordStart(p)) {
            client.player.networkHandler.sendChatCommand(p + " " + text);
        } else {
            client.player.networkHandler.sendChatMessage(p + text);
        }
    }

    private static boolean isWordStart(String s) {
        if (s.isEmpty()) return false;
        char c = s.charAt(0);
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_';
    }

    public static void sendGlobalChat(String text) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null && client.player.networkHandler != null) {
            client.player.networkHandler.sendChatMessage(text);
        }
    }

    public static String getSelfName() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) {
            return client.player.getName().getString();
        }
        return "Player";
    }
}
