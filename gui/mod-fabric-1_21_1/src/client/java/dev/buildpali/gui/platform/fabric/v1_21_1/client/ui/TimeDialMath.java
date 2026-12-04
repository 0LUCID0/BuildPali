package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * Pure text-scaling, clock formatting, and sky simulation math for the world panel's time dial display.
 */
public final class TimeDialMath {

    private TimeDialMath() {}

    /** Picks 1.0f for CJK/unicode lines and 0.75f for compact Latin lines. */
    public static float gameTimeScale(String[] game) {
        if (game == null || game.length < 2) return 0.75f;
        return GuiText.needsUnicodeFont(game[0]) || GuiText.needsUnicodeFont(game[1]) ? 1f : 0.75f;
    }

    /** Converts total world ticks into Minecraft 24-hour {@code HH:mm} clock string (0 ticks = 06:00). */
    public static String clock(long totalTicks) {
        long tod = Math.floorMod(totalTicks, 24000L);
        int totalMinutes = (int) ((tod * 1440L / 24000L + 360L) % 1440L);
        return String.format(java.util.Locale.ROOT, "%02d:%02d", totalMinutes / 60, totalMinutes % 60);
    }

    /** Parses a 24-hour input string ({@code 0..23}), returning {@code -1} on out-of-range or invalid input. */
    public static int parseHour(String raw) {
        if (raw == null || raw.isBlank()) return -1;
        try {
            int h = Integer.parseInt(raw.trim());
            return (h >= 0 && h <= 23) ? h : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Computes approximate ARGB sky color at given tick and weather intensities ({@code 0/1}). */
    public static int skyAt(int tod, int rain, int thunder, int nightVision) {
        int r = 120, g = 169, b = 255;
        if (rain > 0) {
            r = (int) (r * 0.75f);
            g = (int) (g * 0.75f);
            b = (int) (b * 0.72f);
        }
        if (thunder > 0) {
            r = (int) (r * 0.60f);
            g = (int) (g * 0.60f);
            b = (int) (b * 0.55f);
        }
        return (0xFF << 24) | (r << 16) | (g << 8) | b;
    }
}
