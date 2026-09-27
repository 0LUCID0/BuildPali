package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import java.util.ArrayList;
import java.util.List;

/**
 * Schematic and structure file I/O configuration and selection state.
 */
public class IoPanelState {
    private static IoPanelState INSTANCE;

    public static IoPanelState get() {
        if (INSTANCE == null) {
            INSTANCE = new IoPanelState();
        }
        return INSTANCE;
    }

    public static final String[] FORMAT_LABELS = {".nbt", ".schematic"};

    public int          ioFormatIndex     = 0;
    public String       ioFileName        = "new_structure";
    public List<String> ioFileList        = new ArrayList<>();
    public int          ioSelectedFile    = -1;
    public boolean      ioFileNameFocused = false;
    public int          ioCursorPos       = ioFileName.length();
    public int          ioSelectionStart  = -1;
    public int          ioSelectionEnd    = -1;
    public boolean      ioMouseSelecting  = false;

    public String       ioVerifyFile      = "";
    public boolean      ioVerifyFocused   = false;
    public int          ioVerifyCursor    = 0;
}
