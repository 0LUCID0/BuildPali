package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import dev.buildpali.core.logic.command.syntax.CommandVariables;
import dev.buildpali.core.platform.fabric.v1_21_1.command.LineVariables;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ArgsService;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** A typed /bp line with $names against the real command tree: not red, positions kept, wrong words still wrong. */
class LineVariablesTest {

    private static CommandDispatcher<ServerCommandSource> dispatcher;

    @BeforeAll
    static void registerTree() {
        dispatcher = TestCommandTree.open();
    }

    private static ParseResults<ServerCommandSource> read(String line) {
        StringReader reader = new StringReader(line);
        if (line.startsWith("/")) reader.skip();
        return LineVariables.read(dispatcher, reader, null);
    }

    @Test
    void placesAreNotRed() {
        for (String line : new String[]{
                "/bp generate sphere stone $r", "bp generate sphere $wall $calc($r*2+1)", "bp edit stack $n $d",
                "bp edit rotate $angle $axis", "bp tool brush sphere $wall $r", "bp tool brush splatter stone $r $s",
                "bp navigate jumpto $p", "bp navigate jumpto $x $y $z", "bp navigate jumpto $x 64 $z",
                "bp near scatter stone $r $density", "bp edit flora $calc($d/100)", "bp edit noise $kind $scale", "bp edit shatter $n $c"}) {
            ParseResults<ServerCommandSource> parsed = read(line);
            assertFalse(parsed.getReader().canRead(), () -> line + " stopped at " + parsed.getReader().getRemaining());
            assertTrue(parsed.getExceptions().isEmpty(), () -> line + " " + parsed.getExceptions());
            assertEquals(line.length(), parsed.getReader().getString().length(), "positions fit the text on screen");
        }
    }

    @Test
    void wrongWordsStayRed() {
        for (String line : new String[]{"bp generate sphere stone abc", "bp generate sphere $wall abc", "bp edit bogus $r", "bp tool brush scatter stone 3 30"}) {
            assertTrue(read(line).getReader().canRead(), line);
        }
        assertTrue(dispatcher.parse("bp edit shatter 2 $c", null).getReader().canRead(), "running a line takes no place");
    }

    @Test
    void aNumberSlotIsKnown() {
        assertTrue(number("bp generate sphere stone $"));
        assertFalse(number("bp generate sphere $"));
        assertFalse(number("bp edit stack 2 $"));
    }

    private static boolean number(String typed) {
        return CommandVariables.needsNumber(typed, LineVariablesTest::read, parse -> parse.getReader().getCursor());
    }

    @Test
    void aFilledLineIsReadByTheTree() {
        ArgsService args = ArgsService.getInstance();
        args.setArg("uuid-line", "lr", "4");
        args.setArg("uuid-line", "ld", "north");
        String filled = args.resolveLine("uuid-line", "bp edit stack $lr $ld", LineVariables.categories(dispatcher));
        assertEquals("bp edit stack 4 north", filled);
        assertNotNull(dispatcher.parse(filled, null).getContext().getCommand());
        assertEquals("bp edit set minecraft:stone", args.resolveLine("", "bp edit set $stone", LineVariables.categories(dispatcher)),
            "without a player the server's variables count");
    }
}
