package dev.buildpali.core.platform.fabric.v1_21_1;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that the English and Korean lang files both carry msg.set.complete with its {count} and {time} placeholders.
 */
public class BuildPaliI18nTest {

    private String readResource(String path) throws Exception {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "Resource not found: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** The line of {@code key} in a lang file (the key a finished edit reports with: msg.set.complete). */
    private String line(String res, String key) {
        for (String l : res.split("\n")) {
            if (l.trim().startsWith("\"" + key + "\"")) return l;
        }
        return null;
    }

    @Test
    public void enUsContainsSetCompleteKey() throws Exception {
        String l = line(readResource("assets/buildpali-core/lang/en_us.json"), "msg.set.complete");
        assertNotNull(l, "en_us.json should contain msg.set.complete");
        assertTrue(l.contains("{count}") && l.contains("{time}"), "en_us.json msg.set.complete should have {count} and {time}: " + l);
    }

    @Test
    public void koKrContainsSetCompleteKey() throws Exception {
        String l = line(readResource("assets/buildpali-core/lang/ko_kr.json"), "msg.set.complete");
        assertNotNull(l, "ko_kr.json should contain msg.set.complete");
        assertTrue(l.contains("{count}") && l.contains("{time}"), "ko_kr.json msg.set.complete should have {count} and {time}: " + l);
    }
}
