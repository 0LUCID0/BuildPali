package dev.buildpali.core.platform.fabric.v1_21_1.service.macro;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import java.util.HashSet;

/** $variables in a command: inside a word, $$, unknown names reported, [n] and ?, and saved across a restart. */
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
    void unknownNamesAreReported() {
        args.setArg(P, "ta", "stone");
        var r = args.resolve(P, "set $nosuchvar_xyz,$ta");
        assertEquals("set $nosuchvar_xyz,stone", r.command());
        assertEquals(List.of("$nosuchvar_xyz"), r.unknown());
    }

    @Test
    void nthAndRandom() {
        args.setArg(P, "tl", "50%grass_block,30%dirt,20%stone");
        assertEquals("set dirt", args.resolveArgs(P, "set $tl[2]"));
        // past the end: left and reported
        var r = args.resolve(P, "set $tl[9]");
        assertEquals("set $tl[9]", r.command());
        assertEquals(List.of("$tl[9]"), r.unknown());
        // one item at random, its weight dropped
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 300; i++) seen.add(args.resolveArgs(P, "$tl?"));
        assertEquals(Set.of("grass_block", "dirt", "stone"), seen);
    }

    @Test
    void weightsDecideTheRandomPick() {
        int grass = 0;
        for (int i = 0; i < 4000; i++) if (ArgsService.pick("90%grass_block,10%dirt", "?", null).equals("grass_block")) grass++;
        assertTrue(grass > 3400 && grass < 3800, "about 90% grass: " + grass);
    }

    @Test
    void builtInWeightedArgsUseNativeWeightSyntax() {
        String terrain = args.listGlobalArgs().get("terrain");
        assertTrue(terrain.contains("weight("), terrain);
        assertEquals("dirt", args.resolveArgs(P, "$terrain[2]"));
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 400; i++) seen.add(args.resolveArgs(P, "$terrain?"));
        assertTrue(seen.contains("grass_block") && seen.contains("dirt"));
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
