package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;

import java.util.List;

/**
 * Single source of truth for flexible dock layout state:
 * right-dock vertical 2-split, split ratio, small-height auto-fold guard,
 * and active workspace preset.
 */
public final class DockLayoutState {

    public static final int MIN_SPLIT_HEIGHT = 360;
    public static final float MIN_SPLIT_RATIO = 0.30f;
    public static final float MAX_SPLIT_RATIO = 0.70f;
    public static final float DEFAULT_SPLIT_RATIO = 0.50f;

    public static final int DEFAULT_FLOATING_WIDTH = 220;
    public static final int DEFAULT_FLOATING_HEIGHT = 250;
    public static final int MIN_FLOATING_WIDTH = 160;
    public static final int MIN_FLOATING_HEIGHT = 140;
    public static final int FLOATING_HEADER_HEIGHT = 22;
    public static final int SCREEN_TOP_RESERVE = 28;
    public static final int SCREEN_BOTTOM_RESERVE = 20;

    private static final DockablePanel.PanelType[] SPLIT_CYCLE_ORDER = {
            DockablePanel.PanelType.AI,
            DockablePanel.PanelType.WORLD,
            DockablePanel.PanelType.MONITORING,
            DockablePanel.PanelType.PROPERTIES,
            DockablePanel.PanelType.BLOCK_STATE_INSPECTOR
    };

    public enum WorkspacePreset {
        BUILD("gui.workspace.preset.build", "gui.workspace.preset.build.desc"),
        WORLD("gui.workspace.preset.world", "gui.workspace.preset.world.desc"),
        AI("gui.workspace.preset.ai", "gui.workspace.preset.ai.desc"),
        FOCUS("gui.workspace.preset.focus", "gui.workspace.preset.focus.desc");

        public final String titleKey;
        public final String descKey;

        WorkspacePreset(String titleKey, String descKey) {
            this.titleKey = titleKey;
            this.descKey = descKey;
        }
    }

    private static final DockLayoutState INSTANCE = new DockLayoutState();

    private DockablePanel.PanelType rightSplitBottom;
    private float splitRatio = DEFAULT_SPLIT_RATIO;
    private WorkspacePreset activePreset = WorkspacePreset.BUILD;

    private DockablePanel.PanelType floatingPanel;
    private boolean floatingPositionInitialized;
    private int floatingX = 120;
    private int floatingY = 48;
    private int floatingWidth = DEFAULT_FLOATING_WIDTH;
    private int floatingHeight = DEFAULT_FLOATING_HEIGHT;
    private boolean draggingFloating;
    private double dragOffsetX;
    private double dragOffsetY;

    private DockLayoutState() {}

    public static DockLayoutState get() {
        return INSTANCE;
    }

    public DockablePanel.PanelType getRightSplitBottom() {
        return rightSplitBottom;
    }

    public void setRightSplitBottom(DockablePanel.PanelType bottom) {
        this.rightSplitBottom = bottom;
    }

    public void setRightSplitBottom(DockablePanel.PanelType bottom, DockablePanel.PanelType primaryRight) {
        if (bottom != null && bottom == primaryRight) {
            this.rightSplitBottom = null;
        } else {
            this.rightSplitBottom = bottom;
        }
    }

    public boolean isRightSplitRequested() {
        return rightSplitBottom != null;
    }

    public boolean isRightSplitEffective(int screenHeight, DockablePanel.PanelType primaryRight) {
        return rightSplitBottom != null
                && rightSplitBottom != primaryRight
                && rightSplitBottom != floatingPanel
                && screenHeight >= MIN_SPLIT_HEIGHT;
    }

    public boolean isRightSplitEffective(int screenHeight, DockablePanel.PanelType primaryRight,
                                         DockablePanel.PanelType pinnedLeft) {
        return isRightSplitEffective(screenHeight, primaryRight)
                && rightSplitBottom != pinnedLeft;
    }

    /**
     * Toggles the right-dock vertical 2-split. When turning on, picks a sensible companion
     * panel that differs from {@code primaryRight}.
     */
    public DockablePanel.PanelType toggleRightSplit(DockablePanel.PanelType primaryRight) {
        return toggleRightSplit(primaryRight, null);
    }

    /**
     * Toggles the right-dock vertical 2-split while skipping {@code primaryRight}, {@code excludedLeft},
     * and any open floating panel.
     */
    public DockablePanel.PanelType toggleRightSplit(DockablePanel.PanelType primaryRight,
                                                    DockablePanel.PanelType excludedLeft) {
        if (rightSplitBottom != null) {
            rightSplitBottom = null;
            return null;
        }
        rightSplitBottom = pickNonCollidingCompanion(primaryRight, excludedLeft, floatingPanel);
        return rightSplitBottom;
    }

    /**
     * Cycles the bottom split panel through the core companion list, skipping {@code primaryRight}.
     */
    public DockablePanel.PanelType cycleRightSplitBottom(DockablePanel.PanelType primaryRight) {
        return cycleRightSplitBottom(primaryRight, null);
    }

    /**
     * Cycles the bottom split panel through the core companion list, skipping {@code primaryRight},
     * {@code excludedLeft}, and any open floating panel.
     */
    public DockablePanel.PanelType cycleRightSplitBottom(DockablePanel.PanelType primaryRight,
                                                         DockablePanel.PanelType excludedLeft) {
        int currentIdx = -1;
        for (int i = 0; i < SPLIT_CYCLE_ORDER.length; i++) {
            if (SPLIT_CYCLE_ORDER[i] == rightSplitBottom) {
                currentIdx = i;
                break;
            }
        }
        for (int step = 1; step <= SPLIT_CYCLE_ORDER.length; step++) {
            DockablePanel.PanelType candidate = SPLIT_CYCLE_ORDER[(currentIdx + step) % SPLIT_CYCLE_ORDER.length];
            if (candidate != primaryRight && candidate != excludedLeft && candidate != floatingPanel) {
                rightSplitBottom = candidate;
                return candidate;
            }
        }
        rightSplitBottom = null;
        return null;
    }

    public static DockablePanel.PanelType pickNonCollidingCompanion(
            DockablePanel.PanelType target,
            DockablePanel.PanelType excludedA,
            DockablePanel.PanelType excludedB) {
        DockablePanel.PanelType preferred = defaultCompanionFor(target);
        if (preferred != null && preferred != target && preferred != excludedA && preferred != excludedB) {
            return preferred;
        }
        for (DockablePanel.PanelType candidate : SPLIT_CYCLE_ORDER) {
            if (candidate != target && candidate != excludedA && candidate != excludedB) {
                return candidate;
            }
        }
        return preferred;
    }

    public DockablePanel.PanelType onPanelPinnedToLeft(
            DockablePanel.PanelType pinnedType,
            DockablePanel.PanelType currentRightPrimary,
            List<DockablePanel.PanelType> openRightTabs) {
        if (pinnedType == null) {
            return currentRightPrimary;
        }
        if (floatingPanel == pinnedType) {
            setFloatingPanel(null);
        }
        if (rightSplitBottom == pinnedType) {
            rightSplitBottom = null;
        }
        if (currentRightPrimary == pinnedType) {
            if (rightSplitBottom != null && rightSplitBottom != pinnedType && rightSplitBottom != floatingPanel) {
                DockablePanel.PanelType promoted = rightSplitBottom;
                rightSplitBottom = null;
                return promoted;
            }
            DockablePanel.PanelType nextRight = null;
            if (openRightTabs != null) {
                for (DockablePanel.PanelType t : openRightTabs) {
                    if (t != null && t != pinnedType && t != floatingPanel) {
                        nextRight = t;
                        break;
                    }
                }
            }
            if (nextRight == null) {
                nextRight = pickNonCollidingCompanion(pinnedType, pinnedType, floatingPanel);
            }
            if (rightSplitBottom == nextRight) {
                rightSplitBottom = null;
            }
            return nextRight;
        }
        return currentRightPrimary;
    }

    public void onRightPrimaryActivated(DockablePanel.PanelType newPrimary) {
        if (newPrimary == null) {
            return;
        }
        if (rightSplitBottom == newPrimary) {
            rightSplitBottom = null;
        }
        if (floatingPanel == newPrimary) {
            setFloatingPanel(null);
        }
    }

    public DockablePanel.PanelType onPanelFloated(
            DockablePanel.PanelType floatedType,
            DockablePanel.PanelType currentRightPrimary,
            List<DockablePanel.PanelType> openRightTabs) {
        if (floatedType == null) {
            return currentRightPrimary;
        }
        if (rightSplitBottom == floatedType) {
            rightSplitBottom = null;
        }
        if (currentRightPrimary == floatedType) {
            if (rightSplitBottom != null && rightSplitBottom != floatedType) {
                DockablePanel.PanelType promoted = rightSplitBottom;
                rightSplitBottom = null;
                return promoted;
            }
            DockablePanel.PanelType nextRight = null;
            if (openRightTabs != null) {
                for (DockablePanel.PanelType t : openRightTabs) {
                    if (t != null && t != floatedType) {
                        nextRight = t;
                        break;
                    }
                }
            }
            if (nextRight == null) {
                nextRight = pickNonCollidingCompanion(floatedType, floatedType, null);
            }
            if (rightSplitBottom == nextRight) {
                rightSplitBottom = null;
            }
            return nextRight;
        }
        return currentRightPrimary;
    }

    public static DockablePanel.PanelType defaultCompanionFor(DockablePanel.PanelType primaryRight) {
        if (primaryRight == DockablePanel.PanelType.WORLD) {
            return DockablePanel.PanelType.MONITORING;
        }
        if (primaryRight == DockablePanel.PanelType.AI) {
            return DockablePanel.PanelType.WORLD;
        }
        if (primaryRight == DockablePanel.PanelType.PROPERTIES) {
            return DockablePanel.PanelType.BLOCK_STATE_INSPECTOR;
        }
        return DockablePanel.PanelType.AI;
    }

    public float getSplitRatio() {
        return splitRatio;
    }

    public void setSplitRatio(float ratio) {
        if (!Float.isFinite(ratio)) {
            this.splitRatio = DEFAULT_SPLIT_RATIO;
            return;
        }
        this.splitRatio = Math.max(MIN_SPLIT_RATIO, Math.min(MAX_SPLIT_RATIO, ratio));
    }

    public int topPercent() {
        return Math.round(splitRatio * 100f);
    }

    public int bottomPercent() {
        return 100 - topPercent();
    }

    public WorkspacePreset getActivePreset() {
        return activePreset;
    }

    public void setActivePreset(WorkspacePreset preset) {
        this.activePreset = preset != null ? preset : WorkspacePreset.BUILD;
    }

    // ── Stage 2: Lightweight Floating (Detached) Panel ──────────────────

    public DockablePanel.PanelType getFloatingPanel() {
        return floatingPanel;
    }

    public boolean isFloatingPanelOpen() {
        return floatingPanel != null;
    }

    public void setFloatingPanel(DockablePanel.PanelType type) {
        this.floatingPanel = type;
        if (type == null) {
            this.draggingFloating = false;
        }
    }

    /**
     * Toggles whether {@code type} is detached as a floating viewport window.
     */
    public DockablePanel.PanelType toggleFloatingPanel(DockablePanel.PanelType type, int screenWidth, int screenHeight) {
        if (type == null || floatingPanel == type) {
            floatingPanel = null;
            draggingFloating = false;
            return null;
        }
        floatingPanel = type;
        if (!floatingPositionInitialized) {
            floatingWidth = DEFAULT_FLOATING_WIDTH;
            floatingHeight = DEFAULT_FLOATING_HEIGHT;
            if (screenWidth > 0 && screenHeight > 0) {
                floatingX = Math.max(8, (screenWidth - floatingWidth) / 2);
                floatingY = Math.max(SCREEN_TOP_RESERVE + 6, (screenHeight - floatingHeight) / 2);
            } else {
                floatingX = 120;
                floatingY = 48;
            }
            floatingPositionInitialized = true;
        }
        clampFloatingBounds(screenWidth, screenHeight);
        return floatingPanel;
    }

    public int getFloatingX() {
        return Math.max(4, floatingX);
    }

    public int getFloatingY() {
        return Math.max(SCREEN_TOP_RESERVE + 2, floatingY);
    }

    public int getFloatingWidth() {
        return floatingWidth;
    }

    public int getFloatingHeight() {
        return floatingHeight;
    }

    public void setFloatingPosition(int x, int y, int screenWidth, int screenHeight) {
        this.floatingPositionInitialized = true;
        this.floatingX = x;
        this.floatingY = y;
        clampFloatingBounds(screenWidth, screenHeight);
    }

    public void setFloatingSize(int width, int height, int screenWidth, int screenHeight) {
        this.floatingWidth = Math.max(MIN_FLOATING_WIDTH, width);
        this.floatingHeight = Math.max(MIN_FLOATING_HEIGHT, height);
        clampFloatingBounds(screenWidth, screenHeight);
    }

    /**
     * Clamps the floating panel's width, height, and position so it never overflows the screen
     * or overlaps the top header bar / bottom status bar.
     */
    public void clampFloatingBounds(int screenWidth, int screenHeight) {
        if (screenWidth <= 0 || screenHeight <= 0) {
            floatingWidth = Math.max(MIN_FLOATING_WIDTH, floatingWidth);
            floatingHeight = Math.max(MIN_FLOATING_HEIGHT, floatingHeight);
            if (!floatingPositionInitialized) {
                floatingX = 120;
                floatingY = SCREEN_TOP_RESERVE + 8;
                floatingPositionInitialized = true;
            }
            return;
        }
        int maxW = Math.max(MIN_FLOATING_WIDTH, screenWidth - 16);
        int maxH = Math.max(MIN_FLOATING_HEIGHT, screenHeight - SCREEN_TOP_RESERVE - SCREEN_BOTTOM_RESERVE - 8);
        floatingWidth = Math.max(MIN_FLOATING_WIDTH, Math.min(maxW, floatingWidth));
        floatingHeight = Math.max(MIN_FLOATING_HEIGHT, Math.min(maxH, floatingHeight));

        if (!floatingPositionInitialized) {
            floatingX = Math.max(4, (screenWidth - floatingWidth) / 2);
            floatingY = Math.max(SCREEN_TOP_RESERVE + 4, (screenHeight - floatingHeight) / 2);
            floatingPositionInitialized = true;
        }

        int maxX = Math.max(4, screenWidth - floatingWidth - 4);
        int minY = SCREEN_TOP_RESERVE + 2;
        int maxY = Math.max(minY, screenHeight - SCREEN_BOTTOM_RESERVE - floatingHeight - 2);
        floatingX = Math.max(4, Math.min(maxX, floatingX));
        floatingY = Math.max(minY, Math.min(maxY, floatingY));
    }

    /**
     * Returns true when the floating panel is open and {@code (mouseX, mouseY)} lies inside its bounds.
     * Used by {@code ViewportRaycastManager} and {@code DockZoneManager} to prevent 3D world click-through.
     */
    public boolean isFloatingHit(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        if (floatingPanel == null) return false;
        if (screenWidth > 0 && screenHeight > 0) {
            clampFloatingBounds(screenWidth, screenHeight);
        }
        int x = getFloatingX();
        int y = getFloatingY();
        return mouseX >= x && mouseX < x + floatingWidth
                && mouseY >= y && mouseY < y + floatingHeight;
    }

    /**
     * Returns true when {@code (mouseX, mouseY)} is on the draggable title portion of the floating header
     * (excluding the trailing action buttons on the right of the header).
     */
    public boolean isFloatingDragBarHit(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        if (floatingPanel == null) return false;
        if (screenWidth > 0 && screenHeight > 0) {
            clampFloatingBounds(screenWidth, screenHeight);
        }
        int x = getFloatingX();
        int y = getFloatingY();
        int dragWidth = Math.max(24, floatingWidth - 44);
        return mouseX >= x && mouseX < x + dragWidth
                && mouseY >= y && mouseY < y + FLOATING_HEADER_HEIGHT;
    }

    public boolean beginFloatingDrag(double mouseX, double mouseY, int button, int screenWidth, int screenHeight) {
        if (button != 0 || !isFloatingDragBarHit(mouseX, mouseY, screenWidth, screenHeight)) {
            return false;
        }
        this.draggingFloating = true;
        this.dragOffsetX = mouseX - getFloatingX();
        this.dragOffsetY = mouseY - getFloatingY();
        return true;
    }

    public boolean updateFloatingDrag(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        if (!draggingFloating || floatingPanel == null) return false;
        int nextX = (int) Math.round(mouseX - dragOffsetX);
        int nextY = (int) Math.round(mouseY - dragOffsetY);
        setFloatingPosition(nextX, nextY, screenWidth, screenHeight);
        return true;
    }

    public boolean endFloatingDrag(int button) {
        if (button == 0 && draggingFloating) {
            draggingFloating = false;
            return true;
        }
        return false;
    }

    public boolean isDraggingFloating() {
        return draggingFloating;
    }

    public void reset() {
        this.rightSplitBottom = null;
        this.splitRatio = DEFAULT_SPLIT_RATIO;
        this.activePreset = WorkspacePreset.BUILD;
        this.floatingPanel = null;
        this.floatingPositionInitialized = false;
        this.floatingX = 120;
        this.floatingY = 48;
        this.floatingWidth = DEFAULT_FLOATING_WIDTH;
        this.floatingHeight = DEFAULT_FLOATING_HEIGHT;
        this.draggingFloating = false;
    }
}
