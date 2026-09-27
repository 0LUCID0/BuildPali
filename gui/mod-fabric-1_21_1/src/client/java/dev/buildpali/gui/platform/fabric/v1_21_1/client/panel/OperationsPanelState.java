package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import net.minecraft.text.Text;

/**
 * World editing operations (fill, replace, stack, move, smooth, deform) panel state.
 */
public class OperationsPanelState {
    private static OperationsPanelState INSTANCE;

    public static OperationsPanelState get() {
        if (INSTANCE == null) {
            INSTANCE = new OperationsPanelState();
        }
        return INSTANCE;
    }

    public static String[] getOpsDirectionLabels() {
        return new String[]{
            Text.translatable("gui.ops.dir.north").getString(),
            Text.translatable("gui.ops.dir.south").getString(),
            Text.translatable("gui.ops.dir.east").getString(),
            Text.translatable("gui.ops.dir.west").getString(),
            Text.translatable("gui.ops.dir.up").getString(),
            Text.translatable("gui.ops.dir.down").getString()
        };
    }

    public static final String[] OPS_DIRECTION_LABELS = getOpsDirectionLabels();
    public static final String[] OPS_DIRECTION_IDS    = {"north", "south", "east", "west", "up", "down"};

    public String  opsFillBlock        = "stone";
    public boolean opsFillFocused      = false;
    public int     opsFillCursor       = 5;
    public String  opsReplaceFrom      = "stone";
    public boolean opsReplaceFocused   = false;
    public int     opsReplaceCursor    = 5;
    public String  opsReplaceTo        = "air";
    public boolean opsReplaceToFocused = false;
    public int     opsReplaceToCount   = 3;
    public double  opsHollowThickness  = 1.0;
    public int     opsStackCount       = 1;
    public int     opsStackDirIndex    = 4;
    public int     opsMoveAmount       = 1;
    public int     opsMoveDirIndex     = 4;
    public int     opsSmoothIter       = 1;
    public String  opsDeformExpr       = "y+=sin(x*0.3)";
    public boolean opsDeformFocused    = false;
    public int     opsDeformCursor     = 0;

    // Object transform
    public int     objMoveStep         = 1;
    public int     objRepeatCount      = 4;
    public String  objReplaceFrom      = "stone";
    public String  objReplaceTo        = "deepslate";
    public boolean objReplaceFromFocused = false;
    public boolean objReplaceToFocused   = false;
}
