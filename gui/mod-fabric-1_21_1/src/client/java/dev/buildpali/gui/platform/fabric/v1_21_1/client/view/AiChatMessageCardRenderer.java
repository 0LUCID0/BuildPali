package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.Channel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.ChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.MessageType;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 옴니채팅 및 AI 채팅 메시지 카드와 아바타 렌더러.
 */
public final class AiChatMessageCardRenderer {

    private AiChatMessageCardRenderer() {}

    public static Component buildGenericChatCard(ChatMessage msg) {
        if (msg.type == MessageType.COMMAND_INPUT) {
            return buildCommandInputCard(msg);
        }
        if (msg.type == MessageType.COMMAND_OUTPUT) {
            return buildCommandOutputCard(msg);
        }
        if (msg.type == MessageType.ADVANCEMENT) {
            return buildAdvancementCard(msg);
        }
        if (msg.type == MessageType.SYSTEM_NOTICE) {
            return buildSystemNoticeCard(msg);
        }
        return buildPlayerChatCard(msg);
    }

    public static Component buildPlayerChatCard(ChatMessage msg) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.gap(2);

        FlowLayout metaRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(12));
        metaRow.verticalAlignment(VerticalAlignment.CENTER);

        var avatar = Components.button(Text.empty(), b -> {});
        size(avatar, Sizing.fixed(12), Sizing.fixed(12));
        avatar.renderer((context, button, delta) -> renderHeadAvatar(context, button.getX(), button.getY(), 12, msg.senderName));
        UIButtonStyler.markCustomRenderer(avatar);
        metaRow.child(w(avatar));

        if (msg.playerTitle != null && !msg.playerTitle.isBlank()) {
            var titleBadge = Components.label(Text.literal(msg.playerTitle + " "));
            titleBadge.color(Color.ofArgb(0xFFF59E0B));
            metaRow.child(w(titleBadge));
        }

        if (msg.type == MessageType.GROUP_CHAT && msg.whisperTarget != null) {
            var groupBadge = Components.label(Text.literal("[" + msg.whisperTarget.toUpperCase() + "] "));
            groupBadge.color(Color.ofArgb(0xFF10B981));
            metaRow.child(w(groupBadge));
        } else if (msg.type == MessageType.TEAM_CHAT) {
            var teamBadge = Components.label(Text.literal("[").append(Text.translatable("gui.omni_chat.badge.team")).append(Text.literal("] ")));
            teamBadge.color(Color.ofArgb(0xFF14B8A6));
            metaRow.child(w(teamBadge));
        } else if (msg.channel == Channel.WHISPER) {
            var whisperBadge = Components.label(Text.literal("🤫 "));
            metaRow.child(w(whisperBadge));
        }

        var senderLabel = Components.label(Text.literal(msg.senderName));
        senderLabel.color(Color.ofArgb(msg.isSelf ? 0xFF60A5FA : 0xFF34D399));
        metaRow.child(w(senderLabel));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        metaRow.child(spacer);

        var timeLabel = Components.label(Text.literal(msg.timestamp));
        timeLabel.color(Color.ofArgb(0xFF6B7280));
        metaRow.child(w(timeLabel));

        card.child(metaRow);

        FlowLayout bubble = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        int bubbleBg = msg.isSelf ? 0xFF1E3A8A : (msg.type == MessageType.GROUP_CHAT ? 0xFF064E3B : (msg.type == MessageType.TEAM_CHAT ? 0xFF134E4A : 0xFF222228));
        bubble.surface(Surface.flat(bubbleBg));
        bubble.padding(Insets.of(3, 4, 3, 4));

        var textLabel = Components.label(Text.literal(msg.content));
        textLabel.color(Color.ofArgb(msg.isSelf ? 0xFFEFF6FF : 0xFFF3F4F6));
        textLabel.horizontalSizing(Sizing.fill(100));   // wraps in the bubble (it ran on past the dock's edge)
        bubble.child(w(textLabel));

        card.child(bubble);
        return card;
    }

    public static Component buildAdvancementCard(ChatMessage msg) {
        FlowLayout card = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        card.surface(Surface.flat(0xFF292510));
        card.padding(Insets.of(3, 4, 3, 4));
        card.verticalAlignment(VerticalAlignment.CENTER);
        card.gap(3);

        var iconLabel = Components.label(Text.literal("🏆 "));
        card.child(w(iconLabel));

        var textLabel = Components.label(Text.literal(msg.senderName + " → [" + msg.content + "]"));
        textLabel.color(Color.ofArgb(0xFFFDE047));
        card.child(w(textLabel));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        card.child(spacer);

        var timeLabel = Components.label(Text.literal(msg.timestamp));
        timeLabel.color(Color.ofArgb(0xFFB45309));
        card.child(w(timeLabel));

        return card;
    }

    public static Component buildCommandInputCard(ChatMessage msg) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.surface(Surface.flat(0xFF0F172A));
        card.padding(Insets.of(3, 4, 3, 4));
        card.gap(2);

        FlowLayout metaRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(14));
        metaRow.verticalAlignment(VerticalAlignment.CENTER);

        var cmdBadge = Components.label(Text.translatable("gui.omni_chat.badge.cmd_input"));
        cmdBadge.color(Color.ofArgb(0xFFA855F7));
        metaRow.child(w(cmdBadge));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        metaRow.child(spacer);

        var rerunBtn = Components.button(Text.translatable("gui.omni_chat.cmd.rerun"), b -> {
            OmniChatManager.getInstance().sendMessage(msg.content);
            String rawCmd = msg.content.startsWith("/") ? msg.content.substring(1) : msg.content;
            EditorState.get().showToast(Text.translatable("gui.omni_chat.cmd.rerun_toast", rawCmd).getString(), false);
        });
        size(rerunBtn, Sizing.content(), Sizing.fixed(12));
        rerunBtn.renderer(ButtonComponent.Renderer.flat(0xFF475569, 0xFF64748B, 0xFF334155));
        rerunBtn.textShadow(false);
        metaRow.child(w(rerunBtn));

        var copyBtn = Components.button(Text.translatable("gui.omni_chat.cmd.copy"), b -> {
            if (MinecraftClient.getInstance() != null) {
                MinecraftClient.getInstance().keyboard.setClipboard(msg.content);
                EditorState.get().showToast(Text.translatable("gui.omni_chat.cmd.copied_toast").getString(), false);
            }
        });
        size(copyBtn, Sizing.content(), Sizing.fixed(12));
        copyBtn.renderer(ButtonComponent.Renderer.flat(0xFF334155, 0xFF475569, 0xFF1E293B));
        copyBtn.textShadow(false);
        metaRow.child(w(copyBtn));

        var timeLabel = Components.label(Text.literal(" " + msg.timestamp));
        timeLabel.color(Color.ofArgb(0xFF64748B));
        metaRow.child(w(timeLabel));

        card.child(metaRow);

        var cmdText = Components.label(Text.literal("> " + msg.content));
        cmdText.color(Color.ofArgb(0xFFC084FC));
        card.child(w(cmdText));

        return card;
    }

    public static Component buildCommandOutputCard(ChatMessage msg) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.surface(Surface.flat(0xFF0B132B));
        card.padding(Insets.of(2, 4, 2, 4));
        card.gap(1);

        FlowLayout metaRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(12));
        metaRow.verticalAlignment(VerticalAlignment.CENTER);

        var outBadge = Components.label(Text.translatable("gui.omni_chat.badge.cmd_output"));
        outBadge.color(Color.ofArgb(0xFF38BDF8));
        metaRow.child(w(outBadge));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        metaRow.child(spacer);

        var timeLabel = Components.label(Text.literal(msg.timestamp));
        timeLabel.color(Color.ofArgb(0xFF475569));
        metaRow.child(w(timeLabel));

        card.child(metaRow);

        var contentLabel = Components.label(Text.literal(msg.content));
        contentLabel.color(Color.ofArgb(0xFFE2E8F0));
        contentLabel.horizontalSizing(Sizing.fill(100));   // wraps in the card
        card.child(w(contentLabel));

        return card;
    }

    public static Component buildSystemNoticeCard(ChatMessage msg) {
        FlowLayout card = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        card.surface(Surface.flat(0xFF18181B));
        card.padding(Insets.of(2, 4, 2, 4));
        card.verticalAlignment(VerticalAlignment.CENTER);
        card.gap(3);

        var iconLabel = Components.label(Text.literal("📢"));
        card.child(w(iconLabel));

        var contentLabel = Components.label(Text.literal(msg.content));
        contentLabel.color(Color.ofArgb(0xFF9CA3AF));
        contentLabel.horizontalSizing(Sizing.expand(100));   // what the icon leaves, wrapping (the welcome ran off the dock)
        card.child(w(contentLabel));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        card.child(spacer);

        var timeLabel = Components.label(Text.literal(msg.timestamp));
        timeLabel.color(Color.ofArgb(0xFF52525B));
        card.child(w(timeLabel));

        return card;
    }

    public static Component buildAiMessageCard(AiChatMessage msg) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.gap(2);

        boolean isUser = msg.role == AiChatMessage.Role.USER;
        boolean isSystem = msg.role == AiChatMessage.Role.SYSTEM;

        FlowLayout metaRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        metaRow.verticalAlignment(VerticalAlignment.CENTER);

        var avatar = Components.button(Text.empty(), b -> {});
        size(avatar, Sizing.fixed(16), Sizing.fixed(16));   // an icon's size (16: drawn whole)
        avatar.renderer((context, button, delta) -> {
            int ax = button.getX();
            int ay = button.getY();
            if (isUser) {
                renderHeadAvatar(context, ax, ay, 16, getSelfPlayerName());
            } else if (!isSystem) {
                GuiIconResources.draw(context, GuiIconResources.AI, ax, ay, 0xFFA78BFA);
            }
        });
        UIButtonStyler.markCustomRenderer(avatar);
        metaRow.child(w(avatar));

        String badgeName = isUser
                ? Text.translatable("gui.ai.chat.user_badge").getString()
                : (isSystem ? Text.translatable("gui.ai.chat.system_badge").getString() : Text.translatable("gui.ai.chat.ai_badge").getString());

        int badgeColor = isUser ? 0xFF60A5FA : (isSystem ? 0xFF9CA3AF : 0xFF34D399);
        var badge = Components.label(Text.literal(badgeName));
        badge.color(Color.ofArgb(badgeColor));
        metaRow.child(w(badge));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        metaRow.child(spacer);

        var timeLabel = Components.label(Text.literal(msg.timestamp));
        timeLabel.color(Color.ofArgb(0xFF6B7280));
        metaRow.child(w(timeLabel));

        card.child(metaRow);

        FlowLayout bubble = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        int bubbleBg = isUser ? 0xFF1E3A8A : (isSystem ? 0xFF262626 : 0xFF222228);
        bubble.surface(Surface.flat(bubbleBg));
        bubble.padding(Insets.of(4, 5, 4, 5));
        bubble.gap(3);

        if (msg.isThinking) {
            var thinkLabel = Components.label(Text.literal("⏳ ").append(Text.translatable("gui.ai.chat.thinking")));
            thinkLabel.color(Color.ofArgb(0xFFFBBF24));
            bubble.child(w(thinkLabel));
        } else {
            var contentLabel = Components.label(Text.literal(msg.content));
            contentLabel.color(Color.ofArgb(isUser ? 0xFFEFF6FF : 0xFFF3F4F6));
            contentLabel.horizontalSizing(Sizing.fill(100));   // wraps in the bubble
            bubble.child(w(contentLabel));
        }

        if (msg.hasCommands()) {
            FlowLayout codeBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            codeBox.surface(Surface.flat(0xFF0F172A));
            codeBox.padding(Insets.of(3, 4, 3, 4));
            codeBox.gap(2);

            FlowLayout codeHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
            codeHeader.verticalAlignment(VerticalAlignment.CENTER);

            var codeTitle = Components.label(GuiText.tr("gui.ai.chat.commands_count", msg.commands.size()));
            codeTitle.color(Color.ofArgb(0xFF94A3B8));
            codeHeader.child(w(codeTitle));

            FlowLayout codeSpacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
            codeHeader.child(codeSpacer);

            var runBtn = Components.button(Text.translatable("gui.ai.chat.run_commands"), b -> {
                for (String cmd : msg.commands) {
                    CommandContextHelper.sendCommand(cmd);
                }
                EditorState.get().showToast(Text.translatable("gui.ai.chat.executed_toast").getString(), false);
            });
            size(runBtn, Sizing.content(), Sizing.fixed(14));
            runBtn.renderer(ButtonComponent.Renderer.flat(0xFF10B981, 0xFF059669, 0xFF047857));
            runBtn.textShadow(false);
            codeHeader.child(w(runBtn));

            var copyBtn = Components.button(Text.translatable("gui.ai.chat.copy_commands"), b -> {
                String fullCommands = String.join("\n", msg.commands);
                if (MinecraftClient.getInstance() != null) {
                    MinecraftClient.getInstance().keyboard.setClipboard(fullCommands);
                    EditorState.get().showToast(Text.translatable("gui.ai.chat.copied").getString(), false);
                }
            });
            size(copyBtn, Sizing.content(), Sizing.fixed(14));
            copyBtn.renderer(ButtonComponent.Renderer.flat(0xFF475569, 0xFF64748B, 0xFF334155));
            copyBtn.textShadow(false);
            codeHeader.child(w(copyBtn));

            codeBox.child(codeHeader);

            for (String cmd : msg.commands) {
                var cmdLabel = Components.label(Text.literal("/" + cmd));
                cmdLabel.color(Color.ofArgb(0xFF38BDF8));
                codeBox.child(w(cmdLabel));
            }

            bubble.child(codeBox);
        }

        card.child(bubble);
        return card;
    }

    public static void renderHeadAvatar(DrawContext context, int x, int y, int size, String playerName) {
        Identifier skin = getPlayerSkin(playerName);
        if (skin != null) {
            context.drawTexture(skin, x, y, 8, 8, size, size, 8, 8, 64, 64);
            context.drawTexture(skin, x, y, 40, 8, size, size, 8, 8, 64, 64);
        } else {
            context.fill(x, y, x + size, y + size, 0xFF3B82F6);
        }
    }

    public static Identifier getPlayerSkin(String playerName) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || playerName == null) return null;
        if (client.player != null && client.player.getName().getString().equalsIgnoreCase(playerName)) {
            return client.player.getSkinTextures().texture();
        }
        if (client.getNetworkHandler() != null) {
            PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(playerName);
            if (entry != null) {
                return entry.getSkinTextures().texture();
            }
        }
        return null;
    }

    public static String getSelfPlayerName() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) {
            return client.player.getName().getString();
        }
        return "Player";
    }
}
