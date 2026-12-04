package dev.buildpali.gui.testing;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks harness planning: shard parsing and partition, cuts that keep a case group together, suites and report
 * names.
 */
class EditorTestPlanTest {

    @Test
    void parseShardAcceptsValidAndRejectsInvalid() {
        EditorTestPlan.ShardSpec s = EditorTestPlan.parseShard("2/4");
        assertNotNull(s);
        assertEquals(2, s.index());
        assertEquals(4, s.total());
        assertEquals("2of4", s.label());
        assertNull(EditorTestPlan.parseShard(""));
        assertNull(EditorTestPlan.parseShard(null));

        assertThrows(IllegalArgumentException.class, () -> EditorTestPlan.parseShard("0/4"));
        assertThrows(IllegalArgumentException.class, () -> EditorTestPlan.parseShard("5/4"));
        assertThrows(IllegalArgumentException.class, () -> EditorTestPlan.parseShard("1/0"));
        assertThrows(IllegalArgumentException.class, () -> EditorTestPlan.parseShard("abc"));
        assertThrows(IllegalArgumentException.class, () -> EditorTestPlan.parseShard("1/2/3"));
    }

    @Test
    void shardsPartitionAllItemsExactlyInOrder() {
        List<String> all = new ArrayList<>();
        String[] prefixes = {"brush", "edit", "schem", "gen", "util", "ui", "world", "row"};
        for (int i = 0; i < 392; i++) {
            all.add(prefixes[i / 49] + ".case_" + i);
        }

        for (int total : new int[]{1, 2, 3, 4, 5, 8}) {
            List<String> combined = new ArrayList<>();
            for (int k = 1; k <= total; k++) {
                List<String> part = EditorTestPlan.selectShard(
                        all, new EditorTestPlan.ShardSpec(k, total), Function.identity());
                assertFalse(part.isEmpty(), "shard " + k + "/" + total + " should not be empty");
                combined.addAll(part);
            }
            assertEquals(all, combined, "union of shards for total=" + total + " must equal full list");
        }
    }

    @Test
    void shardCutSnapsToPrefixBoundaryToKeepAdjacentGroupTogether() {
        // 10 items: 6 edit.* + 4 schem.* -> ideal cut at 5 lands inside edit.*, should snap to 6
        List<String> cases = Arrays.asList(
                "edit.a", "edit.b", "edit.c", "edit.d", "edit.e", "edit.f",
                "schem.save", "schem.folder", "schem.pick", "schem.delete"
        );
        List<String> shard1 = EditorTestPlan.selectShard(
                cases, new EditorTestPlan.ShardSpec(1, 2), Function.identity());
        List<String> shard2 = EditorTestPlan.selectShard(
                cases, new EditorTestPlan.ShardSpec(2, 2), Function.identity());

        assertEquals(6, shard1.size());
        assertEquals(4, shard2.size());
        assertTrue(shard1.stream().allMatch(s -> s.startsWith("edit.")));
        assertTrue(shard2.stream().allMatch(s -> s.startsWith("schem.")));
    }

    @Test
    void parseSuitesAndMatchCases() {
        Set<EditorTestPlan.Suite> suites = EditorTestPlan.parseSuites("contract, ai_mcp");
        assertEquals(2, suites.size());
        assertTrue(EditorTestPlan.matchesAnySuite("help.covers_every_command", suites));
        assertTrue(EditorTestPlan.matchesAnySuite("ui.icons_load", suites));
        assertTrue(EditorTestPlan.matchesAnySuite("mcp.propose_ghost_apply_and_reject", suites));
        assertTrue(EditorTestPlan.matchesAnySuite("gen.ai_llm_watchtower", suites));
        assertFalse(EditorTestPlan.matchesAnySuite("brush.sphere", suites));

        assertThrows(IllegalArgumentException.class, () -> EditorTestPlan.parseSuites("nonexistent"));
    }

    @Test
    void reportAndScreenshotNamesFollowShardOrCustomOverride() {
        EditorTestPlan.ShardSpec shard = new EditorTestPlan.ShardSpec(3, 4);
        assertEquals("editor-test-report.txt", EditorTestPlan.reportFileName(null, null));
        assertEquals("editor-test-report-shard-3of4.txt", EditorTestPlan.reportFileName(null, shard));
        assertEquals("custom.txt", EditorTestPlan.reportFileName("custom.txt", shard));
        assertEquals("editor-test-screenshot.png", EditorTestPlan.screenshotFileName(null));
        assertEquals("editor-test-screenshot-shard-3of4.png", EditorTestPlan.screenshotFileName(shard));
    }

    @Test
    void everyKnownCasePrefixMatchesAtLeastOneSuite() {
        String[] sampleCases = {
                "commands.documented_paths_parse", "help.covers_every_command", "ui.icons_load",
                "edit.section_fill", "selection.set", "sel.trim_to_blocks", "history.timeline_jump",
                "mask.gmask_limits_set", "pattern.we_state_random_tag", "state.rotate_all_properties",
                "block.state_flip_and_sign", "blockentity.undo_keeps_chest", "physics.off_by_default",
                "light.fast_matches_vanilla", "sync.selection_s2c", "object.move_keeps_state_and_undoes",
                "ghost.matches_placed", "builder.ghosts_match", "wand.far_pos1", "display.place_remove_undo",
                "brush.sphere", "shape.sphere", "gen.maze_three_levels", "tool.tree", "tools.click_replace",
                "fawe.lay_and_recursive", "biome.panel_picks_biome", "bench.maze_panel_shot",
                "schem.cli_roundtrip", "clipboard.copy_paste", "clip.history_modal", "format.sponge",
                "nbt.editor_roundtrip", "entities.panel_ops",
                "util.drain", "world.sky_clock", "chat.number_grouping", "cmd.refusals_and_sys_answers",
                "sys.report", "alias.basic", "perm.check", "chunk.load", "mods.many_blocks",
                "pack.installed", "axiom.compare", "face.table", "fps.ui_open_vs_shut",
                "jobs.monitor_live", "doc.tree", "capabilities.force_place",
                "mcp.propose_ghost_apply_and_reject", "gen.ai_llm_watchtower", "settings.ai_provider_key",
                "ui.style_editor_recolors", "gui.mask_panel_via_packet", "gizmo.ring_rotate",
                "mouse.brush_stroke", "camera.t_teleports_player", "views.saved_view_round_trip",
                "keys.ctrl_z_undoes", "viewport.cursor_ray_on_cursor", "window.animated_rebuild",
                "palette.pick_block", "annotations.pin_and_draw", "settings.pages_apply",
                "creative.hotbar_history", "row.brush.smooth"
        };
        Set<EditorTestPlan.Suite> allSuites = java.util.EnumSet.allOf(EditorTestPlan.Suite.class);
        for (String name : sampleCases) {
            assertTrue(EditorTestPlan.matchesAnySuite(name, allSuites),
                    "Case prefix must belong to at least one suite: " + name);
        }
    }
}
