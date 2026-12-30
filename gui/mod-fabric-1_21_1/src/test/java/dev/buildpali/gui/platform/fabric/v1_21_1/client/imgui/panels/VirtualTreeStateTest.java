package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for {@link VirtualTreeState} expand/collapse, filtering, and 5,000-row flattening. */
class VirtualTreeStateTest {

    @Test
    void expandCollapseAndFilterAutoOpenMatchingParents() {
        VirtualTreeState state = new VirtualTreeState();
        List<VirtualTreeState.Node> roots = List.of(
            VirtualTreeState.Node.group("house", "House", "2", List.of(
                VirtualTreeState.Node.leaf("roof", "Oak Roof", ""),
                VirtualTreeState.Node.leaf("door", "Front Door", "")
            )),
            VirtualTreeState.Node.leaf("tree", "Birch Tree", "1")
        );

        assertEquals(2, state.flatten(roots).size());
        state.toggle("house");
        assertTrue(state.isExpanded("house"));
        assertEquals(4, state.flatten(roots).size());

        state.toggle("house");
        assertFalse(state.isExpanded("house"));
        state.setFilter("roof");
        var filtered = state.flatten(roots);
        assertEquals(2, filtered.size());
        assertEquals("house", filtered.get(0).id());
        assertEquals("roof", filtered.get(1).id());
    }

    @Test
    void flattensFiveThousandRowsEfficiently() {
        VirtualTreeState state = new VirtualTreeState();
        List<VirtualTreeState.Node> children = new ArrayList<>(5000);
        for (int i = 0; i < 5000; i++) {
            children.add(VirtualTreeState.Node.leaf("n" + i, "Item " + i, ""));
        }
        List<VirtualTreeState.Node> roots = List.of(VirtualTreeState.Node.group("root", "Root", "5000", children));
        state.setExpanded("root", true);
        assertEquals(5001, state.flatten(roots).size());
    }
}
