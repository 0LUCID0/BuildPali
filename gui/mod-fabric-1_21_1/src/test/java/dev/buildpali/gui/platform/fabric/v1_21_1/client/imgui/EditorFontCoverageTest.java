package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets;
import org.junit.jupiter.api.Test;

import java.awt.Font;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Pins that the built-in editor font can draw every character of the editor's own text; a missing one shows as a question mark. */
class EditorFontCoverageTest {

    @Test
    void everyCharacterOfTheEditorTextIsInTheFont() throws Exception {
        Font font;
        try (InputStream in = getClass().getResourceAsStream("/assets/buildpali/font/suit_medium.ttf")) {
            assertNotNull(in);
            font = Font.createFont(Font.TRUETYPE_FONT, in);
        }
        TreeSet<String> missing = new TreeSet<>();
        for (String language : new String[]{"en_us", "ko_kr"}) {
            try (InputStream in = getClass().getResourceAsStream("/assets/buildpali/lang/" + language + ".json")) {
                assertNotNull(in);
                JsonObject lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (var e : lang.entrySet()) {
                    if (!e.getKey().startsWith("gui.")) continue;
                    ImGuiWidgets.drawable(e.getValue().getAsString()).codePoints().filter(c -> c > 0x1F && !font.canDisplay(c))
                        .forEach(c -> missing.add(String.format("U+%04X in %s %s", c, language, e.getKey())));
                }
            }
        }
        assertEquals(new TreeSet<String>(), missing);
    }
}
