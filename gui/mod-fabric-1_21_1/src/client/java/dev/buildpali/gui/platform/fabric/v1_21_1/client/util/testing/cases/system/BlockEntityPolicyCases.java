package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import dev.buildpali.core.logic.blockentity.BlockEntityWriteScope;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.ToolSweepCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;

/**
 * The block-entity policy on each write path (paste, set with NBT from chat and the GUI, the NBT panel, undo) for each
 * actor (operator, player without the node, AI): a sign's click command and a command block's command are blocked or
 * kept as it says.
 */
public final class BlockEntityPolicyCases {

    private BlockEntityPolicyCases() {}

    private static final int REGION = 367;
    private static final String NODE = "buildpali.blockentity.privileged";
    private static final String CLICK_SIGN = "{front_text:{messages:['{\"text\":\"policy\",\"clickEvent\":"
        + "{\"action\":\"run_command\",\"value\":\"/say pwned\"}}','\"\"','\"\"','\"\"']}}";
    /** Mixed-case NBT with spaces: the command words around it are case-insensitive, the NBT is not. */
    private static final String SET_COMMAND = "command_block{Command:\"say Hi There\",TrackOutput:0b}";
    private static final String SET_SIGN = "oak_sign{front_text:{messages:['{\"text\":\"Set Sign\",\"clickEvent\":"
        + "{\"action\":\"run_command\",\"value\":\"/say Hi\"}}','\"\"','\"\"','\"\"']}}";
    private static final List<String> problems = new ArrayList<>();
    private static final StringBuilder seen = new StringBuilder();

    private static BlockPos at(int x, int y, int z) {
        return regionMin(REGION).add(x, y, z);
    }

    /** The actor the next writes are by: the stand-in permission mod denies the node for a player without it. */
    private static void actor(boolean privileged) {
        PermissionCases.hook();
        if (privileged) PermissionCases.ANSWERS.remove(NODE);
        else PermissionCases.ANSWERS.put(NODE, TriState.FALSE);
        MC.getServer().submitAndJoin(PermissionService::clearCache);
    }

    /** Starts or ends an AI run for the harness player, as the AI command runner does. */
    private static void aiRun(boolean start) {
        if (start) BlockEntityWriteScope.enterAi(MC.player.getUuidAsString());
        else BlockEntityWriteScope.exitAi(MC.player.getUuidAsString());
    }

    /** Places a block with block-entity data straight into the world (the "already there" source, not a BP write). */
    private static void placeRaw(BlockPos p, net.minecraft.block.Block block, String snbt) {
        MC.getServer().submitAndJoin(() -> {
            try {
                ServerWorld w = MC.getServer().getOverworld();
                w.setBlockState(p, block.getDefaultState());
                BlockEntity be = w.getBlockEntity(p);
                if (be != null && snbt != null) {
                    be.read(StringNbtReader.parse(snbt), w.getRegistryManager());
                    be.markDirty();
                }
            } catch (Exception e) {
                problems.add("! place " + p + ": " + e);
            }
        });
    }

    /** The block entity's NBT at {@code p} as text ("(none)" when there is none). */
    private static String nbt(BlockPos p) {
        return onServer(server -> {
            ServerWorld w = server.getOverworld();
            BlockEntity be = w.getBlockEntity(p);
            if (be == null) return "(none)";
            NbtCompound c = be.createNbt(w.getRegistryManager());
            return c.toString();
        }, "(query failed)");
    }

    private static void select(BlockPos a, BlockPos b) {
        GuiEditorPackets.selectPos(1, a);
        GuiEditorPackets.selectPos(2, b);
    }

    /** Pastes the copied column (clipboard relative to its min corner) with its sign on {@code signAt}. */
    private static void paste(BlockPos signAt) {
        GuiEditorPackets.pasteAt(signAt);
    }

    /** Fills the one block {@code p} with an NBT pattern from chat ({@code /bp edit set}) or the GUI's set op. */
    private static void setWithNbt(BlockPos p, String pattern, boolean gui, String blockId) {
        step(4, () -> select(p, p));
        step(4, () -> {
            if (gui) GuiEditorPackets.op("set", pattern);
            else runCommand("edit set " + pattern);
        });
        stepUntil(10, 400, () -> serverHas(p, blockId));
    }

    private static String panelTarget(BlockPos p) {
        return "block:" + p.getX() + "," + p.getY() + "," + p.getZ();
    }

    /** The sign and command block a paste at {@code band} left, wherever the clipboard's offset put them. */
    private static String pasted(int band) {
        return onServer(server -> {
            ServerWorld w = server.getOverworld();
            StringBuilder sb = new StringBuilder();
            for (BlockPos p : BlockPos.iterate(at(3, 0, band - 1), at(9, 4, band + 3))) {
                BlockEntity be = w.getBlockEntity(p);
                if (be != null) sb.append(be.createNbt(w.getRegistryManager())).append(';');
            }
            return sb.toString();
        }, "(query failed)");
    }

    /** Back to air: the source blocks were put straight into the world, so no undo takes them away. */
    private static void clearRegion() {
        MC.getServer().submitAndJoin(() -> {
            ServerWorld w = MC.getServer().getOverworld();
            for (BlockPos p : BlockPos.iterate(at(0, 0, 0), at(14, 4, 20))) {
                if (!w.getBlockState(p).isAir()) w.setBlockState(p, Blocks.AIR.getDefaultState());
            }
        });
    }

    private static void expect(String label, String text, String needle, boolean want) {
        boolean has = text.contains(needle);
        seen.append(' ').append(label).append('=').append(has);
        if (has != want) problems.add(label + ": " + (want ? "lost " : "kept ") + needle + " in " + text);
    }

    public static void add(List<Case> CASES) {
        CASES.add(new Case("blockentity.policy_paths_actors", REGION,
            () -> { },
            () -> {
                begin();
                problems.clear();
                seen.setLength(0);
                BlockPos src = at(1, 1, 1);
                BlockPos signP = at(12, 1, 1), cmdP = at(12, 1, 3), signO = at(12, 1, 5), cmdO = at(12, 1, 7);
                step(2, () -> {
                    actor(true);
                    // the source: a sign whose text runs a command when clicked, and a command block with a command
                    placeRaw(src, Blocks.OAK_SIGN, CLICK_SIGN);
                    placeRaw(src.add(0, 0, 2), Blocks.COMMAND_BLOCK, "{Command:\"say pwned\"}");
                    placeRaw(signP, Blocks.OAK_SIGN, null);
                    placeRaw(cmdP, Blocks.COMMAND_BLOCK, null);
                    placeRaw(signO, Blocks.OAK_SIGN, null);
                    placeRaw(cmdO, Blocks.COMMAND_BLOCK, null);
                    select(src, src.add(0, 0, 2));
                    GuiEditorPackets.op("copy");
                });
                // each actor's writes land before the next actor is set: the server reads the permission when it writes
                // a player without the node: paste and the NBT panel
                step(20, () -> {
                    actor(false);
                    paste(at(5, 1, 4));
                    GuiEditorPackets.nbtEdit(panelTarget(signP), CLICK_SIGN);
                    GuiEditorPackets.nbtEdit(panelTarget(cmdP), "{Command:\"say pwned\",auto:1b}");
                });
                stepUntil(10, 400, () -> pasted(4).contains("policy") && nbt(signP).contains("policy")
                    && nbt(cmdP).contains("auto:1b"));
                // the operator: the same writes keep everything
                step(2, () -> {
                    actor(true);
                    paste(at(5, 1, 10));
                    GuiEditorPackets.nbtEdit(panelTarget(signO), CLICK_SIGN);
                    GuiEditorPackets.nbtEdit(panelTarget(cmdO), "{Command:\"say pwned\",auto:1b}");
                });
                stepUntil(10, 400, () -> pasted(10).contains("policy") && nbt(signO).contains("policy")
                    && nbt(cmdO).contains("auto:1b"));
                // the AI, for that same operator: blocked as a player without the node
                step(2, () -> {
                    aiRun(true);
                    paste(at(5, 1, 16));
                });
                stepUntil(10, 400, () -> pasted(16).contains("policy"));
                step(2, () -> aiRun(false));
                // set with mixed-case NBT, from chat and from the GUI, for each actor
                BlockPos setCmdP = at(14, 1, 1), setSignP = at(14, 1, 3), setCmdO = at(14, 1, 5);
                BlockPos setSignO = at(14, 1, 7), setCmdA = at(14, 1, 9), setSignA = at(14, 1, 11);
                step(2, () -> actor(false));
                setWithNbt(setCmdP, SET_COMMAND, false, "minecraft:command_block");
                setWithNbt(setSignP, SET_SIGN, true, "minecraft:oak_sign");
                step(2, () -> actor(true));
                setWithNbt(setCmdO, SET_COMMAND, true, "minecraft:command_block");
                setWithNbt(setSignO, SET_SIGN, false, "minecraft:oak_sign");
                step(2, () -> aiRun(true));
                setWithNbt(setCmdA, SET_COMMAND, false, "minecraft:command_block");
                setWithNbt(setSignA, SET_SIGN, false, "minecraft:oak_sign");
                step(2, () -> aiRun(false));
                // undo puts back what the world held, for a player without the node too
                step(2, () -> {
                    actor(false);
                    select(src, src);
                    GuiEditorPackets.op("set", "stone");
                });
                stepUntil(10, 400, () -> serverHas(src, "minecraft:stone"));
                step(2, () -> runCommand("history undo block"));
                stepUntil(10, 400, () -> serverHas(src, "minecraft:oak_sign"));
                step(10, () -> {
                    actor(true);
                    String player = pasted(4), op = pasted(10), ai = pasted(16);
                    expect("player_paste_text", player, "policy", true);
                    expect("player_paste_click", player, "run_command", false);
                    expect("player_paste_command", player, "say pwned", false);
                    expect("player_panel_click", nbt(signP), "run_command", false);
                    expect("player_panel_command", nbt(cmdP), "say pwned", false);
                    expect("op_paste_click", op, "run_command", true);
                    expect("op_paste_command", op, "say pwned", true);
                    expect("op_panel_click", nbt(signO), "run_command", true);
                    expect("op_panel_command", nbt(cmdO), "say pwned", true);
                    expect("ai_paste_text", ai, "policy", true);
                    expect("ai_paste_click", ai, "run_command", false);
                    expect("ai_paste_command", ai, "say pwned", false);
                    expect("undo_restores_click", nbt(src), "run_command", true);
                    // set with NBT: the operator keeps the command (case and spaces intact), the others lose it;
                    // each set must have placed its block, or "lost" below would pass on a failed parse
                    expect("player_set_placed", nbt(setCmdP) + nbt(setSignP), "(none)", false);
                    expect("op_set_placed", nbt(setCmdO) + nbt(setSignO), "(none)", false);
                    expect("ai_set_placed", nbt(setCmdA) + nbt(setSignA), "(none)", false);
                    expect("op_set_command", nbt(setCmdO), "say Hi There", true);
                    expect("op_set_click", nbt(setSignO), "run_command", true);
                    expect("op_set_text", nbt(setSignO), "Set Sign", true);
                    expect("player_set_command", nbt(setCmdP), "say Hi", false);
                    expect("player_set_text", nbt(setSignP), "Set Sign", true);
                    expect("player_set_click", nbt(setSignP), "run_command", false);
                    expect("ai_set_command", nbt(setCmdA), "say Hi", false);
                    expect("ai_set_text", nbt(setSignA), "Set Sign", true);
                    expect("ai_set_click", nbt(setSignA), "run_command", false);
                    seen.append(" done");
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                actor(true);
                clearRegion();
                String steps = MouseCases.seen.toString();
                if (steps.contains("threw")) problems.add("a step threw:" + steps);
                if (!seen.toString().contains(" done")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS" : "FAIL " + problems) + " ||" + seen;
            }, 0));

        // exact(sign(...)) as typed in chat: twenty numbered signs on twenty cells, one each; nbt(...) obeys the policy
        CASES.add(new Case("pattern.exact_numbered_signs", 384,
            () -> { },
            () -> {
                begin();
                problems.clear();
                seen.setLength(0);
                BlockPos r = regionMin(384);
                step(2, () -> {
                    actor(true);
                    select(r.add(1, 0, 1), r.add(5, 0, 4));
                });
                step(2, () -> runCommand("edit set exact(stone,weight(3,dirt))"));
                stepUntil(10, 400, () -> countOf(MC, 384, "minecraft:dirt") + countOf(MC, 384, "minecraft:stone") == 20);
                step(4, () -> {
                    problemUnless(countOf(MC, 384, "minecraft:stone") == 5, "stone " + countOf(MC, 384, "minecraft:stone") + " of 20 (5)");
                    select(r.add(1, 1, 1), r.add(5, 1, 4));
                });
                step(2, () -> runCommand("edit set exact(sign(oak_sign,'No. $calc(($f-1)*5+$r) of $calc(4*5)', f=1..4, r=1..$calc($f+4), where=$r <= 5))"));
                stepUntil(10, 400, () -> countOf(MC, 384, "minecraft:oak_sign") == 20);
                step(10, () -> {
                    String read = signLines(r.add(1, 1, 1), r.add(5, 1, 4));
                    for (int i = 1; i <= 20; i++) {
                        problemUnless(read.contains("|No. " + i + " of 20|"), "no sign " + i + " in " + read);
                    }
                });
                step(2, () -> {
                    aiRun(true);
                    select(r.add(8, 1, 8), r.add(8, 1, 8));
                });
                step(2, () -> runCommand("edit set nbt(command_block,'{Command:\"say pwned\",auto:1b}')"));
                stepUntil(10, 400, () -> serverHas(r.add(8, 1, 8), "minecraft:command_block"));
                step(4, () -> {
                    aiRun(false);
                    String data = nbt(r.add(8, 1, 8));
                    expect("ai_nbt_auto", data, "auto:1b", true);
                    expect("ai_nbt_command", data, "say pwned", false);
                    select(r.add(9, 1, 9), r.add(9, 1, 9));
                });
                // refused: a name no sign has, and a block without data
                step(2, () -> runCommand("edit set nbt(oak_sign,'{front_txt:{}}')"));
                step(2, () -> runCommand("edit set nbt(stone,'{Lock:\"a\"}')"));
                step(20, () -> {
                    problemUnless(serverHas(r.add(9, 1, 9), "minecraft:air"), "data that does not fit was placed");
                    seen.append(" done");
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                if (MouseCases.seen.toString().contains("threw")) problems.add("a step threw:" + MouseCases.seen);
                if (!seen.toString().contains(" done")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS 5 stone and 15 dirt, signs 1..20 once each" : "FAIL " + problems) + " ||" + seen;
            }, 3));

        // for=(...): one line per combination, each at its own at=, one undo for the whole line, all or nothing
        CASES.add(new Case("command.repeat_for", 385,
            () -> { },
            () -> {
                begin();
                problems.clear();
                seen.setLength(0);
                BlockPos r = regionMin(385);
                int x = r.getX(), y = r.getY(), z = r.getZ();
                step(2, () -> actor(true));
                step(2, () -> runCommand("edit set sign(oak_sign,'$f-$r') at=" + x + "+$r," + y + "+$f,"
                    + (z + 1) + " for=(f=1..4, r=1..$f, where=$r != 3)"));
                stepUntil(10, 400, () -> countOf(MC, 385, "minecraft:oak_sign") == 8);
                step(4, () -> {
                    String read = signLines(r.add(1, 1, 1), r.add(4, 4, 1));
                    problemUnless(read.equals("|1-1|2-1|2-2|3-1|3-2|4-1|4-2|4-4|"), "signs " + read);
                });
                // the last of the five is no whole coordinate: the four before it must not be placed either
                step(2, () -> runCommand("edit set gold_block at=" + x + "+12/$i," + y + "," + z + " for=(i=2..5)"));
                step(20, () -> problemUnless(countOf(MC, 385, "minecraft:gold_block") == 0, "a refused line placed something"));
                step(2, () -> runCommand("generate sphere glass 1 at=" + x + "+$i*4," + (y + 9) + "," + (z + 4) + " for=(i=1..2)"));
                stepUntil(10, 400, () -> serverHas(r.add(4, 9, 4), "minecraft:glass") && serverHas(r.add(8, 9, 4), "minecraft:glass"));
                // every option a shape takes, in one line: four cones of a mix, each cell only where there was air
                step(2, () -> runCommand("generate cone weight(3,stone_bricks),mossy_stone_bricks 0+1 1+$f at=" + x
                    + "+$r*2," + y + "+$f*3," + (z + 7) + " dir=down hollow=false diameter=false scale=1 object=false mask=air()|#leaves"
                    + " seed=7 for=(f=1..2,r=1..$f+2,where=($f+$r)%2==0)"));
                stepUntil(10, 400, () -> countOf(MC, 385, "minecraft:stone_bricks") + countOf(MC, 385, "minecraft:mossy_stone_bricks") >= 8);
                // stopped while it runs: the lines still waiting do not run, and what was placed is one undo step (a cancel: jobs.cancel_takes_back)
                int[] placed = new int[1], before = new int[1];
                step(20, () -> runCommand("edit set clay at=" + x + "+$a," + y + "+$c," + z + "+$b for=(c=10..11,a=1..10,b=1..10,d=1..5)"));   // 1000 lines: the stop comes in time
                // once two cells are there: what those lines placed stays
                stepUntil(1, 400, () -> countOf(MC, 385, "minecraft:clay") >= 2);
                step(0, () -> {
                    before[0] = countOf(MC, 385, "minecraft:clay");
                    runCommand("system job stop");
                });
                // the server has dealt with it: a slow client runs thirty ticks at once, before the last cells reach it
                stepUntil(2, 400, () -> dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.bpJobs() == 0);
                step(30, () -> {
                    placed[0] = countOf(MC, 385, "minecraft:clay");
                    problemUnless(placed[0] >= before[0] && placed[0] < 200, "stopped at " + before[0] + " cells of 200, left with " + placed[0]);
                });
                step(20, () -> {
                    problemUnless(countOf(MC, 385, "minecraft:clay") == placed[0], "the stopped line went on");
                    if (placed[0] > 0) runCommand("history undo block");
                });
                step(20, () -> {
                    problemUnless(countOf(MC, 385, "minecraft:clay") == 0, "one undo left clay of the stopped line");
                    problemUnless(countOf(MC, 385, "minecraft:oak_sign") == 8, "the undo went further than the stopped line");
                    runCommand("custom macro record harness_for");
                });
                long[] from = new long[1];
                step(20, () -> {
                    seen.append(" cone cells ").append(countOf(MC, 385, "minecraft:stone_bricks") + countOf(MC, 385, "minecraft:mossy_stone_bricks"));
                    from[0] = System.currentTimeMillis();
                    runCommand("edit set dirt at=" + x + "+$a," + y + "," + z + "+$b for=(a=1..10,b=1..10)");
                });
                stepUntil(1, 600, () -> countOf(MC, 385, "minecraft:dirt") == 100);
                step(2, () -> runCommand("custom macro stop"));
                step(4, () -> {
                    String chat = ToolSweepCases.chatTail();
                    problemUnless(chat.matches("(?s).*harness_for.*\\D1( commands|개).*"), "the macro is not one line: " + chat);
                    runCommand("custom macro delete harness_for");
                    seen.append(" stopped after ").append(placed[0]);
                });
                step(10, () -> seen.append(" 100 lines in at most ").append(System.currentTimeMillis() - from[0]).append(" ms, done"));
            },
            () -> { },
            MouseCases::run,
            () -> {
                if (MouseCases.seen.toString().contains("threw")) problems.add("a step threw:" + MouseCases.seen);
                if (!seen.toString().contains(" done")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS 8 signs, 2 spheres, 4 cones, 100 cells" : "FAIL " + problems) + " ||" + seen;
            }, 4));

        // a list file names signs in order, line i at place i, and near() decides on the blocks before the edit
        CASES.add(new Case("command.list_file", 387,
            () -> { },
            () -> {
                begin();
                problems.clear();
                seen.setLength(0);
                BlockPos r = regionMin(387);
                step(2, () -> {
                    actor(true);
                    try {
                        java.nio.file.Files.createDirectories(harnessList().getParent());
                        java.nio.file.Files.write(harnessList(), List.of("Kim,101", "", "Lee,102", "박,103"));
                    } catch (java.io.IOException e) {
                        problems.add("list file: " + e);
                    }
                });
                step(2, () -> runCommand("edit set sign(oak_sign,'$name[0] $name[1]') at=" + r.getX() + "+1+$i," + r.getY() + "," + r.getZ()
                    + " for=(i=0..9,name=list(harness_names,$i))"));
                stepUntil(10, 400, () -> countOf(MC, 387, "minecraft:oak_sign") == 3);
                step(4, () -> {
                    String read = signLines(r.add(1, 0, 0), r.add(10, 0, 0));
                    problemUnless(read.equals("|Kim 101|Lee 102|박 103|"), "signs " + read);
                });
                // a list in a variable: each item at the place of its number, then the items one after another
                step(2, () -> {
                    runCommand("custom arguments add harness_wall weight(3,gold_block),iron_block,emerald_block");
                    runCommand("edit set $harness_wall[$i] at=" + r.getX() + "+$i," + (r.getY() + 2) + "," + r.getZ()
                        + " for=(i=0..$harness_wall.length-1)");
                });
                step(20, () -> {
                    String[] wall = {"gold_block", "iron_block", "emerald_block"};
                    for (int i = 0; i < wall.length; i++) {
                        problemUnless(isBlock(r.add(i, 2, 0), "minecraft:" + wall[i]), "item " + i + " is not " + wall[i]);
                    }
                    runCommand("edit replace $block air for=(block=$harness_wall) box=" + corner(r, 0, 2, 0) + ".." + corner(r, 9, 2, 9));
                });
                step(20, () -> {
                    for (int i = 0; i < 3; i++) problemUnless(isBlock(r.add(i, 2, 0), "minecraft:air"), "item " + i + " was not replaced");
                    runCommand("custom arguments delete harness_wall");
                });
                step(2, () -> runCommand("edit set stone box=" + corner(r, 0, 4, 0) + ".." + corner(r, 10, 4, 10)));
                step(20, () -> runCommand("edit set gold_block at=" + corner(r, 5, 4, 5)));
                step(20, () -> runCommand("edit set dirt box=" + corner(r, 0, 4, 0) + ".." + corner(r, 10, 4, 10)
                    + " mask=near(gold_block,3)&stone"));
                step(20, () -> {
                    // the 29 cells of a flat disc of radius 3, without the gold in its middle
                    problemUnless(countOf(MC, 387, "minecraft:dirt") == 28, "near gave " + countOf(MC, 387, "minecraft:dirt"));
                    try {
                        java.nio.file.Files.delete(harnessList());
                    } catch (java.io.IOException e) {
                        problems.add("list file: " + e);
                    }
                    seen.append(" done");
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                if (MouseCases.seen.toString().contains("threw")) problems.add("a step threw:" + MouseCases.seen);
                if (!seen.toString().contains(" done")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS 3 signs from a file, 3 items of a variable, 28 cells near gold" : "FAIL " + problems) + " ||" + seen;
            }, 6));

        // spaced() keeps its distance in a real edit, spaced2d() puts flowers on the ground, a bayer gradient is half and half
        CASES.add(new Case("pattern.spaced_and_dither", 386,
            () -> { },
            () -> {
                begin();
                problems.clear();
                seen.setLength(0);
                BlockPos r = regionMin(386);
                String at = " box=" + corner(r, 0, 0, 0) + "..";
                step(2, () -> actor(true));
                step(2, () -> runCommand("edit set spaced(4,emerald_block)" + at + corner(r, 9, 5, 9) + " seed=3"));
                // how many fit follows from the seed and the place, and each run stands somewhere else (4 to 8 seen)
                step(20, () -> spacing(r, "minecraft:emerald_block", 4, 2));
                step(2, () -> runCommand("edit set grass_block" + " box=" + corner(r, 0, 6, 0) + ".." + corner(r, 9, 6, 9)));
                step(20, () -> runCommand("edit set spaced2d(3,poppy) box=" + corner(r, 0, 7, 0) + ".." + corner(r, 9, 8, 9)
                    + " mask=air&above(grass_block)"));
                step(20, () -> spacing(r, "minecraft:poppy", 3, 2));
                // one flat layer half way along the gradient: the weave gives each block exactly half of an 8x8 tile
                step(2, () -> runCommand("edit set gradient(y,gold_block,iron_block,from=" + (r.getY() + 9) + ",to=" + (r.getY() + 11)
                    + ",dither=bayer) box=" + corner(r, 0, 10, 0) + ".." + corner(r, 7, 10, 7)));
                // counted on the client, which hears of the edit a moment later
                stepUntil(5, 60, () -> countOf(MC, 386, "minecraft:gold_block") + countOf(MC, 386, "minecraft:iron_block") >= 64);
                step(20, () -> {
                    int gold = countOf(MC, 386, "minecraft:gold_block"), iron = countOf(MC, 386, "minecraft:iron_block");
                    problemUnless(gold == 32 && iron == 32, "bayer gave " + gold + " gold, " + iron + " iron");
                    seen.append(" done");
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                if (MouseCases.seen.toString().contains("threw")) problems.add("a step threw:" + MouseCases.seen);
                if (!seen.toString().contains(" done")) problems.add("the checks did not all run");
                return (problems.isEmpty() ? "PASS spaced blocks, flowers and an even weave" : "FAIL " + problems) + " ||" + seen;
            }, 4));
    }

    private static java.nio.file.Path harnessList() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("buildpali").resolve("lists").resolve("harness_names.txt");
    }

    private static String corner(BlockPos r, int x, int y, int z) {
        return (r.getX() + x) + "," + (r.getY() + y) + "," + (r.getZ() + z);
    }

    /** Asks for at least {@code least} blocks {@code id} in region 386, no two nearer than {@code distance}. */
    private static void spacing(BlockPos r, String id, int distance, int least) {
        List<BlockPos> found = onServer(server -> {
            List<BlockPos> cells = new ArrayList<>();
            for (BlockPos p : BlockPos.iterate(r, r.add(11, 11, 11))) {
                if (Registries.BLOCK.getId(server.getOverworld().getBlockState(p).getBlock()).toString().equals(id)) cells.add(p.toImmutable());
            }
            return cells;
        }, List.<BlockPos>of());
        for (BlockPos a : found) {
            for (BlockPos b : found) {
                problemUnless(a.equals(b) || a.getSquaredDistance(b) >= distance * distance, id + " at " + a + " and " + b);
            }
        }
        problemUnless(found.size() >= least, found.size() + " " + id);
        seen.append(' ').append(found.size()).append(' ').append(id);
    }

    private static void problemUnless(boolean ok, String problem) {
        if (!ok) problems.add(problem);
    }

    /** The first line of every sign in the box, each between bars. */
    private static String signLines(BlockPos from, BlockPos to) {
        return onServer(server -> {
            StringBuilder out = new StringBuilder("|");
            for (BlockPos p : BlockPos.iterate(from, to)) {
                if (server.getOverworld().getBlockEntity(p) instanceof SignBlockEntity sign) {
                    out.append(sign.getFrontText().getMessage(0, false).getString()).append('|');
                }
            }
            return out.toString();
        }, "(query failed)");
    }
}
