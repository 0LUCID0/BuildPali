package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import java.nio.file.Files;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import javax.imageio.ImageIO;

/** Editor harness helpers. Files cases write or read: schematics, reports, PNGs, region files, config backups. */
public final class HarnessFiles {

    private HarnessFiles() {}

    /** A 4x1 PNG, 25/50/75/100% grey from west to east, as buildpali/heightmaps/bp_test_grad.png. */
    public static void writeGradientPng() {
        try {
            var img = new java.awt.image.BufferedImage(4, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            int[] v = {64, 128, 191, 255};
            for (int x = 0; x < 4; x++) img.setRGB(x, 0, 0xFF000000 | v[x] << 16 | v[x] << 8 | v[x]);
            var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("buildpali").resolve("heightmaps");
            Files.createDirectories(dir);
            ImageIO.write(img, "png", dir.resolve("bp_test_grad.png").toFile());
        } catch (Exception e) {
            LOGGER.warn("[EditorTest] couldn't write the test heightmap: {}", e.toString());
        }
    }

    /** gen.image_in_blocks: a 2×2 picture — red, blue / white, see-through. */
    public static void writeColourPng() {
        writePng("bp_test_colour", 2, (x, y) -> new int[][]{{0xFFFF0000, 0xFFFFFFFF}, {0xFF0000FF, 0x00000000}}[x][y]);
    }

    /** bp_test_between.png: 8x8 of one colour that lies between the picture blocks' colours. */
    public static void writeBetweenPng() {
        writePng("bp_test_between", 8, (x, y) -> 0xFFC8A078);
    }

    private static void writePng(String name, int side, java.util.function.IntBinaryOperator argb) {
        try {
            var img = new java.awt.image.BufferedImage(side, side, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            for (int x = 0; x < side; x++) for (int y = 0; y < side; y++) img.setRGB(x, y, argb.applyAsInt(x, y));
            var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("buildpali").resolve("heightmaps");
            Files.createDirectories(dir);
            ImageIO.write(img, "png", dir.resolve(name + ".png").toFile());
        } catch (Exception e) {
            LOGGER.warn("[EditorTest] couldn't write the test picture: {}", e.toString());
        }
    }
}

