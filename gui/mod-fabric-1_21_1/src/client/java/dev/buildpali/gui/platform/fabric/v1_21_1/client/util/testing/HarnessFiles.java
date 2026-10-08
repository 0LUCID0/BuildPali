package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import java.nio.file.Files;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/** Editor harness helpers. Files cases write or read: schematics, reports, PNGs, region files, config backups. */
final class HarnessFiles {

    private HarnessFiles() {}

    /** A 4x1 PNG, 25/50/75/100% grey from west to east, as buildpali/heightmaps/bp_test_grad.png. */
    static void writeGradientPng() {
        try {
            var img = new java.awt.image.BufferedImage(4, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            int[] v = {64, 128, 191, 255};
            for (int x = 0; x < 4; x++) img.setRGB(x, 0, 0xFF000000 | v[x] << 16 | v[x] << 8 | v[x]);
            var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("buildpali").resolve("heightmaps");
            java.nio.file.Files.createDirectories(dir);
            javax.imageio.ImageIO.write(img, "png", dir.resolve("bp_test_grad.png").toFile());
        } catch (Exception e) {
            LOGGER.warn("[EditorTest] couldn't write the test heightmap: {}", e.toString());
        }
    }

    /** gen.image_in_blocks: a 2×2 picture — red, blue / white, see-through. */
    static void writeColourPng() {
        try {
            var img = new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            img.setRGB(0, 0, 0xFFFF0000);
            img.setRGB(1, 0, 0xFF0000FF);
            img.setRGB(0, 1, 0xFFFFFFFF);
            img.setRGB(1, 1, 0x00000000);
            var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("buildpali").resolve("heightmaps");
            java.nio.file.Files.createDirectories(dir);
            javax.imageio.ImageIO.write(img, "png", dir.resolve("bp_test_colour.png").toFile());
        } catch (Exception e) {
            LOGGER.warn("[EditorTest] couldn't write the test picture: {}", e.toString());
        }
    }
}
