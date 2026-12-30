package dev.buildpali.core.logic.object.classify;

import dev.buildpali.api.object.classify.ClassifiedObject;
import dev.buildpali.api.object.classify.ObjectClassifier;
import dev.buildpali.api.object.classify.ObjectScan;
import dev.buildpali.api.object.classify.ObjectScene;

import java.util.ArrayList;
import java.util.List;

/** The default classifier: sets the ground aside, takes the trees one by one, then the paths, then what else is built. */
public final class RuleObjectClassifier implements ObjectClassifier {

    @Override
    public ObjectScan classify(ObjectScene scene) {
        BlockRoles roles = new BlockRoles(scene);
        GroundFinder land = new GroundFinder(scene, roles);
        boolean[] ground = land.find();
        TreeSplitter splitter = new TreeSplitter(scene, roles);
        List<ClassifiedObject> trees = new ArrayList<>(splitter.split());

        boolean[] leaves = new boolean[ground.length], built = new boolean[ground.length];
        for (int cell = 0; cell < ground.length; cell++) {
            if (scene.isAir(cell) || splitter.isTaken(cell) || ground[cell]) continue;
            byte role = roles.role(scene.state(cell));
            if (role == BlockRoles.CROWN || role == BlockRoles.PLACED_CROWN) leaves[cell] = true;
            else if (role != BlockRoles.COVER) built[cell] = true;
        }
        land.releaseWalls(ground, built);
        List<ClassifiedObject> found = new PathFinder(scene, roles, land, ground, built).take();
        found.addAll(new BuiltSplitter(scene, roles).split(built, leaves, trees));
        found.addAll(trees);

        int groundCells = 0;
        for (int cell = 0; cell < ground.length; cell++) {
            if (ground[cell] || roles.role(scene.state(cell)) == BlockRoles.COVER && !splitter.isTaken(cell)) groundCells++;
        }
        return new ObjectScan(found, groundCells);
    }
}
