package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.EditCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.FaceTableCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.HistoryCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.MultiPlayerCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SameBlockCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.LastToolEditCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.LightFillCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.LightPlacementCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.VanillaParityCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.PatternMaskCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SelectionCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.AliasArgCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.MacroCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.ServerBuildCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.VanillaRunCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.ChatVariableCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.BlockEntityPolicyCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.AiRunnerCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.GoldenRunCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.AxiomCompareCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.ChunkLoadCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.CommandCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.CommandRootCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.DocTreeCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.McpCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.ModBlockCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.LandProtectionCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.PermissionCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.VersionCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.ResourcePackCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.UtilCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.BrushCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.ClipboardCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.EntityCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.FormatCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.GenCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.ObjectCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.SlopeCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.PathCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.SchemCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.SymmetryCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.ToolCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.ToolSweepCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.ClientStateCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.KeyCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.WindowValueCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.UiCases;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.CASES;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.Case;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.Level;

/**
 * Central case registry, level classification, and deterministic execution order
 * for {@link EditorInteractionTestHarness}.
 */
final class HarnessRegistry {
    private HarnessRegistry() {}

    /** The contract checks (see {@link Level}). */
    static final String[] CONTRACT_CASES = {
        "commands.documented_paths_parse", "ui.icons_load", "ui.activities_cover_panels", "commands.gui_buttons_parse",
        "help.covers_every_command", "help.bare_equals_help"
    };

    /** The cases that drive the UI (see {@link Level}). */
    static final String[] E2E_CASES = {
        "gizmo.extrude_carve", "gizmo.drag_move_negative", "gizmo.drag_face_contract", "gizmo.drag_extrude", "gizmo.no_tool_drag_moves", "gizmo.no_tool_face_extrudes", "gizmo.alt_drag_stacks", "mouse.box_select_drag", "mouse.box_select_second", "mouse.box_face_resize", "mouse.face_extrudes", "mouse.arrow_moves", "mouse.arrow_moves_up_over_itself", "mouse.ring_turns", "mouse.ring_turn_keeps_round_it", "mouse.undo_puts_selection_back", "mouse.handle_menu_and_click", "mouse.brush_stroke", "mouse.control_schemes", "mouse.shape_click", "mouse.eyedropper_and_click_replace", "mouse.eyedropper_takes_state",
        "clipboard.paste_at_preview", "camera.editor_cam_moves_view", "selection.magic_select_exact",
        "world.properties_panel", "world.time_field", "world.tick_box_steady", "ui.every_panel_and_modal_opens",
        "ui.window_stack_and_escape", "ui.permission_lock_gate", "ui.tutorial_parts_and_callout", "ui.toolset_launcher", "gizmo.entity_editor_sync",
        "ui.side_buttons_follow_docks", "ui.dock_follows_active_tab", "ui.quick_brush_options_only", "ui.quick_tool_options_only", "ui.brush_picker", "ui.sculpt_tile_after_sweep", "ui.path_keeps_line_modes", "ui.tile_after_quiet_off", "ui.feature_tool", "ui.structure_tool", "ui.text_tool", "ui.palette_hub", "ui.tool_groups", "ui.pattern_bar", "ui.material_typed", "ui.splitter_keeps_right_bar", "camera.t_teleports_player",
        "biome.panel_picks_biome", "annotations.pin_and_draw", "palette.pick_block", "world.block_rules", "world.all_rules_covered",
        "world.capability_tiles", "world.slice_rules", "world.sky_clock", "world.bed_detail", "world.farm_detail",
        "world.mob_detail", "tool.clentaminator", "window.animated_rebuild", "tool.superpickaxe_area",
        "ui.style_editor_recolors", "keys.ctrl_z_undoes", "keys.r_rotates_clipboard", "keys.ctrl_c_ctrl_v",
        "schem.browser_thumbnail", "schem.rich_thumbnail", "tool.paste_place_click", "clip.history_modal",
        "settings.ai_provider_key", "settings.pages_apply", "creative.hotbar_history", "tools.click_replace",
        "tools.sculpt_mode", "tools.sculpt_keeps_states", "settings.survives_resize", "ui.modals_follow_resize", "ui.responsive_and_viewport_bar", "ui.palette_fits_small_screen", "ui.statusbar_fits_small_screen",
        "brush.stroke_follows_ground", "gizmo.ring_rotate", "viewport.cursor_ray_on_cursor", "jobs.monitor_live", "jobs.cancel_takes_back"
    };

    /** A case's level. */
    static Level levelOf(String name) {
        if (Arrays.asList(CONTRACT_CASES).contains(name)) return Level.CONTRACT;
        if (Arrays.asList(E2E_CASES).contains(name) || name.startsWith("row.")) return Level.E2E;
        return Level.INTEGRATION;
    }

    /** Every case, in the order the harness runs them (cases are defined in the *Cases files by domain). */
    static final String[] RUN_ORDER = {
        "brush.sphere",
        "shape.sphere",
        "shape.cylinder",
        "shape.dir_and_scale",
        "selection.set",
        "selection.walls",
        "brush.replace_mask",
        "selection.stack",
        "selection.move",
        "tool.tree",
        "brush.raise",
        "selection.expand",
        "selection.clone",
        "brush.flatten",
        "brush.paint",
        "brush.scatter", "brush.scatter_every_cell",
        "shape.hollow_sphere",
        "shape.torus",
        "sync.selection_s2c",
        "clipboard.copy_paste",
        "clipboard.rotate",
        "util.drain",
        "util.replacenear",
        "util.removeabove",
        "gizmo.rotate_inplace",
        "gizmo.flip_inplace",
        "edit.rotate_flip_and_box_override",
        "edit.reads_after_earlier_edits",
        "clipboard.apply_hollow",
        "clipboard.history_undo",
        "clipboard.waits_for_edits",
        "clipboard.apply_center",
        "clipboard.slots_rotate_axis_flip_paste_opts",
        "clipboard.paste_part_and_biomes",
        "clipboard.paste_where_i_stood",
        "clipboard.paste_needs_a_preview",
        "clipboard.stored_panel", "clipboard.mask_and_fill", "clipboard.drop_ground", "clipboard.random_stamp",
        "gizmo.extrude_out",
        "gizmo.extrude_carve",
        "gizmo.drag_move_negative",
        "gizmo.drag_face_contract",
        "gizmo.drag_extrude", "gizmo.no_tool_drag_moves", "gizmo.no_tool_face_extrudes", "gizmo.alt_drag_stacks", "mouse.box_select_drag", "mouse.box_select_second", "mouse.box_face_resize", "mouse.face_extrudes", "mouse.arrow_moves", "mouse.arrow_moves_up_over_itself", "mouse.ring_turns", "mouse.ring_turn_keeps_round_it", "mouse.undo_puts_selection_back", "mouse.handle_menu_and_click", "mouse.brush_stroke", "mouse.control_schemes", "mouse.shape_click", "mouse.eyedropper_and_click_replace", "mouse.eyedropper_takes_state",
        "schem.worldedit_interop",
        "state.paste_keeps_facing",
        "state.undo_restores_facing",
        "state.rotate_turns_facing",
        "state.rotate_all_properties",
        "state.flip_all_properties",
        "state.flip_y_slab",
        "history.snapshot_keeps_state",
        "clipboard.preview_follows_load",
        "clipboard.paste_at_preview",
        "schem.export_to_worldedit",
        "blockentity.undo_keeps_chest",
        "blockentity.copy_paste_chest",
        "blockentity.rotate_keeps_chest",
        "blockentity.nbt_keeps_chest",
        "blockentity.schem_roundtrip_chest",
        "blockentity.worldedit_reads_chest",
        "physics.off_by_default",
        "physics.toggle_on_falls",
        "physics.off_keeps_supports",
        "commands.documented_paths_parse",
        "world.relight_loaded_scope",
        "tool.deltree_click",
        "tool.cycler_click",
        "tool.repl_pick_and_place",
        "edit.jobs_apply_in_order",
        "edit.bad_biome_frees_slot",
        "tool.lrbuild_far_right",
        "tool.lrbuild_far_left",
        "tool.compass_far_jump",
        "wand.far_pos1",
        "edit.paste_waits_for_set",
        "camera.editor_cam_moves_view",
        "camera.chunks_follow_camera",
        "camera.plain_backdrop",
        "viewport.reach_and_zoom",
        "selection.magic_select_exact", "selection.connected_options",
        "world.properties_panel",
        "world.time_field",
        "world.tick_box_steady",
        "ui.every_panel_and_modal_opens",
        "ui.window_stack_and_escape",
        "ui.permission_lock_gate",
        "ui.tutorial_parts_and_callout",
        "ui.toolset_launcher",
        "gizmo.entity_editor_sync",
        "ui.icons_load",
        "ui.activities_cover_panels",
        "ui.side_buttons_follow_docks",
        "ui.dock_follows_active_tab",
        "ui.quick_brush_options_only",
        "ui.quick_tool_options_only",
        "ui.brush_picker",
        "ui.sculpt_tile_after_sweep",
        "ui.path_keeps_line_modes",
        "ui.tile_after_quiet_off",
        "ui.feature_tool",
        "ui.structure_tool",
        "ui.text_tool",
        "ui.palette_hub", "ui.tool_groups",
        "ui.pattern_bar",
        "ui.material_typed",
        "ui.splitter_keeps_right_bar",
        "commands.gui_buttons_parse",
        "gui.mask_panel_via_packet",
        "block.state_flip_and_sign",
        "tool.symmetry_mirrors_shape",
        "camera.t_teleports_player",
        "views.saved_view_round_trip",
        "tool.text_places_letters",
        "tool.biome_paint_undo",
        "biome.panel_picks_biome",
        "edit.replace_exact_and_type",
        "pattern.seed_repeats",
        "mask.brightness_rooms",
        "mask.tags_in_edit_and_palette",
        "selection.lasso_triangle",
        "selection.filter_mask",
        "selection.filter_as_in_the_world_block",
        "selection.filter_as_in_the_world_neighbour",
        "selection.filter_as_in_the_world_surface",
        "selection.filter_as_in_the_world_far",
        "selection.filter_as_in_the_world_state",
        "selection.filter_as_in_the_world_biome",
        "selection.filter_as_in_the_world_expression",
        "selection.filter_as_in_the_world_light",
        "history.timeline_jump",
        "annotations.pin_and_draw",
        "palette.pick_block",
        "brush.script_disc",
        "brush.blend_seam",
        "selection.freehand_paint",
        "clipboard.scale_up",
        "edit.autoshade_cube",
        "edit.palette_replace",
        "brush.weld_holes",
        "edit.distort_wall",
        "tool.path_curve",
        "object.move_keeps_state_and_undoes",
        "object.scan_splits_a_wood",
        "object.acts_on_all_trees",
        "object.shape_keeps_field",
        "edit.shatter_block",
        "display.place_remove_undo",
        "display.rotate_selection",
        "tool.symmetry_rotate4",
        "tool.symmetry_slices", "tool.symmetry_turns_stairs4", "tool.symmetry_turns_stairs8", "tool.symmetry_turns_corner8",
        "tool.symmetry_turns_corner_back8", "tool.symmetry_turns_stairs5", "tool.symmetry_turns_ring_out_brush",
        "tool.symmetry_turns_ring_in_brush", "tool.symmetry_turns_sign8", "tool.symmetry_turns_sign5",
        "tool.symmetry_turns_log8", "tool.symmetry_turns_door8",
        "tool.symmetry_mirror_states", "tool.symmetry_rings", "tool.symmetry_panel",
        "capabilities.reach_replace_angel_tinker",
        "capabilities.force_place",
        "world.block_rules",
        "world.all_rules_covered",
        "world.capability_tiles",
        "world.slice_rules",
        "world.sky_clock",
        "world.bed_detail",
        "world.farm_detail",
        "world.mob_detail",
        "tool.clentaminator",
        "window.animated_rebuild",
        "capabilities.bulldozer_fastplace",
        "capabilities.no_clip",
        "capabilities.phantom",
        "capabilities.no_updates",
        "mask.we_offset_gmask",
        "mask.we_space_and_surface",
        "pattern.we_state_random_tag",
        "mask.we_biome_expr_state",
        "brush.melt_rounds_cube",
        "brush.roughen_remove_add",
        "brush.fluid_ball",
        "brush.freehand_draw_joins",
        "sel.trim_to_blocks",
        "gen.vanilla_feature",
        "gen.vanilla_structure",
        "brush.feature_forest",
        "tool.stacker",
        "edit.snowsmooth",
        "tool.range_tracemask",
        "fawe.lay_and_recursive",
        "fawe.target_stencil_pull",
        "brush.gravity_clipboard_fall",
        "gen.flora_and_forest",
        "gen.pumpkins",
        "brush.catenary_hangs",
        "brush.surfacespline_on_ground",
        "gen.image_dithered",
        "gen.image_for_a_map",
        "gen.image_in_blocks",
        "brush.sweep_clipboard",
        "brush.image_paints_ground",
        "brush.shatter_cracks",
        "util.confirm_over_limit",
        "schem.loadall_random_paste",
        "clip.lazycopy_reads_at_paste",
        "brush.secondary_left_click",
        "brush.item_hoe_tills",
        "schem.code_install",
        "brush.scroll_size",
        "brush.transform_and_smask",
        "util.gsmask_gtransform",
        "history.rollback_radius",
        "util.gtexture_color",
        "util.perf_side_effects",
        "history.list_find",
        "brush.save_load", "brush.command_places", "brush.commands_use_looked_at", "commands.macro_root_plays",
        "mask.fawe_adjacent_angle_yaxis",
        "pattern.fawe_cycle_offset_typeswap",
        "pattern.fawe_shade_biome_radius", "pattern.offhand_and_pos1",
        "pattern.biome_pattern_hotbar_mask",
        "brush.spline_joins_shapes",
        "util.setlight_undo",
        "help.covers_every_command",
        "help.bare_equals_help",
        "history.undo_big_chunk_edit",
        "history.undo_through_selection",
        "light.fast_matches_vanilla",
        "edit.section_fill",
        "edit.section_fill_undo",
        "light.sphere_matches_vanilla",
        "light.place_meets_target",
        "edit.row_matches_vanilla_fill",
        "edit.gradient_and_scatter",
        "chat.number_grouping",
        "chat.pos_feedback_order",
        "cmd.refusals_and_sys_answers",
        "schem.move_to_folder",
        "tool.modelling_surfaces",
        "fawe.blob_surface_command",
        "gen.ores_in_stone",
        "fawe.featureplacer",
        "util.timeout_stops_generate",
        "gen.heightmap_image_and_brush",
        "edit.deform_moves_blocks",
        "util.extinguish",
        "sel.toggleeditwand_report",
        "history.snap_select_restore",
        "brush.fillgaps_fills_inside_corner",
        "brush.stroke_follows_ground",
        "ghost.matches_placed",
        "builder.ghosts_match",
        "gizmo.ring_rotate",
        "tool.superpickaxe_area",
        "util.placement_pos1",
        "edit.update_shapes",
        "ui.style_editor_recolors",
        "keys.ctrl_z_undoes",
        "keys.r_rotates_clipboard",
        "keys.ctrl_c_ctrl_v",
        "physics.gui_op_toggles",
        "selection.union_fills_only_boxes",
        "edit.regen_restores_terrain",
        "mask.gmask_limits_set",
        "schem.browser_thumbnail",
        "schem.rich_thumbnail",
        "tool.paste_place_click",
        "schem.browser_folders_search",
        "schem.browser_folder_pick",
        "schem.browser_spaced_name",
        "schem.browser_roundtrip",
        "schem.browser_delete",
        "schem.cli_roundtrip",
        "tool.biome",
        "entities.panel_ops",
        "nbt.editor_roundtrip",
        "clip.history_modal",
        "history.block_rollback_rerun",
        "gen.maze_quarters_round_pond",
        "gen.maze_in_cylinder_selection",
        "gen.maze_three_levels",
        "gen.maze_seed_and_doors",
        "gen.maze_under_mask",
        "gen.maze_preview_is_the_maze",
        "gen.maze_hard_ladders_goal",
        "bench.maze_panel_shot",
        "gen.maze_pattern_walls",
        "gen.maze_round_cut_by_mask",
        "gen.maze_preview_cut_shape",
        "gen.maze_solution_path",
        "gen.maze_solution_path_levels",
        "gen.maze_preview_off_thread",
        "gen.maze_big_server_ticks",
        "gen.maze_pick_way",
        "gen.maze_level_materials",
        "gen.ai_llm_watchtower",
        "settings.ai_provider_key",
        "settings.pages_apply",
        "creative.hotbar_history",
        "tools.click_replace",
        "tools.sculpt_mode",
        "tools.sculpt_keeps_states",
        "settings.survives_resize",
        "ui.modals_follow_resize",
        "ui.responsive_and_viewport_bar",
        "ui.palette_fits_small_screen",
        "ui.statusbar_fits_small_screen",

        "viewport.cursor_ray_on_cursor",
        "util.pregen",
        "jobs.monitor_live", "jobs.cancel_takes_back",
        "edit.busy_tick_budget",
        "edit.client_update_pacing",
    };

    static void buildCases() {
        CASES.clear();
        List<Case> defined = new ArrayList<>();
        BrushCases.add(defined);
        ToolCases.add(defined);
        SymmetryCases.add(defined);
        EditCases.add(defined);
        LightFillCases.add(defined);
        LightPlacementCases.add(defined);
        VanillaParityCases.add(defined);
        SchemCases.add(defined);
        ClipboardCases.add(defined);
        SelectionCases.add(defined);
        PatternMaskCases.add(defined);
        GenCases.add(defined);
        HistoryCases.add(defined);
        UtilCases.add(defined);
        UiCases.add(defined);
        CommandCases.add(defined);
        ClientStateCases.add(defined);
        MouseCases.add(defined);
        // every tool of the tools row, with the mouse: named from the row itself ("row.brush.smooth"), so they run after
        // RUN_ORDER in the order they are defined
        List<Case> sweep = new ArrayList<>();
        ToolSweepCases.add(sweep);
        EntityCases.add(sweep);
        VanillaRunCases.add(sweep);
        MacroCases.add(sweep);
        ServerBuildCases.add(sweep);
        WindowValueCases.add(sweep);
        KeyCases.add(sweep);
        ChunkLoadCases.add(sweep);
        CommandRootCases.add(sweep);
        AliasArgCases.add(sweep);
        ChatVariableCases.add(sweep);
        PermissionCases.add(sweep);
        LandProtectionCases.add(sweep);
        VersionCases.add(sweep);
        MultiPlayerCases.add(sweep);
        SameBlockCases.add(sweep);
        LastToolEditCases.add(sweep);
        ObjectCases.add(sweep);
        SlopeCases.add(sweep);
        PathCases.add(sweep);
        BlockEntityPolicyCases.add(sweep);
        AiRunnerCases.add(sweep);
        GoldenRunCases.add(sweep);
        DocTreeCases.add(sweep);
        FormatCases.add(sweep);
        FaceTableCases.add(sweep);
        AxiomCompareCases.add(sweep);
        ResourcePackCases.add(sweep);
        ModBlockCases.add(sweep);
        McpCases.add(sweep);
        defined.addAll(sweep);
        Map<String, Case> byName = new HashMap<>();
        for (Case c : defined) {
            if (byName.put(c.name(), c) != null) throw new IllegalStateException("case defined twice: " + c.name());
        }
        for (String n : RUN_ORDER) {
            Case c = byName.remove(n);
            if (c == null) throw new IllegalStateException("RUN_ORDER names a case nobody defines: " + n);
            CASES.add(c);
        }
        for (Case c : sweep) CASES.add(byName.remove(c.name()));
        if (!byName.isEmpty()) throw new IllegalStateException("cases missing from RUN_ORDER: " + byName.keySet());
        for (String[] list : new String[][]{CONTRACT_CASES, E2E_CASES}) {
            for (String n : list) {
                if (!Arrays.asList(RUN_ORDER).contains(n)) throw new IllegalStateException("a level lists a case RUN_ORDER doesn't: " + n);
            }
        }
        CASES.sort(Comparator.comparing(c -> levelOf(c.name())));   // level by level, RUN_ORDER inside (a stable sort)
    }
}
