package dev.buildpali.core.logic.object.classify;

import dev.buildpali.api.object.ObjectOrigin;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.object.classify.ClassifiedObject;
import dev.buildpali.api.object.classify.ObjectClassifier;
import dev.buildpali.api.object.classify.ObjectScan;
import dev.buildpali.core.logic.object.VoxelInstanceSegmenter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Scores the classifier on the evaluation scenes against grouping by contact alone, and holds it to what it reached. */
class ObjectClassifierScoreTest {

    /** Grouping by contact and nothing else, as the scan did before there were rules: the number to beat. */
    private static final ObjectClassifier BY_CONTACT = scene -> {
        boolean[] all = new boolean[scene.cellCount()];
        for (int c = 0; c < all.length; c++) all[c] = !scene.isAir(c);
        List<ClassifiedObject> found = new ArrayList<>();
        for (int[] cells : VoxelInstanceSegmenter.clusters(scene, all, 8)) {
            found.add(new ClassifiedObject(VoxelObjectType.UNKNOWN, ObjectOrigin.UNKNOWN, "", 0, cells, null));
        }
        return new ObjectScan(found, 0);
    };

    static List<Scenes.Labelled> forests(long seed) {
        String grass = "minecraft:grass_block";
        List<Scenes.Labelled> all = new ArrayList<>();
        for (int spacing : new int[] {4, 6, 9}) {
            all.add(new Scenes.Builder("oak, birch " + spacing, 64, 4, grass, seed + spacing)
                .forest(spacing, "oak", "oak", "birch", "fancy_oak", "oak_bees_005", "super_birch_bees").build());
            all.add(new Scenes.Builder("one species: oak " + spacing, 64, 2, grass, seed + 10 + spacing).forest(spacing, "oak").build());
            all.add(new Scenes.Builder("spruce, pine " + spacing, 64, 6, grass, seed + 20 + spacing).forest(spacing, "spruce", "pine").build());
        }
        all.add(new Scenes.Builder("dark oak 5", 64, 2, grass, seed + 31).forest(5, "dark_oak").build());
        all.add(new Scenes.Builder("acacia 8", 64, 3, grass, seed + 32).forest(8, "acacia").build());
        all.add(new Scenes.Builder("cherry 9", 64, 5, grass, seed + 33).forest(9, "cherry").build());
        all.add(new Scenes.Builder("azalea, oak 6", 64, 2, grass, seed + 34).forest(6, "azalea_tree", "oak").build());
        all.add(new Scenes.Builder("swamp 6", 64, 1, grass, seed + 35).forest(6, "swamp_oak").build());
        all.add(new Scenes.Builder("jungle 6", 80, 3, grass, seed + 36)
            .forest(9, "mega_jungle_tree").forest(6, "jungle_tree", "jungle_tree_no_vine", "jungle_bush").build());
        all.add(new Scenes.Builder("big spruce 8", 80, 4, grass, seed + 37).forest(8, "mega_spruce", "mega_pine", "spruce").build());
        all.add(new Scenes.Builder("mangrove 8", 64, 1, "minecraft:mud", seed + 38).forest(8, "mangrove", "tall_mangrove").build());
        all.add(new Scenes.Builder("huge mushrooms 8", 64, 2, "minecraft:mycelium", seed + 39)
            .forest(8, "huge_red_mushroom", "huge_brown_mushroom").build());
        all.add(new Scenes.Builder("fungi 6", 64, 2, "minecraft:crimson_nylium", seed + 40).forest(6, "crimson_fungus", "warped_fungus").build());
        return all;
    }

    static List<Scenes.Labelled> mixed(long seed) {
        String grass = "minecraft:grass_block";
        return Arrays.asList(
            new Scenes.Builder("cabins in an oak wood", 72, 2, grass, seed + 51).forest(6, "oak", "birch", "fancy_oak")
                .logCabin(14, 14, "oak").logCabin(44, 40, "spruce").pavilion(40, 14, "oak").build(),
            new Scenes.Builder("hedges and built trees", 72, 1, grass, seed + 52).forest(7, "oak", "birch")
                .builtTree(20, 20).builtTree(50, 48).hedge(10, 34, 30).hedge(36, 60, 24).pavilion(50, 16, "birch").build(),
            new Scenes.Builder("cabins in a spruce wood", 72, 4, grass, seed + 53).forest(5, "spruce", "pine")
                .logCabin(20, 40, "spruce").pavilion(48, 20, "spruce").build());
    }

    private static SceneScore score(String title, List<Scenes.Labelled> scenes, ObjectClassifier by) {
        SceneScore sum = new SceneScore();
        System.out.println("== " + title);
        for (Scenes.Labelled s : scenes) {
            SceneScore one = SceneScore.of(s, by.classify(s.scene));
            System.out.printf("  %-26s %s%n", s.name, one);
            sum.add(one);
        }
        System.out.printf("  %-26s %s%n", "ALL", sum);
        return sum;
    }

    @Test
    void groupingByContactIsTheBaseline() {
        SceneScore forests = score("forests, by contact", forests(0), BY_CONTACT);
        SceneScore mixed = score("mixed, by contact", mixed(0), BY_CONTACT);
        assertTrue(forests.trees > 900, "the scenes hold enough trees to tell: " + forests.trees);
        assertTrue(forests.foundShare() < 0.05, "trees touch each other and the ground, so contact alone joins them");
        assertEquals(mixed.buildingBlocks, mixed.buildingInTrees, "and the buildings with them");
    }

    /** The rules were tuned on the scenes of seed 0; those of seed 1000 were not looked at while tuning. */
    @ParameterizedTest
    @ValueSource(longs = {0, 1000})
    void treesAreFoundOneByOne(long seed) {
        SceneScore forests = score("forests, rules", forests(seed), new RuleObjectClassifier());
        assertTrue(forests.foundShare() >= 0.88, forests.toString());
        assertTrue(forests.fairShare() >= 0.95, forests.toString());
        assertTrue(forests.strayShare() <= 0.05, forests.toString());
        assertTrue(forests.merged <= 5, forests.toString());
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 1000})
    void woodenBuildingsStayOutOfTheTrees(long seed) {
        SceneScore mixed = score("mixed, rules", mixed(seed), new RuleObjectClassifier());
        assertTrue(mixed.foundShare() >= 0.98, mixed.toString());
        assertEquals(0, mixed.buildingInTrees, mixed.toString());
        assertEquals(mixed.builtTrees, mixed.builtFound, "hand-built trees are found, as built ones");
    }

    /** Drawn houses, towers, props, circuits, paths and hand-built trees among grown ones; seed 1001 was not looked at while tuning. */
    @ParameterizedTest
    @ValueSource(longs = {1, 1001})
    void eachKindOfThingIsFoundAndNamedForWhatItIs(long seed) {
        SceneScore sum = score("villages, rules", Settlements.drawn(seed), new RuleObjectClassifier());
        System.out.print(sum.kinds());
        assertEquals(0, sum.buildingInTrees, sum.kinds());
        for (Scenes.Kind kind : Scenes.Kind.values()) {
            if (sum.count(kind) == 0) continue;
            assertTrue(sum.typedShare(kind) >= 0.95, kind + "\n" + sum.kinds() + sum.missed);
            assertTrue(sum.matchedShare(kind) >= 0.85, kind + "\n" + sum.kinds() + sum.missed);
        }
    }
}
