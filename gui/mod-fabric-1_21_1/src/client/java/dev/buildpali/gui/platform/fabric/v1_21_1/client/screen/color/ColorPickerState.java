package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color;

import dev.buildpali.gui.common.math.ColorMath;

/**
 * Encapsulates HSV + Alpha color model state and ARGB conversions for the Color Picker.
 */
public final class ColorPickerState {

    private float hue = 0.0f;        // 0..360
    private float saturation = 1.0f; // 0..1
    private float value = 1.0f;      // 0..1
    private int alpha = 255;         // 0..255

    public ColorPickerState(int initialArgb) {
        setFromRgb(initialArgb);
    }

    public float getHue() {
        return hue;
    }

    public void setHue(float hue) {
        this.hue = Math.max(0.0f, Math.min(360.0f, hue));
    }

    public float getSaturation() {
        return saturation;
    }

    public void setSaturation(float saturation) {
        this.saturation = Math.max(0.0f, Math.min(1.0f, saturation));
    }

    public float getValue() {
        return value;
    }

    public void setValue(float value) {
        this.value = Math.max(0.0f, Math.min(1.0f, value));
    }

    public int getAlpha() {
        return alpha;
    }

    public void setAlpha(int alpha) {
        this.alpha = Math.max(0, Math.min(255, alpha));
    }

    public int getCurrentArgb() {
        int rgb = ColorMath.hsvToRgb(hue, saturation, value);
        return (alpha << 24) | (rgb & 0x00FFFFFF);
    }

    public void setFromRgb(int argb) {
        this.alpha = (argb >> 24) & 0xFF;
        if (this.alpha == 0 && (argb & 0x00FFFFFF) != 0) {
            this.alpha = 255; // Prevent total transparency if RGB color exists
        }

        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;

        float[] hsv = ColorMath.rgbToHsv(r, g, b);
        this.hue = hsv[0];
        this.saturation = hsv[1];
        this.value = hsv[2];
    }
}
