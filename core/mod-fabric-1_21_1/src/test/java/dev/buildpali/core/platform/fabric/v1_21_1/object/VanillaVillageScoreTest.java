package dev.buildpali.core.platform.fabric.v1_21_1.object;

import dev.buildpali.core.logic.object.classify.RuleObjectClassifier;
import dev.buildpali.core.logic.object.classify.SceneScore;
import dev.buildpali.core.logic.object.classify.Scenes;
import dev.buildpali.core.logic.object.classify.Settlements;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Scores the classifier on the game's own village houses, read from the game when the test runs, set in woods. */
class VanillaVillageScoreTest {

    private static List<Scenes.Design> designs;

    @BeforeAll
    static void read() throws IOException {
        VanillaBuildings.bootstrap();
        TreeSceneExporter.bindBlockTags();   // what is soil and what is the house is read from the tags
        designs = Scenes.designs(VanillaBuildings.lines());
    }

    private static SceneScore score(String of, long seed, String top, int spacing, String... trees) {
        Pattern name = Pattern.compile(of);
        List<Scenes.Design> some = designs.stream().filter(d -> name.matcher(d.name).find()).collect(Collectors.toList());
        assertTrue(some.size() >= 8, of + ": " + some.size());
        SceneScore sum = new SceneScore();
        for (Scenes.Labelled s : Settlements.of(of, some, seed, top, spacing, trees)) {
            sum.add(SceneScore.of(s, new RuleObjectClassifier().classify(s.scene)));
        }
        System.out.println("== " + of + "\n" + sum.kinds());
        return sum;
    }

    /** The zombie villages were not looked at while tuning. */
    @ParameterizedTest
    @CsvSource({"^plains_,grass_block", "^desert_,sand", "^savanna_,grass_block", "^snowy_,grass_block", "^taiga_,grass_block",
        "zombie/plains,grass_block", "zombie/desert,sand", "zombie/savanna,grass_block", "zombie/snowy,grass_block", "zombie/taiga,grass_block"})
    void villageHousesAreBuildingsAndTreesStayTrees(String of, String top) {
        SceneScore sum = score(of, 20, "minecraft:" + top, 8, "oak", "spruce", "birch");
        assertTrue(sum.typedShare(Scenes.Kind.BUILDING) >= 0.95, sum.kinds() + sum.missed);
        assertTrue(sum.matchedShare(Scenes.Kind.BUILDING) >= 0.85, sum.kinds() + sum.missed);
        assertTrue(sum.matchedShare(Scenes.Kind.TREE) >= 0.95, sum.kinds() + sum.missed);
        assertTrue(sum.buildingInTrees <= 60, "building blocks in trees: " + sum.buildingInTrees);
    }
}
