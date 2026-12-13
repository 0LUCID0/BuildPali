package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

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

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.SchemCases.*;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import net.minecraft.world.World;

/**
 * Blueprint formats (regions 249-252): core's vanilla structure .nbt keeps a copy's shape and is the game's own
 * format both ways, and the 3D I/O module reads Litematica's bit array, a value split over two longs included.
 */
public final class FormatCases {

    private FormatCases() {}

    /** A block's state on the server: "id" or, for stairs, "facing/half". */
    public static String serverState(BlockPos pos) {
        return onServer(server -> {
            var st = server.getOverworld().getBlockState(pos);
            if (st.getBlock() instanceof StairsBlock) {
                return st.get(StairsBlock.FACING).asString() + "/" + st.get(StairsBlock.HALF).asString();
            }
            return Registries.BLOCK.getId(st.getBlock()).toString();
        }, "no server");
    }

    /** "selection pos1/pos2" as commands: a selection packet followed by a command could reach the server after it. */
    public static void selBox(BlockPos a, BlockPos b) {
        runCommand("selection wand mode cuboid");
        runCommand("selection pos1 " + a.getX() + " " + a.getY() + " " + a.getZ());
        runCommand("selection pos2 " + b.getX() + " " + b.getY() + " " + b.getZ());
    }

    public static int ellipsoidCells = -1;
    public static String litematicError = null;

    public static void add(List<Case> CASES) {
        // 1) the reason core's format is the structure file: a sphere copy saved and pasted over stone leaves the
        //    stone round it (a .schem is a full box: its corners come back as air and carve the stone away)
        CASES.add(new Case("schem.nbt_keeps_copy_shape", 249,
            () -> { selRegion(249, 1, 4); GuiEditorPackets.op("set", "gold_block"); },
            () -> {
                BlockPos c = regionMin(249).add(3, 3, 3);
                runCommand("selection ellipsoid 2 2 2 at=" + xyz(c));
                runCommand("clipboard copy");
                runCommand("schematic save fmt_shape_probe");
            },
            () -> {
                ellipsoidCells = serverClipboardCount();
                // back to a box: the ellipsoid would take the stone only where the gold sphere is
                selBox(regionMin(249).add(1, 1, 1), regionMin(249).add(5, 5, 5));
                runCommand("edit set stone");
                runCommand("clipboard clear");
                runCommand("schematic load fmt_shape_probe");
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
                runCommand("clipboard copy");
                runCommand("schematic save fmt_vanilla_place_probe");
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

        // 5) a .litematic Litematica itself wrote (-Plitematica; defined only when Litematica is loaded): stairs facing,
        //    a chest's contents, glass, an air cell and 7 states (3 bits: cell 21 crosses a long), cell for cell
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("litematica")) {
            CASES.add(new Case("schem.reads_real_litematic", 253,
                () -> {
                    BlockPos a = realLitMin();
                    selBox(a, a.add(3, 1, 2));
                    runCommand("edit set stone");
                    String[][] cells = {{"0,0,0", "gold_block"}, {"1,0,0", "diamond_block"}, {"2,0,0", "oak_stairs[facing=east,half=top]"},
                        {"3,0,0", "chest[facing=north]"}, {"0,1,0", "glass"}, {"1,1,0", "air"}, {"1,1,2", "diamond_block"}};
                    for (String[] c : cells) {
                        String[] xyz = c[0].split(",");
                        BlockPos p = a.add(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
                        selBox(p, p);
                        runCommand("edit set " + c[1]);
                    }
                },
                () -> {
                    fillChest(realLitMin().add(3, 0, 0));
                    realLitError = null;
                    realLitFeedback.setLength(0);
                },
                () -> {
                    Boolean written = onServer(server -> {
                        try {
                            return writeWithLitematica(server.getOverworld());
                        } catch (Exception e) {
                            Throwable t = e instanceof InvocationTargetException ite ? ite.getCause() : e;
                            realLitError = String.valueOf(t);
                            LOGGER.warn("[EditorTest] Litematica write failed", t);
                            return false;
                        }
                    }, false);
                    if (Boolean.TRUE.equals(written)) {
                        GuiEditorPackets.schemLoad("fmt_real_lit.litematic");
                        GuiEditorPackets.pasteAt(realLitPaste());
                    } else if (realLitError == null) {
                        realLitError = "writeToFile said no:" + realLitFeedback;
                    }
                },
                () -> {
                    if (realLitError != null) return "FAIL Litematica could not write the probe: " + realLitError;
                    StringBuilder bad = new StringBuilder();
                    for (int y = 0; y < 2; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 4; x++) {
                        String want = serverState(realLitMin().add(x, y, z));
                        String got = serverState(realLitPaste().add(x, y, z));
                        if (!want.equals(got)) bad.append(' ').append(x).append(',').append(y).append(',').append(z).append(':').append(got).append("!=").append(want);
                    }
                    String chest = serverSlot0(realLitPaste().add(3, 0, 0));
                    if (!"minecraft:diamond x5".equals(chest)) bad.append(" chest:").append(chest);
                    return bad.length() == 0
                        ? "PASS a .litematic Litematica 0.19 wrote (7 states, 3 bits, cell 21 across two longs) pasted all 24 cells right, chest with 5 diamonds"
                        : "FAIL" + bad;
                }, 9));
        }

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

    /** The probe box Litematica saves: 4 x 2 x 3 at region 253 (24 cells; 7 states is 3 bits, so cell 21 crosses a long). */
    public static BlockPos realLitMin() {
        return regionMin(253).add(1, 1, 1);
    }

    /** Where the loaded probe is pasted. */
    public static BlockPos realLitPaste() {
        return regionMin(253).add(1, 5, 1);
    }

    public static String realLitError = null;
    public static final StringBuilder realLitFeedback = new StringBuilder();

    /** Litematica's own writer, by reflection (no compile-time dependency): the probe box to fmt_real_lit.litematic. */
    public static boolean writeWithLitematica(World world) throws Exception {
        BlockPos a = realLitMin();
        Class<?> areaCls = Class.forName("fi.dy.masa.litematica.selection.AreaSelection");
        Object area = areaCls.getConstructor().newInstance();
        areaCls.getMethod("setName", String.class).invoke(area, "fmt_real_lit");
        Class<?> boxCls = Class.forName("fi.dy.masa.litematica.selection.Box");
        Object box = boxCls.getConstructor(BlockPos.class, BlockPos.class, String.class).newInstance(a, a.add(3, 1, 2), "probe");
        areaCls.getMethod("addSubRegionBox", boxCls, boolean.class).invoke(area, box, false);
        areaCls.getMethod("setExplicitOrigin", BlockPos.class).invoke(area, a);
        Class<?> infoCls = Class.forName("fi.dy.masa.litematica.schematic.LitematicaSchematic$SchematicSaveInfo");
        // visibleOnly, includeSupportBlocks, ignoreEntities, fromSchematicWorld
        Object info = infoCls.getConstructor(boolean.class, boolean.class, boolean.class, boolean.class).newInstance(false, false, true, false);
        Class<?> consumerCls = Class.forName("fi.dy.masa.malilib.interfaces.IStringConsumer");
        Object feedback = Proxy.newProxyInstance(consumerCls.getClassLoader(), new Class<?>[]{consumerCls},
            (proxy, m, args) -> {
                if (args != null && args.length > 0) realLitFeedback.append(' ').append(args[0]);
                return null;
            });
        Class<?> schCls = Class.forName("fi.dy.masa.litematica.schematic.LitematicaSchematic");
        Method create = null;
        for (Method m : schCls.getMethods()) {
            if (m.getName().equals("createFromWorld") && m.getParameterCount() == 5) create = m;
        }
        if (create == null) throw new IllegalStateException("no createFromWorld(5) in this Litematica");
        Object schematic = create.invoke(null, world, area, info, "BuildPali harness", feedback);
        if (schematic == null) throw new IllegalStateException("Litematica made no schematic:" + realLitFeedback);
        Object ok = schCls.getMethod("writeToFile", File.class, String.class, boolean.class)
            .invoke(schematic, schemDir().toFile(), "fmt_real_lit", true);
        return Boolean.TRUE.equals(ok);
    }

    public static final String[] LIT_PALETTE = {"minecraft:air", "minecraft:stone", "minecraft:gold_block", "minecraft:oak_stairs",
        "minecraft:diamond_block"};
    /** What each palette entry reads as in the world (stairs by facing/half). */
    public static final String[] LIT_EXPECT = {"minecraft:air", "minecraft:stone", "minecraft:gold_block", "east/bottom",
        "minecraft:diamond_block"};

    /** Cell i's palette index: 0 air at cell 0, diamond at the split cell 21, else 1-4 in turn. */
    public static int litValue(int i) {
        if (i == 0) return 0;
        if (i == 21) return 4;
        return 1 + (i % 4);
    }

    /** A one-region .litematic, 5 x 1 x 5, packed as Litematica packs it (values may cross a long). */
    public static void writeLitematic(Path file) throws IOException {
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

