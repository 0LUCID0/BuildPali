package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.expression.ExpressionParser;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Variables in a whole /bp line: filled in every word once, one word each, stored texts kept, names completed. */
class CommandVariablesTest {

    private static final Set<String> CATEGORIES = new HashSet<>(Arrays.asList("edit", "generate", "near", "tool", "mask", "custom", "ai"));
    private static final Map<String, String> VALUES = new TreeMap<>();

    static {
        VALUES.put("wall", "stone,dirt");
        VALUES.put("r", "3");
        VALUES.put("rim", "5");
        VALUES.put("two", "stone mask=air");
        VALUES.put("spaced", "if(solid(), stone, sand)");
        VALUES.put("open", "stone(");
        VALUES.put("money", "$r");
    }

    private static final ValueTemplate.Scope SCOPE = new ValueTemplate.Scope() {
        @Override
        public String value(String name) {
            return VALUES.get(name);
        }

        @Override
        public List<String> items(String name) {
            return name.equals("wall") ? Arrays.asList("stone", "5", "dirt") : null;
        }

        @Override
        public Collection<String> names() {
            return VALUES.keySet();
        }
    };

    private static String fill(String line) {
        List<String> lines = lines(line);
        assertEquals(1, lines.size(), line);
        return lines.get(0);
    }

    private static List<String> lines(String line) {
        return CommandVariables.lines(line, CATEGORIES::contains, SCOPE, ExpressionParser.VALUES, CommandVariablesTest::place);
    }

    /** A small command: {@code bp generate sphere <pattern> <radius> [at= scale= mask=]}, {@code bp near raise <n 1..8>}. */
    private static CommandOptions.Kind place(String line, int from) {
        String word = line.substring(from);
        String before = line.substring(0, from);
        if (word.startsWith("at=")) return CommandOptions.Kind.WHOLE;
        if (word.startsWith("scale=")) return CommandOptions.Kind.NUMBER;
        if (before.matches("bp generate sphere \\S+ ") && word.matches("-?\\d+(\\.\\d+)?")) return CommandOptions.Kind.NUMBER;
        if (before.equals("bp near raise ") && word.matches("[1-8](\\.\\d+)?")) return CommandOptions.Kind.WHOLE;
        return CommandOptions.Kind.VALUE;
    }

    @Test
    void aNumberPlaceCalculates() {
        String[][] same = {
            {"bp generate sphere $wall $r*2+1", "bp generate sphere stone,dirt 7"},
            {"bp generate sphere stone ($r+1)/8", "bp generate sphere stone 0.5"},
            {"bp generate sphere stone 2*3", "bp generate sphere stone 6"},
            {"bp generate sphere stone 3 at=100+$r,$calc($r*2)+1,-$r scale=$r/2", "bp generate sphere stone 3 at=103,7,-3 scale=1.5"},
            {"bp generate sphere stone 3 at=~$r*2,64,max(1,$rim)", "bp generate sphere stone 3 at=~6,64,5"},
            {"bp near raise 100-95", "bp near raise 5"}, {"bp near raise 10*10", "bp near raise 100"}};
        for (String[] c : same) assertEquals(c[1], fill(c[0]), c[0]);
        assertEquals("bp edit set sign(oak_sign,'3-5')", fill("bp edit set sign(oak_sign,'$r-$rim')"), "a text stays a text");
        assertEquals("bp near sign 3-5", fill("bp near sign $r-$rim"));
        assertEquals("bp generate sphere stone 3 scale=pick(0.5,3) seed=7", fill("bp generate sphere stone 3 scale=pick(0.5,$r) seed=7"),
            "the command draws a pick itself");
        assertEquals("bp generate sphere stone 3 mask=3-5", fill("bp generate sphere stone 3 mask=$r-$rim"));
        assertEquals(Arrays.asList("bp generate sphere stone 2 at=110,64,0", "bp generate sphere stone 4 at=120,64,0"),
            lines("bp generate sphere stone $i*2 at=100+$i*10,64,0 for=(i=1..$r-1)"), "a range is a number place too");
    }

    @Test
    void aNumberPlaceSaysWhatIsWrong() {
        String[][] bad = {{"bp near raise $r/2", "msg.parse.template.whole_place", "1.5"},
            {"bp generate sphere stone 3 at=$r/2,64,0", "msg.parse.template.whole_place", "1.5,64,0"},
            {"bp generate sphere stone $r/0", "msg.parse.template.number_place", "$r/0"},
            {"bp generate sphere stone $wall*2", "msg.parse.template.number_place", "stone,dirt"},
            {"bp generate sphere stone $rin*2", "msg.parse.template.unknown_name_near", "rin"}};
        for (String[] c : bad) {
            InputException e = assertThrows(InputException.class, () -> fill(c[0]), c[0]);
            assertEquals(c[1], e.getKey(), c[0]);
            assertTrue(e.getMessage().contains(c[2]), e.getMessage());
        }
    }

    @Test
    void aRepeatedLineIsOneLineForEachNumber() {
        assertEquals(Arrays.asList("bp generate sphere stone 3 at=10,64,0", "bp generate sphere stone 3 at=20,64,0"),
            lines("bp generate sphere stone 3 at=$calc($i*10),64,0 for=(i=1..2)"));
        assertEquals(Arrays.asList("bp edit set stone,dirt at=1,1,0", "bp edit set stone,dirt at=1,2,0", "bp edit set stone,dirt at=2,2,0"),
            lines("bp edit set $wall at=$r,$f,0 for=(f=1..3, r=1..$f, where=$f < 3)"), "a range uses the names before it");
        assertEquals(Arrays.asList("/bp edit smooth 3 mask=air", "/bp edit smooth 3 mask=air"),
            lines("/bp edit smooth 3 for=(i=1..2) mask=air"), "wherever it stands, used or not");
        assertEquals(Arrays.asList("bp edit set sign(oak_sign,'1-$(i)',i=1..2) at=1,0,0"),
            lines("bp edit set sign(oak_sign,'$f-$i',i=1..2) at=$f,0,0 for=(f=1..1)"), "a sign's own range stays its own");
        assertEquals(Arrays.asList("execute as @p run bp edit set stone at=1,0,0", "execute as @p run bp edit set stone at=2,0,0"),
            lines("execute as @p run bp edit set stone at=$i,0,0 for=(i=1..2)"));
        for (String kept : new String[]{"bp custom alias a b $i for=(i=1..2)", "bp my_alias $i for=(i=1..2)", "say for=(i=1..2)"}) {
            assertEquals(Collections.singletonList(kept), lines(kept));
        }
    }

    @Test
    void aWrongRepeatIsRefused() {
        String[][] bad = {
            {"for=i=1..5", "msg.parse.template.write_as", "for=(i=1..5)"}, {"for=1..5", "msg.parse.template.write_as", "for=(i=1..5)"},
            {"for=()", "msg.parse.template.write_as", "for=(i=1..5)"}, {"for=(1..5)", "msg.parse.template.bad_declaration", "1..5"},
            {"for=(where=1)", "msg.parse.template.bad_declaration", "where=1"}, {"for=(i=1..2,i=1..2)", "msg.parse.template.taken_name", "i"},
            {"for=(i=1..2) for=(k=1..2)", "msg.option.twice", "for"}, {"for=(i=5..1)", "msg.parse.template.reversed_range", "1..5"},
            {"for=(i=1..5000)", "msg.parse.template.range_too_long", "5000"}, {"for=(i=1..2,where=$i>9)", "msg.parse.template.nothing_left", "$i>9"}};
        for (String[] c : bad) {
            InputException e = assertThrows(InputException.class, () -> lines("bp edit set stone " + c[0]), c[0]);
            assertEquals(c[1], e.getKey(), c[0]);
            assertTrue(e.getMessage().contains(c[2]), e.getMessage());
        }
    }

    @Test
    void aRepeatAtTheEndOfATypedLineIsFound() {
        String line = "bp generate sphere stone 3";
        for (String end : new String[]{" for=", " for=(", " for=(i=1..", " for=(i=1..5, k=1..2)"}) {
            assertEquals(line.length(), CommandVariables.repeatStart(line + end, CATEGORIES::contains), end);
        }
        for (String other : new String[]{line, line + " for=(i=1..2) mask=air", "bp custom alias a b for=(i=1..2)", "say for=("}) {
            assertEquals(-1, CommandVariables.repeatStart(other, CATEGORIES::contains), other);
        }
    }

    @Test
    void everyWordIsFilled() {
        assertEquals("bp generate sphere stone,dirt 3", fill("bp generate sphere $wall $r"));
        assertEquals("bp generate sphere stone 7", fill("bp generate sphere stone $calc($r * 2 + 1)"));
        assertEquals("bp tool brush sphere stone,dirt 3", fill("bp tool brush sphere $wall $r"));
        assertEquals("bp mask set !stone,dirt", fill("bp mask set !$wall"));
        assertEquals("/bp near raise 3 mask=x", fill("/bp near raise $r mask=x"));
        assertEquals("execute as @p run bp edit set stone,dirt", fill("execute as @p run bp edit set $wall"));
    }

    @Test
    void quotedDataIsPartOfItsWord() {
        assertEquals("bp edit set nbt(chest,'{a:$(i), b:\"x) y\"}',i=1..3) mask=air",
            fill("bp edit set nbt(chest,'{a:$i, b:\"x) y\"}',i=1..$r) mask=air"));
    }

    @Test
    void aNegativeNumberIsOneNumberInAFormula() {
        assertEquals("bp edit generate stone x**2<(-3)**2", fill("bp edit generate stone x**2<$calc(-$r)**2"));
        assertEquals("bp mask set expr(y<(-3) ** 2)", fill("bp mask set expr(y<$calc(-$r) ** 2)"));
        assertEquals("bp edit generate stone (-6)^2", fill("bp edit generate stone $calc(-$r*2)^2"));
        // everywhere else it is written as it is
        assertEquals("bp edit generate stone x>-3-3", fill("bp edit generate stone x>$calc(-$r)-$r"));
        assertEquals("bp near raise -3 ^ ^ ^5", fill("bp near raise $calc(-$r) ^ ^ ^5"));
    }

    @Test
    void valuesAreNotReadAgain() {
        assertEquals("bp near sign $r", fill("bp near sign $money"));
        assertEquals("bp near sign $5", fill("bp near sign $$5"));
        assertEquals("bp edit replace regex('oak$') stone,dirt", fill("bp edit replace regex('oak$') $wall"));
    }

    @Test
    void aValueStaysOneWord() {
        assertEquals("bp edit set if(solid(), stone, sand)", fill("bp edit set $spaced"));
        for (String line : new String[]{"bp edit set $two", "bp edit set $open mask=air"}) {
            assertEquals("msg.parse.template.several_words", assertThrows(InputException.class, () -> fill(line), line).getKey());
        }
        assertEquals("bp near sign \"a stone mask=air b\"", fill("bp near sign \"a $two b\""), "a quoted text is one word");
    }

    @Test
    void storedTextsAreKept() {
        for (String kept : new String[]{"bp custom alias add w \"edit set $wall\"", "bp custom arguments add x $gone",
                "bp ai build it for $5", "bp tool bind command edit set $wall", "bp myalias $wall", "say $wall", "bpx $wall"}) {
            assertEquals(kept, fill(kept));
        }
        assertEquals("bp tool brush command 3 edit set $wall", fill("bp tool brush command $r edit set $wall"));
        assertEquals("bp tool brush scattercommand 3 5 2 say $wall", fill("bp tool brush scattercommand $r $rim 2 say $wall"));
    }

    @Test
    void anUnknownNameIsRefused() {
        InputException e = assertThrows(InputException.class, () -> fill("bp generate sphere stone $rin"));
        assertEquals("msg.parse.template.unknown_name_near", e.getKey());
    }

    /** A reading that takes "bp", a category, then only numbers up to {@code max}; its result is where it stopped. */
    private static int numbers(String line, int max) {
        int at = 0;
        for (String word : line.split(" ")) {
            boolean ok = at < 8 || (word.matches("\\d+") && Integer.parseInt(word) <= max && Integer.parseInt(word) >= 2);
            if (!ok) return at;
            at = Math.min(line.length(), at + word.length() + 1);
        }
        return line.length();
    }

    @Test
    void whileTypedAPlaceIsReadAsANumberOfItsLength() {
        String[] read = new String[1];
        String line = "bp edit $r $calc($r*2) 5";
        int reached = CommandVariables.read(line, CATEGORIES::contains, l -> {
            read[0] = l;
            return numbers(l, 8);
        }, n -> n);
        assertEquals(line.length(), reached);
        assertEquals("bp edit 02 00000000002 5", read[0]);
        assertEquals(8, CommandVariables.<Integer>read("bp edit x $r", CATEGORIES::contains, l -> numbers(l, 8), n -> n), "a wrong word stays wrong");
        assertEquals(0, CommandVariables.takesPlace("$r"), "only while a line is typed");
    }

    private static java.util.List<String> choices(String typed, boolean number) {
        CommandVariables.Typed place = CommandVariables.typed(typed, CATEGORIES::contains);
        return place == null ? Collections.<String>emptyList() : place.choices(SCOPE, number);
    }

    @Test
    void namesAreCompleted() {
        assertEquals(Arrays.asList("$r", "$rim"), choices("bp edit set $r", false));
        assertEquals(Arrays.asList("$(r)", "$(rim)"), choices("bp edit set $(r", false));
        assertEquals(Arrays.asList("$r", "$rim", "$calc("), choices("/bp generate sphere stone $", true), "numbers only");
        assertEquals(Arrays.asList("$r", "$rim"), choices("bp edit set $calc($", false), "inside a calculation too");
        assertEquals(12, CommandVariables.typed("bp edit set $r", CATEGORIES::contains).start);
        assertEquals(Arrays.asList("$wall[0]", "$wall[1]", "$wall[2]"), choices("bp edit set $wall[", false), "the items of a list");
        assertEquals(Arrays.asList("$wall[1]"), choices("bp edit set $wall[1", false));
        assertEquals(Arrays.asList("$wall[1]"), choices("/bp generate sphere stone $wall[", true), "numbers only");
        for (String none : new String[]{"bp edit set $$", "bp edit set oak[", "bp edit set $wall[f", "bp edit set r", "bp custom arguments add x $w", "bp myalias $w", "say $w"}) {
            assertNull(CommandVariables.typed(none, CATEGORIES::contains), none);
        }
    }
}
