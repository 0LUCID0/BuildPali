package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.FlipAxis;
import net.minecraft.nbt.NbtCompound;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@link DisplayPose}, checked by where the game would draw points of the model. */
class DisplayPoseTest {

    private static final DisplayPose UNEVEN = new DisplayPose(new Vector3f(0.3f, -0.7f, 1.1f),
        new Quaternionf().rotateXYZ(0.4f, 1.3f, -0.6f), new Vector3f(0.5f, 2f, 1.25f), new Quaternionf().rotateXYZ(-0.2f, 0.5f, 0.9f));

    /** The game's own order: right turn, size, left turn, shift. */
    private static Vector3f drawn(DisplayPose p, Vector3f point) {
        return p.left().transform(p.right().transform(new Vector3f(point)).mul(p.scale())).add(p.translation());
    }

    private static void near(Vector3f want, Vector3f got, String what) {
        assertTrue(want.distance(got) < 1e-4f, what + ": want " + want + ", got " + got);
    }

    private static Vector3f across(Vector3f v, FlipAxis axis) {
        return new Vector3f(axis == FlipAxis.X ? -v.x : v.x, axis == FlipAxis.Y ? -v.y : v.y, axis == FlipAxis.Z ? -v.z : v.z);
    }

    @Test
    void aTurnGoesAboutTheEntityNotTheModelsCorner() {
        Vector3f middle = drawn(DisplayPose.upright(1f, "block").turned(DisplayPose.turn("y", 45)), new Vector3f(0.5f, 0.5f, 0.5f));
        near(new Vector3f(), middle, "the block's middle");
    }

    @Test
    void turnsGoTheWayBlocksTurn() {
        near(new Vector3f(0, 0, 1), DisplayPose.turn("y", 90).transform(new Vector3f(1, 0, 0)), "east to south");
        near(new Vector3f(0, 0, 1), DisplayPose.turn("x", 90).transform(new Vector3f(0, 1, 0)), "up to south");
        near(new Vector3f(0, 1, 0), DisplayPose.turn("z", 90).transform(new Vector3f(1, 0, 0)), "east to up");
        near(new Vector3f(-1, 0, 0), DisplayPose.facing(90f, 0f).transform(new Vector3f(0, 0, 1)), "yaw 90 faces west");
    }

    @Test
    void sizingATurnedBlockKeepsItsMiddle() {
        DisplayPose turned = DisplayPose.upright(1f, "block").turned(DisplayPose.turn("y", 30));
        near(new Vector3f(), drawn(turned.sized(3f, 1f, 0.5f), new Vector3f(0.5f, 0.5f, 0.5f)), "the block's middle");
        assertEquals(16f, turned.sized(100f, 100f, 100f).size(), "the largest size the game takes");
    }

    @Test
    void theFaceAcrossFromTheDraggedOneStays() {
        for (String kind : new String[]{"block", "item"}) {
            float start = DisplayPose.modelStart(kind);
            for (int i = 0; i < 6; i++) {
                int axis = i / 2, sign = i % 2 == 0 ? 1 : -1;
                DisplayPose was = DisplayPose.upright(1f, kind).turned(DisplayPose.turn("y", 30));
                DisplayPose now = was.sized(axis == 0 ? 2.5f : 1f, axis == 1 ? 2.5f : 1f, axis == 2 ? 2.5f : 1f, axis, sign, start);
                Vector3f across = new Vector3f(start + 0.5f).setComponent(axis, sign > 0 ? start : start + 1f);
                near(drawn(was, across), drawn(now, across), kind + ", axis " + axis + ", dragged side " + sign);
            }
        }
    }

    @Test
    void aMirroredBlockFillsTheMirroredPlace() {
        for (int n = 0; n < 24; n++) {
            FlipAxis axis = FlipAxis.values()[n / 8];
            DisplayPose mirrored = UNEVEN.mirrored(axis, true);
            int i = n % 8;
            Vector3f p = new Vector3f(i & 1, i >> 1 & 1, i >> 2);
            // the mirrored state is drawn 0 to 1 again: this corner of it is the one opposite along the axis
            Vector3f q = new Vector3f(axis == FlipAxis.X ? 1 - p.x : p.x, axis == FlipAxis.Y ? 1 - p.y : p.y, axis == FlipAxis.Z ? 1 - p.z : p.z);
            near(across(drawn(UNEVEN, p), axis), drawn(mirrored, q), axis + " corner " + p);
        }
    }

    @Test
    void aMirroredItemStaysAboutItsMiddle() {
        Vector3f p = new Vector3f(0.2f, -0.4f, 0.1f);
        for (FlipAxis axis : FlipAxis.values()) near(across(drawn(UNEVEN, p), axis), drawn(UNEVEN.mirrored(axis, false), across(p, axis)), axis + " point");
    }

    @Test
    void savedAndReadBackTheSame() {
        NbtCompound nbt = new NbtCompound();
        UNEVEN.writeTo(nbt);
        DisplayPose back = DisplayPose.of(nbt);
        near(drawn(UNEVEN, new Vector3f(1, 2, 3)), drawn(back, new Vector3f(1, 2, 3)), "point");
        near(new Vector3f(1, 2, 3), drawn(DisplayPose.of(new NbtCompound()), new Vector3f(1, 2, 3)), "no transformation saved");
    }
}
