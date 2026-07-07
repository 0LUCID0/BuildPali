package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * AI 패널 — owo-lib 마이그레이션.
 *
 * <p>건축 스타일 선택 + 프롬프트 입력 + 실행/내역.</p>
 */
public class OwoAiScreen extends BaseOwoEditorPanel {

    private static int styleIndex = 0;
    private static String prompt  = "";
    private static String status  = "대기 중";

    private static final java.util.List<Message> chatHistory = new java.util.ArrayList<>(java.util.List.of(
        new Message("ai", "안녕하세요! BuildPali AI 어시스턴트입니다. 무엇을 도와드릴까요?")
    ));

    public static class Message {
        public final String role;
        public final String text;

        public Message(String role, String text) {
            this.role = role;
            this.text = text;
        }
    }

    public OwoAiScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.ai"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {

        // ── 상태 표시 ─────────────────────────────────────
        content.child(buildStatusRow());

        // ── 1. AI 채팅 히스토리 영역 ─────────────────────
        FlowLayout chatList = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        chatList.gap(4).padding(Insets.of(2));

         for (Message msg : chatHistory) {
            boolean isUser = "user".equals(msg.role);
            FlowLayout msgRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            msgRow.alignment(isUser ? HorizontalAlignment.RIGHT : HorizontalAlignment.LEFT, VerticalAlignment.CENTER);

            FlowLayout bubble = Containers.verticalFlow(Sizing.fixed((int) (PANEL_WIDTH * 0.7f)), Sizing.content());
            bubble.padding(Insets.of(4, 6, 4, 6));

            // 말풍선 배경색 설정
            int bgCol = isUser ? 0xFF1D3557 : 0xFF2A2A2A;
            bubble.surface(Surface.flat(bgCol));

            bubble.child(Components.label(Text.literal(msg.text))
                    .color(Color.ofArgb(0xFFFFFFFF))
                    .sizing(Sizing.fill(100), Sizing.content()));

            msgRow.child(bubble);
            chatList.child(msgRow);
        }

        var scroll = Containers.verticalScroll(Sizing.fill(100), Sizing.fixed(160), chatList);
        scroll.surface(Surface.flat(0xFF181818));
        content.child(scroll);

        // ── 2. 설정 및 입력 영역 ─────────────────────────
        content.child(sectionHeader("▶ 건축 스타일"));
        String currentStyle = WorldEditorPanelState.STYLE_LABELS[styleIndex];
        content.child(fullWidthBtn("스타일: " + currentStyle + " (클릭하여 변경)", b -> {
            styleIndex = (styleIndex + 1) % WorldEditorPanelState.STYLE_LABELS.length;
            if (this.client != null) {
                this.client.setScreen(new OwoAiScreen(null));
            }
        }));

        content.child(sectionHeader("▶ 건축 프롬프트"));
        TextBoxComponent tb = Components.textBox(Sizing.fill(), prompt);
        tb.onChanged().subscribe(v -> prompt = v);
        content.child(w(tb));

        // ── 실행 ─────────────────────────────────────────
        content.child(fullWidthBtn("🤖  AI 실행 (Ctrl+Enter)",
                b -> {
                    if (!prompt.isEmpty()) {
                        chatHistory.add(new Message("user", prompt));
                        String currentStyleLabel = WorldEditorPanelState.STYLE_LABELS[styleIndex];
                        chatHistory.add(new Message("ai", "스타일 '" + currentStyleLabel + "'으로 '" + prompt + "' 생성을 요청했습니다."));

                        CommandBuilder.sendAiCommand(
                                WorldEditorPanelState.STYLE_IDS[styleIndex],
                                prompt);
                        
                        prompt = "";
                        status = "AI 처리 중...";
                        if (this.client != null) {
                            this.client.setScreen(new OwoAiScreen(null));
                        }
                    }
                }));

        content.child(halfBtnRow(
                "📖 실행 내역", b -> CommandBuilder.sendCommand("ai history list"),
                "✅ 승인 (approve)", b -> {
                    CommandBuilder.sendCommand("ai approve");
                    chatHistory.add(new Message("ai", "AI 작업이 승인되었습니다."));
                    if (this.client != null) {
                        this.client.setScreen(new OwoAiScreen(null));
                    }
                }
        ));

        // ── AI Undo / Redo ────────────────────────────────
        content.child(sectionHeader("▶ AI 작업 취소 / 재실행"));
        content.child(halfBtnRow(
                "↩ AI Undo", b -> CommandBuilder.sendCommand("ai history undo"),
                "↪ AI Redo",  b -> CommandBuilder.sendCommand("ai history redo")
        ));
    }

    private FlowLayout buildStatusRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(6).padding(Insets.of(2, 0, 4, 0));
        row.child(Components.label(Text.literal("§7상태: §f" + status)).sizing(Sizing.fill(), Sizing.content()));
        return row;
    }
}
