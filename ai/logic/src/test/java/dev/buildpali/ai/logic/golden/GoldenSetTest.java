package dev.buildpali.ai.logic.golden;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the golden set loader: the shipped set loads, covers every category, and names only commands that exist. */
class GoldenSetTest {

    @Test
    void shippedSetLoadsWithEnoughCasesInEveryCategory() throws Exception {
        GoldenSet set = GoldenSet.loadDefault();
        assertTrue(set.cases().size() >= 50, "first version needs 50+ cases, has " + set.cases().size());
        Set<String> used = new HashSet<>();
        for (GoldenCase c : set.cases()) {
            used.add(c.category());
            assertTrue(!c.context().isEmpty(), c.id() + " has no context");
        }
        assertEquals(new HashSet<>(set.categories()), used, "every declared category has cases");
    }

    @Test
    void everyAcceptedBpPathExistsInTheCommandTree() throws Exception {
        File tree = findUp("docs/spec/command-tree.txt");
        List<String> lines = Files.readAllLines(tree.toPath(), StandardCharsets.UTF_8);
        List<String> real = new ArrayList<>();
        for (String l : lines) {
            if (!l.contains("redirect")) real.add(l);
        }
        // the literal part of each executable path, so "bp edit set <pattern>" gives "bp edit set"
        GoldenScorer scorer = new GoldenScorer(GoldenScorer.pathsFromReference(real));
        for (GoldenCase c : GoldenSet.loadDefault().cases()) {
            for (GoldenCase.Form f : c.accept()) {
                if (!f.path().get(0).equals("bp")) continue;
                assertFalse(scorer.isInvalid(f.path()),
                        c.id() + ": accept path not in the command tree: " + f);
            }
        }
    }

    /** A model that writes the same edit the other way round is right too: this is what failed replace-05. */
    @Test
    void replaceCasesAlsoAcceptTheSameEditAsSetWithAMask() throws Exception {
        int checked = 0;
        for (GoldenCase c : GoldenSet.loadDefault().cases()) {
            for (GoldenCase.Form f : c.accept()) {
                if (!f.path().equals(Arrays.asList("bp", "edit", "replace")) || f.args().size() != 2 || f.args().get(0).equals("*")) continue;
                String to = f.args().get(1);
                List<String> same = Arrays.asList("bp", "edit", "set", to.startsWith("~") ? "stone," + to.substring(1) : to,
                        "mask=" + f.args().get(0));
                assertTrue(c.accept().stream().anyMatch(form -> GoldenScorer.matches(form, same)), c.id() + " refuses " + same);
                checked++;
            }
        }
        assertTrue(checked >= 10, "replace forms checked: " + checked);
    }

    @Test
    void acceptStringSplitsPathFromArgSpecs() {
        GoldenCase.Form f = GoldenSet.parseForm("x", "/BP Generate Sphere : minecraft:Glass 15 -h|hollow=true");
        assertEquals(Arrays.asList("bp", "generate", "sphere"), f.path());
        assertEquals(Arrays.asList("glass", "15", "-h|hollow=true"), f.args());
        assertEquals(Arrays.asList("bp", "clipboard", "copy"), GoldenSet.parseForm("x", "bp clipboard copy").path());
    }

    @Test
    void rejectsDuplicateIdsUndeclaredCategoriesAndCasesWithoutAccept() {
        assertThrows(IllegalArgumentException.class, () -> load(
                "{'id':'a','category':'set','intent':'i','accept':['bp edit set : stone']},"
                        + "{'id':'a','category':'set','intent':'i','accept':['bp edit set : stone']}"));
        assertThrows(IllegalArgumentException.class, () -> load(
                "{'id':'a','category':'other','intent':'i','accept':['bp edit set : stone']}"));
        assertThrows(IllegalArgumentException.class, () -> load(
                "{'id':'a','category':'set','intent':'i','accept':[]}"));
        assertThrows(IllegalArgumentException.class, () -> load(
                "{'id':'a','category':'set','accept':['bp edit set']}"));
    }

    @Test
    void caseWithoutContextGetsTheDefault() {
        GoldenSet set = load("{'id':'a','category':'set','intent':'i','accept':['bp edit set : stone']},"
                + "{'id':'b','category':'set','intent':'i','context':'own','accept':['bp edit set : stone']}");
        assertEquals("ctx", set.cases().get(0).context());
        assertEquals("own", set.cases().get(1).context());
    }

    private static GoldenSet load(String cases) {
        String json = "{'version':1,'defaultContext':'ctx','categories':['set'],'cases':[" + cases + "]}";
        return GoldenSet.load(new StringReader(json.replace('\'', '"')));
    }

    private static File findUp(String relative) {
        File dir = new File("").getAbsoluteFile();
        while (dir != null) {
            File f = new File(dir, relative);
            if (f.isFile()) return f;
            dir = dir.getParentFile();
        }
        throw new IllegalStateException(relative + " not found above " + new File("").getAbsolutePath());
    }
}
