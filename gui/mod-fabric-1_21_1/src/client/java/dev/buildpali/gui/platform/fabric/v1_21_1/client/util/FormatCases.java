package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.StairsBlock;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;

import java.nio.file.Path;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.SchemCases.*;

/**
 * Blueprint formats (regions 249-252): core's vanilla structure .nbt keeps a copy's shape and is the game's own
 * format both ways, and the 3D I/O module reads Litematica's bit array, a value split over two longs included.
 */
final class FormatCases {

    private FormatCases() {}

    /** A block's state on the server: "id" or, for stairs, "facing/half". */
    static String serverState(BlockPos pos) {
        return onServer(server -> {
            var st = server.getOverworld().getBlockState(pos);
            if (st.getBlock() instanceof StairsBlock) {
                return st.get(StairsBlock.FACING).asString() + "/" + st.get(StairsBlock.HALF).asString();
            }
            return Registries.BLOCK.getId(st.getBlock()).toString();
        }, "no server");
    }

    /** "sel pos1/pos2" as commands: a selection packet followed by a command could reach the server after it. */
    static void selBox(BlockPos a, BlockPos b) {
        runCommand("sel mode cuboid");
        runCommand("sel pos1 " + a.getX() + " " + a.getY() + " " + a.getZ());
        runCommand("sel pos2 " + b.getX() + " " + b.getY() + " " + b.getZ());
    }

    static int ellipsoidCells = -1;
    static String litematicError = null;

    static void add(List<Case> CASES) {
        // 1) the reason core's format is the structure file: a sphere copy saved and pasted over stone leaves the
        //    stone round it (a .schem is a full box: its corners come back as air and carve the stone away)
        CASES.add(new Case("schem.nbt_keeps_copy_shape", 249,
            () -> { selRegion(249, 1, 4); GuiEditorPackets.op("set", "gold_block"); },
            () -> {
                BlockPos c = regionMin(249).add(3, 3, 3);
                runCommand("sel ellipsoid " + c.getX() + " " + c.getY() + " " + c.getZ() + " 2 2 2");
                runCommand("clip copy");
                runCommand("schem save fmt_shape_probe");
            },
            () -> {
                ellipsoidCells = serverClipboardCount();
                // back to a box: the ellipsoid would take the stone only where the gold sphere is
                selBox(regionMin(249).add(1, 1, 1), regionMin(249).add(5, 5, 5));
                runCommand("edit set stone");
                runCommand("clip clear");
                runCommand("schem load fmt_shape_probe");
                GuiEditorPackets.pasteAt(regionMin(249).add(1, 1, 1));
            },
            () -> {
                BlockPos a = regionMin(249).add(1, 1, 1);
                BlockPos[] box = {a, a.add(4, 4, 4)};
                int gold = countIn(box, "minecraft:gold_block"), stone = countIn(box, "minecraft:stone");
                int air = countIn(box, "minecraft:air");
                boolean corner = serverHas(a, "minecraft:stone");
                boolean centre = serverHas(regionMin(249).add(3, 3, 3), "minecraft:gold_block");
                return (gold == ellipsoidCells && gold > 0 && gold < 125 && stone == 125 - gold && air == 0 && corner && centre)
                    ? "PASS a sphere copy (" + gold + " cells) saved as .nbt pasted gold inside and left " + stone + " stone round it"
                    : "FAIL gold " + gold + " (copied " + ellipsoidCells + "), stone " + stone + ", air " + air
                        + ", corner stone " + corner + ", centre gold " + centre;
            }, 3));

        // 2) the game's own structure code places what BuildPali saved: a stair's facing and a chest's contents
        CASES.add(new Case("schem.vanilla_places_our_nbt", 250,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(250).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(250).add(1, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=east,half=top]");
                GuiEditorPackets.selectPos(1, regionMin(250).add(2, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(250).add(2, 1, 1));
                GuiEditorPackets.op("set", "chest[facing=north]");
            },
            () -> {
                fillChest(regionMin(250).add(2, 1, 1));
                selBox(regionMin(250).add(1, 1, 1), regionMin(250).add(2, 1, 1));
                runCommand("clip copy");
                runCommand("schem save fmt_vanilla_place_probe");
            },
            () -> onServer(server -> {
                try {
                    ServerWorld w = server.getOverworld();
                    NbtCompound nbt = NbtIo.readCompressed(schemDir().resolve("fmt_vanilla_place_probe.nbt"),
                        NbtSizeTracker.ofUnlimitedBytes());
                    StructureTemplate t = new StructureTemplate();
                    t.readNbt(w.createCommandRegistryWrapper(RegistryKeys.BLOCK), nbt);
                    BlockPos at = regionMin(250).add(1, 4, 1);
                    return t.place(w, at, at, new StructurePlacementData(), w.getRandom(), Block.NOTIFY_LISTENERS);
                } catch (Exception e) {
                    LOGGER.warn("[EditorTest] vanilla place failed", e);
                    return false;
                }
            }, false),
            () -> {
                BlockPos at = regionMin(250).add(1, 4, 1);
                String stair = serverState(at);
                String chest = serverSlot0(at.add(1, 0, 0));
                // the game placed these, not a BuildPali edit: clear them for the region's restore check
                runRaw("fill " + at.getX() + " " + at.getY() + " " + at.getZ() + " " + (at.getX() + 1) + " " + at.getY() + " "
                    + at.getZ() + " air");
                return ("east/top".equals(stair) && "minecraft:diamond x5".equals(chest))
                    ? "PASS the game's StructureTemplate placed BuildPali's .nbt: stair east/top, chest with 5 diamonds"
                    : "FAIL stair " + stair + " (east/top), chest " + chest + " (diamond x5)";
            }, 2));

        // 3) the other way: a structure the game saved (StructureTemplate.saveFromWorld) loads and pastes in BuildPali
        CASES.add(new Case("schem.reads_vanilla_structure", 251,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(251).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(251).add(1, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=south,half=bottom]");
                GuiEditorPackets.selectPos(1, regionMin(251).add(2, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(251).add(2, 2, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> onServer(server -> {
                try {
                    StructureTemplate t = new StructureTemplate();
                    t.saveFromWorld(server.getOverworld(), regionMin(251).add(1, 1, 1), new Vec3i(2, 2, 1), false, Blocks.STRUCTURE_VOID);
                    NbtIo.writeCompressed(t.writeNbt(new NbtCompound()), schemDir().resolve("fmt_vanilla_probe.nbt"));
                    return true;
                } catch (Exception e) {
                    LOGGER.warn("[EditorTest] vanilla save failed", e);
                    return false;
                }
            }, false),
            () -> {
                GuiEditorPackets.schemLoad("fmt_vanilla_probe.nbt");
                GuiEditorPackets.pasteAt(regionMin(251).add(1, 5, 1));
            },
            () -> {
                BlockPos at = regionMin(251).add(1, 5, 1);
                String stair = serverState(at);
                boolean gold = serverHas(at.add(1, 0, 0), "minecraft:gold_block") && serverHas(at.add(1, 1, 0), "minecraft:gold_block");
                boolean air = serverHas(at.add(0, 1, 0), "minecraft:air");
                return ("south/bottom".equals(stair) && gold && air)
                    ? "PASS a structure the game saved pasted from BuildPali: stair south/bottom, 2 gold, the air cell air"
                    : "FAIL stair " + stair + " (south/bottom), gold " + gold + ", air above the stair " + air;
            }, 3));

        // 4) Litematica (3D I/O module): 5 palette entries are 3 bits a cell, so cell 21 (bits 63-65) is split over two
        //    longs; cell 0 is air (a box's filler: left out)
        CASES.add(new Case("schem.reads_litematic", 252,
            () -> { },
            () -> {
                litematicError = null;
                try {
                    writeLitematic(schemDir().resolve("fmt_lit_probe.litematic"));
                } catch (Exception e) {
                    litematicError = e.toString();
                }
            },
            () -> {
                GuiEditorPackets.schemLoad("fmt_lit_probe.litematic");
                GuiEditorPackets.pasteAt(regionMin(252).add(1, 1, 1));
            },
            () -> {
                if (litematicError != null) return "FAIL writing the probe file: " + litematicError;
                StringBuilder bad = new StringBuilder();
                for (int i = 0; i < 25; i++) {
                    BlockPos p = regionMin(252).add(1 + i % 5, 1, 1 + i / 5);
                    String want = LIT_EXPECT[litValue(i)];
                    String got = serverState(p);
                    if (!want.equals(got)) bad.append(' ').append(i).append(':').append(got).append("!=").append(want);
                }
                return bad.length() == 0
                    ? "PASS a .litematic with 3-bit cells (cell 21 across two longs) pasted all 25 cells right, the air one left out"
                    : "FAIL" + bad;
            }, 1));
    }

    static final String[] LIT_PALETTE = {"minecraft:air", "minecraft:stone", "minecraft:gold_block", "minecraft:oak_stairs",
        "minecraft:diamond_block"};
    /** What each palette entry reads as in the world (stairs by facing/half). */
    static final String[] LIT_EXPECT = {"minecraft:air", "minecraft:stone", "minecraft:gold_block", "east/bottom",
        "minecraft:diamond_block"};

    /** Cell i's palette index: 0 air at cell 0, diamond at the split cell 21, else 1-4 in turn. */
    static int litValue(int i) {
        if (i == 0) return 0;
        if (i == 21) return 4;
        return 1 + (i % 4);
    }

    /** A one-region .litematic, 5 x 1 x 5, packed as Litematica packs it (values may cross a long). */
    static void writeLitematic(Path file) throws java.io.IOException {
        int bits = 3;
        long[] packed = new long[(25 * bits + 63) / 64];
        for (int i = 0; i < 25; i++) {
            long v = litValue(i);
            long start = (long) i * bits;
            int first = (int) (start >> 6), offset = (int) (start & 63);
            packed[first] |= v << offset;
            if (offset + bits > 64) packed[first + 1] |= v >>> (64 - offset);
        }
        NbtList palette = new NbtList();
        for (String name : LIT_PALETTE) {
            NbtCompound e = new NbtCompound();
            e.putString("Name", name);
            if (name.endsWith("oak_stairs")) {
                NbtCompound props = new NbtCompound();
                props.putString("facing", "east");
                props.putString("half", "bottom");
                props.putString("shape", "straight");
                props.putString("waterlogged", "false");
                e.put("Properties", props);
            }
            palette.add(e);
        }
        NbtCompound pos = new NbtCompound();
        pos.putInt("x", 0); pos.putInt("y", 0); pos.putInt("z", 0);
        NbtCompound size = new NbtCompound();
        size.putInt("x", 5); size.putInt("y", 1); size.putInt("z", 5);
        NbtCompound region = new NbtCompound();
        region.put("Position", pos);
        region.put("Size", size);
        region.put("BlockStatePalette", palette);
        region.putLongArray("BlockStates", packed);
        region.put("TileEntities", new NbtList());
        NbtCompound regions = new NbtCompound();
        regions.put("probe", region);
        NbtCompound meta = new NbtCompound();
        meta.putString("Name", "fmt_lit_probe");
        NbtCompound root = new NbtCompound();
        root.putInt("Version", 6);
        root.put("Metadata", meta);
        root.put("Regions", regions);
        NbtIo.writeCompressed(root, file);
    }
}
