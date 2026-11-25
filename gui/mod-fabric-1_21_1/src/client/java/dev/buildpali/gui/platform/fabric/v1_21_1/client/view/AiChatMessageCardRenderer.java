package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.Channel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.ChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.MessageType;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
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
import dev.buildpali.gui.common.macro.ActionSequenceStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatPrefixHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.AiStructureGhostPreview;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 매직 챗(통합 채팅 + 에이전트) 메시지 카드 및 비대칭 에이전트 스트림 렌더러.
 */
public final class AiChatMessageCardRenderer {

    private static final int COLLAPSED_COMMAND_LIMIT = 5;
    private static final Set<String> expandedPlans = ConcurrentHashMap.newKeySet();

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
        card.gap(1);

        FlowLayout metaRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(12));
        metaRow.verticalAlignment(VerticalAlignment.CENTER);
        metaRow.gap(3);

        var avatar = Components.button(Text.empty(), b -> {});
        size(avatar, Sizing.fixed(12), Sizing.fixed(12));
        avatar.renderer((context, button, delta) -> renderHeadAvatar(context, button.getX(), button.getY(), 12, msg.senderName));
        UIButtonStyler.markCustomRenderer(avatar);
        metaRow.child(w(avatar));

        if (msg.playerTitle != null && !msg.playerTitle.isBlank()) {
            var titleBadge = Components.label(Text.literal(msg.playerTitle + " "));
            titleBadge.color(Color.ofArgb(EditorStyle.semanticWarningText()));
            metaRow.child(w(titleBadge));
        }

        if (msg.type == MessageType.GROUP_CHAT && msg.whisperTarget != null) {
            var groupBadge = Components.label(Text.literal("[" + msg.whisperTarget.toUpperCase() + "] "));
            groupBadge.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
            metaRow.child(w(groupBadge));
        } else if (msg.type == MessageType.TEAM_CHAT) {
            var teamBadge = Components.label(Text.literal("[").append(Text.translatable("gui.omni_chat.badge.team")).append(Text.literal("] ")));
            teamBadge.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
            metaRow.child(w(teamBadge));
        }

        var senderLabel = Components.label(Text.literal(msg.senderName));
        senderLabel.color(Color.ofArgb(msg.isSelf
                ? EditorStyle.get(EditorStyle.Token.TEXT)
                : EditorStyle.get(EditorStyle.Token.ACCENT)));
        metaRow.child(w(senderLabel));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        metaRow.child(spacer);

        var timeLabel = Components.label(Text.literal(msg.timestamp));
        timeLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        metaRow.child(w(timeLabel));

        card.child(metaRow);

        FlowLayout bubble = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        boolean tinted = msg.isSelf || msg.type == MessageType.GROUP_CHAT || msg.type == MessageType.TEAM_CHAT;
        if (tinted) {
            EditorStyle.Token tint = msg.isSelf ? EditorStyle.Token.CHIP_ARMED : EditorStyle.Token.ACCENT;
            bubble.surface(EditorStyle.accentStripeSurface(
                    () -> EditorStyle.tone(EditorStyle.Token.WINDOW_BG, tint, EditorStyle.isLightTheme() ? 0.12f : 0.18f),
                    () -> EditorStyle.get(EditorStyle.Token.SEPARATOR),
                    () -> EditorStyle.get(tint)
            ));
            bubble.padding(Insets.of(3, 4, 5, 4));
        } else {
            bubble.surface(EditorStyle.borderedSurface(EditorStyle.Token.PANEL_HEADER_BG, EditorStyle.Token.SEPARATOR));
            bubble.padding(Insets.of(3, 4, 4, 4));
        }

        var textLabel = Components.label(Text.literal(msg.content));
        textLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        textLabel.horizontalSizing(Sizing.fill(100));
        bubble.child(w(textLabel));

        card.child(bubble);
        return card;
    }

    public static Component buildAdvancementCard(ChatMessage msg) {
        FlowLayout card = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        card.surface(EditorStyle.accentStripeSurface(
                () -> EditorStyle.tone(EditorStyle.Token.WINDOW_BG, EditorStyle.Token.ACCENT, 0.12f),
                () -> EditorStyle.get(EditorStyle.Token.SEPARATOR),
                EditorStyle::semanticWarningText
        ));
        card.padding(Insets.of(3, 4, 5, 4));
        card.verticalAlignment(VerticalAlignment.CENTER);
        card.gap(3);

        var textLabel = Components.label(Text.literal(msg.senderName + " -> [" + msg.content + "]"));
        textLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        textLabel.horizontalSizing(Sizing.expand(100));
        card.child(w(textLabel));

        var timeLabel = Components.label(Text.literal(msg.timestamp));
        timeLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        card.child(w(timeLabel));

        return card;
    }

    public static Component buildCommandInputCard(ChatMessage msg) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.surface(EditorStyle.borderedSurface(EditorStyle.Token.PANEL_HEADER_BG, EditorStyle.Token.BORDER));
        card.padding(Insets.of(3, 4, 3, 4));
        card.gap(2);

        FlowLayout metaRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        metaRow.verticalAlignment(VerticalAlignment.CENTER);
        metaRow.gap(2);

        var cmdBadge = Components.label(Text.translatable("gui.omni_chat.badge.cmd_input"));
        cmdBadge.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
        metaRow.child(w(cmdBadge));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        metaRow.child(spacer);

        var rerunBtn = Components.button(Text.empty(), b -> {
            OmniChatManager.getInstance().sendMessage(msg.content);
            String rawCmd = msg.content.startsWith("/") ? msg.content.substring(1) : msg.content;
            EditorState.get().showToast(Text.translatable("gui.omni_chat.cmd.rerun_toast", rawCmd).getString(), false);
        });
        size(rerunBtn, Sizing.fixed(16), Sizing.fixed(16));
        GuiIconResources.styleSquareIconButton(rerunBtn, GuiIconResources.REFRESH);
        w(rerunBtn).id("chat.cmd.rerun");
        tooltip(rerunBtn, Text.translatable("gui.omni_chat.cmd.rerun"));
        metaRow.child(w(rerunBtn));

        var copyBtn = Components.button(Text.empty(), b -> {
            if (MinecraftClient.getInstance() != null) {
                MinecraftClient.getInstance().keyboard.setClipboard(msg.content);
                EditorState.get().showToast(Text.translatable("gui.omni_chat.cmd.copied_toast").getString(), false);
            }
        });
        size(copyBtn, Sizing.fixed(16), Sizing.fixed(16));
        GuiIconResources.styleSquareIconButton(copyBtn, GuiIconResources.CLIPBOARD);
        w(copyBtn).id("chat.cmd.copy");
        tooltip(copyBtn, Text.translatable("gui.omni_chat.cmd.copy"));
        metaRow.child(w(copyBtn));

        var timeLabel = Components.label(Text.literal(" " + msg.timestamp));
        timeLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        metaRow.child(w(timeLabel));

        card.child(metaRow);

        var cmdText = Components.label(Text.literal("/" + (msg.content.startsWith("/") ? msg.content.substring(1) : msg.content)));
        cmdText.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        cmdText.horizontalSizing(Sizing.fill(100));
        card.child(w(cmdText));

        return card;
    }

    public static Component buildCommandOutputCard(ChatMessage msg) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.surface(EditorStyle.accentStripeSurface(
                () -> EditorStyle.get(EditorStyle.Token.TOOLBAR_BG),
                () -> EditorStyle.get(EditorStyle.Token.SEPARATOR),
                () -> EditorStyle.get(EditorStyle.Token.ACCENT)
        ));
        card.padding(Insets.of(2, 4, 5, 4));
        card.gap(1);

        FlowLayout metaRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(12));
        metaRow.verticalAlignment(VerticalAlignment.CENTER);

        var outBadge = Components.label(Text.translatable("gui.omni_chat.badge.cmd_output"));
        outBadge.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
        metaRow.child(w(outBadge));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        metaRow.child(spacer);

        var timeLabel = Components.label(Text.literal(msg.timestamp));
        timeLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        metaRow.child(w(timeLabel));

        card.child(metaRow);

        var contentLabel = Components.label(Text.literal(msg.content));
        contentLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        contentLabel.horizontalSizing(Sizing.fill(100));
        card.child(w(contentLabel));

        return card;
    }

    public static Component buildSystemNoticeCard(ChatMessage msg) {
        FlowLayout card = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        card.surface(EditorStyle.accentStripeSurface(
                () -> EditorStyle.get(EditorStyle.Token.PANEL_HEADER_BG),
                () -> EditorStyle.get(EditorStyle.Token.SEPARATOR),
                () -> EditorStyle.get(EditorStyle.Token.TEXT_MUTED)
        ));
        card.padding(Insets.of(3, 4, 5, 4));
        card.verticalAlignment(VerticalAlignment.CENTER);
        card.gap(3);

        var contentLabel = Components.label(Text.literal(msg.content));
        contentLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        contentLabel.horizontalSizing(Sizing.expand(100));
        card.child(w(contentLabel));

        var timeLabel = Components.label(Text.literal(msg.timestamp));
        timeLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        card.child(w(timeLabel));

        return card;
    }

    public static Component buildAiMessageCard(AiChatMessage msg) {
        return buildAiMessageCard(msg, null);
    }

    public static Component buildAiMessageCard(AiChatMessage msg, Runnable onRebuild) {
        boolean isUser = msg.role == AiChatMessage.Role.USER;
        boolean isSystem = msg.role == AiChatMessage.Role.SYSTEM;

        if (isSystem) {
            return buildAiSystemCard(msg);
        }
        if (isUser) {
            return buildUserTurnCard(msg);
        }
        return buildAssistantTurnBlock(msg, onRebuild);
    }

    private static Component buildAiSystemCard(AiChatMessage msg) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.surface(EditorStyle.borderedSurface(EditorStyle.Token.PANEL_HEADER_BG, EditorStyle.Token.SEPARATOR));
        card.padding(Insets.of(3, 5, 3, 5));
        var lbl = Components.label(Text.literal(msg.content));
        lbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        lbl.horizontalSizing(Sizing.fill(100));
        card.child(w(lbl));
        return card;
    }

    /** Compact tinted user prompt block with 2px left accent bar (no 16px avatar bloat). */
    private static Component buildUserTurnCard(AiChatMessage msg) {
        FlowLayout box = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        box.surface(EditorStyle.accentStripeSurface(
                () -> EditorStyle.tone(EditorStyle.Token.WINDOW_BG, EditorStyle.Token.CHIP_ARMED, EditorStyle.isLightTheme() ? 0.12f : 0.20f),
                () -> EditorStyle.tone(EditorStyle.Token.BORDER, EditorStyle.Token.CHIP_ARMED, 0.45f),
                () -> EditorStyle.get(EditorStyle.Token.CHIP_ARMED)
        ));
        box.padding(Insets.of(4, 4, 6, 4));
        box.gap(2);

        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(3);
        row.verticalAlignment(VerticalAlignment.TOP);

        var contentLabel = Components.label(Text.literal(msg.content));
        contentLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        contentLabel.horizontalSizing(Sizing.expand(100));
        row.child(w(contentLabel));

        if (msg.content != null && !msg.content.isBlank()) {
            var rerunBtn = Components.button(Text.empty(), b ->
                    AiSessionManager.getInstance().submitPrompt(msg.content));
            size(rerunBtn, Sizing.fixed(16), Sizing.fixed(16));
            GuiIconResources.styleThemedIconButton(rerunBtn, GuiIconResources.REFRESH);
            tooltip(rerunBtn, Text.translatable("gui.ai.chat.rerun_prompt_tip"));
            row.child(w(rerunBtn));
        }
        box.child(row);
        return box;
    }

    /** Modern borderless assistant turn: clean flat prose + pixel-pulse thinking + bordered Build Plan card. */
    private static Component buildAssistantTurnBlock(AiChatMessage msg, Runnable onRebuild) {
        FlowLayout turn = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        turn.surface((ctx, c) -> ctx.fill(c.x(), c.y() + c.height() - 1, c.x() + c.width(), c.y() + c.height(),
                EditorStyle.get(EditorStyle.Token.SEPARATOR)));
        turn.padding(Insets.of(2, 2, 5, 2));
        turn.gap(3);

        boolean hasBody = msg.content != null && !msg.content.isBlank();
        boolean hasStyleTag = msg.styleTag != null && !msg.styleTag.isBlank() && !"free".equalsIgnoreCase(msg.styleTag);
        if (hasStyleTag || (!msg.isThinking && (hasBody || msg.hasStatus() || msg.hasCommands()))) {
            FlowLayout meta = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(14));
            meta.verticalAlignment(VerticalAlignment.CENTER);
            meta.gap(3);

            var badge = Components.label(Text.translatable("gui.ai.chat.ai_badge"));
            badge.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
            meta.child(w(badge));

            if (hasStyleTag) {
                var styleLbl = Components.label(Text.literal("· ").append(Text.translatable("gui.ai.style." + msg.styleTag)));
                styleLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
                meta.child(w(styleLbl));
            }

            FlowLayout sp = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
            meta.child(sp);

            var timeLbl = Components.label(Text.literal(msg.timestamp));
            timeLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            meta.child(w(timeLbl));

            if (!msg.isThinking && hasBody) {
                var copyTextBtn = Components.button(Text.empty(), b -> {
                    if (MinecraftClient.getInstance() != null) {
                        MinecraftClient.getInstance().keyboard.setClipboard(msg.content);
                        EditorState.get().showToast(Text.translatable("gui.ai.chat.copied").getString(), false);
                    }
                });
                size(copyTextBtn, Sizing.fixed(16), Sizing.fixed(16));
                GuiIconResources.styleThemedIconButton(copyTextBtn, GuiIconResources.CLIPBOARD);
                tooltip(copyTextBtn, Text.translatable("gui.ai.chat.copy_commands"));
                meta.child(w(copyTextBtn));
            }
            turn.child(meta);
        }

        if (msg.isThinking) {
            FlowLayout thinkBox = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            thinkBox.surface(EditorStyle.borderedSurface(EditorStyle.Token.PANEL_HEADER_BG, EditorStyle.Token.SEPARATOR));
            thinkBox.padding(Insets.of(3, 4, 3, 4));
            thinkBox.gap(4);
            thinkBox.verticalAlignment(VerticalAlignment.CENTER);

            var pulseDot = Components.button(Text.empty(), b -> {});
            size(pulseDot, Sizing.fixed(6), Sizing.fixed(6));
            pulseDot.renderer((ctx, btn, delta) -> {
                double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 160.0);
                int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
                int c = EditorStyle.withAlpha(accent, (int) (90 + 165 * pulse));
                ctx.fill(btn.getX() + 1, btn.getY() + 1, btn.getX() + 5, btn.getY() + 5, c);
            });
            UIButtonStyler.markCustomRenderer(pulseDot);
            thinkBox.child(w(pulseDot));

            Text statusOrThinking = msg.hasStatus()
                    ? Text.literal(msg.statusText)
                    : Text.translatable("gui.ai.chat.thinking");
            var thinkLabel = Components.label(statusOrThinking);
            thinkLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            thinkLabel.horizontalSizing(Sizing.expand(100));
            thinkBox.child(w(thinkLabel));
            turn.child(thinkBox);
        } else if (hasBody) {
            if (msg.isError) {
                int errTextCol = EditorStyle.semanticDangerText();
                FlowLayout errBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
                errBox.surface(EditorStyle.accentStripeSurface(
                        () -> EditorStyle.tone(EditorStyle.Token.WINDOW_BG, EditorStyle.Token.BORDER, 0.25f),
                        () -> EditorStyle.get(EditorStyle.Token.BORDER),
                        EditorStyle::semanticDangerText
                ));
                errBox.padding(Insets.of(3, 4, 5, 4));
                var contentLabel = Components.label(Text.literal(msg.content));
                contentLabel.color(Color.ofArgb(errTextCol));
                contentLabel.horizontalSizing(Sizing.fill(100));
                errBox.child(w(contentLabel));
                turn.child(errBox);
            } else {
                var contentLabel = Components.label(Text.literal(msg.content));
                contentLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
                contentLabel.horizontalSizing(Sizing.fill(100));
                turn.child(w(contentLabel));
            }
        }

        if (msg.hasCommands()) {
            turn.child(buildPlanCard(msg, onRebuild));
        }

        if (!msg.isThinking && (msg.hasStatus() || msg.hasProgress() || msg.pendingApproval)) {
            turn.child(buildTurnStatusFooter(msg));
        }

        return turn;
    }

    private static Component buildTurnStatusFooter(AiChatMessage msg) {
        FlowLayout footer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        footer.gap(2);

        String statusLine = msg.hasStatus()
                ? msg.statusText
                : (msg.pendingApproval ? Text.translatable("gui.ai.chat.awaiting_approval").getString() : "");
        if (msg.hasProgress() && !msg.pendingApproval && msg.progressCurrent < msg.progressTotal) {
            String counter = msg.progressCurrent + "/" + msg.progressTotal;
            statusLine = statusLine.isEmpty() ? counter : (counter + " · " + statusLine);
        }
        if (!statusLine.isEmpty()) {
            int statusColor;
            if (msg.isError) {
                statusColor = EditorStyle.semanticDangerText();
            } else if (msg.isCompletedProgress()) {
                statusColor = EditorStyle.semanticSuccessText();
            } else if (msg.pendingApproval) {
                statusColor = EditorStyle.semanticWarningText();
            } else {
                statusColor = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            }
            var statusLbl = Components.label(Text.literal(statusLine));
            statusLbl.color(Color.ofArgb(statusColor));
            statusLbl.horizontalSizing(Sizing.fill(100));
            footer.child(w(statusLbl));
        }

        if (msg.hasProgress() && !msg.pendingApproval && msg.progressCurrent < msg.progressTotal) {
            float ratio = Math.max(0f, Math.min(1f, (float) msg.progressCurrent / (float) msg.progressTotal));
            var track = Components.button(Text.empty(), b -> {});
            size(track, Sizing.fill(100), Sizing.fixed(2));
            track.renderer((ctx, btn, delta) -> {
                int bx = btn.getX(), by = btn.getY(), bw = btn.getWidth(), bh = btn.getHeight();
                ctx.fill(bx, by, bx + bw, by + bh, EditorStyle.get(EditorStyle.Token.SEPARATOR));
                int fillW = Math.max(2, Math.round(bw * ratio));
                ctx.fill(bx, by, bx + Math.min(bw, fillW), by + bh, EditorStyle.get(EditorStyle.Token.ACCENT));
            });
            UIButtonStyler.markCustomRenderer(track);
            footer.child(w(track));
        }

        if (msg.pendingApproval) {
            FlowLayout approvalRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
            approvalRow.gap(3);
            approvalRow.verticalAlignment(VerticalAlignment.CENTER);

            Text approveLabel = EditorStyle.styledTextOn(
                    Text.translatable("gui.ai.chat.approve"),
                    EditorStyle.get(EditorStyle.Token.ACCENT));
            var approveBtn = Components.button(approveLabel, b ->
                    CommandContextHelper.sendCommand("ai approve"));
            size(approveBtn, Sizing.expand(50), Sizing.fixed(16));
            approveBtn.textShadow(false);
            approveBtn.renderer(EditorStyle.primaryButton());
            UIButtonStyler.markCustomRenderer(approveBtn);
            w(approveBtn).id("ai.msg.approve");

            var rejectBtn = Components.button(Text.translatable("gui.ai.chat.reject"), b ->
                    CommandContextHelper.sendCommand("ai reject"));
            size(rejectBtn, Sizing.expand(50), Sizing.fixed(16));
            rejectBtn.renderer(EditorStyle.button());
            rejectBtn.textShadow(false);
            w(rejectBtn).id("ai.msg.reject");

            approvalRow.child(w(approveBtn)).child(w(rejectBtn));
            footer.child(approvalRow);
        }

        return footer;
    }

    private static Component buildPlanCard(AiChatMessage msg, Runnable onRebuild) {
        FlowLayout codeBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        codeBox.surface(EditorStyle.borderedSurface(EditorStyle.Token.PANEL_HEADER_BG, EditorStyle.Token.BORDER));
        codeBox.padding(Insets.of(3, 3, 3, 3));
        codeBox.gap(2);

        FlowLayout codeHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        codeHeader.verticalAlignment(VerticalAlignment.CENTER);
        codeHeader.gap(2);

        var codeTitle = Components.label(GuiText.tr("gui.ai.chat.commands_count", msg.commands.size()));
        codeTitle.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
        codeTitle.horizontalSizing(Sizing.expand(100));
        codeHeader.child(w(codeTitle));

        var previewBtn = Components.button(Text.empty(), b -> {
            if (AiStructureGhostPreview.isActive()) {
                AiStructureGhostPreview.clear();
            } else {
                int cnt = AiStructureGhostPreview.previewCommands(msg.commands, null);
                EditorState.get().showToast(GuiText.tr("gui.ai.chat.preview_toast", cnt).getString(), false);
            }
        });
        size(previewBtn, Sizing.fixed(16), Sizing.fixed(16));
        GuiIconResources.styleSquareIconButton(previewBtn, GuiIconResources.EYE);
        w(previewBtn).id("ai.msg.preview");
        tooltip(previewBtn, Text.translatable("gui.ai.chat.preview_3d"));
        codeHeader.child(w(previewBtn));

        var runBtn = Components.button(Text.empty(), b -> {
            CommandContextHelper.sendCommand("bp history compound start AI Plan: " + msg.jobId);
            for (String cmd : msg.commands) {
                CommandContextHelper.sendCommand(cmd);
            }
            CommandContextHelper.sendCommand("bp history compound end");
            AiStructureGhostPreview.clear();
            EditorState.get().showToast(Text.translatable("gui.ai.chat.executed_toast").getString(), false);
        });
        size(runBtn, Sizing.fixed(16), Sizing.fixed(16));
        GuiIconResources.styleSemanticSquareButton(runBtn, GuiIconResources.PLAY,
                EditorStyle.get(EditorStyle.Token.CHIP_ARMED),
                EditorStyle.get(EditorStyle.Token.CHIP_ARMED_HOVERED),
                EditorStyle.get(EditorStyle.Token.CHIP_ARMED_HOVERED));
        w(runBtn).id("ai.msg.run");
        tooltip(runBtn, Text.translatable("gui.ai.chat.run_commands"));
        codeHeader.child(w(runBtn));

        var seqBtn = Components.button(Text.empty(), b -> {
            ActionSequenceStore.exportAiPlan(
                    "AI Plan (" + msg.timestamp + ")", msg.commands);
            EditorState.get().showToast(
                    GuiText.tr("gui.ai.chat.to_sequencer_toast", msg.commands.size()).getString(), false);
        });
        size(seqBtn, Sizing.fixed(16), Sizing.fixed(16));
        GuiIconResources.styleSquareIconButton(seqBtn, GuiIconResources.LAYERS);
        w(seqBtn).id("ai.msg.to_seq");
        tooltip(seqBtn, Text.translatable("gui.ai.chat.to_sequencer"));
        codeHeader.child(w(seqBtn));

        var copyBtn = Components.button(Text.empty(), b -> {
            String fullCommands = String.join("\n", msg.commands);
            if (MinecraftClient.getInstance() != null) {
                MinecraftClient.getInstance().keyboard.setClipboard(fullCommands);
                EditorState.get().showToast(Text.translatable("gui.ai.chat.copied").getString(), false);
            }
        });
        size(copyBtn, Sizing.fixed(16), Sizing.fixed(16));
        GuiIconResources.styleSquareIconButton(copyBtn, GuiIconResources.CLIPBOARD);
        w(copyBtn).id("ai.msg.copy_cmds");
        tooltip(copyBtn, Text.translatable("gui.ai.chat.copy_commands"));
        codeHeader.child(w(copyBtn));

        // With Chat: 인게임 채팅(전체/그룹)으로 AI 계획 및 명령어 공유
        var shareChatBtn = Components.button(Text.empty(), b -> {
            String shareSummary = "[AI Plan] " + (msg.content != null && !msg.content.isBlank() ? msg.content : "Commands (" + msg.commands.size() + ")");
            OmniChatPrefixHelper.sendGlobalChat(shareSummary);
            EditorState.get().showToast(Text.translatable("gui.ai.chat.shared_toast").getString(), false);
        });
        size(shareChatBtn, Sizing.fixed(16), Sizing.fixed(16));
        GuiIconResources.styleSquareIconButton(shareChatBtn, GuiIconResources.CHAT_AGENT);
        w(shareChatBtn).id("ai.msg.share_chat");
        tooltip(shareChatBtn, Text.translatable("gui.ai.chat.share_to_chat"));
        codeHeader.child(w(shareChatBtn));

        // AI 작업 되돌리기 (Undo/Rollback) 전용 테마 텍스처 아이콘 버튼:
        // 사람의 중간 작업을 파괴하지 않는 타깃 선택적 롤백(Selective Rollback) 실행
        var undoJobBtn = Components.button(Text.empty(), b -> {
            CommandContextHelper.sendCommand("bp history rollback job " + msg.jobId);
            EditorState.get().showToast(Text.translatable("gui.ai.chat.job_undo_toast").getString(), false);
        });
        size(undoJobBtn, Sizing.fixed(16), Sizing.fixed(16));
        GuiIconResources.styleSquareIconButton(undoJobBtn, GuiIconResources.UNDO);
        w(undoJobBtn).id("ai.msg.undo_job");
        tooltip(undoJobBtn, Text.translatable("gui.ai.chat.job_undo_tip"));
        codeHeader.child(w(undoJobBtn));

        codeBox.child(codeHeader);

        String planKey = msg.resolvedTurnKey();
        boolean expandable = msg.commands.size() > COLLAPSED_COMMAND_LIMIT;
        boolean expanded = !expandable || expandedPlans.contains(planKey);
        int visibleCount = expanded ? msg.commands.size() : COLLAPSED_COMMAND_LIMIT;

        for (int i = 0; i < visibleCount; i++) {
            final int stepNum = i + 1;
            final String cmd = msg.commands.get(i);
            final boolean even = (i % 2 == 0);
            FlowLayout stepRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            stepRow.surface((ctx, c) -> ctx.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(),
                    even ? EditorStyle.get(EditorStyle.Token.TOOLBAR_BG)
                         : EditorStyle.tone(EditorStyle.Token.TOOLBAR_BG, EditorStyle.Token.WINDOW_BG, 0.5f)));
            stepRow.padding(Insets.of(1, 2, 2, 2));
            stepRow.gap(3);
            stepRow.verticalAlignment(VerticalAlignment.CENTER);

            var stepPlayBtn = Components.button(Text.empty(), b -> {
                CommandContextHelper.sendCommand(cmd);
                EditorState.get().showToast(
                        GuiText.tr("gui.ai.chat.step_executed_toast", stepNum, cmd).getString(), false);
            });
            size(stepPlayBtn, Sizing.fixed(16), Sizing.fixed(16));
            GuiIconResources.styleThemedIconButton(stepPlayBtn, GuiIconResources.PLAY);
            stepRow.child(w(stepPlayBtn));

            var idxLabel = Components.label(Text.literal(String.format("%02d", stepNum)));
            idxLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            stepRow.child(w(idxLabel));

            var cmdLabel = Components.label(Text.literal("/" + cmd));
            cmdLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
            cmdLabel.horizontalSizing(Sizing.expand(100));
            stepRow.child(w(cmdLabel));

            codeBox.child(stepRow);
        }

        if (expandable) {
            int hiddenCount = msg.commands.size() - COLLAPSED_COMMAND_LIMIT;
            Text toggleLabel = expanded
                    ? Text.translatable("gui.ai.chat.commands_collapse")
                    : GuiText.tr("gui.ai.chat.commands_show_more", hiddenCount);
            var toggleBtn = Components.button(toggleLabel, b -> {
                if (expandedPlans.contains(planKey)) {
                    expandedPlans.remove(planKey);
                } else {
                    expandedPlans.add(planKey);
                }
                if (onRebuild != null) {
                    onRebuild.run();
                }
            });
            size(toggleBtn, Sizing.fill(100), Sizing.fixed(15));
            toggleBtn.renderer(EditorStyle.button());
            toggleBtn.textShadow(false);
            w(toggleBtn).id("ai.msg.toggle_cmds");
            codeBox.child(w(toggleBtn));
        }

        return codeBox;
    }

    public static void renderHeadAvatar(DrawContext context, int x, int y, int size, String playerName) {
        Identifier skin = getPlayerSkin(playerName);
        if (skin != null) {
            context.drawTexture(skin, x, y, 8, 8, size, size, 8, 8, 64, 64);
            context.drawTexture(skin, x, y, 40, 8, size, size, 8, 8, 64, 64);
        } else {
            context.fill(x, y, x + size, y + size, EditorStyle.get(EditorStyle.Token.ACCENT));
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
        return Text.translatable("gui.ai.chat.default_player").getString();
    }
}
