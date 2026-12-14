package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pins that AI replies keep prose but drop commands and fenced tool JSON, and become empty when only commands remain. */
class AiReplySanitizerTest {

    @Test
    void preservesPureKoreanAndEnglishProse() {
        String ko = "돌 벽돌과 참나무 목재로 중세 감시탑을 추천합니다.\n창문 주변에는 계단 블록으로 입체감을 주면 좋습니다.";
        assertEquals(ko, AiReplySanitizer.extractProse(ko));

        String en = "I recommend stone bricks paired with dark oak trim for warmth and contrast.";
        assertEquals(en, AiReplySanitizer.extractProse(en));
    }

    @Test
    void stripsCommandsAndKeepsSummaryInMixedResponse() {
        String mixed = """
            따뜻한 참나무와 석재 벽돌로 5x5 감시탑 기초와 지붕을 배치했습니다.

            @offset 0 0 0 bp generate cuboid stone_bricks 5 8 5 hollow
            /bp edit walls oak_planks
            /setblock 2 1 0 oak_door[facing=north]
            fill 0 8 0 4 8 4 dark_oak_slab
            """;

        assertEquals(
            "따뜻한 참나무와 석재 벽돌로 5x5 감시탑 기초와 지붕을 배치했습니다.",
            AiReplySanitizer.extractProse(mixed)
        );
    }

    @Test
    void stripsFencedToolJsonAndFencedCommands() {
        String raw = """
            ```json
            {
              "tool": "build_shape",
              "parameters": {"shape": "cylinder"}
            }
            ```

            ```mcfunction
            @offset 0 0 0 bp generate cylinder stone_bricks 4 10 hollow
            /bp generate cone dark_oak_planks 5 4
            ```

            원형 탑 외벽을 쌓고 짙은 참나무 원뿔 지붕을 얹었습니다.
            """;

        assertEquals(
            "원형 탑 외벽을 쌓고 짙은 참나무 원뿔 지붕을 얹었습니다.",
            AiReplySanitizer.extractProse(raw)
        );
    }

    @Test
    void returnsEmptyWhenOnlyCommandsPresent() {
        String cmdsOnly = """
            @offset 0 0 0 /bp generate cuboid stone_bricks 5 5 5 hollow
            - /setblock 2 1 0 oak_door
            /bp edit replace cobblestone 50%stone_bricks,50%cobblestone
            noop
            """;

        assertEquals("", AiReplySanitizer.extractProse(cmdsOnly));
        assertEquals("", AiReplySanitizer.extractProse(null));
        assertEquals("", AiReplySanitizer.extractProse("   \n  "));
    }

    @Test
    void extractsSummaryFromStructuredCommandJson() {
        String structured = """
            {"summary":"선택 영역을 돌로 채웠습니다.","commands":[{"command":"bp edit set","args":"stone"}]}
            """;
        assertEquals("선택 영역을 돌로 채웠습니다.", AiReplySanitizer.extractProse(structured));
    }
}
