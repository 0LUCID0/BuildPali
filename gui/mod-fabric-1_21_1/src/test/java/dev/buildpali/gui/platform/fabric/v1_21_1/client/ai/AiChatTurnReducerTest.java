package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that AI chat events fold into one turn card per request (thinking, approval, progress, done, error).
 */
class AiChatTurnReducerTest {

    @Test
    void structuredLifecycleKeepsSingleTurnCardInPlace() {
        List<AiChatMessage> initial = List.of(
                AiChatMessage.user("석조 탑 지어줘", ""),
                AiChatMessage.thinking("AI가 생각하는 중...", "pending_1")
        );

        // 1. Server status updates thinking card in-place and binds turnId
        var s1 = AiChatTurnReducer.applyStructuredEvent(
                initial, "t_1234", "status", "[AI] 에이전트가 건축 계획을 세우는 중...", List.of(), 0, 0, false, ""
        );
        assertEquals(2, s1.messages().size());
        AiChatMessage card = s1.messages().get(1);
        assertEquals("t_1234", card.turnId);
        assertTrue(card.isThinking);
        assertEquals("에이전트가 건축 계획을 세우는 중...", card.statusText);
        assertTrue(s1.stillProcessing());
        assertFalse(s1.shouldPersist());

        // 2. Real LLM reply replaces thinking state with prose + build plan
        var s2 = AiChatTurnReducer.applyStructuredEvent(
                s1.messages(), "t_1234", "reply",
                "돌 벽돌로 원형 감시탑을 세우고 참나무 지붕을 추가했습니다.",
                List.of("bp generate cylinder stone_bricks 4 8 hollow", "setblock 0 65 0 oak_door"),
                0, 2, false, "job_1"
        );
        assertEquals(2, s2.messages().size());
        card = s2.messages().get(1);
        assertFalse(card.isThinking);
        assertEquals("돌 벽돌로 원형 감시탑을 세우고 참나무 지붕을 추가했습니다.", card.content);
        assertEquals(2, card.commands.size());
        assertNull(card.statusText);
        assertTrue(s2.stillProcessing());
        assertTrue(s2.shouldPersist());
        assertEquals(2, s2.previewCommands().size());

        // 3. Execution progress updates in-place without extra bubbles or disk writes
        var s3 = AiChatTurnReducer.applyStructuredEvent(
                s2.messages(), "t_1234", "progress", "Building structure", List.of(), 1, 2, false, ""
        );
        assertEquals(2, s3.messages().size());
        card = s3.messages().get(1);
        assertEquals("Building structure", card.statusText);
        assertEquals(1, card.progressCurrent);
        assertEquals(2, card.progressTotal);
        assertTrue(s3.stillProcessing());
        assertFalse(s3.shouldPersist());

        // 4. Completion marks card finished and persists
        var s4 = AiChatTurnReducer.applyStructuredEvent(
                s3.messages(), "t_1234", "done", "건축 완료: 2/2개 적용", List.of(), 2, 2, false, ""
        );
        assertEquals(2, s4.messages().size());
        card = s4.messages().get(1);
        assertEquals("건축 완료: 2/2개 적용", card.statusText);
        assertTrue(card.isCompletedProgress());
        assertFalse(s4.stillProcessing());
        assertTrue(s4.shouldPersist());
    }

    @Test
    void pendingApprovalTransitionsToProgressAndDone() {
        List<AiChatMessage> initial = List.of(
                AiChatMessage.user("build house", ""),
                AiChatMessage.thinking("Thinking...", "pending_2")
        );

        var reply = AiChatTurnReducer.applyStructuredEvent(
                initial, "t_app", "reply", "Prepared a 2-step oak cabin plan.",
                List.of("bp generate cuboid oak_planks 5 4 5 hollow", "bp generate cone spruce_planks 6 3"),
                0, 2, true, "job_2"
        );
        assertEquals(2, reply.messages().size());
        AiChatMessage card = reply.messages().get(1);
        assertTrue(card.pendingApproval);
        assertFalse(reply.stillProcessing());

        var progress = AiChatTurnReducer.applyStructuredEvent(
                reply.messages(), "t_app", "progress", "Building roof", List.of(), 1, 2, false, ""
        );
        card = progress.messages().get(1);
        assertFalse(card.pendingApproval);
        assertEquals(1, card.progressCurrent);
        assertTrue(progress.stillProcessing());

        var done = AiChatTurnReducer.applyStructuredEvent(
                progress.messages(), "t_app", "done", "Build complete: 2/2 applied", List.of(), 2, 2, false, ""
        );
        card = done.messages().get(1);
        assertFalse(card.pendingApproval);
        assertTrue(card.isCompletedProgress());
        assertFalse(done.stillProcessing());
    }

    @Test
    void errorEventReplacesThinkingCleanly() {
        List<AiChatMessage> initial = List.of(
                AiChatMessage.user("hello", ""),
                AiChatMessage.thinking("Thinking...", "pending_3")
        );

        var err = AiChatTurnReducer.applyStructuredEvent(
                initial, "t_err", "error", "§c[AI] OpenAI API 키가 필요합니다.", List.of(), 0, 0, false, ""
        );
        assertEquals(2, err.messages().size());
        AiChatMessage card = err.messages().get(1);
        assertFalse(card.isThinking);
        assertTrue(card.isError);
        assertEquals("OpenAI API 키가 필요합니다.", card.content);
        assertFalse(err.stillProcessing());
        assertTrue(err.shouldPersist());
    }

    @Test
    void legacyFallbackFiltersOverlaysDeduplicatesAndMergesProse() {
        List<AiChatMessage> msgs = List.of(
                AiChatMessage.user("탑 설명해줘", ""),
                AiChatMessage.thinking("AI가 생각하는 중...", "pending_legacy")
        );

        // Actionbar progress bar (0x2588 blocks) must be ignored
        String bar = "\u00a77[AI] " + String.valueOf((char) 0x2588).repeat(5) + " 1/3 (33%) \u00a7r";
        var overlayRes = AiChatTurnReducer.applyLegacyServerLine(msgs, bar);
        assertEquals(2, overlayRes.messages().size());
        assertTrue(overlayRes.messages().get(1).isThinking);

        // Legacy status line updates thinking card in-place
        var statusRes = AiChatTurnReducer.applyLegacyServerLine(overlayRes.messages(), "[AI] 기준 좌표 설정: X=0, Y=64, Z=0");
        assertEquals(2, statusRes.messages().size());
        assertTrue(statusRes.messages().get(1).isThinking);
        assertEquals("기준 좌표 설정: X=0, Y=64, Z=0", statusRes.messages().get(1).statusText);

        // Real prose replaces thinking card; identical line deduplicated
        var prose1 = AiChatTurnReducer.applyLegacyServerLine(statusRes.messages(), "[AI] 석재 기반 탑입니다.");
        assertEquals(2, prose1.messages().size());
        assertFalse(prose1.messages().get(1).isThinking);
        assertEquals("석재 기반 탑입니다.", prose1.messages().get(1).content);

        var dup = AiChatTurnReducer.applyLegacyServerLine(prose1.messages(), "[AI] 석재 기반 탑입니다.");
        assertEquals("석재 기반 탑입니다.", dup.messages().get(1).content);

        // Extract command with Korean 다음 명령어:
        var cmdRes = AiChatTurnReducer.applyLegacyServerLine(dup.messages(), "[AI] 다음 명령어: /bp generate cylinder stone 3 5");
        assertEquals(2, cmdRes.messages().size());
        assertEquals(List.of("bp generate cylinder stone 3 5"), cmdRes.messages().get(1).commands);
    }
}
