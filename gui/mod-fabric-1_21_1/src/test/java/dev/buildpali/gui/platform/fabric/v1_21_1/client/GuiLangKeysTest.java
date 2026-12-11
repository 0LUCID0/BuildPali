package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Every key the GUI asks for by name is in both language files. A missing one shows as itself: the job monitor's,
 * pose and scatter modals' bottom row read "gui.modal.close" for a Close button.
 */
class GuiLangKeysTest {

    /**
     * Text.translatable("…" / GuiText.tr("…" with a whole key: a literal ending in '.', or followed by {@code +}, is a
     * prefix a name is added to ("gui.palette_replace.by_" + how), not a key.
     */
    private static final Pattern KEY = Pattern.compile("(?:Text\\.translatable|GuiText\\.tr)\\(\\s*\"([a-z0-9_.]+[a-z0-9_])\"(?!\\s*\\+)");
    /** Minecraft's own keys, in its language files, not ours. */
    private static final String[] VANILLA = {"container.", "biome.", "block.", "item.", "entity.", "key.", "options.",
        "menu.", "selectWorld.", "narrator.", "chat.", "commands.", "gui.done", "gui.cancel", "gui.back", "gui.yes",
        "gui.no", "gui.ok", "gui.proceed", "gui.none"};

    @Test
    void everyKeyTheGuiUsesIsInEnglishAndKorean() throws IOException {
        Path src = Paths.get("src/client/java");
        Path lang = Paths.get("src/main/resources/assets/buildpali/lang");
        assertTrue(Files.isDirectory(src), "run from the GUI module: " + Paths.get("").toAbsolutePath());
        JsonObject en = read(lang.resolve("en_us.json"));
        JsonObject ko = read(lang.resolve("ko_kr.json"));
        // the GUI runs with core installed, so core's strings (help pages, chat answers) are there too
        Path coreLang = Paths.get("../../core/mod-fabric-1_21_1/src/main/resources/assets/buildpali-core/lang");
        JsonObject coreEn = read(coreLang.resolve("en_us.json"));
        JsonObject coreKo = read(coreLang.resolve("ko_kr.json"));

        Map<String, String> missing = new TreeMap<>();
        int seen = 0;
        try (Stream<Path> files = Files.walk(src)) {
            for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator) {
                if (f.getFileName().toString().equals("EditorInteractionTestHarness.java")) continue;   // asks for vanilla ones
                Matcher m = KEY.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) {
                    String key = m.group(1);
                    if (!key.contains(".") || vanilla(key)) continue;
                    seen++;
                    String where = (en.has(key) || coreEn.has(key) ? "" : "en ") + (ko.has(key) || coreKo.has(key) ? "" : "ko ");
                    if (!where.isEmpty()) missing.merge(key, where.trim() + " (" + f.getFileName() + ")", (a, b) -> a);
                }
            }
        }
        assertTrue(seen > 300, "found the GUI's keys: " + seen);
        assertTrue(missing.isEmpty(), "keys missing from the language files: " + missing);
    }

    @Test
    void compositeAndEnumKeysExistInEnglishAndKorean() throws IOException {
        Path lang = Paths.get("src/main/resources/assets/buildpali/lang");
        JsonObject en = read(lang.resolve("en_us.json"));
        JsonObject ko = read(lang.resolve("ko_kr.json"));

        List<String> keys = new ArrayList<>();
        for (String action : List.of("cut", "copy", "paste", "fill", "air", "rotate", "flip", "stack", "extrude", "move", "clear")) {
            keys.add("gui.panel.actions." + action + ".tip");
        }
        for (DockablePanel.PanelType type : DockablePanel.PanelType.values()) {
            keys.add(type.translationKey);
        }
        for (BuildPaliKeybindingManager.KeyEntry entry : BuildPaliKeybindingManager.get().getKeybindings().values()) {
            keys.add(entry.translationKey);
        }
        Path editorScreen = Paths.get("src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/BuildPaliEditorScreen.java");
        if (Files.isRegularFile(editorScreen)) {
            Matcher cheatMatcher = Pattern.compile("\\btr\\(\\s*\"([a-z0-9_.]+)\"").matcher(Files.readString(editorScreen, StandardCharsets.UTF_8));
            while (cheatMatcher.find()) {
                String k = cheatMatcher.group(1);
                if (!vanilla(k)) keys.add(k);
            }
        }

        Map<String, String> missing = new TreeMap<>();
        for (String key : keys) {
            String where = (en.has(key) ? "" : "en ") + (ko.has(key) ? "" : "ko ");
            if (!where.isEmpty()) missing.put(key, where.trim());
        }
        assertTrue(missing.isEmpty(), "composite/enum keys missing from the language files: " + missing);
    }

    private static boolean vanilla(String key) {
        for (String v : VANILLA) if (key.startsWith(v) || key.equals(v)) return true;
        return false;
    }

    private static JsonObject read(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
    }
}
