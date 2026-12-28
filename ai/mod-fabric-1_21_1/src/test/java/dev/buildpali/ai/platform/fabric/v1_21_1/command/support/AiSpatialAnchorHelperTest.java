package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pins @offset translation: plain commands pass through, setblock and /bp commands get absolute coordinates from the anchor. */
@DisplayName("AiSpatialAnchorHelper Command Translation Tests")
class AiSpatialAnchorHelperTest {

    private final String playerId = "test-player-uuid";

    @BeforeEach
    void setUp() {
        AiSpatialAnchorHelper.initialAnchorStrings.put(playerId, "100,64,200");
    }

    @AfterEach
    void tearDown() {
        AiSpatialAnchorHelper.initialAnchorStrings.remove(playerId);
    }

    /** Stands in for the command tree: here only shape commands declare an at option. */
    private static final java.util.function.Predicate<String> SHAPES_TAKE_AT = c -> c.startsWith("bp generate ");

    @Test
    @DisplayName("A command without an at option runs without the anchor (it would refuse at=)")
    void aCommandWithoutAtKeepsNoAnchor() {
        assertEquals("bp clipboard copy", AiSpatialAnchorHelper.applyOffsetCommand("@offset 0 0 0 bp clipboard copy", playerId, SHAPES_TAKE_AT));
        assertEquals("bp history undo", AiSpatialAnchorHelper.applyOffsetCommand("@offset 0 0 0 /bp history undo", playerId, SHAPES_TAKE_AT));
        assertEquals("bp selection pos1 1 2 3", AiSpatialAnchorHelper.applyOffsetCommand("@offset 0 0 0 bp selection pos1 1 2 3", playerId, SHAPES_TAKE_AT));
    }

    @Test
    @DisplayName("A command that names its own at= keeps it (a second at= is refused)")
    void aCommandsOwnAtIsKept() {
        assertEquals("bp generate sphere stone 10 at=100,64,200 hollow=true", AiSpatialAnchorHelper.applyOffsetCommand(
            "@offset 0 0 0 bp generate sphere stone 10 at=100,64,200 hollow=true", playerId, SHAPES_TAKE_AT));
    }

    @Test
    @DisplayName("Non-offset commands pass through without dropping or returning null")
    void testNonOffsetPassthrough() {
        String cmd1 = "setblock 100 64 200 stone";
        assertEquals("setblock 100 64 200 stone", AiSpatialAnchorHelper.applyOffsetCommand(cmd1, playerId, SHAPES_TAKE_AT));

        String cmd2 = "/fill ~ ~ ~ ~5 ~5 ~5 dirt";
        assertEquals("fill ~ ~ ~ ~5 ~5 ~5 dirt", AiSpatialAnchorHelper.applyOffsetCommand(cmd2, playerId, SHAPES_TAKE_AT));

        String cmd3 = "bp generate sphere stone 5";
        assertEquals("bp generate sphere stone 5", AiSpatialAnchorHelper.applyOffsetCommand(cmd3, playerId, SHAPES_TAKE_AT));
    }

    @Test
    @DisplayName("@offset setblock translates relative offset to absolute coordinates")
    void testOffsetSetblock() {
        String cmd = "@offset 5 2 -3 setblock stone";
        String translated = AiSpatialAnchorHelper.applyOffsetCommand(cmd, playerId, SHAPES_TAKE_AT);
        assertEquals("setblock 105 66 197 stone", translated);

        String cmdWithTilde = "@offset 1 0 0 setblock ~ ~ ~ oak_log";
        String translatedTilde = AiSpatialAnchorHelper.applyOffsetCommand(cmdWithTilde, playerId, SHAPES_TAKE_AT);
        assertEquals("setblock 101 64 200 oak_log", translatedTilde);
    }

    @Test
    @DisplayName("@offset bp command preserves verb and appends coordinates")
    void testOffsetBpCommand() {
        String cmd1 = "@offset 0 0 0 /bp generate cylinder stone 5 10";
        String translated1 = AiSpatialAnchorHelper.applyOffsetCommand(cmd1, playerId, SHAPES_TAKE_AT);
        assertEquals("bp generate cylinder stone 5 10 at=100,64,200", translated1);

        String cmd2 = "@offset 10 5 -5 generate sphere glass 4";
        String translated2 = AiSpatialAnchorHelper.applyOffsetCommand(cmd2, playerId, SHAPES_TAKE_AT);
        assertEquals("bp generate sphere glass 4 at=110,69,195", translated2);

        String cmd3 = "@offset 0 0 0 bp generate cuboid stone 5 5 5 hollow";
        String translated3 = AiSpatialAnchorHelper.applyOffsetCommand(cmd3, playerId, SHAPES_TAKE_AT);
        assertEquals("bp generate cuboid stone 5 5 5 at=100,64,200 hollow=true", translated3);
    }
}
