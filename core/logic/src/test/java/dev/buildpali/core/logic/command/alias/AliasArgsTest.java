package dev.buildpali.core.logic.command.alias;

import dev.buildpali.api.msg.InputException;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The one place alias arguments are filled: what each way of calling an alias now gets. */
class AliasArgsTest {

    @Test
    void invalidNumberIsReportedInsteadOfIssuingAnEdit() {
        AliasArgs.Result refused = run("'bp edit set $pattern' pattern=wepattern", "0:99");
        assertNull(refused.command);
        assertEquals("msg.parse.invalid_number_id", refused.errorKey);
        assertEquals(Arrays.asList("number", "0:99"), refused.errorArgs);
    }

    @Test
    void maskArgumentsPreserveRegexQuotesAndTranslateFaweIds() {
        assertEquals("bp mask set regex('minecraft:(oak|birch)_stairs')",
                run("'bp mask set $mask' mask=wemask", "regex('minecraft:(oak|birch)_stairs')").command);
        assertEquals("bp edit replace regex('(minecraft:)?(oak|birch)_stairs') stone",
                run("'bp edit replace $mask $to' mask=wemask to=wepattern", "(oak|birch)_stairs stone").command);
    }

    @Test
    void faweNearIsConvertedOnlyInExpressionArguments() {
        assertEquals("bp system calculate approx(1 + 2,3)&&approx(1,2)",
                run("'bp system calculate $args' args=weexpr(default='')", "1 + 2 ~= 3 && 1~=2").command);
        assertEquals("bp edit deform \"x+=approx(x + 1,y)\" raw=true",
                run("'bp edit deform $formula $...' formula=weexpr(default='')", "\"x+=x + 1 ~= y\" raw=true").command);
        assertEquals("bp edit generate stone approx(x,y) box=0,0,0..2,2,2",
                run("'bp edit generate $material $formula $...' material=wepattern formula=weexpr",
                        "stone x ~= y box=0,0,0..2,2,2").command);
        assertEquals("bp mask set expr(max(approx(approx(x,y),z),0))",
                run("'bp mask set $m' m=wemask", "=max(x~=y~=z,0)").command);
        assertEquals("bp system calculate approx(x**2,y)",
                run("'bp system calculate $args' args=weexpr(default='')", "x^2~=y").command);
        assertEquals("bp mask set expr(approx(is('stone[axis~=y]'),1))",
                run("'bp mask set $m' m=wemask", "\"=is('stone[axis~=y]')~=1\"").command);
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
    void noPlacesAddsTheWords() {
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
        assertEquals("bp edit set " + nbt, run("'bp edit set $pattern $...' pattern=wepattern", nbt).command);
        assertEquals("bp edit set " + nbt, run("bp edit set", nbt).command);
    }

    @Test
    void missingRequiredIsAnErrorWithTheUsage() {
        AliasArgs.Result r = run("'bp generate sphere $block $radius' block=pattern radius=integer", "stone");
        assertFalse(r.ok());
        assertEquals("alias.arg_missing", r.errorKey);
        assertEquals("<radius:integer>", arg(r, "name"));
        assertEquals("/a <block:pattern> <radius:integer>", arg(r, "usage"));
    }

    @Test
    void moreWordsThanPlacesIsAnError() {
        AliasArgs.Result r = run("'bp generate sphere $block $radius' radius=word(default=5)", "stone 7 extra words");
        assertEquals("alias.arg_extra", r.errorKey);
        assertEquals("extra words", arg(r, "extra"));
    }

    @Test
    void defaultsAndTypes() {
        assertEquals("bp generate sphere stone 5", run("'bp generate sphere $block $radius' radius=integer(default=5)", "stone").command);
        AliasArgs.Result r = run("'bp generate sphere $block $radius' radius=integer(default=5)", "stone big");
        assertEquals("alias.arg_type", r.errorKey);
        assertEquals("radius", arg(r, "name"));
        assertEquals("big", arg(r, "value"));
        assertEquals("alias.arg_type", run("'x $f' f=number", "1.5.2").errorKey);
        assertEquals("x 1.5", run("'x $f' f=number", "1.5").command);
        assertEquals("alias.arg_type", run("'x $b' b=boolean", "maybe").errorKey);
        assertEquals("alias.arg_type", run("'x $w' w=word", "\"two words\"").errorKey);
        // a variable is left to the command (alias first, then $)
        assertEquals("x $size", run("'x $r' r=integer", "$size").command);
        assertEquals("x 7", run("'x $r' r=integer", "2*3+1").command, "a number place calculates");
        assertFalse(run("'x $r' r=integer", "3/2").ok());
    }

    @Test
    void byNameSkipsAnEarlierDefault() {
        // {a=1} {b}: b alone, by name
        assertEquals("x 1 7", run("'x $a $b' a=word(default=1)", "b=7").command);
        assertEquals("x 3 7", run("'x $a $b' a=word(default=1)", "b=7 3").command);
        // a block state is a value, not a name (no such argument)
        assertEquals("set stone[facing=north]", run("set $block", "stone[facing=north]").command);
        assertEquals("alias.arg_twice", run("x $a $b", "a=1 a=2").errorKey);
    }

    @Test
    void sameNameTwiceGetsOneValue() {
        assertEquals("x 4 then 4", run("x $n then $n", "4").command);
    }

    @Test
    void wordsGoInOrderOfAppearanceAndDeclaredOnesAsDeclared() {
        assertEquals("tp 5 to home", run("tp $x to $where", "5 home").command);
        assertEquals("/a <x> <where>", AliasArgs.usage("/a", "tp $x to $where"));
        // one declaration changes nothing; several say the order
        assertEquals("tp 5 to 7", run("'tp $x to $n' n=integer", "5 7").command);
        assertEquals("tp a b 5", run("'tp $from $to $n' n=integer from=word to=word", "5 a b").command);
    }

    @Test
    void whatIsLeftOverGoesOnAsTyped() {
        assertEquals("bp edit set stone mask=air -h", run("bp edit set $b $...", "stone mask=air -h").command);
        assertEquals("x \"a b\" c", run("x $...", "'a b' c").command);
        assertEquals("x c 1", run("x $... $n", "1 c").command, "the named places first, wherever $... stands");
        assertEquals("/a <n> [...]", AliasArgs.usage("/a", "x $... $n"));
    }

    @Test
    void anOptionalPlaceWritesItsNameOrNothing() {
        String tree = "'generate tree $kind $seed?' seed=integer";
        assertEquals("generate tree oak", run(tree, "oak").command);
        assertEquals("generate tree oak seed=7", run(tree, "oak 7").command);
        assertEquals("generate tree oak seed=7", run(tree, "seed=7 oak").command);
        assertEquals("/a <kind> [seed:integer]", AliasArgs.usage("/a", tree));
    }

    @Test
    void aVariableGoesOnToTheLineAndANumberIsCalculatedHere() {
        String flora = "'edit flora $calc($d/100)' d=number(default=5)";
        assertEquals("edit flora 0.05", run(flora, "").command);
        assertEquals("edit flora 0.2", run(flora, "20").command);
        assertEquals("edit flora $calc(($dense)/100)", run(flora, "$dense").command);
        assertEquals("edit set $wall", run("edit set $$wall", "").command, "$$ keeps the player's own variable");
        assertEquals("edit set $wall", run("edit set $b", "$wall").command);
    }

    @Test
    void aNegativeWordIsOneNumberInAFormula() {
        AliasArgs.Result r = AliasArgs.apply("/bowl", "'bp edit generate stone x**2<$r**2' r=integer", "-3", AliasArgs.PLAIN);
        assertEquals("bp edit generate stone x**2<(-3)**2", r.command);
    }

    @Test
    void typesOfTheRegistryAreChecked() {
        String stack = "'edit stack $n $d' n=integer(1..64) d=direction";
        assertEquals("edit stack 3 up", run(stack, "3 up").command);
        assertEquals("alias.arg_type", run(stack, "65 up").errorKey);
        assertEquals("integer(1..64)", arg(run(stack, "65 up"), "type"));
        assertEquals("alias.arg_type", run(stack, "3 sideways").errorKey);
    }

    @Test
    void aWrongDefinitionIsRefusedWhenItIsSaved() {
        refused("alias.braces", "bp edit set {b:pattern}", "fixed", "$b");
        refused("alias.braces", "bp edit set {b}", "fixed", "$b");
        refused("alias.braces", "bp selection pos1 {@pos}", "fixed", "$pos");
        refused("alias.braces", "bp generate {args:rest=}", "fixed", "$...");
        refused("alias.braces", "bp near fill stone {0}", "fixed", "$name");
        refused("alias.bad_type", "'edit set $b' b=int", "name", "b");
        refused("alias.bad_type", "'edit set $b' b=myBlocks", "type", "myBlocks");
        refused("alias.bad_type", "'edit set $b' b=integer(default=stone)", "name", "b");
        refused("alias.not_in_command", "'edit set $b' c=pattern", "name", "c");
        refused("alias.declared_twice", "'edit set $b' b=word b=pattern", "name", "b");
        refused("alias.bad_declaration", "'edit set $b' pattern", "word", "pattern");
        refused("alias.two_rests", "x $... $...", null, null);
        refused("alias.unclosed_quote", "'edit set $b", null, null);
        for (String taken : new String[]{"pos", "calc"}) {
            assertThrows(InputException.class, () -> AliasTemplate.parse("'x $a' " + taken + "=word"), taken);
        }
    }

    private static void refused(String key, String definition, String arg, String value) {
        InputException e = assertThrows(InputException.class, () -> AliasTemplate.parse(definition), definition);
        assertEquals(key, e.getKey(), definition);
        AliasArgs.Result r = run(definition, "");
        assertEquals(key, r.errorKey, "and when it came from a file, at its call");
        if (arg != null) assertEquals(value, arg(r, arg), definition);
    }

    @Test
    void aQuoteInsideTheDefinitionIsWrittenTwice() {
        assertEquals("say \"hi\" 1", AliasTemplate.bodyOf("\"say \"\"hi\"\" $n\" n=integer").replace("$n", "1"));
        assertEquals("bp edit set $b", AliasTemplate.bodyOf("'bp edit set $b' b=pattern"));
        assertEquals("bp edit set $b", AliasTemplate.bodyOf("bp edit set $b"));
    }

    @Test
    void quotedWordsAreOne() {
        assertEquals(Arrays.asList("a b", "c", "d\"e"), AliasArgs.split("\"a b\" c 'd\"e'"));
        assertEquals(Arrays.asList("a\"b c", "d"), AliasArgs.split("\"a\"\"b c\" d"));
        assertEquals("say a b", run("say $msg", "\"a b\"").command);
        assertEquals("say say \"q\"", run("say $m", "'say \"q\"'").command);
    }

    @Test
    void contextValues() {
        AliasArgs.Context ctx = new AliasArgs.Context() {
            @Override public String value(String name) {
                if (name.equals("hand")) return "minecraft:glass";
                if (name.equals("pos1")) return null;   // no selection
                return null;
            }
            @Override public String check(AliasTemplate.Param p, String v) { return AliasArgs.basicCheck(p, v); }
        };
        assertEquals("bp generate sphere minecraft:glass 5", AliasArgs.apply("/here", "'bp generate sphere $hand $r' r=word(default=5)", "", ctx).command);
        assertEquals("alias.context_missing", AliasArgs.apply("/a", "x $pos1", "", ctx).errorKey);
        // situation values are not typed: no usage slot, words beyond are extra
        assertEquals("/here [r:word=5]", AliasArgs.usage("/here", "'bp generate sphere $hand $r' r=word(default=5)"));
        assertEquals("alias.arg_extra", AliasArgs.apply("/a", "x $hand", "more", ctx).errorKey);
    }

    @Test
    void snbtBracesStay() {
        assertEquals("give @s stone{x:1} 3", run("give @s stone{x:1} $n", "3").command);
        assertEquals("setblock ~ ~ ~ chest{Lock:key} 3", run("setblock ~ ~ ~ chest{Lock:key} $n", "3").command);
        assertEquals("setblock ~ ~ ~ oak_sign[facing=north]{Open:true} 3",
            run("setblock ~ ~ ~ oak_sign[facing=north]{Open:true} $n", "3").command);
        assertEquals("summon zombie ~ ~ ~ {Silent:true} 3", run("summon zombie ~ ~ ~ {Silent:true} $n", "3").command);
        assertEquals("generate size=5", run("'generate size=$s' s=integer(default=5)", "").command);
        assertEquals("generate size=12", run("'generate size=$s' s=integer(default=5)", "12").command);
        assertEquals("bp mask set solid()", run("'bp mask set $m' m=wemask", "#solid").command);

    }

    @Test
    void worldEditMaskTakesTheRestAndIsGivenOnInOurSyntax() {
        assertEquals("bp mask set stone&!air", run("'bp mask set $m' m=wemask(default=none)", "stone !air").command);
        assertEquals("bp mask set (stone|dirt)&!air", run("'bp mask set $m' m=wemask(default=none)", "stone,dirt !air").command);
        assertEquals("bp mask set none", run("'bp mask set $m' m=wemask(default=none)", "").command);
        assertEquals("bp edit replace stone|dirt glass", run("'bp edit replace $from $to' from=wemask", "stone,dirt glass").command,
            "followed by another place, the mask leaves it its word");
        assertEquals("bp edit replace stone&!air glass", run("'bp edit replace $from $to' from=wemask", "stone !air glass").command);
        assertEquals("bp near replace above(stone) glass 5", run("'bp near replace $from $to $r' from=wemask", ">stone glass 5").command);
        assertEquals("bp selection count #wool", run("'bp selection count $m' m=wemask", "##wool").command);
    }

    @Test
    void replaceAcceptsOneOrTwoArgumentsAndGmaskConvertsOrClears() {
        String replace = "'bp edit replace $from $to' from=wemask(default=!air)";
        assertEquals("bp edit replace !air glass", run(replace, "glass").command);
        assertEquals("bp edit replace stone glass", run(replace, "stone glass").command);
        assertEquals("bp edit replace (stone|dirt)&!air glass", run(replace, "stone,dirt !air glass").command);
        AliasArgs.Result missing = run(replace, "");
        assertFalse(missing.ok());
        assertEquals("alias.arg_missing", missing.errorKey);
        assertEquals("<to>", arg(missing, "name"));

        String gmask = "'bp mask set $mask' mask=wemask(default=none)";
        assertEquals("bp mask set none", run(gmask, "").command);
        assertEquals("bp mask set above(stone)", run(gmask, ">stone").command);
        assertEquals("bp mask set (stone|dirt)&!air", run(gmask, "stone,dirt !air").command);
    }

    @Test
    void worldEditPatternAndRestConvertOnCompatAliases() {
        String set = "'bp edit set $pattern $...' pattern=wepattern";
        assertEquals("bp edit set weight(50,stone),weight(50,dirt)", run(set, "50%stone,50%dirt").command);
        assertEquals("bp edit set weight(50,stone) mask=air", run(set, "50%stone mask=air").command);

        String sphere = "'bp generate sphere $pattern $...' pattern=wepattern";
        assertEquals("bp generate sphere weight(50,stone) 5 -h", run(sphere, "50%stone 5 -h").command);

        String replace = "'bp edit replace $from $to' from=wemask(default=!air) to=wepattern";
        assertEquals("bp edit replace !air weight(50,dirt)", run(replace, "50%dirt").command);
        assertEquals("bp edit replace !air weight(50,dirt)", run(replace, "!air 50%dirt").command);

        String replacenear = "'bp near replace $from $to $radius' from=wemask to=wepattern";
        assertEquals("bp near replace air noise(simplex,stone,dirt,size=10) 10",
            run(replacenear, "air #simplex[10][stone,dirt] 10").command);
    }

    /** The places the next word may go to, by name. */
    private static String next(String template, String... words) {
        StringBuilder out = new StringBuilder();
        for (AliasTemplate.Param p : AliasArgs.next(AliasTemplate.parse(template), Arrays.asList(words), AliasArgs.PLAIN)) {
            out.append(out.length() == 0 ? "" : " ").append(p.name);
        }
        return out.toString();
    }

    @Test
    void theNextWordsPlacesFollowTheFillingRule() {
        String xyz = "'p $x $y $z' x=integer y=integer z=integer(default=5)";
        assertEquals("x", next(xyz));
        assertEquals("z", next(xyz, "1", "2"));
        assertEquals("y", next(xyz, "z=9", "3"));
        assertEquals("", next(xyz, "1", "2", "3"));
        // one word goes to $b, the first of two to $n
        assertEquals("n b", next("'p $n $b' n=integer(default=5) b=pattern"));
        // //stack up: the count may be skipped
        assertEquals("n ...", next("'edit stack $n $...' n=integer(default=1)"));
        assertEquals("...", next("'edit stack $n $...' n=integer(default=1)", "up"));
        assertEquals("b r", next("'p $b $r' b=list(integer) r=boolean", "1"));
        assertEquals("", next("'p $b $r' b=list(integer) r=boolean", "1", "true"));
    }

    @Test
    void aListTakesTheWordsThatFit() {
        String mix = "'edit set $b radius=$r' b=list(pattern) r=integer(default=3)";
        assertEquals("edit set stone,dirt radius=3", run(mix, "stone dirt").command);
        assertEquals("edit set stone,dirt,glass radius=3", run(mix, "stone,dirt glass").command);
        assertEquals("edit set stone,dirt radius=7", run(mix, "stone dirt 7").command);
        assertEquals("edit set stone,dirt radius=7", run(mix, "stone r=7 dirt").command);
        assertEquals("edit set stone,dirt radius=3", run(mix, "b=stone,dirt").command);
        assertEquals("p 1,2 up", run("'p $n $d' n=list(integer) d=direction", "1 2 up").command);
        assertEquals("p 1,2 up", run("'p $n $...' n=list(integer)", "1 2 up").command);
        assertEquals("p 1,2 3", run("'p $n $m' n=list(integer) m=integer", "1 2 3").command, "a place that needs a word gets it");
        assertEquals("p 1,2 3", run("'p $n $m' n=list(integer) m=integer(default=9)", "1 m=3 2").command);
        AliasArgs.Result wrong = run("'p $n' n=list(integer)", "1 x 2");
        assertEquals("alias.arg_type", wrong.errorKey);
        assertEquals("1,x,2", arg(wrong, "value"));
        assertEquals("alias.arg_missing", run(mix, "").errorKey);
    }

    @Test
    void aDirectionHasAnOppositeAndAnAxis() {
        String pair = "'move $d.opposite $d.axis $d' d=direction";
        assertEquals("move down y up", run(pair, "up").command);
        AliasArgs.Context lookingNorth = new AliasArgs.Context() {
            @Override public String value(String name) { return name.equals("facing") ? "north" : null; }
            @Override public String check(AliasTemplate.Param p, String v) { return AliasArgs.basicCheck(p, v); }
            @Override public dev.buildpali.core.logic.type.Direction resolve(dev.buildpali.core.logic.type.Direction d) { return d.resolve(180, 0); }
        };
        assertEquals("move right x left", AliasArgs.apply("/a", pair, "left", lookingNorth).command);
        assertEquals("move south z me", AliasArgs.apply("/a", pair, "me", lookingNorth).command);
        assertEquals("move south", AliasArgs.apply("/a", "move $facing.opposite", "", lookingNorth).command);
        assertEquals("alias.context_missing", run(pair, "me").errorKey, "nobody looks");
        assertEquals("alias.part_of_variable", run(pair, "$way").errorKey);
        refused("msg.parse.template.no_part", "'move $d.oposite' d=direction", "part", "oposite");
        refused("msg.parse.template.no_part", "'move $d.axis' d=word", "name", "d");
    }

    @Test
    void placesThatTakeTheSameKindOfValueAreNamed() {
        assertEquals("[w, h]", alike("'p $b $w $h' b=pattern w=integer h=integer(1..9)"));
        assertEquals("[r, h]", alike("'p $r $h $b' r=number h=integer b=pattern"));
        assertEquals("[a, b]", alike("p $a $b $..."));
        assertEquals("[]", alike("'p $b $r $d $s' b=pattern r=integer d=direction s=string"));
    }

    private static String alike(String definition) {
        List<String> names = new java.util.ArrayList<>();
        for (AliasTemplate.Param p : AliasTemplate.parse(definition).alike()) names.add(p.name);
        return names.toString();
    }

    @Test
    void whereEachValueCameFromIsTold() {
        StringBuilder told = new StringBuilder();
        for (AliasArgs.Filled f : run("'p $b $r $h $seed?' b=word r=integer h=integer(default=2)", "stone r=4").filled) {
            told.append(f.place).append('=').append(f.value).append(' ').append(f.source).append("; ");
        }
        assertEquals("<b:word>=stone ORDER; <r:integer>=4 NAME; [h:integer=2]=2 DEFAULT; [seed]= NONE; ", told.toString());
    }

    @Test
    void anAliasThatComesRoundToItselfIsFound() {
        CommandAliasRegistry all = new CommandAliasRegistry();
        all.registerAlias("me", "inner", "bp outer 3");
        all.registerAlias("me", "ball", "'bp generate sphere $b' b=pattern");
        java.util.function.Predicate<String> commands = "generate"::equals;
        assertEquals(Arrays.asList("outer", "inner", "outer"), all.loop("me", false, "Outer", "/bp INNER $x", commands));
        assertEquals(Arrays.asList("self", "self"), all.loop("me", false, "self", "self $...", commands));
        assertNull(all.loop("me", false, "x", "'bp ball $b' b=pattern", commands));
        assertNull(all.loop("me", false, "generate", "bp generate sphere stone", commands), "a command's own name is the command");
        assertNull(all.loop("other", false, "outer", "bp inner", commands), "not their alias");
    }
}
