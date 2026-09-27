package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import net.minecraft.text.Text;

/**
 * Procedural generation (trees, ores, noise, maze, heightmaps, layers) panel state.
 */
public class GeneratePanelState {
    private static GeneratePanelState INSTANCE;

    public static GeneratePanelState get() {
        if (INSTANCE == null) {
            INSTANCE = new GeneratePanelState();
        }
        return INSTANCE;
    }

    public static String[] getGenTreeLabels() {
        return new String[]{
            Text.translatable("gui.tree.oak").getString(),
            Text.translatable("gui.tree.birch").getString(),
            Text.translatable("gui.tree.spruce").getString(),
            Text.translatable("gui.tree.jungle").getString(),
            Text.translatable("gui.tree.acacia").getString(),
            Text.translatable("gui.tree.dark_oak").getString(),
            Text.translatable("gui.tree.bamboo").getString(),
            Text.translatable("gui.tree.mushroom").getString()
        };
    }
    public static final String[] GEN_TREE_LABELS = getGenTreeLabels();
    public static final String[] GEN_TREE_IDS    = {"oak","birch","spruce","jungle","acacia","dark_oak","bamboo","mushroom"};

    public static String[] getGenNoiseLabels() {
        return new String[]{
            Text.translatable("gui.noise.perlin").getString(),
            Text.translatable("gui.noise.simplex").getString(),
            Text.translatable("gui.noise.ridged").getString(),
            Text.translatable("gui.noise.billow").getString(),
            Text.translatable("gui.noise.voronoi").getString()
        };
    }
    public static final String[] GEN_NOISE_LABELS = getGenNoiseLabels();
    public static final String[] GEN_NOISE_IDS    = {"perlin","simplex","ridged","billow","voronoi"};

    public static String[] getGenMazeAlgoLabels() {
        return new String[]{
            "DFS",
            Text.translatable("gui.maze.prim").getString(),
            Text.translatable("gui.maze.kruskal").getString(),
            "BSP",
            Text.translatable("gui.maze.grow").getString(),
            Text.translatable("gui.maze.div").getString(),
            Text.translatable("gui.maze.eller").getString()
        };
    }
    public static final String[] GEN_MAZE_ALGO_LABELS = getGenMazeAlgoLabels();
    public static final String[] GEN_MAZE_ALGO_IDS    = {"dfs","prim","kruskal","bsp","grow","div","eller"};

    public int     genTreeIndex         = 0;
    public String  genOreBlock          = "iron_ore";
    public double  genOreSize           = 8.0;
    public double  genOreCount          = 4.0;
    public int     genNoiseIndex        = 0;
    public double  genNoiseScale        = 0.05;
    public String  genHeightmapExpr     = "y<64?stone:air";
    public double  genCaveDensity       = 0.5;
    public boolean genOreFocused        = false;
    public int     genOreCursor         = 8;
    public boolean genHeightFocused    = false;
    public int     genHeightCursor     = 0;

    public String  genMazeWallBlock     = "stone_bricks";
    public int     genMazeRoomSize      = 5;
    public int     genMazeWallThickness = 1;
    public int     genMazeAlgoIndex     = 0;
    public boolean genMazeWallFocused   = false;
    public int     genMazeWallCursor    = 12;

    public String  genHmFile            = "heightmap.png";
    public String  genHmPattern         = "stone";
    public int     genHmMaxHeight       = 128;
    public boolean genHmFileFocused     = false;
    public int     genHmFileCursor      = 14;
    public boolean genHmPatternFocused  = false;
    public int     genHmPatternCursor   = 5;

    public String  genLayersExpr        = "3*stone,2*dirt,1*grass_block";
    public boolean genLayersFocused     = false;
    public int     genLayersCursor      = 0;
}
