package dev.buildpali.ai.logic.mcp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Each program has a key, an owner and a level of its own, which survive a restart; the key itself is kept nowhere. */
class AccessKeysTest {

    private static final UUID STEVE = UUID.nameUUIDFromBytes("steve".getBytes(StandardCharsets.UTF_8));
    private static final UUID ALEX = UUID.nameUUIDFromBytes("alex".getBytes(StandardCharsets.UTF_8));

    @TempDir
    Path dir;

    @Test
    void aKeyLeadsToItsOwnProgramAfterARestartToo() throws IOException {
        Path file = dir.resolve("mcp/keys.json");
        AccessKeys keys = AccessKeys.load(file);
        AccessKeys.Created a = keys.add(STEVE, "Steve", "claude", AccessLevel.PROPOSE);
        AccessKeys.Created b = keys.add(ALEX, "Alex", "claude", AccessLevel.OWNER);

        String onDisk = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        assertFalse(onDisk.contains(a.key) || onDisk.contains(a.key.substring(3)), "the file must not give the key away");

        AccessKeys again = AccessKeys.load(file);
        assertEquals(STEVE, again.byKey(a.key).owner());
        assertEquals("Steve.claude", again.byKey(a.key).name());
        assertEquals(AccessLevel.PROPOSE, again.byKey(a.key).level());
        assertEquals(a.entry.id(), again.byKey(" " + a.key + " ").id(), "its edits keep their source");
        assertEquals(ALEX, again.byKey(b.key).owner());
        assertNull(again.byKey(a.key + "0"));
        assertNull(again.byKey(""));
        assertNull(again.byKey(null));
    }

    @Test
    void aRemovedKeyOpensNothing() throws IOException {
        AccessKeys keys = AccessKeys.load(dir.resolve("keys.json"));
        AccessKeys.Created a = keys.add(STEVE, "Steve", "claude", AccessLevel.OWNER);
        assertTrue(keys.remove(a.entry.id()));
        assertNull(keys.byKey(a.key));
        assertNull(AccessKeys.load(dir.resolve("keys.json")).byKey(a.key));
        assertFalse(keys.remove(a.entry.id()));
    }

    @Test
    void theLevelChangesAndTheKeyStays() throws IOException {
        AccessKeys keys = AccessKeys.load(dir.resolve("keys.json"));
        AccessKeys.Created a = keys.add(STEVE, "Steve", "claude", AccessLevel.PROPOSE);
        assertEquals(AccessLevel.LOOK, keys.setLevel(a.entry.id(), AccessLevel.LOOK).level());
        assertEquals(AccessLevel.LOOK, AccessKeys.load(dir.resolve("keys.json")).byKey(a.key).level());
        assertNull(keys.setLevel(UUID.randomUUID(), AccessLevel.OWNER));
    }

    @Test
    void namesAreOnePerOwnerAndLimited() throws IOException {
        AccessKeys keys = AccessKeys.load(dir.resolve("keys.json"));
        assertNotNull(keys.add(STEVE, "Steve", "claude", AccessLevel.PROPOSE));
        assertNull(keys.add(STEVE, "Steve", "Claude", AccessLevel.PROPOSE), "the same name in another case");
        assertThrows(IllegalArgumentException.class, () -> keys.add(STEVE, "Steve", "a b", AccessLevel.PROPOSE));
        for (int i = 1; i < AccessKeys.MAX_PER_OWNER; i++) assertNotNull(keys.add(STEVE, "Steve", "p" + i, AccessLevel.PROPOSE));
        assertNull(keys.add(STEVE, "Steve", "one_more", AccessLevel.PROPOSE));
        assertNotNull(keys.add(ALEX, "Alex", "one_more", AccessLevel.PROPOSE), "another owner has room of their own");
    }

    @Test
    void aBrokenFileIsAnErrorAndAnUnknownLevelTheLeast() throws IOException {
        Path file = dir.resolve("keys.json");
        AccessKeys.load(file).add(STEVE, "Steve", "claude", AccessLevel.OWNER);
        String good = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);

        Files.write(file, good.substring(0, good.length() / 2).getBytes(StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> AccessKeys.load(file), "starting empty would lose every key at the next change");

        Files.write(file, good.replace("\"owner\": \"", "\"was\": \"").getBytes(StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> AccessKeys.load(file));

        Files.write(file, good.replace("\"level\": \"owner\"", "\"level\": \"everything\"").getBytes(StandardCharsets.UTF_8));
        assertEquals(AccessLevel.LOOK, AccessKeys.load(file).ofOwner(STEVE).get(0).level());
    }
}
