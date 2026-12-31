package dev.buildpali.core.logic.object;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks hierarchical object group operations: nesting, cycle rejection, promotion on delete, single-owner assignment,
 * and JSON round trips.
 */
class ObjectHierarchyTreeTest {

    @Test
    void supportsNestingCyclePreventionAndJsonRoundTrip() {
        ObjectHierarchyTree tree = new ObjectHierarchyTree();
        ObjectHierarchyTree.Group village = tree.createGroup("Village", null);
        ObjectHierarchyTree.Group house = tree.createGroup("House", village.id);
        ObjectHierarchyTree.Group roof = tree.createGroup("Roof", house.id);

        assertFalse(tree.moveGroup(village.id, roof.id), "cannot move ancestor inside descendant");
        assertTrue(tree.assignObject("obj-1", house.id));
        assertTrue(tree.assignObject("obj-1", roof.id));
        assertEquals(roof.id, tree.groupOfObject("obj-1"));
        assertTrue(tree.membersOf(house.id).isEmpty());

        tree.setVisible(roof.id, false);
        tree.setLocked(house.id, true);

        ObjectHierarchyTree restored = ObjectHierarchyTree.fromJson(tree.toJson());
        assertEquals(3, restored.groupCount());
        assertEquals(1, restored.rootGroups().size());
        assertEquals(roof.id, restored.groupOfObject("obj-1"));
        assertFalse(restored.getGroup(roof.id).visible);
        assertTrue(restored.getGroup(house.id).locked);

        assertTrue(restored.deleteGroup(house.id));
        assertEquals(2, restored.groupCount());
        assertEquals(village.id, restored.getGroup(roof.id).parentId);
    }

    @Test
    void invalidJsonReturnsEmptyTree() {
        ObjectHierarchyTree tree = ObjectHierarchyTree.fromJson("{not json");
        assertEquals(0, tree.groupCount());
        assertTrue(tree.rootGroups().isEmpty());
    }
}
