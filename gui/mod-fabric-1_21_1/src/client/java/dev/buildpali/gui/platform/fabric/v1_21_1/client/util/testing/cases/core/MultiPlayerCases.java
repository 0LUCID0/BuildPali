package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;

/**
 * Editor harness cases: an edit while its player goes to another dimension, and the undo asked for from there.
 */
public final class MultiPlayerCases {

    private MultiPlayerCases() {}

    private static final List<String> problems = new ArrayList<>();
    private static final StringBuilder seen2 = new StringBuilder();
    private static String cornerBefore = "";

    private static String block(RegistryKey<World> in, BlockPos p) {
        String[] out = {""};
        MC.getServer().submitAndJoin(() -> {
            ServerWorld w = MC.getServer().getWorld(in);
            out[0] = Registries.BLOCK.getId(w.getBlockState(p).getBlock()).getPath();
        });
        return out[0];
    }

    private static void check(String label, String got, String want) {
        seen2.append(' ').append(label).append('=').append(got);
        if (!want.equals(got)) problems.add(label + " is " + got + ", not " + want);
    }

    public static void add(List<Case> CASES) {
        // the undo wrote the overworld's blocks at the same coordinates of the Nether, and left the edit where it was
        CASES.add(new Case("history.other_dimension", 451,
            () -> { },
            () -> {
                BlockPos r = regionMin(451);
                BlockPos lo = r.add(0, 1, 0), hi = r.add(15, 16, 15);
                begin();
                step(2, () -> {
                    problems.clear();
                    seen2.setLength(0);
                    cornerBefore = block(World.OVERWORLD, hi);
                    runRaw("execute in minecraft:the_nether run forceload add " + r.getX() + " " + r.getZ());
                    runRaw("execute in minecraft:the_nether run setblock " + xyz(lo).replace(',', ' ') + " minecraft:obsidian");
                    runCommand("selection pos1 " + xyz(lo).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(hi).replace(',', ' '));
                });
                stepUntil(3, 200, () -> "obsidian".equals(block(World.NETHER, lo)));
                step(5, () -> {
                    // gone before it can have finished: the edit still belongs to the overworld
                    runCommand("edit set gold_block");
                    runRaw("execute in minecraft:the_nether run tp @s " + r.getX() + " 120 " + r.getZ());
                });
                stepUntil(5, 400, () -> MC.world != null && MC.world.getRegistryKey() == World.NETHER
                    && "gold_block".equals(block(World.OVERWORLD, hi)));
                step(20, () -> {
                    check("edited_overworld", block(World.OVERWORLD, hi), "gold_block");
                    check("nether_untouched", block(World.NETHER, lo), "obsidian");
                    runCommand("history undo block");
                });
                stepUntil(3, 200, () -> cornerBefore.equals(block(World.OVERWORLD, hi)));
                step(10, () -> {
                    check("undone_overworld", block(World.OVERWORLD, hi), cornerBefore);
                    check("nether_kept", block(World.NETHER, lo), "obsidian");
                    runRaw("execute in minecraft:the_nether run setblock " + xyz(lo).replace(',', ' ') + " minecraft:netherrack");
                    runRaw("execute in minecraft:the_nether run forceload remove " + r.getX() + " " + r.getZ());
                    runRaw("execute in minecraft:overworld run tp @s " + r.getX() + " " + (r.getY() + 20) + " " + r.getZ());
                });
                stepUntil(5, 400, () -> MC.world != null && MC.world.getRegistryKey() == World.OVERWORLD);
                step(20, () -> {
                    check("back", MC.world.getRegistryKey().getValue().getPath(), "overworld");
                    MC.setScreen(new BuildPaliEditorScreen());   // changing dimension closed it, and later cases use it
                });
                step(5, () -> { });
            },
            () -> { },
            MouseCases::run,
            () -> {
                String steps = MouseCases.seen.toString();
                if (steps.contains("threw")) problems.add("a step threw:" + steps);
                if (!seen2.toString().contains("back=")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen2;
            }, 0));
    }
}
