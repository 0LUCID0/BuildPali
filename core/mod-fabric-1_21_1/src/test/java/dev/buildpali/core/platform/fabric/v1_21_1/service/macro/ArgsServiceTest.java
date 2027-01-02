package dev.buildpali.core.platform.fabric.v1_21_1.service.macro;

import dev.buildpali.api.msg.InputException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** $variables in a command: inside a word, $$, list items, $calc, unknown names refused, and saved across a restart. */
class ArgsServiceTest {

    static final String P = "uuid-args-test";
    final ArgsService args = ArgsService.getInstance();

    @Test
    void insideAWord() {
        args.setArg(P, "ta", "stone");
        args.setArg(P, "tb", "dirt");
        assertEquals("set 50%stone,dirt", args.resolveArgs(P, "set 50%$ta,$tb"));
        assertEquals("set stone,dirt", args.resolveArgs(P, "set $ta,$tb"));
        assertEquals("set stone", args.resolveArgs(P, "set $ta"));
    }

    @Test
    void dollarDollarIsADollar() {
        args.setArg(P, "ta", "stone");
        assertEquals("say $ta costs $5", args.resolveArgs(P, "say $$ta costs $$5"));
    }

    @Test
    void unknownNamesAreRefused() {
        args.setArg(P, "myroof", "stone");
        InputException capital = assertThrows(InputException.class, () -> args.resolveArgs(P, "set $myRoof"));
        assertEquals("myroof", capital.getArgs()[3], "the small name is shown, not taken silently");
        InputException near = assertThrows(InputException.class, () -> args.resolveArgs(P, "set $myrof"));
        assertEquals("msg.parse.template.unknown_name_near", near.getKey());
        assertTrue(near.getMessage().contains("$myroof"), near.getMessage());
        InputException none = assertThrows(InputException.class, () -> args.resolveArgs(P, "set $qqqqqqqqqqqqqqq"));
        assertEquals("msg.parse.template.unknown_name", none.getKey());
    }

    @Test
    void aPartIsOneItemWithoutItsWeight() {
        args.setArg(P, "tl", "weight(5,grass_block),dirt,weight(2,if(solid(),stone,sand))");
        assertEquals("set grass_block", args.resolveArgs(P, "set $tl[0]"));
        assertEquals("set dirt", args.resolveArgs(P, "set $tl[1]"));
        assertEquals("set if(solid(),stone,sand)", args.resolveArgs(P, "set $tl[2]"));
        for (String gone : List.of("$tl[3]", "$tl[30]")) {
            assertEquals("msg.parse.template.no_item",
                assertThrows(InputException.class, () -> args.resolveArgs(P, gone), gone).getKey());
        }
        assertEquals("dirt", args.resolveArgs(P, "$terrain[1]"), "a built-in list");
        assertEquals("3", args.resolveArgs(P, "$tl.length"));
        args.setArg(P, "one", "stone");
        assertEquals("1 stone", args.resolveArgs(P, "$one.length $one[0]"));
    }

    @Test
    void oneItemAtRandomIsThePatternPick() {
        args.setArg(P, "tl", "stone,dirt");
        assertEquals("set pick(stone,dirt)", args.resolveArgs(P, "set pick($tl)"));
        assertEquals("msg.parse.template.optional_not_here",
            assertThrows(InputException.class, () -> args.resolveArgs(P, "set $tl?")).getKey());
    }

    @Test
    void calcReadsVariablesWithTheirDollar() {
        args.setArg(P, "myr", "7");
        assertEquals("sphere stone 15", args.resolveArgs(P, "sphere stone $calc($myr * 2 + 1)"));
        InputException bare = assertThrows(InputException.class, () -> args.resolveArgs(P, "sphere stone $calc(myr * 2 + 1)"));
        assertEquals("$calc($myr * 2 + 1)", bare.getArgs()[1]);
    }

    @Test
    void savedAndLoaded(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("args.json");
        args.load(f);
        args.setArg(P, "keepme", "oak_planks");
        args.setGlobalArg("serverwide", "glass");
        args.removeGlobalArg("hollow");   // a built-in, removed
        String json = Files.readString(f);
        assertTrue(json.contains("keepme") && json.contains("serverwide") && json.contains("hollow"), json);
        assertFalse(json.contains("rainbow"), "built-in globals unchanged are not saved: " + json);

        // as after a restart: memory back to the start (each change saves, so the file is put back after), then loaded
        args.removeArg(P, "keepme");
        args.removeGlobalArg("serverwide");
        args.setGlobalArg("hollow", "-h");
        Files.writeString(f, json);
        args.load(f);
        assertEquals("oak_planks", args.getArg(P, "keepme"));
        assertEquals("glass", args.getArg(P, "serverwide"));
        assertNull(args.listGlobalArgs().get("hollow"));
        args.setGlobalArg("hollow", "-h");
    }
}
