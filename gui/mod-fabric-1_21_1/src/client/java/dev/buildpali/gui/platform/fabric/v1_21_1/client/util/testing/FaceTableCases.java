package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.core.logic.edit.BlockColorTable;
import dev.buildpali.core.logic.edit.Oklab;
import dev.buildpali.core.logic.texture.FaceFeatures;
import dev.buildpali.core.logic.texture.GradientLadder;
import dev.buildpali.core.logic.texture.SideKinds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.GradientBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorUpload;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockTextureColors;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PillarBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.enums.SlabType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/**
 * The block face table read from the vanilla pack (no region is edited): a log's faces follow its axis, a grass
 * block's side carries its green overlay on top, a slab's side is half covered, glass is open, magma animates,
 * faces drawn alike share one result (a turned picture is drawn differently), and a resource reload drops the
 * table and measures again. Then the server's colours: the shipped default table matches the running game, and
 * a player's own table (sent by their client) is what their colour patterns pick from.
 */
final class FaceTableCases {

    private FaceTableCases() {}

    static final String VANILLA_HEADER =
        "# Block colours in the game's default resources (Minecraft 1.21.1): top side bottom, linear-light means.\n"
        + "# Written by the harness case color.vanilla_table; do not edit by hand.\n";

    private static int tableStep, sentBefore;
    private static boolean tableMatched;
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
        addSideKinds(CASES);
        addPaletteReplace(CASES);
        addSimilarBlocks(CASES);
        addFamilyScores(CASES);
        addNameAnalogy(CASES);
        addDeviceRule(CASES);
        addCountSphere(CASES);
        addOrient(CASES);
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

        // the shipped table of default colours is what the running game draws; when it isn't (a new game version),
        // a fresh copy is written to the run folder to replace core/logic's vanilla_block_colors.txt
        CASES.add(new Case("color.vanilla_table", 254,
            () -> { },
            () -> { },
            () -> {
                BlockColorTable live = BlockColorTable.parse(BlockColorUpload.tableText());
                BlockColorTable shipped = BlockColorTable.vanilla();
                Set<String> ids = new TreeSet<>(live.ids());
                ids.addAll(shipped.ids());
                int differ = 0;
                List<String> examples = new ArrayList<>();
                for (String id : ids) {
                    if (live.sideKind(id) != shipped.sideKind(id) || live.contrast(id) != shipped.contrast(id)) {
                        differ++;
                        if (examples.size() < 5) examples.add(id + " sides " + shipped.sideKind(id) + " -> " + live.sideKind(id)
                            + ", contrast " + shipped.contrast(id) + " -> " + live.contrast(id));
                        continue;
                    }
                    for (int f = 0; f < 3; f++) {
                        if (live.face(id, f) != shipped.face(id, f)) {
                            differ++;
                            if (examples.size() < 5) {
                                examples.add(id + "[" + f + "] " + Integer.toHexString(shipped.face(id, f))
                                    + " -> " + Integer.toHexString(live.face(id, f)));
                            }
                            break;
                        }
                    }
                }
                if (differ == 0) return "PASS the shipped table matches the game: " + live.size() + " blocks";
                Path out = Path.of("vanilla_block_colors.txt").toAbsolutePath();
                try {
                    Files.writeString(out, VANILLA_HEADER + live.format());
                } catch (java.io.IOException e) {
                    return "FAIL " + differ + " blocks differ and the fresh table could not be written: " + e;
                }
                return "FAIL " + differ + " of " + ids.size() + " blocks differ from the shipped table " + examples
                    + "; a fresh copy is at " + out;
            }, 0));

        // a player's table: the client sends what its pack draws and the server keeps it for that player. A table
        // that says red wool is blue makes #color:0000ff pick red wool for that player; with the real one, a blue block.
        CASES.add(new Case("color.player_table", 255,
            () -> { },
            () -> {
                tableStep = 0;
                tableMatched = false;
                sentBefore = BlockColorUpload.sentCount();
                BlockColorUpload.resend();
            },
            () -> { },
            () -> {
                String me = MinecraftClient.getInstance().player.getUuidAsString();
                BlockPos control = regionMin(255).add(2, 2, 2), faked = regionMin(255).add(5, 2, 2);
                switch (tableStep) {
                    case 0 -> {
                        if (BlockColorUpload.sentCount() <= sentBefore || !BlockColorTable.hasPlayerTable(me)) return false;
                        tableMatched = BlockColorTable.forPlayer(me).format()
                            .equals(BlockColorTable.parse(BlockColorUpload.tableText()).format());
                        FormatCases.selBox(control, control);
                        runCommand("edit set #color:0000ff");
                        tableStep = 1;
                        return false;
                    }
                    case 1 -> {
                        if (serverHas(control, "minecraft:air")) return false;
                        StringBuilder fake = new StringBuilder();
                        for (String line : BlockColorUpload.tableText().split("\n")) {
                            fake.append(line.startsWith("minecraft:red_wool ") ? "minecraft:red_wool 0000FF 0000FF 0000FF" : line).append('\n');
                        }
                        BlockColorUpload.send(fake.toString());
                        tableStep = 2;
                        return false;
                    }
                    case 2 -> {
                        if (BlockColorTable.forPlayer(me).top("minecraft:red_wool") != 0x0000FF) return false;
                        FormatCases.selBox(faked, faked);
                        runCommand("edit set #color:0000ff");
                        tableStep = 3;
                        return false;
                    }
                    case 3 -> {
                        if (serverHas(faked, "minecraft:air")) return false;
                        sentBefore = BlockColorUpload.sentCount();
                        BlockColorUpload.resend();
                        tableStep = 4;
                        return false;
                    }
                    default -> {
                        return BlockColorUpload.sentCount() > sentBefore
                            && BlockColorTable.forPlayer(me).top("minecraft:red_wool") != 0x0000FF;
                    }
                }
            },
            () -> {
                String me = MinecraftClient.getInstance().player.getUuidAsString();
                BlockPos control = regionMin(255).add(2, 2, 2), faked = regionMin(255).add(5, 2, 2);
                String plain = onServer(sv -> Registries.BLOCK.getId(sv.getOverworld().getBlockState(control).getBlock()).getPath(), "?");
                String withFake = onServer(sv -> Registries.BLOCK.getId(sv.getOverworld().getBlockState(faked).getBlock()).getPath(), "?");
                boolean restored = BlockColorTable.forPlayer(me).top("minecraft:red_wool") != 0x0000FF;
                boolean ok = tableMatched && plain.startsWith("blue_") && withFake.equals("red_wool") && restored;
                return (ok ? "PASS" : "FAIL") + " the server kept the client's table: " + tableMatched + "; #color:0000ff set "
                    + plain + " with it, " + withFake + " with a table calling red wool blue; the real table back: " + restored;
            }, 2));

        // the gradient ladder on the vanilla blocks: the asked number of rungs from start to end, no block twice, the
        // greys stepping one way in lightness, and no colour jump past SLACK times the largest of the ladder picked by
        // colour alone (interpolated colour, nearest block) — the control
        CASES.add(new Case("color.gradient_ladder", 254,
            () -> { },
            () -> { },
            () -> {
                List<String> fails = new ArrayList<>();
                StringBuilder info = new StringBuilder();
                Object[][] pairs = {
                    {Blocks.WHITE_CONCRETE, Blocks.BLACK_CONCRETE, 6, true},
                    {Blocks.STONE, Blocks.DEEPSLATE, 5, true},
                    {Blocks.SAND, Blocks.ORANGE_TERRACOTTA, 5, false},
                    {Blocks.DIRT, Blocks.MOSS_BLOCK, 4, false},
                    {Blocks.YELLOW_CONCRETE, Blocks.BLUE_CONCRETE, 5, false},
                    {Blocks.PUMPKIN, Blocks.BROWN_TERRACOTTA, 5, false, GradientBuilder.Surface.WALL},
                    {Blocks.STONE, Blocks.POLISHED_BLACKSTONE, 6, true, GradientBuilder.Surface.WALL}};
                for (Object[] p : pairs) {
                    Block a = (Block) p[0], b = (Block) p[1];
                    int rungs = (Integer) p[2];
                    long t0 = System.nanoTime();
                    GradientBuilder.Surface surface = p.length > 4 ? (GradientBuilder.Surface) p[4] : GradientBuilder.Surface.FLOOR;
                    surfaceNow = surface;
                    List<Block> ladder = GradientBuilder.buildGradient(a, b, rungs, null, surface).blocks;
                    long ms = (System.nanoTime() - t0) / 1_000_000;
                    String name = Registries.BLOCK.getId(a).getPath() + ">" + Registries.BLOCK.getId(b).getPath()
                        + (surface == GradientBuilder.Surface.WALL ? " (wall)" : "");
                    if (ladder.size() != rungs || ladder.get(0) != a || ladder.get(ladder.size() - 1) != b
                            || new java.util.HashSet<>(ladder).size() != ladder.size()) {
                        fails.add(name + " rungs " + ids(ladder));
                        continue;
                    }
                    if ((Boolean) p[3]) {
                        for (int k = 1; k < ladder.size(); k++) {
                            // back by more than the smallest step the eye sees (2 in Oklab x100)
                            if (top(ladder.get(k)).l > top(ladder.get(k - 1)).l + 2) {
                                fails.add(name + " lightness goes back at rung " + k + ": " + ids(ladder));
                                break;
                            }
                        }
                    }
                    for (int k = 1; k < ladder.size() - 1; k++) {
                        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.isFunctional(ladder.get(k))) {
                            fails.add(name + " has the device " + Registries.BLOCK.getId(ladder.get(k)).getPath());
                        }
                    }
                    // a wall shows sides: no block with a front apart or mixed sides in it
                    if (surface == GradientBuilder.Surface.WALL) {
                        for (int k = 1; k < ladder.size() - 1; k++) {
                            SideKinds.Kind kind = SideKinds.classify(sides(ladder.get(k).getDefaultState())).kind;
                            if (kind == SideKinds.Kind.FRONT || kind == SideKinds.Kind.MIXED) {
                                fails.add(name + " has " + Registries.BLOCK.getId(ladder.get(k)).getPath() + " (" + kind + ")");
                            }
                        }
                    }
                    // colourful ends: no rung below half the chroma expected there (the ladder keeps its colour)
                    double c0 = chroma(a), c1 = chroma(b);
                    for (int k = 1; k < ladder.size() - 1; k++) {
                        double expected = c0 + (c1 - c0) * k / (ladder.size() - 1.0);
                        if (expected >= GradientLadder.GREY_CHROMA && chroma(ladder.get(k)) < GradientLadder.KEEP_CHROMA * expected) {
                            fails.add(String.format(Locale.ROOT, "%s dips to grey at rung %d (%s chroma %.1f, expected %.1f)", name, k,
                                Registries.BLOCK.getId(ladder.get(k)).getPath(), chroma(ladder.get(k)), expected));
                        }
                    }
                    double mine = squared(ladder);
                    List<Block> byColour = colourLadder(a, b, rungs);
                    double control = byColour.size() == rungs ? squared(byColour) : Double.NaN;
                    // the colour-only ladder is one the limit allows (unless it dips to grey, which the colour rule
                    // forbids): so no step of ours jumps further than SLACK times its largest
                    double myMax = maxStep(ladder), controlMax = byColour.size() == rungs ? maxStep(byColour) : Double.NaN;
                    if (controlMax == controlMax && !dipsToGrey(byColour, c0, c1) && myMax > controlMax * GradientLadder.SLACK + 1e-6) {
                        fails.add(String.format(Locale.ROOT, "%s jumps %.1f, past %.2f x the colour ladder's %.1f", name, myMax,
                            GradientLadder.SLACK, controlMax));
                    }
                    StringBuilder ls = new StringBuilder();
                    for (Block x : ladder) ls.append(String.format(Locale.ROOT, "%.0f/%.0f ", top(x).l, chroma(x)));
                    info.append(String.format(Locale.ROOT, " | %s %s L/C %s(cost %.2f, largest step %.1f; colour-only %s cost %.2f, largest step %.1f; %d ms)",
                        name, ids(ladder), ls, mine, myMax, ids(byColour), control, controlMax, ms));
                }
                // the control: with every candidate flag off, the dirt to moss ladder takes devices again (copper bulbs)
                var saved = java.util.EnumSet.copyOf(dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.EXCLUDED);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.EXCLUDED.clear();
                surfaceNow = GradientBuilder.Surface.FLOOR;
                List<Block> open = GradientBuilder.buildGradient(Blocks.DIRT, Blocks.MOSS_BLOCK, 4, null).blocks;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.EXCLUDED.addAll(saved);
                boolean devices = false;
                for (Block x : open) devices |= dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.isFunctional(x);
                if (!devices) fails.add("with the flags off dirt>moss took no device " + ids(open) + " (the flag shows nothing)");
                info.append(" | flags off, dirt>moss_block: ").append(ids(open));
                return (fails.isEmpty() ? "PASS ends, rungs, no repeats, no devices (and with the flags off devices come back), greys one way, colourful ladders keep their colour, jumps within the limit"
                    : "FAIL " + String.join("; ", fails)) + info;
            }, 0));
    }

    private static int paletteStep, countsBefore;
    private static String paletteCounts = "", paletteSuggested = "";

    /**
     * The palette replace section on a 6x6 stone floor with two rows of dirt: it counts 24 stone and 12 dirt, a swap
     * (stone to dirt, dirt to stone) sent at once swaps them instead of chaining into one block, and stone to deepslate
     * as the anchor suggests for dirt a full block darker than dirt.
     */
    static void addPaletteReplace(List<Case> CASES) {
        CASES.add(new Case("palette.replace_section", 256,
            () -> { },
            () -> {
                BlockPos r = regionMin(256);
                FormatCases.selBox(r.add(1, 1, 1), r.add(6, 1, 6));
                runCommand("edit set stone");
                FormatCases.selBox(r.add(1, 1, 1), r.add(6, 1, 2));
                runCommand("edit set dirt");
                paletteStep = 0;
                paletteCounts = "";
                paletteSuggested = "";
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(256);
                switch (paletteStep) {
                    case 0 -> {
                        // both edits on the server and in the world the client sees
                        if (bpJobs() != 0 || !serverHas(r.add(6, 1, 6), "minecraft:stone") || !serverHas(r.add(1, 1, 1), "minecraft:dirt")) return false;
                        if (!MinecraftClient.getInstance().world.getBlockState(r.add(1, 1, 1)).isOf(Blocks.DIRT)
                            || !MinecraftClient.getInstance().world.getBlockState(r.add(6, 1, 6)).isOf(Blocks.STONE)) return false;
                        FormatCases.selBox(r.add(1, 1, 1), r.add(6, 1, 6));
                        paletteStep = 1;
                        return false;
                    }
                    case 1 -> {
                        var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
                        if (st.selectionPos1 == null || !st.selectionPos1.equals(r.add(1, 1, 1)) || st.selectionPos2 == null
                            || !st.selectionPos2.equals(r.add(6, 1, 6))) return false;
                        countsBefore = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.counted();
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.analyze();
                        paletteStep = 10;
                        return false;
                    }
                    case 10 -> {
                        // the server's count came back
                        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.counted() <= countsBefore) return false;
                        var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
                        StringBuilder c = new StringBuilder();
                        for (var row : dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.ROWS) {
                            c.append(row.id.replace("minecraft:", "")).append('=').append(row.count).append(' ');
                            row.target = row.id.equals("minecraft:stone") ? "dirt" : row.id.equals("minecraft:dirt") ? "stone" : "";
                        }
                        paletteCounts = c.toString().trim();
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.apply(st);
                        paletteStep = 2;
                        return false;
                    }
                    case 2 -> {
                        if (bpJobs() != 0 || !serverHas(r.add(1, 1, 1), "minecraft:stone") || !serverHas(r.add(6, 1, 6), "minecraft:dirt")) return false;
                        // the suggestion: the rows as counted before the swap, stone becoming deepslate
                        var rows = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.ROWS;
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.Row stone = null, dirt = null;
                        for (var row : rows) {
                            row.target = "";
                            if (row.id.equals("minecraft:stone")) stone = row;
                            if (row.id.equals("minecraft:dirt")) dirt = row;
                        }
                        if (stone != null && dirt != null) {
                            stone.target = "deepslate";
                            dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.suggest(stone);
                            paletteSuggested = dirt.target;
                        }
                        return true;
                    }
                    default -> {
                        return true;
                    }
                }
            },
            () -> {
                BlockPos r = regionMin(256);
                int wrong = 0;
                for (int x = 1; x <= 6; x++) {
                    for (int z = 1; z <= 6; z++) {
                        String want = z <= 2 ? "minecraft:stone" : "minecraft:dirt";
                        if (!serverHas(r.add(x, 1, z), want)) wrong++;
                    }
                }
                boolean counted = paletteCounts.equals("stone=24 dirt=12");
                Block sugg = paletteSuggested.isEmpty() ? null : Registries.BLOCK.get(net.minecraft.util.Identifier.of(paletteSuggested));
                FaceFeatures dirtFace = BlockFaceTable.face(Blocks.DIRT.getDefaultState(), Direction.UP);
                FaceFeatures suggFace = sugg == null ? null : BlockFaceTable.face(sugg.getDefaultState(), Direction.UP);
                boolean darker = suggFace != null && sugg != Blocks.DIRT && suggFace.l < dirtFace.l - 2
                    && sugg.getDefaultState().isOpaqueFullCube(net.minecraft.world.EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
                boolean noDevice = sugg != null && !dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.isFunctional(sugg);
                boolean ok = counted && wrong == 0 && darker && noDevice;
                return (ok ? "PASS" : "FAIL") + " counted [" + paletteCounts + "]; the swap left " + wrong + " of 36 cells wrong (0: stone and dirt"
                    + " traded places, no chain); with stone>deepslate dirt was offered " + paletteSuggested
                    + (suggFace != null ? String.format(Locale.ROOT, " (L %.1f vs dirt %.1f)", suggFace.l, dirtFace.l) : "")
                    + (noDevice ? ", not a device" : ", a device");
            }, 3));
    }

    /**
     * Similar blocks on the vanilla pack: oak planks looks like other planks; stone bricks' surface in other colours
     * is other bricks, more of them than the blocks nearest it by colour alone (the control).
     */
    static void addSimilarBlocks(List<Case> CASES) {
        CASES.add(new Case("palette.similar_blocks", 254,
            () -> { },
            () -> { },
            () -> {
                var look = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.SimilarBlocks.of(Blocks.OAK_PLANKS,
                    dev.buildpali.core.logic.texture.TextureSimilarity.Mode.LOOK, 6);
                var texture = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.SimilarBlocks.of(Blocks.STONE_BRICKS,
                    dev.buildpali.core.logic.texture.TextureSimilarity.Mode.TEXTURE, 6);
                // the control: the 6 building blocks nearest stone bricks' colour
                FaceFeatures sb = top(Blocks.STONE_BRICKS);
                List<Block> byColour = new ArrayList<>(BlockTextureColors.buildingBlocks());
                byColour.remove(Blocks.STONE_BRICKS);
                byColour.removeIf(b -> top(b) == null
                    || dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.excluded(b,
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.EXCLUDED));
                byColour.sort(java.util.Comparator.comparingDouble(b -> GradientLadder.colourStep(sb, top(b))));
                byColour = byColour.subList(0, Math.min(6, byColour.size()));
                int planks = 0, bricks = 0, colourBricks = 0;
                for (Block b : look) if (Registries.BLOCK.getId(b).getPath().endsWith("_planks")) planks++;
                for (Block b : texture) if (Registries.BLOCK.getId(b).getPath().contains("brick")) bricks++;
                for (Block b : byColour) if (Registries.BLOCK.getId(b).getPath().contains("brick")) colourBricks++;
                boolean ok = planks >= 2 && bricks >= 3 && bricks > colourBricks;
                return (ok ? "PASS" : "FAIL") + " oak planks looks like " + ids(look) + " (" + planks + " planks); stone bricks' surface: "
                    + ids(texture) + " (" + bricks + " bricks; by colour alone " + ids(byColour) + ", " + colourBricks + ")";
            }, 0));
    }

    /**
     * The device rule beyond the class list (a redstone signal or a comparator reading) on the vanilla cubes: every
     * cube it catches must already be a listed device (it adds nothing vanilla, and takes no plain block away), and it
     * catches the redstone ones (redstone block, observer, target...).
     */
    static void addDeviceRule(List<Case> CASES) {
        CASES.add(new Case("color.device_rule", 254,
            () -> { },
            () -> { },
            () -> {
                List<String> caught = new ArrayList<>(), notListed = new ArrayList<>();
                for (Block b : Registries.BLOCK) {
                    try {
                        if (!b.getDefaultState().isOpaqueFullCube(net.minecraft.world.EmptyBlockView.INSTANCE, BlockPos.ORIGIN)) continue;
                    } catch (RuntimeException e) {
                        continue;
                    }
                    if (!dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.byBehaviour(b)) continue;
                    String id = Registries.BLOCK.getId(b).getPath();
                    caught.add(id);
                    if (!dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.isListedDevice(b)
                        && !b.getDefaultState().hasBlockEntity()) notListed.add(id);
                }
                boolean redstone = caught.contains("redstone_block") && caught.contains("observer") && caught.contains("target");
                boolean ok = notListed.isEmpty() && redstone;
                return (ok ? "PASS" : "FAIL") + " the signal / comparator rule caught " + caught + "; plain vanilla cubes it would take: "
                    + notListed;
            }, 0));
    }

    private static int orientStep, orientWait;
    private static List<String> orientStops = List.of();
    private static double orientCost = -1, orientDefaultCost = -1;

    /**
     * Turned blocks face their best way: a stone wall one block thick, glazed terracottas from bottom to top. Each gets
     * a facing, the seams of the picks are no rougher than all facing north (the control), and the server places
     * them facing that way.
     */
    static void addOrient(List<Case> CASES) {
        CASES.add(new Case("color.gradient_orient", 259,
            () -> { },
            () -> {
                BlockPos r = regionMin(259);
                FormatCases.selBox(r.add(2, 1, 5), r.add(9, 8, 5));
                runCommand("edit set stone");
                orientStep = 0;
                orientWait = 0;
                orientStops = List.of();
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(259);
                var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
                BlockPos a = r.add(5, 1, 5), b = r.add(5, 8, 5);
                switch (orientStep) {
                    case 0 -> {
                        if (bpJobs() != 0 || !serverHas(r.add(9, 8, 5), "minecraft:stone") || ++orientWait < 10) return false;
                        st.gradientSphere = false;
                        st.gradientFill = false;
                        st.gradientCut = false;
                        st.gradientDither = false;
                        st.gradientCurve = 0;
                        st.gradientStops = new ArrayList<>(List.of("minecraft:white_glazed_terracotta",
                            "minecraft:light_gray_glazed_terracotta", "minecraft:gray_glazed_terracotta"));
                        orientStops = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.GradientToolView.oriented(st, a, b, st.gradientStops);
                        // the seams of the picks and of all facing north, on the face that shows, along the run
                        Direction shown = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.GradientToolView.shownFace(st.selectionPos1, st.selectionPos2);
                        var toward = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.GradientToolView.edgeFor(shown, Direction.UP);
                        orientCost = seams(orientStops, shown, toward);
                        orientDefaultCost = seams(st.gradientStops, shown, toward);
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.GradientToolView.apply(st, a, b);
                        orientStep = 1;
                        return false;
                    }
                    case 1 -> {
                        return bpJobs() == 0 && serverHas(r.add(5, 8, 5), "minecraft:gray_glazed_terracotta");
                    }
                    default -> {
                        return true;
                    }
                }
            },
            () -> {
                BlockPos r = regionMin(259);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get().gradientStops = null;
                // the bands bottom to top: rows 1-3, 4-5, 6-8 of the wall
                int[] rows = {1, 5, 8};
                boolean placed = orientStops.size() == 3;
                StringBuilder got = new StringBuilder();
                for (int k = 0; k < 3 && placed; k++) {
                    String want = orientStops.get(k);
                    String facing = want.contains("[facing=") ? want.substring(want.indexOf("[facing=") + 8, want.indexOf(']')) : "";
                    final int y = rows[k];
                    String at = onServer(sv -> {
                        var s = sv.getOverworld().getBlockState(r.add(5, y, 5));
                        return Registries.BLOCK.getId(s.getBlock()).getPath() + (s.contains(net.minecraft.state.property.Properties.HORIZONTAL_FACING)
                            ? "/" + s.get(net.minecraft.state.property.Properties.HORIZONTAL_FACING).asString() : "");
                    }, "?");
                    got.append(at).append(' ');
                    placed &= !facing.isEmpty() && at.endsWith("/" + facing);
                }
                boolean better = orientCost >= 0 && orientCost <= orientDefaultCost + 1e-9;
                return (placed && better ? "PASS" : "FAIL") + String.format(Locale.ROOT,
                    " picked %s, seams %.2f (all facing north %.2f); placed %s", orientStops, orientCost, orientDefaultCost, got);
            }, 2));
    }

    /** The seams of {@code stops} (ids, maybe with a facing) in a run along {@code toward} on face {@code shown}. */
    private static double seams(List<String> stops, Direction shown, FaceFeatures.Edge toward) {
        List<FaceFeatures> faces = new ArrayList<>();
        for (String id : stops) {
            String bare = id.contains("[") ? id.substring(0, id.indexOf('[')) : id;
            Block b = Registries.BLOCK.get(net.minecraft.util.Identifier.of(bare));
            var state = b.getDefaultState();
            if (id.contains("[facing=")) {
                String w = id.substring(id.indexOf("[facing=") + 8, id.indexOf(']'));
                state = state.with(net.minecraft.state.property.Properties.HORIZONTAL_FACING, Direction.byName(w));
            }
            faces.add(BlockFaceTable.face(state, shown));
        }
        var back = dev.buildpali.core.logic.texture.FaceOrientation.opposite(toward);
        double t = 0;
        for (int k = 0; k < faces.size(); k++) {
            t += dev.buildpali.core.logic.texture.FaceOrientation.seam(faces.get(k), toward, faces.get(k), back);
            if (k > 0) t += dev.buildpali.core.logic.texture.FaceOrientation.seam(faces.get(k - 1), toward, faces.get(k), back);
        }
        return t;
    }

    private static int sphereStep, sphereCountsBefore, sphereCounted = -1, sphereWait;

    /**
     * The palette replace counts on the server, in the selection's shape: a ball of radius 4 in a 9x9x9 stone box counts
     * exactly the cells a set in that same selection then turns gold — a ball's worth, fewer than the box's 729.
     */
    static void addCountSphere(List<Case> CASES) {
        CASES.add(new Case("palette.count_sphere", 258,
            () -> { },
            () -> {
                BlockPos r = regionMin(258);
                FormatCases.selBox(r.add(1, 1, 1), r.add(9, 9, 9));
                runCommand("edit set stone");
                sphereStep = 0;
                sphereCounted = -1;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(258), c = r.add(5, 5, 5);
                switch (sphereStep) {
                    case 0 -> {
                        if (bpJobs() != 0 || !serverHas(r.add(9, 9, 9), "minecraft:stone")) return false;
                        // a ball of radius 4 round the box's centre
                        runCommand("sel ellipsoid " + c.getX() + " " + c.getY() + " " + c.getZ() + " 4 4 4");
                        sphereWait = 0;
                        sphereStep = 1;
                        return false;
                    }
                    case 1 -> {
                        if (++sphereWait < 10) return false;   // the command is queued behind nothing: a few ticks
                        sphereCountsBefore = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.counted();
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.analyze();
                        sphereStep = 2;
                        return false;
                    }
                    case 2 -> {
                        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.counted() <= sphereCountsBefore) return false;
                        var rows = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.ROWS;
                        sphereCounted = rows.size() == 1 && rows.get(0).id.equals("minecraft:stone") ? rows.get(0).count : -2;
                        runCommand("edit set gold_block");
                        sphereStep = 3;
                        return false;
                    }
                    case 3 -> {
                        return bpJobs() == 0 && serverHas(c, "minecraft:gold_block");
                    }
                    default -> {
                        return true;
                    }
                }
            },
            () -> {
                BlockPos r = regionMin(258);
                int gold = onServer(sv -> {
                    int n = 0;
                    for (BlockPos q : BlockPos.iterate(r.add(1, 1, 1), r.add(9, 9, 9))) if (sv.getOverworld().getBlockState(q).isOf(Blocks.GOLD_BLOCK)) n++;
                    return n;
                }, -1);
                runCommand("sel mode cuboid");
                boolean ok = sphereCounted == gold && gold > 200 && gold < 729;
                return (ok ? "PASS" : "FAIL") + " the server counted " + sphereCounted + " stone in the sphere; a set in it turned " + gold
                    + " gold (of the box's 729)";
            }, 2));
    }

    static final String[] COLOURS = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
        "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"};

    private static String[] suffixed(String[] names, String suffix) {
        String[] out = new String[names.length];
        for (int i = 0; i < names.length; i++) out[i] = names[i] + suffix;
        return out;
    }

    private static String[] prefixed(String prefix, String[] names) {
        String[] out = new String[names.length];
        for (int i = 0; i < names.length; i++) out[i] = prefix + names[i];
        return out;
    }

    /** The family a block belongs to for the scores, by its name, or null. */
    static String family(String path) {
        if (path.endsWith("_planks")) return "planks";
        // logs, stems and their stripped kinds show the same cut rings on top
        if (path.endsWith("_log") || path.endsWith("_stem")) return "log";
        if (path.endsWith("bricks") && !path.contains("chiseled")) return "bricks";
        if (path.endsWith("_concrete")) return "concrete";
        if (path.endsWith("_wool")) return "wool";
        if (path.endsWith("_terracotta") && !path.contains("glazed")) return "terracotta";
        if (path.contains("copper") && !path.contains("bulb") && !path.contains("grate")) return "copper";
        return null;
    }

    /**
     * The palette replace's name analogy over every colour pair: told X concrete becomes Y concrete, X terracotta should
     * become Y terracotta by name, X wool Y wool; glazed terracotta (a different design in each colour) should fall back
     * to colour; an anchor that changes family (red concrete to oak planks) gives no name picks at all; oak planks to
     * spruce planks carries to the stairs, slab, fence and log by name.
     */
    static void addNameAnalogy(List<Case> CASES) {
        CASES.add(new Case("palette.name_analogy", 254,
            () -> { },
            () -> { },
            () -> {
                java.util.Map<String, List<Block>> pools = new java.util.HashMap<>();
                int tries = 0, terraHit = 0, terraName = 0, woolHit = 0, woolName = 0, glazedName = 0, glazedTries = 0;
                StringBuilder glazedPassed = new StringBuilder();
                for (String x : COLOURS) for (String y : COLOURS) {
                    if (x.equals(y)) continue;
                    Block from = block(x + "_concrete"), to = block(y + "_concrete");
                    tries++;
                    var t = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.suggestFor(block(x + "_terracotta"), from, to, pools);
                    if (t != null && t.block() == block(y + "_terracotta")) terraHit++;
                    if (t != null && t.byName()) terraName++;
                    var wl = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.suggestFor(block(x + "_wool"), from, to, pools);
                    if (wl != null && wl.block() == block(y + "_wool")) woolHit++;
                    if (wl != null && wl.byName()) woolName++;
                    Block gx = block(x + "_glazed_terracotta");
                    if (gx == null) continue;
                    glazedTries++;
                    var g = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.suggestFor(gx, from, to, pools);
                    if (g != null && g.byName()) {
                        glazedName++;
                        if (glazedPassed.length() < 300) glazedPassed.append(String.format(Locale.ROOT, " %s>%s(%.1f/%.1f)", x, y,
                            dev.buildpali.core.logic.texture.TextureSimilarity.distance(top(gx), top(block(y + "_glazed_terracotta")),
                                dev.buildpali.core.logic.texture.TextureSimilarity.Mode.TEXTURE),
                            dev.buildpali.core.logic.texture.TextureSimilarity.distance(top(from), top(to),
                                dev.buildpali.core.logic.texture.TextureSimilarity.Mode.TEXTURE)));
                    }
                }
                // control: a change of family has no analogy
                int controlName = 0;
                for (String x : COLOURS) for (String fam : new String[]{"_terracotta", "_wool", "_glazed_terracotta"}) {
                    Block src = block(x + fam);
                    if (src == null) continue;
                    var c = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.suggestFor(src,
                        block("red_concrete"), block("oak_planks"), pools);
                    if (c != null && c.byName()) controlName++;
                }
                // wood: oak to spruce carries to the shapes by name
                StringBuilder wood = new StringBuilder();
                int woodOk = 0;
                String[] shapes = {"oak_stairs", "oak_slab", "oak_fence", "oak_log", "stripped_oak_log"};
                for (String sh : shapes) {
                    var c = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView.suggestFor(block(sh),
                        block("oak_planks"), block("spruce_planks"), pools);
                    String want = sh.replace("oak", "spruce");
                    boolean ok = c != null && c.byName() && c.block() == block(want);
                    if (ok) woodOk++;
                    else wood.append(' ').append(sh).append("->").append(c == null ? "none" : Registries.BLOCK.getId(c.block()).getPath()
                        + (c.byName() ? "(name)" : "(colour)")).append(String.format(Locale.ROOT, "(%.1f/%.1f)",
                        dev.buildpali.core.logic.texture.TextureSimilarity.distance(top(block(sh)), top(block(want)),
                            dev.buildpali.core.logic.texture.TextureSimilarity.Mode.TEXTURE),
                        dev.buildpali.core.logic.texture.TextureSimilarity.distance(top(block("oak_planks")), top(block("spruce_planks")),
                            dev.buildpali.core.logic.texture.TextureSimilarity.Mode.TEXTURE)));
                }
                // design likeness inside families (the guard's measure to be): where same designs and glazed terracotta part
                StringBuilder designs = new StringBuilder();
                java.util.Map<String, String[]> fams = new java.util.LinkedHashMap<>();
                fams.put("concrete", suffixed(COLOURS, "_concrete"));
                fams.put("wool", suffixed(COLOURS, "_wool"));
                fams.put("terracotta", suffixed(COLOURS, "_terracotta"));
                fams.put("glazed", suffixed(COLOURS, "_glazed_terracotta"));
                String[] woods = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry"};
                fams.put("planks", suffixed(woods, "_planks"));
                fams.put("log", suffixed(woods, "_log"));
                fams.put("stripped_log", prefixed("stripped_", suffixed(woods, "_log")));
                for (Direction face : new Direction[]{Direction.UP, Direction.NORTH}) {
                    designs.append(face == Direction.UP ? " top:" : " side:");
                    for (var e : fams.entrySet()) {
                        List<Double> ds = new ArrayList<>();
                        String[] ids = e.getValue();
                        for (int i = 0; i < ids.length; i++) for (int j = i + 1; j < ids.length; j++) {
                            FaceFeatures fi = BlockFaceTable.face(block(ids[i]).getDefaultState(), face), fj = BlockFaceTable.face(block(ids[j]).getDefaultState(), face);
                            if (fi != null && fj != null) ds.add(dev.buildpali.core.logic.texture.NameAnalogy.design(fi, fj));
                        }
                        java.util.Collections.sort(ds);
                        if (!ds.isEmpty()) designs.append(String.format(Locale.ROOT, " %s %.2f/%.2f/%.2f;", e.getKey(), ds.get(0), ds.get(ds.size() / 2), ds.get(ds.size() - 1)));
                    }
                }
                boolean ok = terraHit >= tries - 2 && woolHit >= 220 && glazedName == 0 && controlName == 0
                    && woodOk == shapes.length;
                return String.format(Locale.ROOT, (ok ? "PASS" : "FAIL")
                        + " concrete X>Y: terracotta %d/%d right (%d by name), wool %d/%d right (%d by name), glazed by name %d/%d"
                        + " (none):%s | control red concrete>oak planks: %d by name (none) | oak>spruce shapes %d/%d by name%s",
                    terraHit, tries, terraName, woolHit, tries, woolName, glazedName, glazedTries, glazedPassed, controlName,
                    woodOk, shapes.length, wood) + " | design min/med/max:" + designs;
            }, 0));
    }

    /**
     * Scores on families of vanilla blocks, to judge the measures' weights by more than a pair or two: how many of
     * each block's 5 nearest by surface (colour left out) are of its own family, and how often the palette replace,
     * told that X concrete becomes Y concrete, offers Y wool for X wool and Y terracotta for X terracotta; with the
     * scores the weights were set at as the floor (a change that loses ground fails).
     */
    static void addFamilyScores(List<Case> CASES) {
        CASES.add(new Case("color.family_scores", 254,
            () -> { },
            () -> { },
            () -> {
                // surface: precision at 5 per family
                java.util.Map<String, double[]> per = new java.util.TreeMap<>();
                for (Block b : BlockTextureColors.buildingBlocks()) {
                    String fam = family(Registries.BLOCK.getId(b).getPath());
                    if (fam == null) continue;
                    var near = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.SimilarBlocks.of(b,
                        dev.buildpali.core.logic.texture.TextureSimilarity.Mode.TEXTURE, 5);
                    int same = 0;
                    for (Block n : near) if (fam.equals(family(Registries.BLOCK.getId(n).getPath()))) same++;
                    double[] acc = per.computeIfAbsent(fam, k -> new double[2]);
                    acc[0] += near.isEmpty() ? 0 : same / (double) near.size();
                    acc[1]++;
                }
                // what the weakest families find
                StringBuilder misses = new StringBuilder();
                for (String probe : new String[]{"oak_log", "spruce_log", "stone_bricks", "nether_bricks", "mud_bricks"}) {
                    var near = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.SimilarBlocks.of(block(probe),
                        dev.buildpali.core.logic.texture.TextureSimilarity.Mode.TEXTURE, 5);
                    misses.append(' ').append(probe).append(ids(near));
                }
                double total = 0, n = 0;
                StringBuilder surf = new StringBuilder();
                for (var e : per.entrySet()) {
                    surf.append(String.format(Locale.ROOT, " %s %.2f (%d)", e.getKey(), e.getValue()[0] / e.getValue()[1], (int) e.getValue()[1]));
                    total += e.getValue()[0];
                    n += e.getValue()[1];
                }
                // palette: X concrete -> Y concrete moves X wool to Y wool, X terracotta to Y terracotta
                int hitsWool = 0, hitsTerra = 0, tries = 0;
                java.util.Map<String, Block> pool = new java.util.HashMap<>();
                List<FaceFeatures> faces = new ArrayList<>();
                List<Block> cubes = new ArrayList<>();
                for (Block b : BlockTextureColors.buildingBlocks()) {
                    if (dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.excluded(b,
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter.EXCLUDED)) continue;
                    cubes.add(b);
                    faces.add(top(b));
                }
                for (String x : COLOURS) {
                    for (String y : COLOURS) {
                        if (x.equals(y)) continue;
                        FaceFeatures ax = top(block(x + "_concrete")), ty = top(block(y + "_concrete"));
                        int wi = dev.buildpali.core.logic.texture.PaletteShift.pick(top(block(x + "_wool")), ax, ty, faces);
                        int ti = dev.buildpali.core.logic.texture.PaletteShift.pick(top(block(x + "_terracotta")), ax, ty, faces);
                        if (wi >= 0 && cubes.get(wi) == block(y + "_wool")) hitsWool++;
                        if (ti >= 0 && cubes.get(ti) == block(y + "_terracotta")) hitsTerra++;
                        tries++;
                    }
                }
                // the surface weight's effect on the terracotta and wool offers
                StringBuilder weights = new StringBuilder();
                for (double w : new double[]{0, 0.5, 1, 1.5, 2, 3}) {
                    int ww = 0, tt = 0;
                    for (String x : COLOURS) {
                        for (String y : COLOURS) {
                            if (x.equals(y)) continue;
                            FaceFeatures ax = top(block(x + "_concrete")), ty = top(block(y + "_concrete"));
                            int wi = dev.buildpali.core.logic.texture.PaletteShift.pick(top(block(x + "_wool")), ax, ty, faces, w);
                            int ti = dev.buildpali.core.logic.texture.PaletteShift.pick(top(block(x + "_terracotta")), ax, ty, faces, w);
                            if (wi >= 0 && cubes.get(wi) == block(y + "_wool")) ww++;
                            if (ti >= 0 && cubes.get(ti) == block(y + "_terracotta")) tt++;
                        }
                    }
                    weights.append(String.format(Locale.ROOT, " w%.1f: wool %d terracotta %d;", w, ww, tt));
                }
                misses.append(" | surface weight:").append(weights);
                // surface distances inside a family, colour by colour: where same-design families and glazed terracotta part
                StringBuilder within = new StringBuilder();
                for (String fam : new String[]{"concrete", "wool", "terracotta", "glazed_terracotta"}) {
                    List<Double> ds = new ArrayList<>();
                    for (String x : COLOURS) for (String y : COLOURS) {
                        if (x.compareTo(y) >= 0) continue;
                        FaceFeatures fx = top(block(x + "_" + fam)), fy = top(block(y + "_" + fam));
                        if (fx != null && fy != null) ds.add(dev.buildpali.core.logic.texture.TextureSimilarity.distance(fx, fy,
                            dev.buildpali.core.logic.texture.TextureSimilarity.Mode.TEXTURE));
                    }
                    java.util.Collections.sort(ds);
                    within.append(String.format(Locale.ROOT, " %s min %.1f med %.1f max %.1f;", fam, ds.get(0), ds.get(ds.size() / 2), ds.get(ds.size() - 1)));
                }
                List<Double> planks = new ArrayList<>();
                String[] woods = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped"};
                for (String x : woods) for (String y : woods) {
                    if (x.compareTo(y) >= 0) continue;
                    planks.add(dev.buildpali.core.logic.texture.TextureSimilarity.distance(top(block(x + "_planks")), top(block(y + "_planks")),
                        dev.buildpali.core.logic.texture.TextureSimilarity.Mode.TEXTURE));
                }
                java.util.Collections.sort(planks);
                within.append(String.format(Locale.ROOT, " planks min %.1f med %.1f max %.1f;", planks.get(0), planks.get(planks.size() / 2), planks.get(planks.size() - 1)));
                misses.append(" | within families:").append(within);
                // the skew's weight: precision at 5 over the same blocks, family by family, for a few weights
                {
                    List<Block> all = new ArrayList<>();
                    List<FaceFeatures> af = new ArrayList<>();
                    List<double[]> as = new ArrayList<>();
                    for (Block b : BlockTextureColors.buildingBlocks()) {
                        FaceFeatures f = top(b);
                        if (f == null) continue;
                        all.add(b);
                        af.add(f);
                        as.add(dev.buildpali.core.logic.texture.TextureSimilarity.signature(f));
                    }
                    StringBuilder sweep = new StringBuilder();
                    for (double ws : new double[]{0, 1, 2, 3, 4, 6, 8}) {
                        java.util.Map<String, double[]> pf = new java.util.TreeMap<>();
                        for (int i = 0; i < all.size(); i++) {
                            String fam = family(Registries.BLOCK.getId(all.get(i)).getPath());
                            if (fam == null) continue;
                            List<double[]> sc = new ArrayList<>();
                            for (int j = 0; j < all.size(); j++) {
                                if (j == i) continue;
                                sc.add(new double[]{dev.buildpali.core.logic.texture.TextureSimilarity.distance(af.get(i), as.get(i), af.get(j), as.get(j),
                                    dev.buildpali.core.logic.texture.TextureSimilarity.Mode.TEXTURE, ws), j});
                            }
                            sc.sort((x, y) -> Double.compare(x[0], y[0]));
                            int same = 0;
                            for (int k = 0; k < 5 && k < sc.size(); k++)
                                if (fam.equals(family(Registries.BLOCK.getId(all.get((int) sc.get(k)[1])).getPath()))) same++;
                            double[] acc = pf.computeIfAbsent(fam, k -> new double[2]);
                            acc[0] += same / 5.0;
                            acc[1]++;
                        }
                        double t = 0, c = 0;
                        StringBuilder fams = new StringBuilder();
                        for (var e : pf.entrySet()) {
                            t += e.getValue()[0];
                            c += e.getValue()[1];
                            fams.append(String.format(Locale.ROOT, " %s %.2f", e.getKey(), e.getValue()[0] / e.getValue()[1]));
                        }
                        sweep.append(String.format(Locale.ROOT, " w%.0f: %.3f%s;", ws, t / c, fams));
                    }
                    misses.append(" | skew weight:").append(sweep);
                }
                boolean ok = total / n >= 0.87 && hitsWool >= 220 && hitsTerra >= 100;
                return String.format(Locale.ROOT, (ok ? "PASS" : "FAIL") + " (at least 0.87, wool 220, terracotta 100) surface: %.2f of the 5 nearest are of the block's family (%d blocks):%s"
                    + " | palette: X>Y concrete offers Y wool %d/%d, Y terracotta %d/%d | nearest:%s", total / n, (int) n, surf, hitsWool, tries,
                    hitsTerra, tries, misses);
            }, 0));
    }

    private static Block block(String path) {
        return Registries.BLOCK.get(net.minecraft.util.Identifier.ofVanilla(path));
    }

    static final Direction[] SIDES = BlockColorUpload.SIDES;

    static FaceFeatures[] sides(BlockState st) {
        return BlockColorUpload.sides(st);
    }

    /**
     * How the four sides of every opaque full cube relate (default state): the known ones checked, every kind
     * counted and listed, and the pictures nearest the same/different line reported (to tune its value).
     */
    static void addSideKinds(List<Case> CASES) {
        CASES.add(new Case("color.side_kinds", 254,
            () -> { },
            () -> { },
            () -> {
                java.util.Map<SideKinds.Kind, List<String>> byKind = new java.util.EnumMap<>(SideKinds.Kind.class);
                for (SideKinds.Kind k : SideKinds.Kind.values()) byKind.put(k, new ArrayList<>());
                List<double[]> near = new ArrayList<>();   // {distance, block index}
                List<String> names = new ArrayList<>();
                for (Block b : net.minecraft.registry.Registries.BLOCK) {
                    BlockState st = b.getDefaultState();
                    try {
                        if (!st.isOpaqueFullCube(net.minecraft.world.EmptyBlockView.INSTANCE, BlockPos.ORIGIN)) continue;
                    } catch (RuntimeException e) {
                        continue;
                    }
                    FaceFeatures[] f = sides(st);
                    if (f[0] == null) continue;
                    String id = Registries.BLOCK.getId(b).getPath();
                    SideKinds.Sides s = SideKinds.classify(f);
                    byKind.get(s.kind).add(id + (s.kind == SideKinds.Kind.FRONT ? "@" + SIDES[s.front].asString() : ""));
                    names.add(id);
                    for (int i = 0; i < 4; i++) {
                        for (int j = i + 1; j < 4; j++) {
                            if (f[i] == null || f[j] == null) continue;
                            double d = SideKinds.bestDistance(f[i], f[j]);
                            if (d > 1e-3) near.add(new double[]{d, names.size() - 1});
                        }
                    }
                }
                near.sort((x, y) -> Double.compare(x[0], y[0]));
                StringBuilder lowest = new StringBuilder();
                for (int i = 0; i < Math.min(12, near.size()); i++) {
                    lowest.append(String.format(Locale.ROOT, "%s %.2f, ", names.get((int) near.get(i)[1]), near.get(i)[0]));
                }

                List<String> fails = new ArrayList<>();
                Object[][] known = {
                    {Blocks.STONE, SideKinds.Kind.SAME}, {Blocks.BOOKSHELF, SideKinds.Kind.SAME}, {Blocks.OAK_LOG, SideKinds.Kind.SAME},
                    {Blocks.WHITE_GLAZED_TERRACOTTA, SideKinds.Kind.TURNED}, {Blocks.FURNACE, SideKinds.Kind.FRONT},
                    {Blocks.CARVED_PUMPKIN, SideKinds.Kind.FRONT}, {Blocks.DISPENSER, SideKinds.Kind.FRONT},
                    {Blocks.CRAFTING_TABLE, SideKinds.Kind.MIXED}, {Blocks.OBSERVER, SideKinds.Kind.MIXED}};
                for (Object[] k : known) {
                    SideKinds.Sides s = SideKinds.classify(sides(((Block) k[0]).getDefaultState()));
                    if (s.kind != k[1]) fails.add(Registries.BLOCK.getId((Block) k[0]).getPath() + " is " + s.kind + ", not " + k[1]);
                }
                SideKinds.Sides furnace = SideKinds.classify(sides(Blocks.FURNACE.getDefaultState()));
                if (furnace.front != 0) fails.add("furnace front at side " + furnace.front + ", not north (its default facing)");
                // the colour table's side stands for the four: a jack o'lantern's is its pumpkin side, not its lit face
                BlockColorTable live = BlockColorTable.parse(BlockColorUpload.tableText());
                int lantern = live.face("minecraft:jack_o_lantern", BlockColorTable.SIDE), pumpkin = live.face("minecraft:pumpkin", BlockColorTable.SIDE);
                if (lantern != pumpkin || live.sideKind("minecraft:jack_o_lantern") != SideKinds.Kind.FRONT) {
                    fails.add("jack o'lantern side " + Integer.toHexString(lantern) + " (" + live.sideKind("minecraft:jack_o_lantern")
                        + "), pumpkin side " + Integer.toHexString(pumpkin));
                }

                StringBuilder info = new StringBuilder();
                for (var e : byKind.entrySet()) {
                    info.append(" | ").append(e.getKey()).append(' ').append(e.getValue().size());
                    if (e.getKey() != SideKinds.Kind.SAME) info.append(' ').append(e.getValue());
                }
                info.append(" | nearest different sides: ").append(lowest);
                return (fails.isEmpty() ? "PASS known blocks sorted right" : "FAIL " + String.join("; ", fails)) + info;
            }, 0));
    }

    /** The surface the ladder being checked lies on. */
    private static GradientBuilder.Surface surfaceNow = GradientBuilder.Surface.FLOOR;

    /** The face the ladder sees: the top on a floor, the side standing for the four on a wall. */
    private static FaceFeatures top(Block b) {
        return GradientBuilder.face(b, surfaceNow);
    }

    private static double chroma(Block b) {
        return GradientLadder.chroma(top(b));
    }

    private static double maxStep(List<Block> ladder) {
        double m = 0;
        for (int k = 1; k < ladder.size(); k++) m = Math.max(m, GradientLadder.colourStep(top(ladder.get(k - 1)), top(ladder.get(k))));
        return m;
    }

    private static double squared(List<Block> ladder) {
        double s = 0;
        for (int k = 1; k < ladder.size(); k++) {
            double c = GradientLadder.cost(top(ladder.get(k - 1)), top(ladder.get(k)));
            s += c * c;
        }
        return s;
    }

    private static boolean dipsToGrey(List<Block> ladder, double c0, double c1) {
        for (int k = 1; k < ladder.size() - 1; k++) {
            double expected = c0 + (c1 - c0) * k / (ladder.size() - 1.0);
            if (expected >= GradientLadder.GREY_CHROMA && chroma(ladder.get(k)) < GradientLadder.KEEP_CHROMA * expected) return true;
        }
        return false;
    }

    /**
     * The control: colours interpolated in Oklab between the ends, each rung the nearest building block by colour
     * (on a wall, among the blocks a wall ladder may use).
     */
    private static List<Block> colourLadder(Block a, Block b, int rungs) {
        List<Block> out = new ArrayList<>();
        out.add(a);
        int ca = top(a).rgb, cb = top(b).rgb;
        for (int k = 1; k < rungs - 1; k++) {
            double[] want = Oklab.fromRgb(Oklab.mix(ca, cb, k / (double) (rungs - 1)));
            Block n = null;
            double best = Double.MAX_VALUE;
            for (Block x : BlockTextureColors.buildingBlocks()) {
                if (x == a || x == b || out.contains(x)) continue;
                if (surfaceNow == GradientBuilder.Surface.WALL) {
                    SideKinds.Kind kind = SideKinds.classify(sides(x.getDefaultState())).kind;
                    if (kind == SideKinds.Kind.FRONT || kind == SideKinds.Kind.MIXED) continue;
                }
                FaceFeatures f = top(x);
                if (f == null || f.rgb < 0) continue;
                double d = Oklab.pickDistanceSq(want, Oklab.fromRgb(f.rgb));
                if (d < best) {
                    best = d;
                    n = x;
                }
            }
            if (n != null) out.add(n);
        }
        out.add(b);
        return out;
    }

    private static String ids(List<Block> blocks) {
        List<String> s = new ArrayList<>();
        for (Block b : blocks) s.add(Registries.BLOCK.getId(b).getPath());
        return s.toString();
    }
}
