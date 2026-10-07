package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import dev.buildpali.core.logic.edit.Oklab;
import dev.buildpali.core.logic.texture.FaceFeatures;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockTextureColors;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PillarBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.enums.SlabType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.EditorInteractionTestHarness.*;

/**
 * The block face table read from the vanilla pack (no region is edited): a log's faces follow its axis, a grass
 * block's side carries its green overlay on top, a slab's side is half covered, glass is open, magma animates,
 * faces drawn alike share one result (a turned picture is drawn differently), and a resource reload drops the table and measures again.
 */
final class FaceTableCases {

    private FaceTableCases() {}

    private static int generationBefore;
    private static FaceFeatures stoneBefore;

    private static FaceFeatures face(BlockState s, Direction d) {
        return BlockFaceTable.face(s, d);
    }

    private static double dist(FaceFeatures p, FaceFeatures q) {
        return Math.sqrt(Oklab.distanceSq(new double[]{p.l, p.a, p.b}, new double[]{q.l, q.a, q.b}));
    }

    /** Mean a (green minus, red plus) of a band along an edge. */
    private static double bandA(FaceFeatures f, FaceFeatures.Edge edge) {
        float[] band = f.edgeBand(edge, 2);
        double sum = 0;
        int k = 0;
        for (int i = 0; i < band.length; i += 3) {
            if (Float.isNaN(band[i])) continue;
            sum += band[i + 1];
            k++;
        }
        return k == 0 ? Double.NaN : sum / k;
    }

    static void add(List<Case> CASES) {
        CASES.add(new Case("color.face_table", 254,
            () -> { },
            () -> {
                stoneBefore = face(Blocks.STONE.getDefaultState(), Direction.UP);
                generationBefore = BlockFaceTable.generation();
                MinecraftClient.getInstance().reloadResources();
            },
            () -> { },
            () -> BlockFaceTable.generation() != generationBefore && MinecraftClient.getInstance().getOverlay() == null,
            () -> {
                List<String> fails = new ArrayList<>();
                StringBuilder info = new StringBuilder();

                // a resource reload dropped the table; the stone is measured again, the same
                FaceFeatures stone = face(Blocks.STONE.getDefaultState(), Direction.UP);
                if (stone == stoneBefore || stone.rgb != stoneBefore.rgb) {
                    fails.add("after the reload stone was " + (stone == stoneBefore ? "not measured again" : "different"));
                }

                // log: the axis turns the faces
                BlockState logY = Blocks.OAK_LOG.getDefaultState().with(PillarBlock.AXIS, Direction.Axis.Y);
                BlockState logX = Blocks.OAK_LOG.getDefaultState().with(PillarBlock.AXIS, Direction.Axis.X);
                double ringsVsBark = dist(face(logY, Direction.UP), face(logY, Direction.NORTH));
                double barkOnTop = dist(face(logX, Direction.UP), face(logY, Direction.NORTH));
                double ringsOnEnd = dist(face(logX, Direction.EAST), face(logY, Direction.UP));
                if (ringsVsBark < 5 || barkOnTop > 1.5 || ringsOnEnd > 1.5) {
                    fails.add(String.format(Locale.ROOT, "log axis: rings vs bark %.1f, x-log top vs bark %.1f, x-log end vs rings %.1f",
                        ringsVsBark, barkOnTop, ringsOnEnd));
                }

                // grass block: green top, side green along its top edge only, dirt below
                BlockState grass = Blocks.GRASS_BLOCK.getDefaultState();
                FaceFeatures top = face(grass, Direction.UP), side = face(grass, Direction.NORTH), under = face(grass, Direction.DOWN);
                double sideTopA = bandA(side, FaceFeatures.Edge.TOP), sideBottomA = bandA(side, FaceFeatures.Edge.BOTTOM);
                if (top.a > -5 || sideTopA > sideBottomA - 3 || under.a < 0) {
                    fails.add(String.format(Locale.ROOT, "grass: top a %.1f, side top band a %.1f vs bottom band %.1f, bottom a %.1f",
                        top.a, sideTopA, sideBottomA, under.a));
                }

                // bottom slab: its side half covered, its top whole
                BlockState slab = Blocks.SMOOTH_STONE_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.BOTTOM);
                FaceFeatures slabSide = face(slab, Direction.NORTH), slabTop = face(slab, Direction.UP);
                if (Math.abs(slabSide.aOpen - 0.5) > 0.05 || slabTop.aOpen > 0.001) {
                    fails.add(String.format(Locale.ROOT, "slab: side open %.2f, top open %.2f", slabSide.aOpen, slabTop.aOpen));
                }

                FaceFeatures glass = face(Blocks.GLASS.getDefaultState(), Direction.UP);
                if (glass.aOpen < 0.3 || !glass.has(FaceFeatures.FLAG_OPEN)) fails.add("glass open " + glass.aOpen);

                FaceFeatures magma = face(Blocks.MAGMA_BLOCK.getDefaultState(), Direction.UP);
                if (!magma.has(FaceFeatures.FLAG_ANIMATED) || magma.dAnim < 0.5) fails.add("magma animation " + magma.dAnim);

                // concrete draws all six faces alike: one result. Stone's model is turned at random, so its top
                // picture is turned against its sides: two results, the same colour
                FaceFeatures concrete = face(Blocks.WHITE_CONCRETE.getDefaultState(), Direction.UP);
                if (face(Blocks.WHITE_CONCRETE.getDefaultState(), Direction.NORTH) != concrete) fails.add("concrete's top and side not shared");
                if (face(Blocks.STONE.getDefaultState(), Direction.NORTH).rgb != stone.rgb) fails.add("stone's turned top changed its colour");
                if (concrete.dLocal >= stone.dLocal) {
                    fails.add(String.format(Locale.ROOT, "concrete roughness %.2f not below stone %.2f", concrete.dLocal, stone.dLocal));
                }

                // the whole building set, every face: time and how many differently drawn faces
                long t0 = System.nanoTime();
                int asked = 0;
                for (Block b : BlockTextureColors.buildingBlocks()) {
                    for (Direction d : Direction.values()) {
                        face(b.getDefaultState(), d);
                        asked++;
                    }
                }
                long ms = (System.nanoTime() - t0) / 1_000_000;
                info.append(String.format(Locale.ROOT, "%d faces of %d building blocks in %d ms, %d drawn differently",
                    asked, BlockTextureColors.buildingBlocks().size(), ms, BlockFaceTable.measuredLooks()));
                info.append(" | smooth stone ").append(face(Blocks.SMOOTH_STONE.getDefaultState(), Direction.UP));
                info.append(" | stone bricks ").append(face(Blocks.STONE_BRICKS.getDefaultState(), Direction.UP));
                info.append(" | oak planks ").append(face(Blocks.OAK_PLANKS.getDefaultState(), Direction.UP));
                info.append(" | target ").append(face(Blocks.TARGET.getDefaultState(), Direction.UP));
                info.append(" | stone ").append(stone).append(" | concrete ").append(concrete);

                return (fails.isEmpty() ? "PASS log axis, grass overlay, slab half side, open glass, magma frames, shared looks,"
                    + " reload measured again | " : "FAIL " + String.join("; ", fails) + " | ") + info;
            }, 0));
    }
}
