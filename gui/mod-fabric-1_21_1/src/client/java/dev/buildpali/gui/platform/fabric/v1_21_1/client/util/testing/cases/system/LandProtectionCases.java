package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import com.mojang.authlib.GameProfile;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import eu.pb4.common.protection.api.CommonProtection;
import eu.pb4.common.protection.api.ProtectionProvider;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;

/**
 * Edits on a server with a land protection mod (this case plays the mod, through the Common Protection API): with no
 * setting changed, somebody else's land is left alone and the rest is edited, counted and undone.
 */
public final class LandProtectionCases {

    private LandProtectionCases() {}

    static final Identifier CLAIMS = Identifier.of("buildpali_harness", "claims");
    private static final String TAG = "bp_claim_case";
    /** The run folder's own setting: an older run may have written "off" there (the default is checked in a unit test). */
    private static Boolean wasOn;
    private static final StringBuilder seen = new StringBuilder();
    private static final List<String> problems = new ArrayList<>();

    /** Questions asked on the server thread and on any other: a claim mod need not answer on another one. */
    private static final AtomicInteger ASKED = new AtomicInteger(), ASKED_ELSEWHERE = new AtomicInteger();

    /** One claim of somebody else's: nobody else may break or place in it. */
    record Claim(Box box) implements ProtectionProvider {
        @Override public boolean isProtected(World world, BlockPos pos) { return box.contains(pos.toCenterPos()); }
        /** Wrong on purpose, as Flan answers: an edit may not rely on the question about a whole box. */
        @Override public boolean isAreaProtected(World world, Box area) { return false; }
        @Override public boolean canBreakBlock(World w, BlockPos pos, GameProfile who, PlayerEntity player) { return may(w, pos); }
        @Override public boolean canPlaceBlock(World w, BlockPos pos, GameProfile who, PlayerEntity player) { return may(w, pos); }

        private boolean may(World w, BlockPos pos) {
            (w.getServer().isOnThread() ? ASKED : ASKED_ELSEWHERE).incrementAndGet();
            return !isProtected(w, pos);
        }
    }

    private static String block(BlockPos p) {
        String[] out = {""};
        MC.getServer().submitAndJoin(() -> out[0] = Registries.BLOCK.getId(MC.getServer().getOverworld().getBlockState(p).getBlock()).getPath());
        return out[0];
    }

    private static void check(String label, Object got, Object want) {
        seen.append(' ').append(label).append('=').append(got);
        if (!want.equals(got)) problems.add(label + " is " + got + ", not " + want);
    }

    public static void add(List<Case> CASES) {
        CASES.add(new Case("protection.on_by_itself", 453,
            () -> { },
            () -> {
                BlockPos r = regionMin(453);
                BlockPos lo = r.add(2, 3, 2), hi = r.add(9, 6, 9);   // the claim is the half from x+6 on
                BlockPos mine = lo, theirs = hi;
                String[] before = {"", "", ""};
                begin();
                step(2, () -> {
                    problems.clear();
                    seen.setLength(0);
                    ASKED.set(0);
                    ASKED_ELSEWHERE.set(0);
                    wasOn = BuildPaliCoreFabricMod.getConfig().isLandProtection();
                    BuildPaliCoreFabricMod.getConfig().setLandProtection(true);
                    before[0] = block(mine);
                    before[1] = block(theirs);
                    before[2] = block(r.add(6, 3, 2));
                    PermissionCases.hook();
                    PermissionCases.ANSWERS.clear();
                    PermissionCases.ANSWERS.put("buildpali.bypass.protection", TriState.FALSE);   // a builder, not the server's owner
                    PermissionCases.allowed("buildpali.bypass.protection", 4);                    // forgets the cached answers
                    MC.getServer().submitAndJoin(() -> CommonProtection.register(CLAIMS,
                        new Claim(new Box(r.getX() + 6, r.getY(), r.getZ(), r.getX() + 32, r.getY() + 40, r.getZ() + 32))));
                    runCommand("selection pos1 " + at(lo));
                    runCommand("selection pos2 " + at(hi));
                    runCommand("edit set gold_block");
                });
                stepUntil(3, 200, () -> "gold_block".equals(block(mine)));
                step(10, () -> {
                    check("mine", block(mine), "gold_block");
                    check("edge_mine", block(r.add(5, 3, 2)), "gold_block");
                    check("edge_theirs", block(r.add(6, 3, 2)), before[2]);
                    check("theirs", block(theirs), before[1]);
                    runCommand("history undo block");
                });
                stepUntil(3, 200, () -> before[0].equals(block(mine)));
                step(5, () -> {
                    check("undone", block(mine), before[0]);
                    // a glass block to stand on is a write too
                    runRaw("setblock " + at(r.add(8, 16, 8)) + " air");   // one from a run that broke off would look like one placed now
                    BlockPos over = r.add(8, 12, 8);
                    runRaw("tp @s " + at(over));
                    runCommand("navigate up 5");
                });
                step(10, () -> {
                    check("no_glass", block(r.add(8, 16, 8)), "air");
                    // an entity counts by the block it stands in, where it is and where it would go
                    stand(r.add(3, 9, 3));
                    stand(r.add(8, 9, 8));
                    runCommand("entity clone @e[tag=" + TAG + ",x=" + (r.getX() + 3) + ",dx=0] 5 0 0");
                    runCommand("entity move @e[tag=" + TAG + "] 0 1 0");
                });
                step(5, () -> {
                    check("cloned_into", stands(r, 0, 32, 0, 32), 2);
                    check("moved_mine", stands(r, 0, 6, 10, 11), 1);
                    check("moved_theirs", stands(r, 6, 32, 10, 11), 0);
                    runCommand("entity delete @e[tag=" + TAG + "]");
                });
                step(5, () -> {
                    check("left_mine", stands(r, 0, 6, 0, 32), 0);
                    check("left_theirs", stands(r, 6, 32, 0, 32), 1);
                    runRaw("kill @e[tag=" + TAG + "]");
                    // the same edit with the owner's right to pass
                    PermissionCases.ANSWERS.put("buildpali.bypass.protection", TriState.TRUE);
                    PermissionCases.allowed("buildpali.bypass.protection", 4);
                    runCommand("edit set gold_block");
                });
                stepUntil(3, 200, () -> "gold_block".equals(block(theirs)));
                step(5, () -> {
                    check("owner_passes", block(theirs), "gold_block");
                    runCommand("history undo block");
                });
                stepUntil(3, 200, () -> before[1].equals(block(theirs)));
                step(2, () -> {
                    check("asked", ASKED.get() > 0, true);
                    check("asked_on_another_thread", ASKED_ELSEWHERE.get(), 0);
                    leave();
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                leave();
                String steps = MouseCases.seen.toString();
                if (steps.contains("threw")) problems.add("a step threw:" + steps);
                if (!seen.toString().contains("owner_passes=")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen;
            }, 0));
        CASES.add(new Case("protection.biomes", 443,
            () -> { },
            () -> {
                BlockPos r = regionMin(443);
                // on the grid biomes are kept in: mine at a, one cell cut by the border at b, hers at c
                BlockPos a = new BlockPos((r.getX() + 3) & ~3, (r.getY() + 4) & ~3, (r.getZ() + 3) & ~3), b = a.add(4, 0, 0), c = a.add(8, 0, 0);
                Claim hers = new Claim(new Box(a.getX() + 7, r.getY(), r.getZ(), r.getX() + 32, r.getY() + 40, r.getZ() + 32));
                String[] was = {""};
                begin();
                step(4, () -> {
                    problems.clear();
                    seen.setLength(0);
                    wasOn = BuildPaliCoreFabricMod.getConfig().isLandProtection();
                    BuildPaliCoreFabricMod.getConfig().setLandProtection(true);
                    PermissionCases.hook();
                    PermissionCases.ANSWERS.clear();
                    PermissionCases.ANSWERS.put("buildpali.bypass.protection", TriState.FALSE);
                    PermissionCases.allowed("buildpali.bypass.protection", 4);
                    was[0] = biome(a);
                    runCommand("selection pos1 " + at(a));
                    runCommand("selection pos2 " + at(a.add(11, 3, 3)));
                    runCommand("edit biome set plains");
                });
                stepUntil(3, 200, () -> "plains plains plains".equals(biomes(a, b, c)));
                step(4, () -> {
                    check("before", biomes(a, b, c), "plains plains plains");
                    runCommand("edit set stone");
                    MC.getServer().submitAndJoin(() -> CommonProtection.register(CLAIMS, hers));
                    runCommand("edit biome set desert");
                });
                stepUntil(3, 200, () -> "desert".equals(biome(a)));
                step(4, () -> {
                    check("set", biomes(a, b, c), "desert plains plains");
                    runCommand("near biome jungle 12 at=" + at(b).replace(' ', ','));
                });
                stepUntil(3, 200, () -> "jungle".equals(biome(a)));
                step(4, () -> {
                    check("near", biomes(a, b, c), "jungle plains plains");
                    runCommand("edit replace stone biome(mushroom_fields)");
                });
                stepUntil(3, 200, () -> "mushroom_fields".equals(biome(a)));
                step(50, () -> {
                    check("pattern", biomes(a, b, c), "mushroom_fields plains plains");
                    // a step from before the land was hers: its undo and redo leave her land, as those of blocks do
                    MC.getServer().submitAndJoin(() -> CommonProtection.remove(CLAIMS));
                    runCommand("edit biome set savanna");
                });
                stepUntil(3, 200, () -> "savanna savanna savanna".equals(biomes(a, b, c)));
                step(4, () -> {
                    check("unclaimed", biomes(a, b, c), "savanna savanna savanna");
                    MC.getServer().submitAndJoin(() -> CommonProtection.register(CLAIMS, hers));
                    runCommand("history undo block");
                });
                stepUntil(3, 200, () -> "mushroom_fields".equals(biome(a)));
                step(4, () -> {
                    check("undo", biomes(a, b, c), "mushroom_fields savanna savanna");
                    MC.getServer().submitAndJoin(() -> CommonProtection.remove(CLAIMS));
                    runCommand("edit biome set plains");
                });
                stepUntil(3, 200, () -> "plains plains plains".equals(biomes(a, b, c)));
                step(4, () -> runCommand("history undo block"));
                stepUntil(3, 200, () -> "savanna".equals(biome(c)));
                step(4, () -> {
                    check("undone", biomes(a, b, c), "mushroom_fields savanna savanna");
                    MC.getServer().submitAndJoin(() -> CommonProtection.register(CLAIMS, hers));
                    runCommand("history redo block");
                });
                stepUntil(3, 200, () -> "plains".equals(biome(a)));
                step(4, () -> {
                    check("redo", biomes(a, b, c), "plains savanna savanna");
                    // a command block is no player: its edits are held back by nobody's land, as those of blocks
                    byCommandBlock("selection pos1 " + at(a));
                    byCommandBlock("selection pos2 " + at(a.add(11, 3, 3)));
                    byCommandBlock("edit biome set jungle");
                });
                stepUntil(3, 200, () -> "jungle jungle jungle".equals(biomes(a, b, c)));
                step(4, () -> {
                    check("command_block", biomes(a, b, c), "jungle jungle jungle");
                    byCommandBlock("history undo block");
                });
                stepUntil(3, 200, () -> "plains savanna savanna".equals(biomes(a, b, c)));
                step(4, () -> {
                    check("command_block_undo", biomes(a, b, c), "plains savanna savanna");
                    leave();
                    runCommand("edit set air");
                    runCommand("edit biome set " + was[0]);
                });
                stepUntil(3, 200, () -> was[0].equals(biome(c)) && was[0].equals(biome(a)));
                step(4, () -> check("put_back", biome(b), was[0]));
            },
            () -> { },
            MouseCases::run,
            () -> {
                leave();
                String steps = MouseCases.seen.toString();
                if (steps.contains("threw")) problems.add("a step threw:" + steps);
                if (!seen.toString().contains("put_back=")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen;
            }, 0));
    }

    private static void byCommandBlock(String command) {
        MC.getServer().submitAndJoin(() -> MC.getServer().getCommandManager()
            .executeWithPrefix(MC.getServer().getCommandSource().withLevel(2), "bp " + command));
    }

    /** The biome of the 4x4x4 cell {@code p} lies in. */
    private static String biome(BlockPos p) {
        String[] out = {""};
        MC.getServer().submitAndJoin(() -> out[0] = MC.getServer().getOverworld()
            .getBiomeForNoiseGen(p.getX() >> 2, p.getY() >> 2, p.getZ() >> 2).getIdAsString().replace("minecraft:", ""));
        return out[0];
    }

    private static String biomes(BlockPos a, BlockPos b, BlockPos c) {
        return biome(a) + " " + biome(b) + " " + biome(c);
    }

    private static void stand(BlockPos p) {
        runRaw("summon armor_stand " + at(p) + " {NoGravity:1b,Tags:[\"" + TAG + "\"]}");
    }

    /** How many of the case's armor stands are in that part of the region (x and y from, to). */
    private static int stands(BlockPos r, int x0, int x1, int y0, int y1) {
        int[] n = {0};
        MC.getServer().submitAndJoin(() -> n[0] = MC.getServer().getOverworld().getEntitiesByClass(ArmorStandEntity.class,
            new Box(r.getX() + x0, r.getY() + y0, r.getZ(), r.getX() + x1, r.getY() + y1, r.getZ() + 32),
            // by the block it stands in: a stand is two blocks tall, so the box alone also finds the ones below
            e -> e.getCommandTags().contains(TAG) && e.getBlockY() >= r.getY() + y0 && e.getBlockY() < r.getY() + y1).size());
        return n[0];
    }

    private static void leave() {
        if (wasOn != null) BuildPaliCoreFabricMod.getConfig().setLandProtection(wasOn);
        PermissionCases.ANSWERS.clear();
        PermissionCases.allowed("buildpali.bypass.protection", 4);
        MC.getServer().submitAndJoin(() -> CommonProtection.remove(CLAIMS));
    }

    private static String at(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }
}
