package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiModelMissingException;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiServerException;
import dev.buildpali.api.command.syntax.CommandValidation;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ConnectException;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks that AI failures and progress lines reach the player as language keys both language files have. */
class AiErrorTextTest {

    private static String key(Text text) throws IOException {
        String key = ((TranslatableTextContent) text.getContent()).getKey();
        assertInBothLanguages(key);
        return key;
    }

    private static void assertInBothLanguages(String key) throws IOException {
        for (String lang : List.of("en_us", "ko_kr")) {
            try (var in = AiErrorTextTest.class.getResourceAsStream("/assets/buildpali-ai/lang/" + lang + ".json")) {
                assertTrue(new String(in.readAllBytes(), StandardCharsets.UTF_8).contains('"' + key + '"'), lang + " lacks " + key);
            }
        }
    }

    @Test
    void networkFailuresAreNamedNotQuoted() throws IOException {
        assertEquals("ai.error.unreachable", key(AiErrorText.of(new ConnectException())));   // its message is null
        assertEquals("ai.error.timeout", key(AiErrorText.of(new CompletionException(new HttpTimeoutException("request timed out")))));
        assertEquals("ai.error.unknown", key(AiErrorText.of(new IllegalStateException())));
        assertEquals("disk full", AiErrorText.of(new IOException("disk full")).getString());
    }

    @Test
    void serverAnswersAreSortedByStatus() throws IOException {
        assertEquals("ai.error.denied", key(AiErrorText.of(new AiServerException(false, 401, "{}"))));
        assertEquals("ai.error.not_found", key(AiErrorText.of(new AiServerException(true, 404, null))));
        assertEquals("ai.error.limit", key(AiErrorText.of(new AiServerException(false, 429, "{}"))));
        assertEquals("ai.error.request", key(AiErrorText.of(new AiServerException(false, 400, "{}"))));
        assertEquals("ai.error.server", key(AiErrorText.of(new AiServerException(false, 503, "x".repeat(900)))));
    }

    @Test
    void aMissingModelSaysWhatToChooseFrom() throws IOException {
        assertEquals("ai.error.no_model.local", key(AiErrorText.of(new AiModelMissingException(true, List.of("a", "b")))));
        assertEquals("ai.error.no_model.local_none", key(AiErrorText.of(new AiModelMissingException(true, List.of()))));
        assertEquals("ai.error.no_model.cloud", key(AiErrorText.of(new AiModelMissingException(false, List.of()))));
    }

    @Test
    void refusedCommandSaysWhereAndWhat() throws IOException {
        Text text = AiErrorText.of(CommandValidation.Result.fail("bp edit sett", 8, "", List.of("set"), "/bp edit set stone"));
        assertEquals("ai.error.command", key(text));
        assertEquals(List.of("ai.error.command.at", "ai.error.command.expected", "ai.error.command.example"),
            text.getSiblings().stream().map(t -> ((TranslatableTextContent) t.getContent()).getKey()).toList());
        for (Text part : text.getSiblings()) key(part);
    }

    @Test
    void progressLinesAreLanguageKeys() throws IOException {
        for (String cmd : List.of("bp shape sphere stone 5", "bp shape cone stone 5", "bp edit hollow", "bp edit set stone", "bp gen maze", "x")) {
            assertInBothLanguages(AiTextSupport.actionKey(cmd));
        }
    }
}
