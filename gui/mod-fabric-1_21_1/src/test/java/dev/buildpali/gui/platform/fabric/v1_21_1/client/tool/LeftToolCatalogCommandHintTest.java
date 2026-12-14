package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies the client tool catalog's command hints against {@code docs/spec/command-tree.txt}, ensures canonical
 * {@code erode} naming, and checks that palette keyword lang keys match lowercased {@link EditorScreenId} IDs.
 */
class LeftToolCatalogCommandHintTest {

    @Test
    void everyCatalogHintMatchesTheCommandTreeAndUsesErode() throws Exception {
        Path treeFile = findRepoFile("docs/spec/command-tree.txt");
        Set<String> prefixes = new HashSet<>();
        for (String line : Files.readAllLines(treeFile, StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
            String[] words = trimmed.split("\\s+");
            StringBuilder prefix = new StringBuilder();
            for (String w : words) {
                if (w.startsWith("<") || "->".equals(w)) break;
                if (prefix.length() > 0) prefix.append(' ');
                prefix.append(w);
                prefixes.add(prefix.toString());
            }
        }

        List<String> invalid = new ArrayList<>();
        for (LeftToolCatalog.ToolItem item : LeftToolCatalog.ITEMS) {
            assertNotEquals("erosion", item.target(), "Use canonical 'erode' target for " + item.id());
            String hint = item.commandHint();
            assertNotNull(hint, "Missing commandHint for " + item.id());
            assertTrue(hint.startsWith("/bp "), () -> "Expected '/bp ...' commandHint for " + item.id() + ", got: " + hint);
            String path = hint.substring(1).trim();
            if (!prefixes.contains(path)) {
                invalid.add(item.id() + " -> " + hint);
            }
        }
        assertTrue(invalid.isEmpty(), () -> "LeftToolCatalog hints missing from command-tree.txt: " + invalid);
        assertTrue(BrushToolLogic.INTERACTIVE_BRUSHES.contains("erode"));
        assertFalse(BrushToolLogic.INTERACTIVE_BRUSHES.contains("erosion"));
    }

    @Test
    void paletteKeywordKeysMatchLowercasedScreenIds() throws Exception {
        Path langFile = findRepoFile("gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali/lang/en_us.json");
        JsonObject lang = JsonParser.parseString(Files.readString(langFile, StandardCharsets.UTF_8)).getAsJsonObject();
        Set<String> knownIds = new HashSet<>();
        for (EditorScreenId s : EditorScreenId.values()) {
            knownIds.add(s.id.toLowerCase(Locale.ROOT));
        }
        knownIds.addAll(QuickToolRegistry.toolIds());
        knownIds.addAll(List.of("region_select", "magic_select", "freehand_select", "lasso_select", "ruler"));
        // QuickTool / active-tool / selection-tool / screen keyword entries appear under gui.palette.kw.*
        for (String key : lang.keySet()) {
            if (!key.startsWith("gui.palette.kw.")) continue;
            String suffix = key.substring("gui.palette.kw.".length());
            assertEquals(suffix.toLowerCase(Locale.ROOT), suffix, () -> "Palette keyword key must be lowercase: " + key);
            assertTrue(knownIds.contains(suffix), () -> "Orphan palette keyword key: " + key);
        }
        for (EditorScreenId s : EditorScreenId.values()) {
            if (s.presentation == EditorScreenId.Presentation.RIGHT_PANEL) {
                String kwKey = "gui.palette.kw." + s.id.toLowerCase(Locale.ROOT);
                assertTrue(lang.has(kwKey), () -> "Missing palette keyword key for " + s.name() + ": " + kwKey);
            }
        }
        assertTrue(QuickToolRegistry.isSelectionTool("region_select"));
        assertFalse(QuickToolRegistry.isSelectionTool("box_select"));
        assertTrue(knownIds.contains("ai"));
    }

    private static Path findRepoFile(String relativePath) {
        for (Path p = Path.of("").toAbsolutePath(); p != null; p = p.getParent()) {
            Path f = p.resolve(relativePath);
            if (Files.exists(f)) return f;
        }
        throw new IllegalStateException(relativePath + " not found above " + Path.of("").toAbsolutePath());
    }
}
