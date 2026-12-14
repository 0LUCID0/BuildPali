package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.FormReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that docs/spec/command-tree.txt lists exactly the commands the core registers (ModCommandRegister), so the
 * hand-kept tree the command reference is made from cannot drift from the code.
 */
class CommandTreeDocTest {

    /** Lines other modules add to the /bp tree at runtime; core cannot load them, so they are named here. */
    private static final List<String> OTHER_MODULES = List.of(
        "bp schematic verify",   // 3dio: SchematicCommands
        "bp schematic verify start <file>", "bp schematic verify start <file> <opts>",
        "bp schematic verify status", "bp schematic verify stop");

    @Test
    void theTreeFileListsExactlyTheRegisteredCommands() throws Exception {
        CommandDispatcher<ServerCommandSource> d = new CommandDispatcher<>();
        ModCommandRegister.register(d);
        CommandNode<ServerCommandSource> bp = d.getRoot().getChild("bp");
        assertNotNull(bp);
        TreeSet<String> code = new TreeSet<>();
        for (String line : FormReader.signatures(bp)) code.add(line.replaceAll("<([^:>]+):[^>]*>", "<$1>"));

        Path file = findTreeFile();
        TreeSet<String> doc = new TreeSet<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String t = line.trim();
            if (!t.isEmpty() && !t.startsWith("#")) doc.add(t);
        }
        List<String> missing = new ArrayList<>(), extra = new ArrayList<>();
        for (String c : code) if (!doc.contains(c)) missing.add(c);
        for (String c : doc) if (!code.contains(c) && !OTHER_MODULES.contains(c)) extra.add(c);
        for (String m : OTHER_MODULES) assertFalse(code.contains(m), () -> m + " is registered by core now: drop it from OTHER_MODULES");
        assertTrue(missing.isEmpty() && extra.isEmpty(), () -> "command-tree.txt drifted from the code."
            + "\n  in code, not in the file (" + missing.size() + "): " + head(missing)
            + "\n  in the file, not in code (" + extra.size() + "): " + head(extra));
    }

    @Test
    void theTreeFileIsSortedWithoutDuplicates() throws Exception {
        Path file = findTreeFile();
        List<String> raw = new ArrayList<>();
        TreeSet<String> sorted = new TreeSet<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String t = line.trim();
            if (!t.isEmpty() && !t.startsWith("#")) {
                raw.add(t);
                sorted.add(t);
            }
        }
        List<String> expected = new ArrayList<>(sorted);
        if (!raw.equals(expected)) {
            int limit = Math.min(raw.size(), expected.size());
            for (int i = 0; i < limit; i++) {
                if (!raw.get(i).equals(expected.get(i))) {
                    fail("command-tree.txt is out of order or has a duplicate near entry " + (i + 1)
                        + ": found '" + raw.get(i) + "', expected '" + expected.get(i) + "'");
                }
            }
            fail("command-tree.txt contains duplicate or unexpected entries (raw="
                + raw.size() + ", unique=" + expected.size() + ")");
        }
    }

    private static List<String> head(List<String> l) {
        return l.subList(0, Math.min(40, l.size()));
    }

    private static Path findTreeFile() {
        for (Path p = Path.of("").toAbsolutePath(); p != null; p = p.getParent()) {
            Path f = p.resolve("docs/spec/command-tree.txt");
            if (Files.exists(f)) return f;
        }
        throw new IllegalStateException("docs/spec/command-tree.txt not found above " + Path.of("").toAbsolutePath());
    }
}
