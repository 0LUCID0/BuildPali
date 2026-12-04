package dev.buildpali.core.logic.edit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the Oklab conversion against published values and the hue-first block picking that colour patterns rely on.
 */
class OklabTest {

    private static int r(int rgb) { return (rgb >> 16) & 0xFF; }
    private static int g(int rgb) { return (rgb >> 8) & 0xFF; }
    private static int b(int rgb) { return rgb & 0xFF; }

    @Test
    void knownColoursMatchThePublishedValues() {
        double[] white = Oklab.fromRgb(0xFFFFFF);
        assertEquals(100, white[0], 0.01);
        assertEquals(0, white[1], 0.01);
        assertEquals(0, white[2], 0.01);
        double[] black = Oklab.fromRgb(0x000000);
        assertEquals(0, black[0], 1e-9);
        // sRGB red: L 0.627955, a 0.224863, b 0.125846 (Ottosson's reference)
        double[] red = Oklab.fromRgb(0xFF0000);
        assertEquals(62.7955, red[0], 0.01);
        assertEquals(22.4863, red[1], 0.01);
        assertEquals(12.5846, red[2], 0.01);
        // sRGB blue: L 0.452014, a -0.032457, b -0.311528
        double[] blue = Oklab.fromRgb(0x0000FF);
        assertEquals(45.2014, blue[0], 0.01);
        assertEquals(-3.2457, blue[1], 0.01);
        assertEquals(-31.1528, blue[2], 0.01);
    }

    @Test
    void roundTripsEverySrgbColourOnAGrid() {
        for (int rr = 0; rr < 256; rr += 15) {
            for (int gg = 0; gg < 256; gg += 15) {
                for (int bb = 0; bb < 256; bb += 15) {
                    int rgb = (rr << 16) | (gg << 8) | bb;
                    double[] lab = Oklab.fromRgb(rgb);
                    int back = Oklab.toRgb(lab[0], lab[1], lab[2]);
                    assertTrue(Math.abs(r(back) - rr) <= 1 && Math.abs(g(back) - gg) <= 1 && Math.abs(b(back) - bb) <= 1,
                        Integer.toHexString(rgb) + " came back as " + Integer.toHexString(back));
                }
            }
        }
    }

    @Test
    void blackToWhiteIsOneHundred() {
        assertEquals(100, Oklab.distance(0x000000, 0xFFFFFF), 0.01);
        assertEquals(0, Oklab.distance(0x123456, 0x123456), 1e-9);
    }

    @Test
    void meanIsTakenInLinearLight() {
        Oklab.Mean mean = new Oklab.Mean();
        assertEquals(-1, mean.rgb());
        mean.add(0, 0, 0);
        mean.add(255, 255, 255);
        // half the light of white is sRGB 188; averaging the stored numbers would give 127 or 128
        assertEquals(0xBCBCBC, mean.rgb());
    }

    @Test
    void mixStepsEvenlyToTheEye() {
        int mid = Oklab.mix(0x000000, 0xFFFFFF, 0.5);
        assertEquals(50, Oklab.lightness(mid), 0.5);
        assertEquals(r(mid), g(mid));
        assertEquals(g(mid), b(mid));
        assertEquals(0x000000, Oklab.mix(0x000000, 0xFFFFFF, 0));
        assertEquals(0xFFFFFF, Oklab.mix(0x000000, 0xFFFFFF, 1));
    }

    @Test
    void greyerKeepsLightnessAndLighterKeepsHue() {
        int orange = 0xE06101;
        int grey = Oklab.scaleChroma(orange, 0);
        assertTrue(Math.abs(r(grey) - g(grey)) <= 1 && Math.abs(g(grey) - b(grey)) <= 1, Integer.toHexString(grey));
        assertEquals(Oklab.lightness(orange), Oklab.lightness(grey), 0.5);
        int darker = Oklab.scaleLightness(orange, 0.5);
        assertEquals(Oklab.lightness(orange) * 0.5, Oklab.lightness(darker), 0.5);
        double[] o = Oklab.fromRgb(orange), d = Oklab.fromRgb(darker);
        assertEquals(Math.atan2(o[2], o[1]), Math.atan2(d[2], d[1]), 0.05, "same hue");
    }

    @Test
    void luminanceIsTheSameLightnessOnTheOldScale() {
        assertEquals(255, BlockColors.luminance(0xFFFFFF), 0.1);
        assertEquals(0, BlockColors.luminance(0x000000), 1e-9);
        // pure blue looks darker than pure green of the same channel value
        assertTrue(BlockColors.luminance(0x0000FF) < BlockColors.luminance(0x00FF00));
    }

    @Test
    void pickingLeansOnHue() {
        double[] pureRed = Oklab.fromRgb(0xFF0000);
        double[] redWool = Oklab.fromRgb(0xA12723), orangeConcrete = Oklab.fromRgb(0xE06101);
        // by plain distance orange concrete is nearer (it is as light as pure red) ...
        assertTrue(Oklab.distanceSq(pureRed, orangeConcrete) < Oklab.distanceSq(pureRed, redWool));
        // ... but a block is picked by hue first
        assertTrue(Oklab.pickDistanceSq(pureRed, redWool) < Oklab.pickDistanceSq(pureRed, orangeConcrete));
        assertEquals(0, Oklab.pickDistanceSq(redWool, redWool), 1e-9);
        // a grey target: only lightness and colourfulness count, at half weight for lightness
        double[] grey = {50, 0, 0}, lighter = {60, 0, 0};
        assertEquals(25, Oklab.pickDistanceSq(grey, lighter), 1e-9);
    }
}
