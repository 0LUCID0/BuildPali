package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

/**
 * 3D Mesh deformation sculpting tools panel state.
 */
public class MeshDeformPanelState {
    private static MeshDeformPanelState INSTANCE;

    public static MeshDeformPanelState get() {
        if (INSTANCE == null) {
            INSTANCE = new MeshDeformPanelState();
        }
        return INSTANCE;
    }

    public static final String[] MESH_OP_IDS      = {"raise","lower","smooth","spike","flatten","inflate","pinch","carve","slope_paint","rock"};
    public static final String[] MESH_FALLOFF_IDS = {"cosine","gaussian","linear","sharp"};
    public static final String[] MESH_SHAPE_IDS   = {"sphere","cube","cylinder"};

    public int     meshDeformOpIndex      = 0;
    public int     meshDeformFalloffIndex = 0;
    public int     meshDeformShapeIndex   = 0;
    public double  meshDeformRadius       = 10.0;
    public double  meshDeformStrength     = 5.0;
    public String  meshDeformMaterial     = "grass_block";
    public boolean meshDeformMatFocused   = false;
    public int     meshDeformMatCursor    = 11;
    public String  meshDeformMask         = "";
    public boolean meshDeformMaskFocused  = false;
    public int     meshDeformMaskCursor   = 0;
}
