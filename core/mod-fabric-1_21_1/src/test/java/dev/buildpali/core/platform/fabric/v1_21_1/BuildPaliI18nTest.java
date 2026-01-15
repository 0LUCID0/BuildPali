package dev.buildpali.core.platform.fabric.v1_21_1;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

public class BuildPaliI18nTest {

    private String readResource(String path) throws Exception {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "Resource not found: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    public void enUsContainsSetCompleteKey() throws Exception {
        String res = readResource("assets/buildpali-core/lang/en_us.json");
        assertTrue(res.contains("\"message.buildpali.set.complete\""), "en_us.json should contain message.buildpali.set.complete");
        assertTrue(res.contains("{count}"), "en_us.json set.complete should have {count} placeholder");
        assertTrue(res.contains("{time}"), "en_us.json set.complete should have {time} placeholder");
    }

    @Test
    public void koKrContainsSetCompleteKey() throws Exception {
        String res = readResource("assets/buildpali-core/lang/ko_kr.json");
        assertTrue(res.contains("\"message.buildpali.set.complete\""), "ko_kr.json should contain message.buildpali.set.complete");
        assertTrue(res.contains("{count}"), "ko_kr.json set.complete should have {count} placeholder");
        assertTrue(res.contains("{time}"), "ko_kr.json set.complete should have {time} placeholder");
    }
}
