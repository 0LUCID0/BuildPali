package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.core.logic.blockentity.BlockEntityWriteScope;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/** Editor harness cases: {@code /bp run} undoes what the game's own commands change, blocks, chests and entities. */
public final class VanillaRunCases {

    private VanillaRunCases() {}

    private static final int BLOCKS = 409;
    private static final int ENTITIES = 410;
    private static final List<String> problems = new ArrayList<>();

    public static void add(List<Case> cases) {
        cases.add(new Case("commands.run_vanilla_blocks", BLOCKS, () -> { }, () -> {
            begin();
            BlockPos r = regionMin(BLOCKS), chest = r.add(2, 1, 2), corner = r.add(3, 2, 3);
            String full = "count:5";
            // an edit on another selection first: undoing a /bp run must not go back to that one
            MouseCases.step(4, () -> {
                run("/bp selection pos1 " + at(r.add(9, 1, 9)));
                run("/bp selection pos2 " + at(r.add(9, 1, 9)));
                run("/bp edit set stone");
            });
            MouseCases.stepUntil(2, 60, () -> serverHas(r.add(9, 1, 9), "minecraft:stone"));
            MouseCases.step(2, () -> run("/bp history undo"));
            MouseCases.stepUntil(2, 60, () -> serverHas(r.add(9, 1, 9), "minecraft:air"));
            MouseCases.step(4, () -> {
                run("/fill " + at(r.add(1, 1, 1)) + " " + at(corner) + " air");
                run("/setblock " + at(chest) + " chest{Items:[{Slot:3b,id:\"minecraft:diamond\",count:5}]}");
                run("/bp selection pos1 " + at(r.add(1, 1, 1)));
                run("/bp selection pos2 " + at(corner));
            });
            // the game empties the chest before it replaces it
            MouseCases.step(4, () -> run("/bp run fill $pos1 $pos2 gold_block"));
            MouseCases.stepUntil(2, 60, () -> serverHas(chest, "minecraft:gold_block"));
            MouseCases.step(2, () -> {
                check("filled", serverHas(corner, "minecraft:gold_block") && serverHas(chest, "minecraft:gold_block"));
                run("/bp history undo");
            });
            MouseCases.stepUntil(2, 60, () -> serverHas(chest, "minecraft:chest") && data(chest).contains(full));
            MouseCases.step(2, () -> {
                check("the chest came back full: " + data(chest), data(chest).contains(full));
                check("the air came back", serverHas(corner, "minecraft:air"));
                run("/bp history redo");
            });
            MouseCases.stepUntil(2, 60, () -> serverHas(chest, "minecraft:gold_block"));
            MouseCases.step(2, () -> {
                check("redone", serverHas(chest, "minecraft:gold_block"));
                run("/bp history undo");
            });
            MouseCases.stepUntil(2, 60, () -> data(chest).contains(full));
            // data without writing the block; two spaces in a text stay two
            MouseCases.step(2, () -> run("/bp run data merge block " + at(chest) + " {CustomName:'\"A  B\"'}"));
            MouseCases.stepUntil(2, 60, () -> data(chest).contains("A  B"));
            MouseCases.step(2, () -> {
                check("the name as typed: " + data(chest), data(chest).contains("A  B"));
                run("/bp history undo");
            });
            MouseCases.stepUntil(2, 60, () -> !data(chest).contains("A  B"));
            MouseCases.step(2, () -> {
                check("the name went, the items stayed: " + data(chest), !data(chest).contains("A  B") && data(chest).contains(full));
                // typed at once: the game's command sees the edit before it, and each is one undo
                run("/bp edit set stone");
                run("/bp run fill $pos1 $pos2 dirt replace stone");
            });
            MouseCases.stepUntil(2, 80, () -> serverHas(corner, "minecraft:dirt"));
            MouseCases.step(2, () -> {
                check("the fill saw the edit before it (" + MC.getServer().getOverworld().getBlockState(corner) + ")", serverHas(corner, "minecraft:dirt") && serverHas(chest, "minecraft:dirt"));
                run("/bp history undo");
            });
            MouseCases.stepUntil(2, 60, () -> serverHas(corner, "minecraft:stone"));
            MouseCases.step(2, () -> {
                check("one undo took back only the fill", serverHas(corner, "minecraft:stone") && serverHas(chest, "minecraft:stone"));
                run("/bp history undo");
            });
            MouseCases.stepUntil(2, 60, () -> data(chest).contains(full));
            MouseCases.step(2, () -> {
                check("the next undo took back the edit: " + data(chest), data(chest).contains(full) && serverHas(corner, "minecraft:air"));
                check("bp in run", !run("/bp run bp edit set stone").isEmpty() && serverHas(corner, "minecraft:air"));
                String id = MC.player.getUuidAsString();
                BlockEntityWriteScope.enterAi(id);
                try {
                    run("/bp run setblock " + at(corner) + " tnt");
                } finally {
                    BlockEntityWriteScope.exitAi(id);
                }
                check("an AI's command ran", serverHas(corner, "minecraft:air"));
                List<String> offered = AliasArgCases.suggest("bp run setbl");
                check("suggestions: " + offered, offered.contains("setblock"));
                offered = AliasArgCases.suggest("bp run setblock " + at(corner) + " minecraft:diamond_bl");
                check("block suggestions: " + offered, offered.contains("minecraft:diamond_block"));
                check("bp is offered", !AliasArgCases.suggest("bp run ").contains("bp"));
            });
        }, () -> { }, MouseCases::run, () -> result("/bp run fills and changes data as the game does, one undo each, a chest's items included"), 0));

        cases.add(new Case("commands.run_vanilla_entities", ENTITIES, () -> { }, () -> {
            begin();
            BlockPos r = regionMin(ENTITIES);
            String where = at(r.add(4, 2, 4));
            String near = "@e[x=" + (r.getX() + 4) + ",y=" + (r.getY() + 2) + ",z=" + (r.getZ() + 4) + ",distance=..6,type=!player";
            MouseCases.step(4, () -> {
                clear();
                run("/bp run summon armor_stand " + where + " {NoGravity:1b,Passengers:[{id:\"minecraft:armor_stand\",NoGravity:1b}]}");
            });
            undoAndRedo("summoned a stand on a stand", 2, 0);
            MouseCases.step(2, () -> run("/bp run data merge entity " + near + ",limit=1,sort=nearest] {ShowArms:1b,CustomName:'\"x\"'}"));
            MouseCases.step(4, () -> {
                check("arms", withData("ShowArms:1b") == 1);
                run("/bp history undo");
            });
            MouseCases.stepUntil(2, 60, () -> withData("ShowArms:1b") == 0);
            MouseCases.step(2, () -> {
                check("the arms went", withData("ShowArms:1b") == 0 && count() == 2);
                check("the name went", withData("CustomName") == 0);
                run("/bp run kill " + near + "]");
            });
            MouseCases.stepUntil(2, 60, () -> count() == 0);
            MouseCases.step(2, () -> run("/bp history undo"));
            MouseCases.stepUntil(2, 60, () -> count() == 2);
            MouseCases.step(2, () -> {
                check("both came back, one riding: " + count() + ", " + riding(), count() == 2 && riding() == 1);
                clear();
                run("/summon cow " + where + " {NoAI:1b,NoGravity:1b,Silent:1b}");
            });
            MouseCases.step(4, () -> run("/bp run effect give " + near + "] slowness 60"));
            MouseCases.step(4, () -> {
                check("slowed", withData("active_effects") == 1);
                run("/bp history undo");
            });
            MouseCases.stepUntil(2, 60, () -> withData("active_effects") == 0);
            MouseCases.step(4, () -> check("the effect went, the cow stayed: " + cows(), withData("active_effects") == 0 && cows() == 1));
            // a mob dies over a second and leaves things behind
            MouseCases.step(4, () -> run("/bp run kill " + near + "]"));
            MouseCases.stepUntil(2, 200, () -> cows() == 0);
            MouseCases.step(2, () -> {
                check("the cow died", cows() == 0);
                run("/bp history undo");
            });
            MouseCases.stepUntil(2, 60, () -> cows() == 1);
            MouseCases.step(4, () -> {
                check("the cow is back alone and well: " + cows() + " of " + count(), cows() == 1 && count() == 1 && withData("Health:10.0f") == 1);
                clear();
            });
        }, () -> { }, MouseCases::run, () -> result("/bp run summons, changes and kills entities, one undo each, riders and drops included"), 0));
    }

    /** Waits for {@code there} entities, undoes to {@code gone} and redoes. */
    private static void undoAndRedo(String what, int there, int gone) {
        MouseCases.stepUntil(2, 60, () -> count() == there);
        MouseCases.step(2, () -> {
            check(what + ": " + count(), count() == there);
            run("/bp history undo");
        });
        MouseCases.stepUntil(2, 60, () -> count() == gone);
        MouseCases.step(2, () -> {
            check(what + ", undone: " + count(), count() == gone);
            run("/bp history redo");
        });
        MouseCases.stepUntil(2, 60, () -> count() == there);
        MouseCases.step(2, () -> check(what + ", redone: " + count(), count() == there));
    }

    private static void begin() {
        MouseCases.begin();
        problems.clear();
    }

    private static List<String> run(String command) {
        return AliasArgCases.run(command);
    }

    private static void check(String what, boolean right) {
        if (!right) problems.add(what);
    }

    private static String result(String passed) {
        return problems.isEmpty() ? "PASS " + passed : "FAIL " + problems;
    }

    private static String at(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }

    /** The block entity's data as the game writes it; empty without one. */
    private static String data(BlockPos pos) {
        return onServer(sv -> {
            var be = sv.getOverworld().getBlockEntity(pos);
            return be == null ? "" : be.createNbt(sv.getRegistryManager()).toString();
        }, "");
    }

    private static <T> T entities(java.util.function.Function<List<Entity>, T> read, T fallback) {
        return onServer(sv -> read.apply(sv.getOverworld().getOtherEntities(null, new Box(regionMin(ENTITIES)).expand(14), e -> !e.isPlayer())), fallback);
    }

    private static int count() {
        return entities(List::size, -1);
    }

    private static long cows() {
        return entities(all -> all.stream().filter(e -> e.getType() == net.minecraft.entity.EntityType.COW).count(), -1L);
    }

    private static long riding() {
        return entities(all -> all.stream().filter(Entity::hasVehicle).count(), -1L);
    }

    private static long withData(String part) {
        return entities(all -> all.stream().filter(e -> e.writeNbt(new NbtCompound()).toString().contains(part)).count(), -1L);
    }

    private static void clear() {
        entities(all -> {
            all.forEach(Entity::discard);
            return true;
        }, false);
    }
}
