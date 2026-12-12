package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;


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
