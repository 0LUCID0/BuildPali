package dev.buildpali.gui.platform.fabric.v1_21_1.client.layout;

/**
 * The rectangle left for the 3D viewport after the toolbar and both side docks take their space, with a point hit
 * test.
 */
public final class ViewportBounds {
    public final int x;
    public final int y;
    public final int width;
    public final int height;

    public ViewportBounds(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = Math.max(0, width);
        this.height = Math.max(0, height);
    }

    public boolean contains(double px, double py) {
        return px >= x && px < x + width && py >= y && py < y + height;
    }

    public static ViewportBounds fromReserved(int screenWidth, int screenHeight, int toolbarHeight, int leftReserved, int rightReserved) {
        int x = Math.max(0, leftReserved);
        int y = Math.max(0, toolbarHeight);
        int width = screenWidth - Math.max(0, leftReserved) - Math.max(0, rightReserved);
        int height = screenHeight - y;
        return new ViewportBounds(x, y, width, height);
    }

    public static ViewportBounds fromSidebarWidths(int screenWidth, int screenHeight, int toolbarHeight,
                                                   int leftActivityWidth, int leftDockWidth,
                                                   int rightDockWidth, int rightActivityWidth) {
        int leftReserved = Math.max(0, leftActivityWidth) + Math.max(0, leftDockWidth);
        int rightReserved = Math.max(0, rightActivityWidth) + Math.max(0, rightDockWidth);
        return fromReserved(screenWidth, screenHeight, toolbarHeight, leftReserved, rightReserved);
    }
}
