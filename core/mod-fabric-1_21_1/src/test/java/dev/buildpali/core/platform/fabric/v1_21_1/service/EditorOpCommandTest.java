package dev.buildpali.core.platform.fabric.v1_21_1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.EditorOpLine;
import dev.buildpali.core.logic.shape.EditorShapes;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.TestCommandTree;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.Test;

/**
 * Checks that every /bp line the GUI editor's operation buttons send parses in the live command tree, so a GUI
 * action meets the same type, range and permission checks as the command typed in chat.
 */
class EditorOpCommandTest {

    private static final BlockPos3i AT = BlockPos3i.of(3, 64, -7);

    /** op, block slot, dir slot, mask slot, amount (and radius, the clicked block): one sample per EditorOpLine case. */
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
        {"rotate_display", "30", "y", "", 30}, {"palette_replace", "stone>andesite; oak_log>keep(spruce_log)", "", "", 1},
        {"distort", "", "", "", 3, 16}, {"shatter", "", "", "", 12, 1}, {"autoshade", "deepslate,stone,diorite", "north", "", 1},
        {"paste_at", "", "", "", 1, 1, AT},
        {"clentaminate", "grass_block", "terrain", "", 50, 6, AT}, {"clentaminate", "tall", "decorations", "", 100, 4, AT},
        {"clentaminate", "carrots:grown", "crops", "", 80, 3, AT}, {"clentaminate", "", "clear", "", 100, 2, AT},
        {"text", "Hi \"there\"", "floor:east:suit", "stone_bricks", 2, 3, AT}, {"state_flip", "", "half", "", 1, 1, AT},
        {"sign_text", "one\ntwo words\n\nfour", "", "", 1, 1, AT}, {"sign_text", "", "", "", 1, 1, AT},
        {"symmetry", "", "xzr4", "", 1, 1, AT}, {"symmetry", "", "", "", 1, 1, AT},
    };

    private static String line(String op, String block, String dir, String mask, int amount) {
        return line(op, block, dir, mask, amount, 0);
    }

    private static String line(String op, String block, String dir, String mask, int amount, int radius) {
        return line(op, block, dir, mask, amount, radius, null);
    }

    private static String line(String op, String block, String dir, String mask, int amount, int radius, BlockPos3i at) {
        return EditorOpLine.of(op, block, dir, mask, amount, radius, at);
    }

    @Test
    void theShapeToolShowsALineTheTreeParses() {
        CommandDispatcher<ServerCommandSource> d = TestCommandTree.open();
        List<String> bad = new ArrayList<>();
        for (String type : EditorShapes.KEYS) {
            String cmd = EditorOpLine.shape(type, "stone", 5, 7, AT);
            ParseResults<ServerCommandSource> parsed = d.parse("bp " + cmd, null);
            if (cmd == null || !parsed.getExceptions().isEmpty() || parsed.getReader().canRead()) bad.add(type + " -> " + cmd);
        }
        assertTrue(bad.isEmpty(), () -> String.join("\n", bad));
    }

    @Test
    void everyOperationButtonSendsALineTheTreeParses() {
        CommandDispatcher<ServerCommandSource> d = TestCommandTree.open();
        List<String> bad = new ArrayList<>();
        for (Object[] s : SAMPLES) {
            String cmd = EditorOpLine.of((String) s[0], (String) s[1], (String) s[2], (String) s[3], (Integer) s[4],
                s.length > 5 ? (Integer) s[5] : 0, s.length > 6 ? (BlockPos3i) s[6] : null);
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
        assertEquals("edit rotate 22.5 x", line("rotate_sel", "22.5", "x", "", 23));
        assertEquals("edit rotate 90 y", line("rotate_sel", "", "", "", 90));
        assertEquals("edit rotate 45 z", line("rotate_sel", "45.0", "z", "", 45));
        assertEquals("edit flip x", line("flip_sel", "", "", "", 1));
        assertEquals("edit extrude -3 north", line("extrude_sel", "", "north", "", -3));
        assertNull(line("extrude_sel", "", "up", "", 0), "nothing to push");
        assertEquals("generate path line stone 0.5 2 points=0,64,0;9,64,9",
            line("path", "0,64,0; 9,64,9", "", "", 50, 2));
        assertEquals("generate path surface smart stone 1 points=0,64,0;8,64,0;4,70,8",
            line("surface", "0,64,0;8,64,0;4,70,8", "", "", 1, 0));
    }

    @Test
    void thePointToolsBecomeCommandsAtTheClickedBlock() {
        assertEquals("clipboard paste at=3,64,-7", line("paste_at", "", "", "", 1, 1, AT));
        assertEquals("near dress crops carrots 3 density=0.8 grown=true at=3,64,-7",
            line("clentaminate", "carrots:grown", "crops", "", 80, 3, AT));
        assertEquals("generate text stone_bricks \"Hi \\\"there\\\"\" scale=2 depth=3 dir=east floor=true font=suit at=3,64,-7",
            line("text", "Hi \"there\"", "floor:east:suit", "stone_bricks", 2, 3, AT));
        assertEquals("near sign \"one\" \"two words\" \"\" \"four\" at=3,64,-7",
            line("sign_text", "one\ntwo words\n\nfour", "", "", 1, 1, AT));
        assertEquals("edit replace pairs stone andesite oak_log keep(spruce_log)",
            line("palette_replace", "stone>andesite; oak_log>keep(spruce_log)", "", "", 1));
        assertEquals("edit rotate 30 y displays=true", line("rotate_display", "30", "y", "", 30));
        assertEquals("tool symmetry off at=3,64,-7", line("symmetry", "", "", "", 1, 1, AT));
    }

    @Test
    void aQuotedSignLineIsALineNotAnOption() {
        var parsed = TestCommandTree.open().parse("bp near sign \"a\" \"b c\" at=1,2,3", null);
        assertTrue(parsed.getExceptions().isEmpty() && !parsed.getReader().canRead());
        assertEquals("b c", parsed.getContext().getArguments().get("line2").getResult());
        assertEquals("at=1,2,3", parsed.getContext().getArguments().get("opts").getResult());
    }
}
