package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.ChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.MessageType;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.SelectionPanelView;

/**
 * AI 세션 및 옴니채팅 메시지 스트림 빌더 (빈 대화 온보딩 + 비대칭 대화 스트림).
 */
public final class AiChatMessageStreamBuilder {

    private AiChatMessageStreamBuilder() {}

    public static void buildAiStream(FlowLayout stream, AiSessionManager sessionMgr, boolean narrow, Runnable onRebuild) {
        List<AiChatMessage> messages = sessionMgr.getMessages();
        boolean isEmptyState = messages.isEmpty() || (messages.size() == 1 && messages.get(0).role == AiChatMessage.Role.SYSTEM);
        if (isEmptyState) {
            buildEmptyOnboarding(stream, sessionMgr, narrow, onRebuild);
            return;
        }
        for (AiChatMessage msg : messages) {
            if (msg.role == AiChatMessage.Role.SYSTEM && msg == messages.get(0)) {
                continue; // skip welcome boilerplate once active conversation begins
            }
            stream.child(AiChatMessageCardRenderer.buildAiMessageCard(msg, onRebuild));
        }
    }

    private static void buildEmptyOnboarding(FlowLayout stream, AiSessionManager sessionMgr, boolean narrow, Runnable onRebuild) {
        FlowLayout hero = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        hero.horizontalAlignment(HorizontalAlignment.CENTER);
        hero.padding(Insets.of(6, 4, 6, 4));
        hero.gap(3);

        var iconBox = Components.button(Text.empty(), b -> {});
        size(iconBox, Sizing.fixed(22), Sizing.fixed(22));
        iconBox.renderer((ctx, btn, delta) -> {
            int bx = btn.getX(), by = btn.getY(), bw = btn.getWidth(), bh = btn.getHeight();
            int bg = EditorStyle.tone(EditorStyle.Token.WINDOW_BG, EditorStyle.Token.ACCENT, 0.14f);
            int bd = EditorStyle.get(EditorStyle.Token.ACCENT);
            ctx.fill(bx, by, bx + bw, by + bh, bg);
            ctx.fill(bx, by, bx + bw, by + 1, bd);
            ctx.fill(bx, by + bh - 1, bx + bw, by + bh, bd);
            ctx.fill(bx, by, bx + 1, by + bh, bd);
            ctx.fill(bx + bw - 1, by, bx + bw, by + bh, bd);
            GuiIconResources.draw(ctx, GuiIconResources.CHAT_AGENT, bx + 3, by + 3, bd);
        });
        UIButtonStyler.markCustomRenderer(iconBox);
        hero.child(w(iconBox));

        var titleLbl = Components.label(Text.translatable("gui.ai.chat.empty_title"));
        titleLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        titleLbl.horizontalTextAlignment(HorizontalAlignment.CENTER);
        titleLbl.horizontalSizing(Sizing.fill(100));
        hero.child(w(titleLbl));

        var descLbl = Components.label(Text.translatable("gui.ai.chat.empty_desc"));
        descLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        descLbl.horizontalTextAlignment(HorizontalAlignment.CENTER);
        descLbl.horizontalSizing(Sizing.fill(100));
        hero.child(w(descLbl));

        // 프로젝트 컨텍스트 상태 배지 (스타일 / 선택 영역)
        EditorState est = EditorState.get();
        boolean hasSel = est.hasSelection && est.selectionPos1 != null && est.selectionPos2 != null;
        String selInfo = hasSel ? SelectionPanelView.sizeText(est) : Text.translatable("gui.grab.no_selection").getString();
        var contextBadge = Components.label(Text.translatable("gui.ai.project.context_badge", selInfo));
        contextBadge.color(Color.ofArgb(EditorStyle.get(hasSel ? EditorStyle.Token.ACCENT : EditorStyle.Token.TEXT_MUTED)));
        contextBadge.horizontalTextAlignment(HorizontalAlignment.CENTER);
        contextBadge.horizontalSizing(Sizing.fill(100));
        hero.child(w(contextBadge));

        stream.child(hero);
    }

    public static void buildGlobalStream(FlowLayout stream, OmniChatManager chatMgr) {
        List<ChatMessage> list = chatMgr.getGlobalMessages();
        boolean showFeedback = chatMgr.isShowCommandFeedback();
        for (ChatMessage msg : list) {
            if (!showFeedback && msg.type == MessageType.COMMAND_OUTPUT) {
                continue;
            }
            stream.child(AiChatMessageCardRenderer.buildGenericChatCard(msg));
        }
    }

    public static void buildAllStream(FlowLayout stream, OmniChatManager chatMgr) {
        List<ChatMessage> list = chatMgr.getAllMessages();
        boolean showFeedback = chatMgr.isShowCommandFeedback();
        for (ChatMessage msg : list) {
            if (!showFeedback && msg.type == MessageType.COMMAND_OUTPUT) {
                continue;
            }
            stream.child(AiChatMessageCardRenderer.buildGenericChatCard(msg));
        }
    }

    public static void addQuickChip(FlowLayout container, String text, AiSessionManager sessionMgr, Runnable onRebuild) {
        addQuickChip(container, text, Sizing.expand(50), sessionMgr, onRebuild);
    }

    public static void addQuickChip(FlowLayout container, String text, Sizing widthSizing, AiSessionManager sessionMgr, Runnable onRebuild) {
        var chip = Components.button(Text.literal(text), b -> {
            sessionMgr.submitPrompt(text);
            if (onRebuild != null) onRebuild.run();
        });
        size(chip, widthSizing, Sizing.fixed(16));
        chip.renderer(EditorStyle.button());
        chip.textShadow(false);
        container.child(w(chip));
    }
}
