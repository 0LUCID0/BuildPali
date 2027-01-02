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
                "bp edit rotate $angle $axis", "bp tool brush sphere $wall $r", "bp tool brush scatter stone $r $s",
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
        for (String line : new String[]{"bp generate sphere stone abc", "bp generate sphere $wall abc", "bp edit bogus $r", "bp tool brush texture stone dirt 3 30"}) {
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
        String filled = args.resolveLine("uuid-line", "bp edit stack $lr $ld", LineVariables.categories(dispatcher),
            LineVariables.numberPlaces(dispatcher, null)).get(0);
        assertEquals("bp edit stack 4 north", filled);
        assertNotNull(dispatcher.parse(filled, null).getContext().getCommand());
        assertEquals(java.util.List.of("bp edit set minecraft:stone"), args.resolveLine("", "bp edit set $stone", LineVariables.categories(dispatcher),
            LineVariables.numberPlaces(dispatcher, null)),
            "without a player the server's variables count");
    }

    @Test
    void theTreeKnowsItsNumberPlaces() {
        ArgsService.getInstance().setArg("uuid-calc", "r", "4");
        String[][] same = {
            {"bp generate sphere stone $r*2 at=100+$r,64,-$r scale=$r/8", "bp generate sphere stone 8 at=104,64,-4 scale=0.5"},
            {"/bp edit stack $r-1 up", "/bp edit stack 3 up"}, {"bp edit smooth $r-2 mask=y($r*10..)", "bp edit smooth 2 mask=y(4*10..)"},
            {"bp navigate jumpto 100+$r 64 $r*2", "bp navigate jumpto 104 64 8"}, {"bp navigate jumpto ~ ~$r*2 ~", "bp navigate jumpto ~ ~8 ~"},
            {"bp near scatter stone $r+1 $r/10", "bp near scatter stone 5 0.4"},
            {"bp edit set stone box=0,$r*2,0..$r+1,64,0 seed=$r*3", "bp edit set stone box=0,8,0..5,64,0 seed=12"},
            {"bp edit maze stone 3 1 loops=$r/8 levels=$r-2", "bp edit maze stone 3 1 loops=0.5 levels=2"},
            {"execute as @p run bp edit stack $r-1 up", "execute as @p run bp edit stack 3 up"},
            {"bp edit generate stone x**2+$r-1", "bp edit generate stone x**2+4-1"}, {"bp edit set stone,dirt", "bp edit set stone,dirt"}};
        for (String[] c : same) {
            assertEquals(java.util.List.of(c[1]), ArgsService.getInstance().resolveLine("uuid-calc", c[0],
                LineVariables.categories(dispatcher), LineVariables.numberPlaces(dispatcher, null)), c[0]);
        }
        for (String typed : new String[]{"bp generate sphere stone $r*2 at=100+$r,64,0", "bp edit stack 2+1 up", "bp near scatter stone 2*3 $r/10",
                "bp navigate jumpto 100+$r 64 5*2"}) {
            assertFalse(read(typed).getReader().canRead(), typed);
        }
        assertTrue(read("bp generate sphere stone 2x3").getReader().canRead(), "a text is no number");
    }

    @Test
    void aRepeatedLineIsReadWhileTyped() {
        // with an option slot, without one, and with names of the for= in number and pattern places
        for (String typed : new String[]{"bp generate sphere stone $i for=(i=1..5)", "bp edit stack 2 up for=(i=1..",
                "bp edit set stone at=$calc($i*2),64,0 for=(i=1..5, k=1..$i)", "bp generate sphere stone 3 for=(i=1..2) mask=air"}) {
            var parse = read(typed);
            assertFalse(parse.getReader().canRead(), typed);
            assertEquals(typed.length(), parse.getReader().getString().length(), "positions fit the text on screen");
        }
        assertTrue(read("bp edit no_such_command for=(i=1..5)").getReader().canRead(), "a wrong command stays wrong");
    }
}
