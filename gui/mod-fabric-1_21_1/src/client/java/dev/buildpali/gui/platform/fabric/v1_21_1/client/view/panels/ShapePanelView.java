package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.integration.ShapeCommandHelper;
import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

public class ShapePanelView {

    private static String currentGenType = "ore";
    /** The maze tool's folded groups: levels, paths, ways in and out, seed and preview (their titles' keys). */
    static final String[] MAZE_SECTIONS = {
        "gui.panel.gen.maze_sec_levels", "gui.panel.gen.maze_sec_paths", "gui.panel.gen.maze_sec_ways", "gui.panel.gen.maze_sec_seed" };

    /** Opens the maze tool's group {@code index} (0 levels, 1 paths, 2 ways, 3 seed) and shuts the others; -1 shuts all. */
    public static void showMazeSection(int index) {
        for (int i = 0; i < MAZE_SECTIONS.length; i++) setFold("maze", Text.translatable(MAZE_SECTIONS[i]).getString(), i == index);
    }

    /** Shows one generator (ore, noise, caves, maze) in the operations panel's generate section. */
    public static void showGenerator(String type) {
        currentGenType = type;
    }
    private static String currentGenOreMaterial = "iron_ore";
    private static int currentGenOreSize = 8;
    private static int currentGenOreCount = 16;
    private static String currentGenNoiseType = "perlin";
    private static double currentGenNoiseScale = 0.05;
    private static double currentGenCavesThreshold = 0.5;
    private static boolean objectCopyMode = false;

    /**
     * The shape stamp's own options - hollow or not, radius, material - without choosing the shape. The quick tools
     * show just this under the shape you picked; the studio's shape panel puts the shape choice above it.
     */
    public static void buildShapeOptions(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        String cur = st.shapePreviewType == null || st.shapePreviewType.isBlank() ? "sphere" : st.shapePreviewType;
        String bare = bareShape(cur);
        content.child(infoLabel(Text.translatable("gui.panel.shape." + bare).getString()));
        shapeChoice(content, onRebuild);
        // the hollow variant: an "h" before the shape's name, on and off (the server reads hsphere and the like)
        content.child(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ModernUiKit.pillSwitchRow(
            Text.translatable("gui.panel.shape.hollow_toggle").getString(),
            "panel.shape.hollow",
            () -> {
                String t = st.shapePreviewType == null || st.shapePreviewType.isBlank() ? "sphere" : st.shapePreviewType;
                return t.startsWith("h") && !t.equals("hollow");
            },
            hollowOn -> {
                String t = st.shapePreviewType == null || st.shapePreviewType.isBlank() ? "sphere" : st.shapePreviewType;
                boolean currentlyHollow = t.startsWith("h") && !t.equals("hollow");
                if (currentlyHollow == hollowOn) return;
                st.shapePreviewType = hollowOn ? "h" + t : t.substring(1);
                GhostPreviewRenderer.invalidateCache();
                st.showToast(Text.translatable("gui.panel.shape.hollow_toast", st.shapePreviewType).getString(), false);
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable("gui.panel.shape.hollow_toggle")));
        shapeOptionsRest(content, onRebuild);
    }

    /** The nine shapes as square icon toggles, for the panels that pick the shape themselves (the tools dock has a button for each). */
    public static void shapeChoice(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        String cur = st.shapePreviewType == null || st.shapePreviewType.isBlank() ? "sphere" : st.shapePreviewType;
        String bare = cur.startsWith("h") && !cur.equals("hollow") ? cur.substring(1) : cur;
        Identifier[] shapeIcons = {
            GuiIconResources.SPHERE, GuiIconResources.DOME, GuiIconResources.CYLINDER,
            GuiIconResources.CONE, GuiIconResources.PYRAMID, GuiIconResources.ELLIPSOID,
            GuiIconResources.TORUS, GuiIconResources.CUBE, GuiIconResources.CIRCLE
        };
        FlowLayout types = iconGrid(3);
        for (int i = 0; i < SHAPE_TYPES.length; i++) {
            final String t = SHAPE_TYPES[i];
            types.child(w(squareToggleBtn(shapeIcons[i], 22, "panel.shape.type." + t,
                Text.translatable("gui.panel.shape." + t), () -> t.equals(bare), b -> {
                    boolean hollow = st.shapePreviewType != null && st.shapePreviewType.startsWith("h") && !st.shapePreviewType.equals("hollow");
                    st.shapePreviewType = hollow ? "h" + t : t;
                    if ("shape".equals(st.activeTool)) st.activateShapeTool(st.shapePreviewType, st.shapePreviewMaterial, st.shapePreviewRadius, st.shapePreviewHeight);
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                })));
        }
        content.child(types);
    }

    private static void shapeOptionsRest(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(buildSliderRow(Text.translatable("gui.panel.shape.radius").getString(), 1, 50,
                Math.max(1, st.shapePreviewRadius), v -> {
            st.shapePreviewRadius = v;
            GhostPreviewRenderer.invalidateCache();
        }));

        content.child(MaterialFieldView.create());
        SymmetryToolPanelView.buildSymmetrySection(content, onRebuild);
    }

    /** The shape without its hollow "h" ("hsphere" -> "sphere"); sphere when none is set. */
    public static String bareShape(String type) {
        String cur = type == null || type.isBlank() ? "sphere" : type;
        return cur.startsWith("h") && !cur.equals("hollow") ? cur.substring(1) : cur;
    }

    static final String[] SHAPE_TYPES = { "sphere", "dome", "cylinder", "cone", "pyramid", "ellipsoid", "torus", "cuboid", "circle" };

    /** The quick tools' shape button: the shape tool, armed with the shape last picked. */
    public static void armShapeTool() {
        EditorState st = EditorState.get();
        st.activateShapeTool(st.shapePreviewType == null || st.shapePreviewType.isBlank() ? "sphere" : st.shapePreviewType,
            st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial,
            Math.max(1, st.shapePreviewRadius), st.shapePreviewHeight);
        GhostPreviewRenderer.invalidateCache();
    }

    /** "gen feature|structure <id> x y z" — on top of the block looked at, else at the player's feet. */
    public static String vanillaGenCommand(String kind, String id) {
        String cmd = "gen " + kind + " " + CommandContextHelper.sanitizeCommandToken(id.isBlank() ? "minecraft:fancy_oak" : id.trim());
        var target = CommandContextHelper.getCrosshairTarget();
        if (target != null) cmd += " " + target.getX() + " " + (target.getY() + 1) + " " + target.getZ();
        return cmd;
    }

    /**
     * The generators that work where you aim (ore, noise, caves, maze), as a section of the operations panel. Trees and
     * vanilla features and structures are the feature and structure tools.
     */
    public static void buildGenerateSection(FlowLayout content, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.gen.header").getString()));

        content.child(infoLabel(Text.translatable("gui.panel.gen.type").getString()));
        // the maze is a tool of its own (the left tool row), with the world in view for its preview
        String[] genTypes = { "ore", "noise", "caves" };
        String[] genKeys = { "gui.panel.gen.ore", "gui.panel.gen.noise", "gui.panel.gen.caves" };
        Identifier[] genIcons = { GuiIconResources.ORE, GuiIconResources.NOISE, GuiIconResources.CAVE };
        FlowLayout genTypeRow = iconRow(3);
        for (int i = 0; i < genTypes.length; i++) {
            final String gt = genTypes[i];
            genTypeRow.child(w(squareToggleBtn(genIcons[i], 22, "panel.gen.type." + gt,
                Text.translatable(genKeys[i]), () -> gt.equals(currentGenType), b -> {
                    currentGenType = gt;
                    if (onRebuild != null) onRebuild.run();
                })));
        }
        content.child(genTypeRow);

        content.child(separator());
        switch (currentGenType) {
            case "ore" -> {
                content.child(infoLabel(Text.translatable("gui.panel.gen.ore_material").getString()));
                var oreBox = Components.textBox(Sizing.fill(100), currentGenOreMaterial);
                oreBox.onChanged().subscribe(v -> currentGenOreMaterial = (v == null || v.isBlank()) ? "iron_ore" : v.trim());
                content.child(w(oreBox));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.ore_size").getString(), 1, 32, currentGenOreSize, v -> currentGenOreSize = v));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.ore_count").getString(), 1, 64, currentGenOreCount, v -> currentGenOreCount = v));
                FlowLayout oreRow = iconRow(3);
                oreRow.child(w(squareIconBtn(GuiIconResources.CHECK, 22, "panel.gen.ore.run",
                    Text.translatable("gui.panel.gen.btn_ore"),
                    b -> GenCommandHelper.sendGenOreCommand(currentGenOreMaterial, currentGenOreSize, currentGenOreCount))));
                content.child(oreRow);
            }
            case "noise" -> {
                content.child(infoLabel(Text.translatable("gui.panel.gen.noise_type").getString()));
                String[] noises = { "perlin", "simplex", "voronoi" };
                content.child(optionChips(noises, nIdx -> currentGenNoiseType = noises[nIdx]));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.noise_scale").getString(), 1, 50, (int)(currentGenNoiseScale * 100), v -> currentGenNoiseScale = v / 100.0));
                FlowLayout noiseRow = iconRow(3);
                noiseRow.child(w(squareIconBtn(GuiIconResources.CHECK, 22, "panel.gen.noise.run",
                    Text.translatable("gui.panel.gen.btn_noise"),
                    b -> GenCommandHelper.sendGenNoiseCommand(currentGenNoiseType, currentGenNoiseScale))));
                content.child(noiseRow);
            }
            case "caves" -> {
                content.child(infoLabel(Text.translatable("gui.panel.gen.caves_threshold").getString()));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.caves_threshold").getString(), 1, 10, (int)(currentGenCavesThreshold * 10), v -> currentGenCavesThreshold = v / 10.0));
                FlowLayout cavesRow = iconRow(3);
                cavesRow.child(w(squareIconBtn(GuiIconResources.CHECK, 22, "panel.gen.caves.run",
                    Text.translatable("gui.panel.gen.btn_caves"),
                    b -> GenCommandHelper.sendGenCavesCommand(currentGenCavesThreshold))));
                content.child(cavesRow);
            }
        }

    }

    /**
     * The maze tool's options (the left tool column): material, size, shape and difficulty first, with the preview and
     * Generate, then the details. A left click in the world generates too.
     */
    public static void buildMazeOptions(FlowLayout content, Runnable onRebuild) {
        // ---- what most mazes need: material, Generate, size, shape, difficulty
        // the material every tool shares: its bar, its text, the pattern editor
        content.child(MaterialFieldView.create());
        // what a left click in the world does too
        FlowLayout genRow = iconRow(3);
        genRow.child(w(squareIconBtn(GuiIconResources.CHECK, 22, "panel.gen.maze.run",
            Text.translatable("gui.panel.gen.btn_maze"),
            b -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.generate())));
        content.child(genRow);
        content.child(buildSliderRow(Text.translatable("gui.panel.gen.maze_corridor").getString(), 1, 10, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.room, v -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.room = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.gen.maze_wall").getString(), 1, 10, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.wall, v -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.wall = v));
        // the outline: the selection itself, or a round, half or quarter round one fitted into it
        content.child(infoLabel(Text.translatable("gui.panel.gen.maze_shape").getString()));
        String[] shapes = { "rect", "circle", "half", "quarter" };
        Identifier[] shapeIcons = { GuiIconResources.CUBE, GuiIconResources.CIRCLE, GuiIconResources.DOME, GuiIconResources.WEDGE };
        FlowLayout mazeShapeRow = iconRow(3);
        for (int i = 0; i < shapes.length; i++) {
            final String sh = shapes[i];
            mazeShapeRow.child(w(squareToggleBtn(shapeIcons[i], 22, "panel.gen.maze.shape." + sh,
                Text.translatable("gui.maze.shape." + sh),
                () -> sh.equals(dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.shape),
                b -> {
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.shape = sh;
                    if (onRebuild != null) onRebuild.run();
                })));
        }
        content.child(mazeShapeRow);
        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.shape.equals("half") || dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.shape.equals("quarter")) {
            content.child(infoLabel(Text.translatable("gui.panel.gen.maze_aim").getString()));
        }
        // difficulty: fills in the algorithm, loops and ways up that are left as they were
        content.child(infoLabel(Text.translatable("gui.panel.gen.maze_difficulty").getString()));
        String[] diffs = { "", "easy", "normal", "hard" };
        String[] diffLabels = new String[diffs.length];
        for (int i = 0; i < diffs.length; i++) diffLabels[i] = Text.translatable("gui.maze.difficulty." + (diffs[i].isEmpty() ? "none" : diffs[i])).getString();
        content.child(optionChips(diffLabels, java.util.Arrays.asList(diffs).indexOf(dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.difficulty), dIdx -> {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.difficulty = diffs[dIdx];
            if (onRebuild != null) onRebuild.run();
        }));
        // what the preview's maze changed from the settings (an algorithm that needs a full box, ladders on curved walls,
        // rooms the selection's shape cuts off), as it changes
        content.child(liveInfoLabel(dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview::notice));

        // ---- the rest in four groups, each folded until opened (one open fits the screen with the above)
        FlowLayout more = io.wispforest.owo.ui.container.Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        // levels: floors stacked in the selection's height (3 blocks each), how many rooms go up, and how
        more.child(sectionHeader(Text.translatable(MAZE_SECTIONS[0]).getString()));
        more.child(buildSliderRow(Text.translatable("gui.panel.gen.maze_levels").getString(), 1, 8, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.levels, v -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.levels = v));
        more.child(buildSliderRow(Text.translatable("gui.panel.gen.maze_up").getString(), 0, 100, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.up, v -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.up = v));
        String[] climbs = { "scaffolding", "ladder" };
        String[] climbLabels = { Text.translatable("gui.maze.climb.scaffolding").getString(), Text.translatable("gui.maze.climb.ladder").getString() };
        more.child(optionChips(climbLabels, java.util.Arrays.asList(climbs).indexOf(dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.climb), cIdx -> {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.climb = climbs[cIdx];
            if (onRebuild != null) onRebuild.run();
        }));
        // each level's wall material, bottom up ("stone_bricks/mossy_stone_bricks"); blank: the material above for all
        more.child(infoLabel(Text.translatable("gui.panel.gen.maze_level_materials").getString()));
        var levelMatBox = Components.textBox(Sizing.fill(100), dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.levelMaterials);
        levelMatBox.onChanged().subscribe(v -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.levelMaterials = v == null ? "" : v.trim());
        more.child(w(levelMatBox));
        // paths: every algorithm the command takes, doorway width, loops
        more.child(sectionHeader(Text.translatable(MAZE_SECTIONS[1]).getString()));
        String[] algos = dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.GeneratePanelState.GEN_MAZE_ALGO_IDS;
        String[] algoLabels = dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.GeneratePanelState.getGenMazeAlgoLabels();
        int algoAt = java.util.Arrays.asList(algos).indexOf(dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.algo.equals("backtracker") ? "dfs" : dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.algo);
        more.child(optionChips(algoLabels, algoAt, aIdx -> {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.algo = algos[aIdx];
            if (onRebuild != null) onRebuild.run();
        }));
        more.child(buildSliderRow(Text.translatable("gui.panel.gen.maze_door").getString(), 1, 10, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.door, v -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.door = v));
        more.child(buildSliderRow(Text.translatable("gui.panel.gen.maze_braid").getString(), 0, 100, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.braid, v -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.braid = v));
        // ways in and out: blank = one at random, a count, or places (n,e,s,w,ne..., 45d, X/Z, in, 3:n); the goal; the path
        more.child(sectionHeader(Text.translatable(MAZE_SECTIONS[2]).getString()));
        more.child(infoLabel(Text.translatable("gui.panel.gen.maze_ways_hint").getString()));
        var waysBox = Components.textBox(Sizing.fill(100), dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.ways);
        waysBox.onChanged().subscribe(v -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.ways = v == null ? "" : v.trim());
        more.child(w(waysBox));
        FlowLayout waysActions = iconRow(3);
        waysActions.child(w(squareIconBtn(GuiIconResources.CENTER, 22, "panel.gen.maze.ways_aim",
            Text.translatable("gui.panel.gen.maze_ways_aim"), b -> {
                var aimed = dev.buildpali.gui.integration.CommandContextHelper.getCrosshairTarget();
                if (aimed == null) return;
                String place = aimed.getX() + "/" + aimed.getZ();
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.ways = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.ways.isEmpty() || dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.ways.matches("\\d+")
                    ? place : dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.ways + "," + place;
                if (onRebuild != null) onRebuild.run();
            })));
        waysActions.child(w(squareToggleBtn(GuiIconResources.MAGIC, 22, "panel.gen.maze.ways_pick",
            Text.translatable(dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.pickingWay ? "gui.panel.gen.maze_ways_pick_cancel" : "gui.panel.gen.maze_ways_pick"),
            () -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.pickingWay, b -> {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.pickingWay = !dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.pickingWay;
                if (onRebuild != null) onRebuild.run();
            })));
        more.child(waysActions);
        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.levels > 1) {
            // which level a picked way in opens on
            String[] levelLabels = new String[dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.levels];
            for (int i = 0; i < levelLabels.length; i++) levelLabels[i] = Text.translatable("gui.maze.level", String.valueOf(i + 1)).getString();
            more.child(optionChips(levelLabels, Math.min(dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.pickLevel, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.levels - 1), lIdx -> {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.pickLevel = lIdx;
                if (onRebuild != null) onRebuild.run();
            }));
        }
        // a block in the room farthest from the way in, and one along the way from there out (blank: none)
        more.child(infoLabel(Text.translatable("gui.panel.gen.maze_goal").getString()));
        var goalBox = Components.textBox(Sizing.fill(100), dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.goal);
        goalBox.onChanged().subscribe(v -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.goal = v == null ? "" : v.trim());
        more.child(w(goalBox));
        more.child(infoLabel(Text.translatable("gui.panel.gen.maze_path").getString()));
        var pathBox = Components.textBox(Sizing.fill(100), dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.path);
        pathBox.onChanged().subscribe(v -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.path = v == null ? "" : v.trim());
        more.child(w(pathBox));
        // to the nearest way out, or to the first way in
        String[] pathTo = { Text.translatable("gui.maze.path.nearest").getString(), Text.translatable("gui.maze.path.first").getString() };
        more.child(optionChips(pathTo, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.pathFirst ? 1 : 0, pIdx -> {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.pathFirst = pIdx == 1;
            if (onRebuild != null) onRebuild.run();
        }));
        // seed and preview: a seed builds the same maze again; blank for a new one each time
        more.child(sectionHeader(Text.translatable(MAZE_SECTIONS[3]).getString()));
        more.child(infoLabel(Text.translatable("gui.panel.gen.maze_seed").getString()));
        var seedBox = Components.textBox(Sizing.fill(100), dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.seed);
        seedBox.onChanged().subscribe(v -> { dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.seed = v == null ? "" : v.trim(); dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.seedTyped(); });
        more.child(w(seedBox));
        // the preview: shown on the selection while the tool is in hand
        FlowLayout previewRow = iconRow(3);
        previewRow.child(w(squareToggleBtn(GuiIconResources.EYE, 22, "panel.gen.maze.preview",
            Text.translatable(dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.on ? "gui.panel.gen.maze_preview_off" : "gui.panel.gen.maze_preview_on"),
            () -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.on, b -> {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.on = !dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.on;
                if (dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.on) dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.fixSeed();
                if (onRebuild != null) onRebuild.run();
            })));
        more.child(previewRow);
        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.on) more.child(infoLabel(Text.translatable("gui.panel.gen.maze_preview_note").getString()));
        foldSections(more, content, "maze", java.util.Collections.<String>emptySet(), onRebuild);
    }

    public static void buildObjectView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        WorldEditorPanelState s = WorldEditorPanelState.get();

        // 1. 객체 탐지 및 선택 (Detection & Select)
        content.child(sectionHeader(Text.translatable("gui.panel.object.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.object.select_desc").getString()));

        FlowLayout selectGrid = iconGrid(3);
        selectGrid.child(w(squareIconBtn(GuiIconResources.CENTER, 22, "panel.object.target",
            Text.translatable("gui.panel.object.target"), b -> SystemCommandHelper.sendObjectTargetCommand())));
        selectGrid.child(w(squareIconBtn(GuiIconResources.SEARCH, 22, "panel.object.scan",
            Text.translatable("gui.panel.object.scan"), b -> SystemCommandHelper.sendObjectScanCommand(15))));
        selectGrid.child(w(squareIconBtn(GuiIconResources.CHEVRON_LEFT, 22, "panel.object.prev",
            Text.translatable("gui.panel.object.prev"), b -> SystemCommandHelper.sendObjectPrevCommand())));
        selectGrid.child(w(squareIconBtn(GuiIconResources.CHEVRON_RIGHT, 22, "panel.object.next",
            Text.translatable("gui.panel.object.next"), b -> SystemCommandHelper.sendObjectNextCommand())));
        selectGrid.child(w(squareIconBtn(GuiIconResources.DESELECT, 22, "panel.object.deselect",
            Text.translatable("gui.panel.object.deselect"), b -> SystemCommandHelper.sendObjectDeselectCommand())));
        selectGrid.child(w(squareIconBtn(GuiIconResources.INFO, 22, "panel.object.info",
            Text.translatable("gui.panel.object.info"), b -> SystemCommandHelper.sendObjectInfoCommand())));
        content.child(selectGrid);

        // 2. 객체 이동 (Transform Move)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.move_header").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.object.step").getString(), 1, 32,
            s != null ? s.objMoveStep : 1, v -> { if (s != null) s.objMoveStep = v; }));

        content.child(leverRow(Text.translatable("gui.panel.object.copy").getString(),
            () -> objectCopyMode, v -> objectCopyMode = v));

        int step = s != null ? s.objMoveStep : 1;
        String moveLabel = Text.translatable("gui.panel.object.move").getString();
        String[] axisTokens = { "-X", "+X", "-Y", "+Y", "-Z", "+Z" };
        int[][] axisDeltas = { { -step, 0, 0 }, { step, 0, 0 }, { 0, -step, 0 }, { 0, step, 0 }, { 0, 0, -step }, { 0, 0, step } };
        FlowLayout moveRow = iconGrid(3);
        for (int i = 0; i < axisTokens.length; i++) {
            final int dx = axisDeltas[i][0], dy = axisDeltas[i][1], dz = axisDeltas[i][2];
            final String tok = axisTokens[i];
            var mBtn = Components.button(Text.literal(tok), b -> SystemCommandHelper.sendObjectMoveCommand(dx, dy, dz, objectCopyMode));
            size(mBtn, Sizing.fixed(22), Sizing.fixed(22));
            mBtn.renderer(EditorStyle.chip(false));
            mBtn.textShadow(false);
            w(mBtn).id("panel.object.move." + tok.toLowerCase());
            tooltip(mBtn, Text.literal(tok + " " + moveLabel));
            moveRow.child(w(mBtn));
        }
        content.child(moveRow);

        // 3. 회전 및 반전 (Rotate & Flip)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.rot_flip_header").getString()));
        FlowLayout rotFlipRow = iconRow(3);
        rotFlipRow.child(w(squareIconBtn(GuiIconResources.ROTATE, 22, "panel.object.rotate_90",
            Text.translatable("gui.panel.object.rotate_90"), b -> SystemCommandHelper.sendObjectRotateCommand(90))));
        rotFlipRow.child(w(squareIconBtn(GuiIconResources.AXIS_X, 22, "panel.object.flip_x",
            Text.translatable("gui.panel.object.flip_x"), b -> SystemCommandHelper.sendObjectFlipCommand("x"))));
        rotFlipRow.child(w(squareIconBtn(GuiIconResources.AXIS_Y, 22, "panel.object.flip_y",
            Text.translatable("gui.panel.object.flip_y"), b -> SystemCommandHelper.sendObjectFlipCommand("y"))));
        rotFlipRow.child(w(squareIconBtn(GuiIconResources.AXIS_Z, 22, "panel.object.flip_z",
            Text.translatable("gui.panel.object.flip_z"), b -> SystemCommandHelper.sendObjectFlipCommand("z"))));
        content.child(rotFlipRow);

        // 4. 복제 및 삭제 (Clone & Delete)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.manage_header").getString()));
        FlowLayout manageRow = iconRow(3);
        manageRow.child(w(squareIconBtn(GuiIconResources.CLIPBOARD, 22, "panel.object.clone",
            Text.translatable("gui.panel.object.clone"), b -> SystemCommandHelper.sendObjectCloneCommand())));
        manageRow.child(w(squareIconBtn(GuiIconResources.CLEAR, 22, "panel.object.delete",
            Text.translatable("gui.panel.object.delete"), b -> SystemCommandHelper.sendObjectDeleteCommand())));
        content.child(manageRow);

        // 5. 재질 치환 (Replace Material)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.replace_header").getString()));
        var fromBox = Components.textBox(Sizing.fill(100), s != null ? s.objReplaceFrom : "stone");
        fromBox.onChanged().subscribe(val -> { if (s != null) s.objReplaceFrom = val.trim(); });
        var toBox = Components.textBox(Sizing.fill(100), s != null ? s.objReplaceTo : "deepslate");
        toBox.onChanged().subscribe(val -> { if (s != null) s.objReplaceTo = val.trim(); });
        content.child(w(fromBox));
        content.child(w(toBox));
        FlowLayout replaceRow = iconRow(3);
        replaceRow.child(w(squareIconBtn(GuiIconResources.REPLACE, 22, "panel.object.replace_btn",
            Text.translatable("gui.panel.object.replace_btn"), b -> {
                String from = s != null ? s.objReplaceFrom : fromBox.getText().trim();
                String to = s != null ? s.objReplaceTo : toBox.getText().trim();
                SystemCommandHelper.sendObjectReplaceCommand(from, to);
            })));
        content.child(replaceRow);

        // 6. 절차적 레시피 반복 (Recipe Repeat)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.repeat_header").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.object.repeat_count").getString(), 1, 16,
            s != null ? s.objRepeatCount : 4, v -> { if (s != null) s.objRepeatCount = v; }));
        FlowLayout repeatRow = iconRow(3);
        repeatRow.child(w(squareIconBtn(GuiIconResources.PLAY, 22, "panel.object.repeat_btn",
            Text.translatable("gui.panel.object.repeat_btn"), b -> {
                int cnt = s != null ? s.objRepeatCount : 4;
                SystemCommandHelper.sendObjectRecipeRepeatCommand(cnt);
            })));
        content.child(repeatRow);
    }
}
