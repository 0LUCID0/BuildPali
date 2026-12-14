package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import dev.buildpali.core.logic.type.Axis;
import dev.buildpali.core.logic.type.Direction;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.TestCommandTree;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies declaration-driven tab completion for options, choices, booleans, masks, patterns, points, directions, axes,
 * and duplicate-option filtering across the live /bp command tree.
 */
class OptionsCompletionTest {

    private static CommandDispatcher<ServerCommandSource> dispatcher;

    @BeforeAll
    static void registerTree() {
        dispatcher = TestCommandTree.open();
    }

    private static Suggestions complete(String line) {
        return dispatcher.getCompletionSuggestions(dispatcher.parse(line, null)).join();
    }

    private static Map<String, String> tooltipsByText(Suggestions suggestions) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Suggestion s : suggestions.getList()) {
            out.put(s.getText(), s.getTooltip() == null ? null : s.getTooltip().getString());
        }
        return out;
    }

    @Test
    void booleanOptionsCompleteBothValuesAfterEqualsAndOfferDefaultHintBeforeEquals() {
        Map<String, String> beforeEq = tooltipsByText(complete("bp generate cylinder stone 4 10 hol"));
        assertTrue(beforeEq.containsKey("hollow=true"));
        assertNotNull(beforeEq.get("hollow=true"));

        Map<String, String> afterEq = tooltipsByText(complete("bp generate cylinder stone 4 10 hollow="));
        assertTrue(afterEq.containsKey("hollow=true"));
        assertTrue(afterEq.containsKey("hollow=false"));
        assertNotNull(afterEq.get("hollow=true"));
        assertNotNull(afterEq.get("hollow=false"));

        List<String> partialFalse = complete("bp generate cylinder stone 4 10 hollow=f")
            .getList().stream().map(Suggestion::getText).toList();
        assertEquals(List.of("hollow=false"), partialFalse);
    }

    @Test
    void alreadySpecifiedOptionsAndTheirFlagsAreSkippedFromSuggestions() {
        Map<String, String> afterFlag = tooltipsByText(complete("bp generate cylinder stone 4 10 -h "));
        assertFalse(afterFlag.containsKey("hollow=true"), "flag -h already supplied hollow");
        assertFalse(afterFlag.containsKey("-h"), "flag -h already supplied");
        assertTrue(afterFlag.containsKey("mask="));
        assertTrue(afterFlag.containsKey("dir="));

        Map<String, String> afterPair = tooltipsByText(complete("bp edit set stone mask=stone "));
        assertFalse(afterPair.containsKey("mask="), "mask= already supplied");
        assertTrue(afterPair.containsKey("box="));
        assertTrue(afterPair.containsKey("seed="));
    }

    @Test
    void directionOptionCompletesAllCanonicalOrHorizontalWordsFromDeclaration() {
        Map<String, String> cylinderDirs = tooltipsByText(complete("bp generate cylinder stone 4 10 dir="));
        for (String w : Direction.SET.canonicalWords()) {
            assertTrue(cylinderDirs.containsKey("dir=" + w), "missing dir=" + w);
            assertNotNull(cylinderDirs.get("dir=" + w));
        }

        Map<String, String> textDirs = tooltipsByText(complete("bp generate text stone \"hi\" dir="));
        for (String w : Direction.horizontalWords()) {
            assertTrue(textDirs.containsKey("dir=" + w), "missing horizontal dir=" + w);
        }
        assertTrue(textDirs.containsKey("dir=" + Direction.ME.word()));
        assertFalse(textDirs.containsKey("dir=" + Direction.UP.word()));
        assertFalse(textDirs.containsKey("dir=" + Direction.DOWN.word()));
    }

    @Test
    void maskGroundMidAndBaseOptionsCompleteFunctionsAndBlocksEvenAfterParenthesisSpace() {
        Map<String, String> maskFuncs = tooltipsByText(complete("bp edit set stone mask=abo"));
        assertTrue(maskFuncs.containsKey("mask=above("));
        assertNotNull(maskFuncs.get("mask=above("));

        Map<String, String> maskBlocks = tooltipsByText(complete("bp edit set stone mask=st"));
        assertTrue(maskBlocks.containsKey("mask=minecraft:stone"));

        Map<String, String> maskInsideComma = tooltipsByText(complete("bp edit set stone mask=touching(stone, "));
        assertTrue(maskInsideComma.containsKey("mask=touching(stone, above("));
        assertTrue(maskInsideComma.containsKey("mask=touching(stone, minecraft:stone"));

        Map<String, String> groundOpts = tooltipsByText(complete("bp edit ores ground=st"));
        assertTrue(groundOpts.containsKey("ground=minecraft:stone"));

        Map<String, String> basePattern = tooltipsByText(complete("bp tool brush layer stone 5 base=wei"));
        assertTrue(basePattern.containsKey("base=weight("));
        assertNotNull(basePattern.get("base=weight("));

        Map<String, String> midBlock = tooltipsByText(complete("bp near layer stone 5 mid=st"));
        assertTrue(midBlock.containsKey("mid=minecraft:stone"));
    }

    @Test
    void choiceOptionsAndPointOptionsCompleteDeclaredValues() {
        Map<String, String> style = tooltipsByText(complete("bp tool brush catenary stone 2 3 style="));
        assertTrue(style.containsKey("style=rope"));
        assertTrue(style.containsKey("style=chain"));

        Map<String, String> mode = tooltipsByText(complete("bp tool brush heightmap peak 5 5 mode="));
        assertTrue(mode.containsKey("mode=raise"));
        assertTrue(mode.containsKey("mode=erase"));
        assertTrue(mode.containsKey("mode=flatten"));

        Map<String, String> rng = tooltipsByText(complete("bp edit noise perlin rng="));
        assertTrue(rng.containsKey("rng=java"));
        assertTrue(rng.containsKey("rng=splitmix64"));

        Map<String, String> distrFrom = tooltipsByText(complete("bp selection distribution from="));
        assertTrue(distrFrom.containsKey("from=selection"));
        assertTrue(distrFrom.containsKey("from=clipboard"));

        Map<String, String> schemFrom = tooltipsByText(complete("bp schematic save house from="));
        assertTrue(schemFrom.containsKey("from=clipboard"));
        assertTrue(schemFrom.containsKey("from=object"));

        Map<String, String> atPts = tooltipsByText(complete("bp generate cylinder stone 4 10 at="));
        assertTrue(atPts.containsKey("at=me"));
        assertTrue(atPts.containsKey("at=aim"));
        assertTrue(atPts.containsKey("at=pos1"));
        assertTrue(atPts.containsKey("at=pos2"));

        Map<String, String> boxPts = tooltipsByText(complete("bp edit set stone box="));
        assertTrue(boxPts.containsKey("box=pos1.."));
        assertTrue(boxPts.containsKey("box=pos2.."));
    }

    @Test
    void argumentTypesProvideTooltipsAndValidatorEnforcesAllowedOptionDir() {
        Map<String, String> dirs = tooltipsByText(complete("bp edit move 5 "));
        for (String w : Direction.SET.canonicalWords()) {
            assertTrue(dirs.containsKey(w));
            assertNotNull(dirs.get(w));
        }

        Map<String, String> axes = tooltipsByText(complete("bp clipboard flip "));
        for (String w : Axis.SET.canonicalWords()) {
            assertTrue(axes.containsKey(w));
            assertNotNull(axes.get(w));
        }

        Map<String, String> points = tooltipsByText(complete("bp selection pos1 "));
        assertTrue(points.containsKey("me"));
        assertTrue(points.containsKey("aim"));
        assertNotNull(points.get("me"));

        Map<String, String> patternFns = tooltipsByText(complete("bp edit set wei"));
        assertTrue(patternFns.containsKey("weight("));
        assertNotNull(patternFns.get("weight("));

        assertFalse(FormReader.validate(dispatcher, null, "bp generate text stone \"hi\" dir=" + Direction.UP.word()).valid);
        assertTrue(FormReader.validate(dispatcher, null, "bp generate text stone \"hi\" dir=" + Direction.NORTH.word()).valid);
        assertTrue(FormReader.validate(dispatcher, null, "bp generate text stone \"hi\" dir=" + Direction.ME.word()).valid);
    }
}
