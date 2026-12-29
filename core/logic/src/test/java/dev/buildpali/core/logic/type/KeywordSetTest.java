package dev.buildpali.core.logic.type;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

/** Checks the direction and axis keyword sets: words, word aliases, what each means, suggestions and where me points. */
class KeywordSetTest {

    @Test
    void directionsReadCanonicalWordsInAnyCase() {
        assertFalse(Direction.SET.accepts("n"), "short words are word aliases of the alias packs, not words of the set");
        assertEquals(Direction.UP, Direction.SET.parse("UP"));
        assertEquals(Direction.ME, Direction.SET.parse("me"));
        assertFalse(Direction.SET.accepts("x") || Direction.SET.accepts(""));
        assertThrows(IllegalArgumentException.class, () -> Direction.SET.parse("x"));
        assertEquals(Arrays.asList("up", "down", "north", "south", "east", "west", "me", "forward", "back", "left", "right"),
            Direction.SET.canonicalWords());
        assertEquals(Arrays.asList("north"), Direction.SET.suggestions("n"));
        assertEquals("keyword.direction.north", Direction.NORTH.langKey());
        assertEquals("direction_north", Direction.NORTH.iconId());
        assertEquals(-1, Direction.NORTH.dz());
    }

    @Test
    void theAxisSetReadsEveryDirectionWordAsItsAxis() {
        assertEquals(Axis.Z, Axis.SET.parse("north"));
        assertEquals(Axis.Y, Axis.SET.parse("down"));
        assertEquals(Axis.X, Axis.SET.parse("X"));
        assertEquals(Axis.ME, Axis.SET.parse("me"));
        assertEquals(Arrays.asList("x", "y", "z", "me"), Axis.SET.canonicalWords());
        assertEquals(10, Axis.SET.acceptedWords().size());
        for (Direction d : Direction.values()) if (!d.relative()) assertEquals(d.axis(), Axis.SET.parse(d.word()));
        assertFalse(Axis.SET.accepts("left"), "no axis without a look");
    }

    @Test
    void meIsTheLookUpOrDownWhenSteepElseTheYawQuarter() {
        assertEquals(Direction.UP, Direction.fromLook(10, -45));
        assertEquals(Direction.DOWN, Direction.fromLook(10, 60));
        assertEquals(Direction.SOUTH, Direction.fromLook(0, 0));
        assertEquals(Direction.WEST, Direction.fromLook(90, 0));
        assertEquals(Direction.NORTH, Direction.fromLook(180, 44));
        assertEquals(Direction.NORTH, Direction.fromLook(-180, 0));
        assertEquals(Direction.EAST, Direction.fromLook(-90, 0));
        assertEquals(Direction.EAST, Direction.fromLook(314, 0));
        assertEquals(Direction.SOUTH, Direction.fromLook(316, 0));
    }

    @Test
    void relativeWordsGoByTheFacingAndIgnoreThePitch() {
        for (float pitch : new float[]{-90, 0, 90}) {
            assertEquals(Direction.NORTH, Direction.FORWARD.resolve(180, pitch));
            assertEquals(Direction.SOUTH, Direction.BACK.resolve(180, pitch));
            assertEquals(Direction.WEST, Direction.LEFT.resolve(180, pitch));
            assertEquals(Direction.EAST, Direction.RIGHT.resolve(180, pitch));
            assertEquals(Direction.WEST, Direction.WEST.resolve(180, pitch));
        }
        assertEquals(Direction.DOWN, Direction.ME.resolve(180, 90));
        for (Direction d : Direction.values()) {
            for (int yaw = -360; yaw <= 360; yaw += 15) {
                Direction to = d.resolve(yaw, 0);
                assertFalse(to.relative());
                assertEquals(to.axis(), to.opposite().axis());
                assertNotEquals(to, to.opposite());
                if (d != Direction.ME) assertEquals(to.opposite(), d.opposite().resolve(yaw, 0), d + " at " + yaw);
            }
        }
        assertEquals(null, Direction.ME.opposite());
        assertEquals(null, Direction.block("left"));
        assertEquals(Arrays.asList("north", "south", "east", "west", "me", "forward", "back", "left", "right"), Direction.groundWords());
    }

    @Test
    void axisMeAndDirectionMeAgreeForEveryLook() {
        // the axis argument reads me as the axis of the direction me, and the axis set reads that word the same way
        for (int yaw = -360; yaw <= 360; yaw += 15) {
            for (int pitch = -90; pitch <= 90; pitch += 15) {
                Direction look = Direction.fromLook(yaw, pitch);
                assertNotEquals(Direction.ME, look);
                assertEquals(look.axis(), Axis.SET.parse(look.word()), "yaw " + yaw + " pitch " + pitch);
                assertNotEquals(Axis.ME, look.axis());
            }
        }
    }

    @Test
    void blockReadsTheSixDirectionsButNotMe() {
        assertEquals(Direction.NORTH, Direction.block("North"));
        assertEquals(Direction.UP, Direction.block("up"));
        assertEquals(null, Direction.block("me"));
        assertEquals(null, Direction.block("+x"));
        assertEquals(null, Direction.block(null));
        assertEquals(java.util.Arrays.asList(0, 0, -3), java.util.Arrays.asList(java.util.Arrays.stream(Direction.NORTH.times(3)).boxed().toArray()));
        assertEquals(java.util.Arrays.asList("up", "down", "north", "south", "east", "west"), Direction.blockWords());
        assertEquals(java.util.Arrays.asList("north", "south", "east", "west"), Direction.horizontalWords());
    }

    @Test
    void wordAliasesReadAsTheWordTheyStandForInEverySetThatHasIt() {
        java.util.Map<String, String> words = new java.util.HashMap<>();
        words.put("n", "north");
        words.put("s", "south");
        words.put("u", "up");
        KeywordSet.setWordAliases(words);
        try {
            assertEquals(Direction.NORTH, Direction.SET.parse("N"));
            assertEquals(Direction.UP, Direction.block("u"));
            assertEquals(Axis.Z, Axis.SET.parse("s"), "an alias of a direction word is that word's axis too");
            assertEquals(Arrays.asList("north"), Direction.SET.suggestions("n"), "suggestions stay canonical");
        } finally {
            KeywordSet.setWordAliases(java.util.Collections.<String, String>emptyMap());
        }
        assertFalse(Direction.SET.accepts("n"), "no alias pack, no short word");
    }

    @Test
    void aWordAppearsOnceInASet() {
        assertThrows(IllegalArgumentException.class,
            () -> new KeywordSet<>("axis2", Axis.class, Collections.singletonMap("x", Axis.Y)));
        assertTrue(BuiltinTypes.registry().get("direction") == Direction.SET);
    }

    @Test
    void towardIsTheLargestPartOfAVector() {
        assertEquals(Direction.EAST, Direction.toward(3, 1, -2));
        assertEquals(Direction.DOWN, Direction.toward(1, -5, 2));
        assertEquals(Direction.NORTH, Direction.toward(0, 0, -1));
        assertEquals(Direction.SOUTH, Direction.toward(2, 0, 2));   // a tie between x and z goes to z
        assertEquals(Direction.WEST, Direction.toward(-1, 0, 0));
        assertNull(Direction.toward(0, 0, 0));
    }
}
