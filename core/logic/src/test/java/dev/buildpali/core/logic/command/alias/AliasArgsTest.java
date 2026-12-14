package dev.buildpali.core.logic.command.alias;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The one place alias arguments are filled: what each way of calling an alias now gets. */
class AliasArgsTest {

    @Test
    void maskArgumentsPreserveRegexQuotesAndTranslateFaweIds() {
        assertEquals("bp mask set regex('minecraft:(oak|birch)_stairs')",
                run("bp mask set {mask:wemask}", "regex('minecraft:(oak|birch)_stairs')").command);
        assertEquals("bp edit replace regex('(minecraft:)?(oak|birch)_stairs') stone",
                run("bp edit replace {mask:wemask} {to:wepattern}", "(oak|birch)_stairs stone").command);
    }

    @Test
    void faweNearIsConvertedOnlyInExpressionArguments() {
        assertEquals("bp system calculate approx(1 + 2,3)&&approx(1,2)",
                run("bp system calculate {args:weexpr=}", "1 + 2 ~= 3 && 1~=2").command);
        assertEquals("bp edit deform \"x+=approx(x + 1,y)\" raw=true",
                run("bp edit deform {formula:weexpr=} {args:rest=}", "\"x+=x + 1 ~= y\" raw=true").command);
        assertEquals("bp edit generate stone approx(x,y) box=0,0,0..2,2,2",
                run("bp edit generate {material:wepattern} {formula:weexpr} {args:rest=}",
                        "stone x ~= y box=0,0,0..2,2,2").command);
        assertEquals("bp mask set =max(approx(approx(x,y),z),0)",
                run("bp mask set {m:wemask}", "=max(x~=y~=z,0)").command);
        assertEquals("bp system calculate approx(x**2,y)",
                run("bp system calculate {args:weexpr=}", "x^2~=y").command);
        assertEquals("bp mask set =approx(is('stone[axis~=y]'),1)",
                run("bp mask set {m:wemask}", "\"=is('stone[axis~=y]')~=1\"").command);
    }

    static AliasArgs.Result run(String template, String typed) {
        return AliasArgs.apply("/a", template, typed, AliasArgs.PLAIN);
    }

    static String arg(AliasArgs.Result r, String name) {
        List<String> a = r.errorArgs;
        for (int i = 0; i + 1 < a.size(); i += 2) if (a.get(i).equals(name)) return a.get(i + 1);
        return null;
    }

    @Test
    void noPlaceholdersAddsTheWords() {
        assertEquals("bp selection pos1 10 64 -3", run("bp selection pos1", "10 64 -3").command);
        assertEquals("bp selection pos1", run("bp selection pos1", "").command);
        // a quoted word goes on as one word
        assertEquals("say \"hello there\"", run("say", "\"hello there\"").command);
    }

    @Test
    void blockEntitySnbtStaysAsTyped() {
        String nbt = "command_block{Command:\"say Hi There\",CustomName:'{\"text\":\"A B\"}'}";
        assertEquals(Arrays.asList(nbt, "stone"), AliasArgs.split(nbt + " stone"));
        // through a typed pattern place and through the rest of the words alike
        assertEquals("bp edit set " + nbt, run("bp edit set {pattern:wepattern} {args:rest=}", nbt).command);
        assertEquals("bp edit set " + nbt, run("bp edit set", nbt).command);
    }

    @Test
    void missingRequiredIsAnErrorWithTheUsage() {
        AliasArgs.Result r = run("bp generate sphere {block:pattern} {radius:int}", "stone");
        assertFalse(r.ok());
        assertEquals("alias.arg_missing", r.errorKey);
        assertEquals("<radius:int>", arg(r, "name"));
        assertEquals("/a <block:pattern> <radius:int>", arg(r, "usage"));
    }

    @Test
    void moreWordsThanPlacesIsAnError() {
        AliasArgs.Result r = run("bp generate sphere {block} {radius=5}", "stone 7 extra words");
        assertEquals("alias.arg_extra", r.errorKey);
        assertEquals("extra words", arg(r, "extra"));
    }

    @Test
    void defaultsAndTypes() {
        assertEquals("bp generate sphere stone 5", run("bp generate sphere {block} {radius:int=5}", "stone").command);
        AliasArgs.Result r = run("bp generate sphere {block} {radius:int=5}", "stone big");
        assertEquals("alias.arg_type", r.errorKey);
        assertEquals("radius", arg(r, "name"));
        assertEquals("big", arg(r, "value"));
        assertEquals("alias.arg_type", run("x {f:double}", "1.5.2").errorKey);
        assertEquals("x 1.5", run("x {f:double}", "1.5").command);
        assertEquals("alias.arg_type", run("x {b:bool}", "maybe").errorKey);
        assertEquals("alias.arg_type", run("x {w:word}", "\"two words\"").errorKey);
        // a variable is left to the command (alias first, then $)
        assertEquals("x $size", run("x {r:int}", "$size").command);
    }

    @Test
    void byNameSkipsAnEarlierDefault() {
        // {a=1} {b}: b alone, by name
        assertEquals("x 1 7", run("x {a=1} {b}", "b=7").command);
        assertEquals("x 3 7", run("x {a=1} {b}", "b=7 3").command);
        // a block state is a value, not a name (no such argument)
        assertEquals("set stone[facing=north]", run("set {block}", "stone[facing=north]").command);
        assertEquals("alias.arg_twice", run("x {a} {b}", "a=1 a=2").errorKey);
    }

    @Test
    void sameNameTwiceGetsOneValue() {
        assertEquals("x 4 then 4", run("x {n} then {n}", "4").command);
    }

    @Test
    void positionalAndNamedTogether() {
        // {0} takes the first word, the named the next
        assertEquals("tp 5 to home", run("tp {0} to {where}", "5 home").command);
        assertEquals("/a <1> <where>", AliasArgs.usage("/a", "tp {0} to {where}"));
    }

    @Test
    void quotedWordsAreOne() {
        assertEquals(Arrays.asList("a b", "c", "d\"e"), AliasArgs.split("\"a b\" c 'd\"e'"));
        assertEquals("say a b", run("say {msg}", "\"a b\"").command);
        assertEquals("say say \"q\"", run("say {m}", "'say \"q\"'").command);
    }

    @Test
    void contextValues() {
        AliasArgs.Context ctx = new AliasArgs.Context() {
            @Override public String value(String name) {
                if (name.equals("hand")) return "minecraft:glass";
                if (name.equals("pos1")) return null;   // no selection
                return AliasArgs.UNKNOWN;
            }
            @Override public String check(AliasArgs.Param p, String v) { return AliasArgs.basicCheck(p, v); }
        };
        assertEquals("bp generate sphere minecraft:glass 5", AliasArgs.apply("/here", "bp generate sphere {@hand} {r=5}", "", ctx).command);
        assertEquals("alias.context_missing", AliasArgs.apply("/a", "x {@pos1}", "", ctx).errorKey);
        assertEquals("alias.context_unknown", AliasArgs.apply("/a", "x {@nope}", "", ctx).errorKey);
        // context placeholders are not typed: no usage slot, words beyond are extra
        assertEquals("/here [r=5]", AliasArgs.usage("/here", "bp generate sphere {@hand} {r=5}"));
        assertEquals("alias.arg_extra", AliasArgs.apply("/a", "x {@hand}", "more", ctx).errorKey);
    }

    @Test
    void nonPlaceholderBracesStay() {
        assertEquals("give @s stone{x:1} 3", run("give @s stone{x:1} {n}", "3").command);
        assertEquals("setblock ~ ~ ~ chest{Lock:key} 3", run("setblock ~ ~ ~ chest{Lock:key} {n}", "3").command);
        assertEquals("setblock ~ ~ ~ oak_sign[facing=north]{Open:true} 3",
            run("setblock ~ ~ ~ oak_sign[facing=north]{Open:true} {n}", "3").command);
        assertEquals("summon zombie ~ ~ ~ {Silent:true} 3", run("summon zombie ~ ~ ~ {Silent:true} {n}", "3").command);
        assertEquals("generate size=5", run("generate size={s:int=5}", "").command);
        assertEquals("generate size=12", run("generate size={s:int=5}", "12").command);
        assertEquals("bp mask set solid()", run("bp mask set {m:wemask}", "#solid").command);
        List<AliasArgs.Param> unknownType = AliasArgs.params("bp edit set {b:myBlocks}");
        assertEquals(1, unknownType.size());
        assertEquals("myblocks", unknownType.get(0).rawType);
    }

    @Test
    void worldEditMaskTakesTheRestAndIsGivenOnInOurSyntax() {
        assertEquals("bp mask set stone&!air", run("bp mask set {m:wemask=none}", "stone !air").command);
        assertEquals("bp mask set (stone|dirt)&!air", run("bp mask set {m:wemask=none}", "stone,dirt !air").command);
        assertEquals("bp mask set none", run("bp mask set {m:wemask=none}", "").command);
        assertEquals("bp edit replace stone|dirt glass", run("bp edit replace {from:wemask} {to}", "stone,dirt glass").command,
            "followed by another place, the mask leaves it its word");
        assertEquals("bp edit replace stone&!air glass", run("bp edit replace {from:wemask} {to}", "stone !air glass").command);
        assertEquals("bp near replace above(stone) glass 5", run("bp near replace {from:wemask} {to} {r}", ">stone glass 5").command);
        assertEquals("bp selection count #wool", run("bp selection count {m:wemask}", "##wool").command);
    }

    @Test
    void replaceAcceptsOneOrTwoArgumentsAndGmaskConvertsOrClears() {
        String replace = "bp edit replace {from:wemask=!air} {to}";
        assertEquals("bp edit replace !air glass", run(replace, "glass").command);
        assertEquals("bp edit replace stone glass", run(replace, "stone glass").command);
        assertEquals("bp edit replace (stone|dirt)&!air glass", run(replace, "stone,dirt !air glass").command);
        AliasArgs.Result missing = run(replace, "");
        assertFalse(missing.ok());
        assertEquals("alias.arg_missing", missing.errorKey);
        assertEquals("<to>", arg(missing, "name"));

        String gmask = "bp mask set {mask:wemask=none}";
        assertEquals("bp mask set none", run(gmask, "").command);
        assertEquals("bp mask set above(stone)", run(gmask, ">stone").command);
        assertEquals("bp mask set (stone|dirt)&!air", run(gmask, "stone,dirt !air").command);
    }

    @Test
    void worldEditPatternAndRestConvertOnCompatAliases() {
        String set = "bp edit set {pattern:wepattern} {args:rest=}";
        assertEquals("bp edit set weight(50,stone),weight(50,dirt)", run(set, "50%stone,50%dirt").command);
        assertEquals("bp edit set weight(50,stone) mask=air", run(set, "50%stone mask=air").command);

        String sphere = "bp generate sphere {pattern:wepattern} {args:rest=}";
        assertEquals("bp generate sphere weight(50,stone) 5 -h", run(sphere, "50%stone 5 -h").command);

        String replace = "bp edit replace {from:wemask=!air} {to:wepattern}";
        assertEquals("bp edit replace !air weight(50,dirt)", run(replace, "50%dirt").command);
        assertEquals("bp edit replace !air weight(50,dirt)", run(replace, "!air 50%dirt").command);

        String replacenear = "bp near replace {from:wemask} {to:wepattern} {radius}";
        assertEquals("bp near replace air noise(simplex,stone,dirt,size=10) 10",
            run(replacenear, "air #simplex[10][stone,dirt] 10").command);
    }
}
