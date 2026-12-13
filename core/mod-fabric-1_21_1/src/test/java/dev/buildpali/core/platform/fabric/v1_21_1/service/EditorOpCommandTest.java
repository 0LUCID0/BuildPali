package dev.buildpali.core.platform.fabric.v1_21_1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.TestCommandTree;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.Test;

/**
 * Checks that every /bp line the GUI editor's operation buttons send parses in the live command tree, so a GUI
 * action meets the same type, range and permission checks as the command typed in chat (ROADMAP item 1 step 2b).
 */
class EditorOpCommandTest {

    /** op, block slot, dir slot, mask slot, amount (and radius): one sample per opCommand case. */
    private static final Object[][] SAMPLES = {
        {"set", "stone", "", "", 1}, {"fill", "stone", "", "", 1}, {"replace", "stone", "", "dirt", 1},
        {"walls", "stone", "", "", 1}, {"faces", "stone", "", "", 1}, {"overlay", "grass_block", "", "", 1},
        {"naturalize", "", "", "", 1}, {"hollow", "", "", "", 2}, {"smooth", "", "", "", 3},
        {"deform", "y-=1", "", "", 1}, {"stack", "", "north", "", 2}, {"move", "", "east", "", 3},
        {"clone", "", "up", "", 1}, {"count", "stone", "", "", 1}, {"distr", "", "", "", 1},
        {"expand", "", "up", "", 4}, {"contract", "", "", "", 2}, {"sel_shift", "", "west", "", 1},
        {"sel_clear", "", "", "", 1}, {"sel_union", "", "", "", 1}, {"sel_intersect", "", "", "", 1},
        {"sel_subtract", "", "", "", 1}, {"sel_mode", "", "cuboid", "", 1}, {"hpos1", "", "", "", 1},
        {"hpos2", "", "", "", 1}, {"copy", "", "", "", 1}, {"cut", "", "", "", 1}, {"paste", "", "", "", 1},
        {"rotate", "", "", "", 90}, {"clip_scale", "", "", "", 150}, {"flip", "", "z", "", 1},
        {"undo", "", "", "", 1}, {"redo", "", "", "", 1}, {"undo_to", "", "", "", 3}, {"redo_to", "", "", "", 2},
        {"physics", "", "on", "", 1},
        {"rotate_sel", "22.5", "x", "", 23}, {"rotate_sel", "", "", "", 90}, {"flip_sel", "", "y", "", 1},
        {"extrude_sel", "", "north", "", -3}, {"extrude_sel", "", "", "", 5},
        {"path", "0,64,0;5,66,3;9,64,9", "", "", 50, 2}, {"path", "0,64,0;9,64,9", "", "stone_bricks", 0, 0},
        {"surface", "0,64,0;8,64,0;4,70,8", "flat", "sandstone", 1, 3}, {"surface", "0,64,0;8,64,0;4,70,8", "", "", 1, 0},
    };

    @Test
    void everyOperationButtonSendsALineTheTreeParses() {
        CommandDispatcher<ServerCommandSource> d = TestCommandTree.open();
        List<String> bad = new ArrayList<>();
        for (Object[] s : SAMPLES) {
            String cmd = EditorOpActionDispatcher.opCommand((String) s[0], (String) s[1], (String) s[2], (String) s[3], (Integer) s[4],
                s.length > 5 ? (Integer) s[5] : 0);
            if (cmd == null) {
                bad.add(s[0] + " -> no line");
                continue;
            }
            String line = "bp " + cmd;
            ParseResults<ServerCommandSource> parsed = d.parse(line, null);
            if (!parsed.getExceptions().isEmpty() || parsed.getReader().canRead()) {
                bad.add(line + " stops at " + parsed.getReader().getCursor() + " " + parsed.getExceptions().values());
            }
        }
        assertTrue(bad.isEmpty(), () -> String.join("\n", bad));
    }

    @Test
    void theBuilderHandlesBecomeEditCommands() {
        assertEquals("edit rotate 22.5 x", EditorOpActionDispatcher.opCommand("rotate_sel", "22.5", "x", "", 23));
        assertEquals("edit rotate 90 y", EditorOpActionDispatcher.opCommand("rotate_sel", "", "", "", 90));
        assertEquals("edit rotate 45 z", EditorOpActionDispatcher.opCommand("rotate_sel", "45.0", "z", "", 45));
        assertEquals("edit flip x", EditorOpActionDispatcher.opCommand("flip_sel", "", "", "", 1));
        assertEquals("edit extrude -3 north", EditorOpActionDispatcher.opCommand("extrude_sel", "", "north", "", -3));
        assertNull(EditorOpActionDispatcher.opCommand("extrude_sel", "", "up", "", 0), "nothing to push");
        assertEquals("generate path line stone 0.5 2 points=0,64,0;9,64,9",
            EditorOpActionDispatcher.opCommand("path", "0,64,0; 9,64,9", "", "", 50, 2));
        assertEquals("generate path surface smart stone 1 points=0,64,0;8,64,0;4,70,8",
            EditorOpActionDispatcher.opCommand("surface", "0,64,0;8,64,0;4,70,8", "", "", 1, 0));
    }
}
