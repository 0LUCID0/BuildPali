package dev.buildpali.core.logic.command.alias;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Publishing as a mark, the one lookup order, and the save file that brings aliases back after a restart. */
class AliasStoreTest {

    static final String A = "uuid-a", B = "uuid-b", C = "uuid-c";

    @Test
    void presetsAreListedOnce() {
        CommandAliasRegistry reg = new CommandAliasRegistry();
        PresetAliasLoader.registerIntoRegistry(java.util.Collections.singletonMap("set", "bp edit set"),
            PresetAliasLoader.DEFAULT_PRESET_OWNER, "Presets", reg);
        int entries = reg.getAllAliasesWithOwners().size();
        Set<String> names = new HashSet<>();
        for (CommandAliasRegistry.AliasWithOwner a : reg.getAllAliasesWithOwners().values()) names.add(a.aliasName);
        assertEquals(names.size(), entries, "a published preset is listed under its owner only");
        assertTrue(reg.isPublishedGlobally("set"));
        assertEquals(PresetAliasLoader.DEFAULT_PRESET_OWNER, reg.publishedOwner("set"));
    }

    @Test
    void removingAPublishedAliasUnpublishesIt() {
        CommandAliasRegistry reg = new CommandAliasRegistry();
        reg.registerAlias(A, "a", "wall", "bp edit walls stone");
        reg.publishAliasGlobally(A, "wall");
        assertEquals("bp edit walls stone", reg.getGlobalAliases().get("wall"));
        reg.removeAlias(A, "wall", false);
        assertFalse(reg.isPublishedGlobally("wall"));
        assertTrue(reg.getGlobalAliases().isEmpty());
    }

    @Test
    void oneLookupOrder() {
        CommandAliasRegistry reg = new CommandAliasRegistry();
        reg.registerAlias(A, "a", "x", "own");
        reg.registerAlias(B, "b", "x", "shared");
        reg.registerAlias(C, "c", "x", "published");
        reg.registerAlias(B, "b", "y", "b's private");
        reg.shareAliasWithPlayer(B, "x", A);
        reg.publishAliasGlobally(C, "x");

        assertEquals("own", reg.lookup(A, false, "x").template);
        reg.removeAlias(A, "x", false);
        assertEquals("shared", reg.lookup(A, false, "x").template);
        assertEquals("published", reg.lookup("uuid-d", false, "x").template);
        // not shared, not published: only an admin reaches it
        assertNull(reg.lookup(A, false, "y"));
        assertEquals("b's private", reg.lookup(A, true, "y").template);
        assertEquals(B, reg.lookup(A, true, "y").ownerId);
        // an admin still gets their own and shared before anyone's
        assertEquals("shared", reg.lookup(A, true, "x").template);
    }

    @Test
    void savedAliasesComeBackWithTheirMarks(@TempDir Path dir) {
        Path file = dir.resolve("aliases.json");
        CommandAliasRegistry reg = new CommandAliasRegistry();
        reg.registerAlias(A, "Alice", "tower", "'bp generate cyl $block $r 20' r=integer(default=4)");
        reg.registerAlias(B, "Bob", "tower", "bp generate cyl stone 9 9");
        reg.publishAliasGlobally(A, "tower");
        reg.shareAliasWithPlayer(B, "tower", C);
        AliasStorage.save(file, reg);

        CommandAliasRegistry back = new CommandAliasRegistry();
        AliasStorage.load(file, back);
        assertEquals("'bp generate cyl $block $r 20' r=integer(default=4)", back.lookup(A, false, "tower").template);
        assertEquals("bp generate cyl stone 9 9", back.lookup(B, false, "tower").template);
        assertEquals(A, back.publishedOwner("tower"));
        assertTrue(back.getSharedWithPlayers(B, "tower").contains(C));
        assertEquals("Alice", back.getOwnerName(A));
        // the presets are not in the file (they load from their own each start)
        String json = readAll(file);
        assertFalse(json.contains(PresetAliasLoader.DEFAULT_PRESET_OWNER), json);
    }

    static String readAll(Path f) {
        try {
            return new String(Files.readAllBytes(f), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
