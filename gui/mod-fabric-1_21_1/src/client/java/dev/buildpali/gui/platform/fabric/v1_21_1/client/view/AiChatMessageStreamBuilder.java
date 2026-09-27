package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.ChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.MessageType;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * AI 세션 및 옴니채팅 메시지 스트림 빌더.
 */
public final class AiChatMessageStreamBuilder {

    private AiChatMessageStreamBuilder() {}

    public static void buildAiStream(FlowLayout stream, AiSessionManager sessionMgr) {
        List<AiChatMessage> messages = sessionMgr.getMessages();
        for (AiChatMessage msg : messages) {
            stream.child(AiChatMessageCardRenderer.buildAiMessageCard(msg));
        }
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
        var chip = Components.button(Text.literal(text), b -> {
            sessionMgr.submitPrompt(text);
            if (onRebuild != null) onRebuild.run();
        });
        size(chip, Sizing.expand(50), Sizing.fixed(16));
        chip.renderer(ButtonComponent.Renderer.flat(0xFF24242C, 0xFF383844, 0xFF18181E));
        chip.textShadow(false);
        container.child(w(chip));
    }
}
