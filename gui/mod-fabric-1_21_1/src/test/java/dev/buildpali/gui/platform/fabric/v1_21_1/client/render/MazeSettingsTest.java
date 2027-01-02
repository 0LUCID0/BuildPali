package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.core.logic.shape.maze.PolarMaze;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** The maze panel's settings against the maze generator: it offered hexagons and triangles, which no maze has. */
class MazeSettingsTest {

    @Test
    void everyShapeThePanelOffersIsOneTheGeneratorBuilds() {
        for (String shape : MazeSettings.SHAPES) {
            MazeSettings settings = new MazeSettings();
            settings.shape = shape;
            if (shape.equals("rect")) {
                assertEquals(null, settings.options().get('s'), "the box maze is the command's default");
                continue;
            }
            assertEquals(shape, settings.options().get('s'));
            assertNotNull(PolarMaze.Shape.parse(shape), shape);
        }
        assertEquals(PolarMaze.Shape.values().length + 1, MazeSettings.SHAPES.length, "every shape can be picked");
    }
}
