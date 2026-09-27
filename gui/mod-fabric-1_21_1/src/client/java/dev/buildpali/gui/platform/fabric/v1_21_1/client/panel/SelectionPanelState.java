package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.text.Text;

/**
 * Selection panel mode and distribution analysis state.
 */
public class SelectionPanelState {
    private static SelectionPanelState INSTANCE;

    public static SelectionPanelState get() {
        if (INSTANCE == null) {
            INSTANCE = new SelectionPanelState();
        }
        return INSTANCE;
    }

    public static String[] getSelModeLabels() {
        return new String[]{
            Text.translatable("gui.sel.mode.cuboid").getString(),
            Text.translatable("gui.sel.mode.sphere").getString(),
            Text.translatable("gui.sel.mode.cylinder").getString(),
            Text.translatable("gui.sel.mode.ellipsoid").getString()
        };
    }
    public static final String[] SEL_MODE_LABELS = getSelModeLabels();
    public static final String[] SEL_MODE_IDS    = {"cuboid", "sphere", "cylinder", "ellipsoid"};

    public int selModeIndex = 0;
    public int selShiftAmount = 1;
    public String regionInfoText     = Text.translatable("gui.panel.region.none").getString();
    public String regionDistrText    = Text.translatable("gui.panel.region.no_distr").getString();
    public String regionCountQuery   = "stone";
    public boolean regionCountFocused = false;
    public int     regionCountCursor  = 5;
    public List<String> regionDistrLines = new ArrayList<>(Arrays.asList(
        "stone: 42%", "dirt: 18%", "gravel: 10%", "other: 30%"
    ));
}
