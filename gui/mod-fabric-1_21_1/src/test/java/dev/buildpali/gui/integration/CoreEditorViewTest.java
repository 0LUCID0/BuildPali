package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What the server sends about the selection, against a box being dragged in the editor. */
class CoreEditorViewTest {

    private final EditorState state = EditorState.get();

    @AfterEach
    void letGo() {
        state.boxDragging = false;
        state.updatePos1(null);
        state.updatePos2(null);
    }

    @Test
    void aLateAnswerDoesNotPullTheDraggedCornerBack() {
        BlockPos start = new BlockPos(2, 1, 2), earlier = new BlockPos(4, 1, 5), now = new BlockPos(4, 1, 6);
        state.updatePos1(start);
        state.updatePos2(now);
        state.boxDragging = true;
        new CoreEditorView().selection(start, earlier);
        assertEquals(now, state.selectionPos2);

        state.boxDragging = false;
        new CoreEditorView().selection(start, earlier);
        assertEquals(earlier, state.selectionPos2, "let go, the server's selection counts");
    }
}
