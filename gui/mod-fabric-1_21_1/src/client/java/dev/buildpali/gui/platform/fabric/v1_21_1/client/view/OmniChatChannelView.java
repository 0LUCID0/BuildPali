package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.ChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.GroupChannelInfo;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 귓속말 및 그룹(길드/파티/마을) 채널 목록 및 접두사 편집기 뷰.
 */
public final class OmniChatChannelView {

    private static boolean isEditingPrefix = false;

    private OmniChatChannelView() {}

    public static boolean isEditingPrefix() {
        return isEditingPrefix;
    }

    public static void setEditingPrefix(boolean editing) {
        isEditingPrefix = editing;
    }

    public static void toggleEditingPrefix() {
        isEditingPrefix = !isEditingPrefix;
    }

    public static void buildWhisperAndGroupStream(FlowLayout stream, OmniChatManager chatMgr, Runnable onRebuild) {
        String selectedGroup = chatMgr.getSelectedGroupId();
        String selectedPlayer = chatMgr.getSelectedWhisperPlayer();

        if (selectedGroup != null) {
            List<ChatMessage> list = chatMgr.getGroupMessages(selectedGroup);
            for (ChatMessage msg : list) {
                stream.child(AiChatMessageCardRenderer.buildGenericChatCard(msg));
            }
            return;
        }

        if (selectedPlayer != null) {
            List<ChatMessage> list = chatMgr.getWhisperMessages(selectedPlayer);
            for (ChatMessage msg : list) {
                stream.child(AiChatMessageCardRenderer.buildGenericChatCard(msg));
            }
            return;
        }

        var groupHeader = Components.label(Text.translatable("gui.omni_chat.group.section_groups"));
        groupHeader.color(Color.ofArgb(0xFF34D399));
        stream.child(w(groupHeader));

        for (GroupChannelInfo group : OmniChatManager.GROUP_CHANNELS) {
            stream.child(buildGroupCard(group, chatMgr, onRebuild));
        }

        FlowLayout div = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        div.surface(Surface.flat(0xFF27272A));
        stream.child(div);

        var dmHeader = Components.label(Text.translatable("gui.omni_chat.group.section_dms"));
        dmHeader.color(Color.ofArgb(0xFF60A5FA));
        stream.child(w(dmHeader));

        List<String> candidates = chatMgr.getWhisperCandidates();
        if (candidates.isEmpty()) {
            var emptyLabel = Components.label(Text.translatable("gui.omni_chat.whisper.no_players"));
            emptyLabel.color(Color.ofArgb(0xFF6B7280));
            stream.child(w(emptyLabel));
        } else {
            for (String player : candidates) {
                stream.child(buildWhisperPlayerCard(player, chatMgr, onRebuild));
            }
        }
    }

    public static Component buildGroupPrefixEditor(OmniChatManager chatMgr, Runnable onRebuild) {
        String groupId = chatMgr.getSelectedGroupId();
        String curPrefix = chatMgr.getEffectiveGroupPrefix(groupId).trim();

        FlowLayout editor = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        editor.surface(Surface.flat(0xFF18181B));
        editor.padding(Insets.of(4));
        editor.gap(3);

        FlowLayout presetRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        presetRow.gap(3);
        presetRow.verticalAlignment(VerticalAlignment.CENTER);

        var titleLabel = Components.label(Text.translatable("gui.omni_chat.group.prefix_title"));
        titleLabel.color(Color.ofArgb(0xFF34D399));
        presetRow.child(w(titleLabel));

        List<String> presets = getPresetsForGroup(groupId);
        for (String p : presets) {
            var pBtn = Components.button(Text.literal(p), b -> {
                chatMgr.setCustomGroupPrefix(groupId, p);
                isEditingPrefix = false;
                MinecraftClient client = MinecraftClient.getInstance();
                if (client != null && client.player != null) {
                    client.player.sendMessage(Text.translatable("gui.omni_chat.group.prefix_changed", p), true);
                }
                if (onRebuild != null) onRebuild.run();
            });
            size(pBtn, Sizing.content(), Sizing.fixed(16));
            pBtn.renderer(ButtonComponent.Renderer.flat(0xFF27272A, 0xFF3F3F46, 0xFF18181B));
            pBtn.textShadow(false);
            presetRow.child(w(pBtn));
        }
        editor.child(presetRow);

        FlowLayout inputRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        inputRow.gap(3);

        var customBox = Components.textBox(Sizing.expand(), curPrefix);
        customBox.setPlaceholder(Text.translatable("gui.omni_chat.group.prefix_placeholder"));
        size(customBox, Sizing.expand(), Sizing.fixed(18));
        inputRow.child(w(customBox));

        var applyBtn = Components.button(Text.translatable("gui.omni_chat.group.prefix_apply"), b -> {
            String typed = customBox.getText().trim();
            if (!typed.isBlank()) {
                chatMgr.setCustomGroupPrefix(groupId, typed);
                isEditingPrefix = false;
                MinecraftClient client = MinecraftClient.getInstance();
                if (client != null && client.player != null) {
                    client.player.sendMessage(Text.translatable("gui.omni_chat.group.prefix_changed", typed), true);
                }
                if (onRebuild != null) onRebuild.run();
            }
        });
        size(applyBtn, Sizing.content(), Sizing.fixed(18));
        applyBtn.renderer(ButtonComponent.Renderer.flat(0xFF059669, 0xFF10B981, 0xFF047857));
        applyBtn.textShadow(false);
        inputRow.child(w(applyBtn));

        editor.child(inputRow);
        return editor;
    }

    private static List<String> getPresetsForGroup(String groupId) {
        if ("guild".equalsIgnoreCase(groupId)) {
            return List.of("/g", "/gc", "/guild chat", "#");
        } else if ("party".equalsIgnoreCase(groupId)) {
            return List.of("/p", "/pc", "/party msg", "@");
        } else if ("town".equalsIgnoreCase(groupId)) {
            return List.of("/tc", "/t c", "/town chat", "%");
        }
        return List.of("/g", "#");
    }

    private static Component buildGroupCard(GroupChannelInfo group, OmniChatManager chatMgr, Runnable onRebuild) {
        FlowLayout card = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        card.surface(Surface.flat(0xFF1E1E24));
        card.padding(Insets.of(2, 4, 2, 4));
        card.gap(4);
        card.verticalAlignment(VerticalAlignment.CENTER);

        var iconLabel = Components.label(Text.literal(group.icon + " "));
        card.child(w(iconLabel));

        var nameLabel = Components.label(Text.translatable(group.nameKey));
        nameLabel.color(Color.ofArgb(0xFFF3F4F6));
        card.child(w(nameLabel));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        card.child(spacer);

        int unread = chatMgr.getGroupUnreadCount(group.id);
        if (unread > 0) {
            var badge = Components.label(Text.literal(String.valueOf(unread)));
            badge.color(Color.ofArgb(0xFFEF4444));
            card.child(w(badge));
        }

        var openBtn = Components.button(Text.empty(), b -> {   // the chat icon is drawn by the renderer
            chatMgr.setSelectedGroupId(group.id);
            if (onRebuild != null) onRebuild.run();
        });
        size(openBtn, Sizing.fixed(20), Sizing.fixed(18));
        openBtn.renderer(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.flatWithIcon(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.icon16("chat"), 0xFF059669, 0xFF10B981, 0xFF047857));
        tooltip(openBtn, Text.literal(group.commandPrefix));
        card.child(w(openBtn));

        return card;
    }

    private static Component buildWhisperPlayerCard(String playerName, OmniChatManager chatMgr, Runnable onRebuild) {
        FlowLayout card = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        card.surface(Surface.flat(0xFF1E1E24));
        card.padding(Insets.of(2, 4, 2, 4));
        card.gap(4);
        card.verticalAlignment(VerticalAlignment.CENTER);

        var avatar = Components.button(Text.empty(), b -> {});
        size(avatar, Sizing.fixed(14), Sizing.fixed(14));
        avatar.renderer((context, button, delta) -> AiChatMessageCardRenderer.renderHeadAvatar(context, button.getX(), button.getY(), 14, playerName));
        UIButtonStyler.markCustomRenderer(avatar);
        card.child(w(avatar));

        var nameLabel = Components.label(Text.literal(playerName));
        nameLabel.color(Color.ofArgb(0xFFF3F4F6));
        card.child(w(nameLabel));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        card.child(spacer);

        int unread = chatMgr.getUnreadCount(playerName);
        if (unread > 0) {
            var badge = Components.label(Text.literal(String.valueOf(unread)));
            badge.color(Color.ofArgb(0xFFEF4444));
            card.child(w(badge));
        }

        var openBtn = Components.button(Text.empty(), b -> {   // the chat icon is drawn by the renderer
            chatMgr.setSelectedWhisperPlayer(playerName);
            if (onRebuild != null) onRebuild.run();
        });
        size(openBtn, Sizing.fixed(20), Sizing.fixed(18));
        openBtn.renderer(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.flatWithIcon(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.icon16("chat"), 0xFF2563EB, 0xFF3B82F6, 0xFF1D4ED8));
        tooltip(openBtn, Text.translatable("gui.omni_chat.whisper.start_chat"));
        card.child(w(openBtn));

        return card;
    }
}
