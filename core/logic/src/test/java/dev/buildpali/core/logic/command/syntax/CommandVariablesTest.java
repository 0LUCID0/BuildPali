package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.expression.ExpressionParser;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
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
        public Collection<String> names() {
            return VALUES.keySet();
        }
    };

    private static String fill(String line) {
        return CommandVariables.fill(line, CATEGORIES::contains, SCOPE, ExpressionParser.VALUES);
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
        for (String none : new String[]{"bp edit set $$", "bp edit set r", "bp custom arguments add x $w", "bp myalias $w", "say $w"}) {
            assertNull(CommandVariables.typed(none, CATEGORIES::contains), none);
        }
    }
}
