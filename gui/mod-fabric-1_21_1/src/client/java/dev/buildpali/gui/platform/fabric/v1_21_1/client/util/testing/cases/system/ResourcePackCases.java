package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.FormatCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import dev.buildpali.core.logic.edit.BlockColorTable;
import dev.buildpali.core.logic.edit.Oklab;
import dev.buildpali.core.logic.texture.FaceFeatures;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorUpload;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockTextureColors;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.render.model.BakedQuad;

/**
 * The face table and the player's colour table under a resource pack: a small pack written for the run (stone a flat
 * red 16px, dirt a flat blue 32px, oak planks 64px stripes, red wool painted blue) is turned on, and the faces must
 * read exactly those textures, the server must get this player's new colours (its default table untouched), and
 * #color picks by them — the blue the pack gives red wool picks red wool, where the default colours pick a blue block.
 * Then the pack is turned off and everything must read the default pack again.
 */
public final class ResourcePackCases {

    private ResourcePackCases() {}

    public static final String PACK = "bp_test_pack";
    public static final int STONE = 0xC82828, DIRT = 0x2850C8, WOOL = 0x2828C8;
    public static final int PLANK_A = 0xDCB478, PLANK_B = 0x785028;

    private static int step, sentBefore, generationBefore;
    private static final List<String> seen = new ArrayList<>();
    private static String colourWithPack = "", colourControl = "";

    public static void add(List<Case> CASES) {
        addHires(CASES);
        CASES.add(new Case("color.resource_pack", 257,
            () -> { },
            () -> {
                step = 0;
                seen.clear();
                colourWithPack = "";
                colourControl = "";
                try {
                    writePack(MinecraftClient.getInstance().runDirectory.toPath().resolve("resourcepacks").resolve(PACK));
                } catch (IOException e) {
                    seen.add("pack not written: " + e);
                }
                generationBefore = BlockFaceTable.generation();
                sentBefore = BlockColorUpload.sentCount();
                setPack(true);
            },
            () -> { },
            () -> {
                MinecraftClient mc = MinecraftClient.getInstance();
                String me = mc.player.getUuidAsString();
                BlockPos cell = regionMin(257).add(3, 2, 3), control = regionMin(257).add(6, 2, 3);
                switch (step) {
                    case 0 -> {
                        // the pack is on and read, and the server has this player's new colours
                        if (BlockFaceTable.generation() == generationBefore || mc.getOverlay() != null) return false;
                        if (BlockColorUpload.sentCount() <= sentBefore || BlockColorTable.forPlayer(me).top("minecraft:stone") != STONE) return false;
                        checkFacesWithPack(me);
                        // #color picks from the 49 flat blocks: the pack's blue red wool, for this player
                        FormatCases.selBox(cell, cell);
                        runCommand("edit set color(" + String.format(Locale.ROOT, "%06x", WOOL) + ")");
                        step = 1;
                        return false;
                    }
                    case 1 -> {
                        if (bpJobs() != 0 || serverHas(cell, "minecraft:air")) return false;
                        colourWithPack = id(cell);
                        generationBefore = BlockFaceTable.generation();
                        sentBefore = BlockColorUpload.sentCount();
                        setPack(false);
                        step = 2;
                        return false;
                    }
                    case 2 -> {
                        if (BlockFaceTable.generation() == generationBefore || mc.getOverlay() != null) return false;
                        if (BlockColorUpload.sentCount() <= sentBefore || BlockColorTable.forPlayer(me).top("minecraft:stone") == STONE) return false;
                        checkFacesWithout(me);
                        // the control: the same colour with the default colours picks a blue block
                        FormatCases.selBox(control, control);
                        runCommand("edit set color(" + String.format(Locale.ROOT, "%06x", WOOL) + ")");
                        step = 3;
                        return false;
                    }
                    case 3 -> {
                        if (bpJobs() != 0 || serverHas(control, "minecraft:air")) return false;
                        colourControl = id(control);
                        return true;
                    }
                    default -> {
                        return true;
                    }
                }
            },
            () -> {
                boolean wool = colourWithPack.equals("red_wool");
                boolean blue = colourControl.startsWith("blue_") || colourControl.startsWith("light_blue_");
                if (!wool) seen.add("with the pack #color picked " + colourWithPack + ", not red_wool");
                if (!blue) seen.add("with the default colours #color picked " + colourControl + ", not a blue block");
                deletePack();
                boolean faults = seen.stream().anyMatch(s -> s.startsWith("!"));
                return (wool && blue && !faults ? "PASS" : "FAIL") + " pack on: faces read its textures, the server took this player's colours"
                    + " (its default table kept), #color picked " + colourWithPack + " for the pack's blue; pack off: back to the default,"
                    + " #color picked " + colourControl + " | " + String.join("; ", seen);
            }, 2));
    }

    // ── a high-resolution pack: how long the face table and the colour table take ──

    public static final String HIRES = "bp_hires_pack";
    /** The resolution every texture of the building blocks gets. */
    public static final int HIRES_SIZE = 256;
    private static long baseFacesMs, baseTableMs, hiFacesMs, hiTableMs;
    private static int hiSprites, faceCount;
    private static String hiError = "";
    private static double hiLongestTickMs;
    /** The longest a tick may spend on the upload's measuring (a frame at 20 fps). */
    public static final double MAX_TICK_MS = 50;

    /** Times the face table over every building block × 6 faces, from empty: {ms, faces}. */
    private static long[] timeFaces() {
        BlockFaceTable.clear();
        long t0 = System.nanoTime();
        int n = 0;
        for (var b : BlockTextureColors.buildingBlocks()) {
            for (Direction d : Direction.values()) {
                BlockFaceTable.face(b.getDefaultState(), d);
                n++;
            }
        }
        return new long[]{(System.nanoTime() - t0) / 1_000_000, n};
    }

    private static long timeTable() {
        long t0 = System.nanoTime();
        BlockColorUpload.tableText();
        return (System.nanoTime() - t0) / 1_000_000;
    }

    /** Every non-animated sprite the building blocks' models draw, as its texture path, with its colour now. */
    private static Map<String, Integer> buildingSprites() {
        MinecraftClient mc = MinecraftClient.getInstance();
        Map<String, Integer> out = new TreeMap<>();
        var random = net.minecraft.util.math.random.Random.create(42L);
        for (var b : BlockTextureColors.buildingBlocks()) {
            var st = b.getDefaultState();
            var model = mc.getBlockRenderManager().getModel(st);
            List<BakedQuad> quads = new ArrayList<>(model.getQuads(st, null, random));
            for (Direction d : Direction.values()) quads.addAll(model.getQuads(st, d, random));
            for (var q : quads) {
                var contents = q.getSprite().getContents();
                if (contents.getDistinctFrameCount().count() > 1) continue;
                var id = contents.getId();
                FaceFeatures f = BlockFaceTable.face(st, q.getFace());
                out.putIfAbsent(id.getNamespace() + "/" + id.getPath(), f == null || f.rgb < 0 ? 0x808080 : f.rgb);
            }
        }
        return out;
    }

    private static void writeHires(Path dir, Map<String, Integer> sprites) throws IOException {
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("pack.mcmeta"),
            "{\"pack\":{\"pack_format\":34,\"description\":\"BuildPali 256px test pack\"}}", StandardCharsets.UTF_8);
        java.util.Random rnd = new java.util.Random(7);
        for (var e : sprites.entrySet()) {
            String ns = e.getKey().substring(0, e.getKey().indexOf('/')), path = e.getKey().substring(e.getKey().indexOf('/') + 1);
            Path file = dir.resolve("assets/" + ns + "/textures/" + path + ".png");
            Files.createDirectories(file.getParent());
            int base = e.getValue();
            BufferedImage img = new BufferedImage(HIRES_SIZE, HIRES_SIZE, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < HIRES_SIZE; y++) {
                for (int x = 0; x < HIRES_SIZE; x++) {
                    int n = rnd.nextInt(41) - 20;
                    int r = Math.max(0, Math.min(255, (base >> 16 & 0xFF) + n));
                    int g = Math.max(0, Math.min(255, (base >> 8 & 0xFF) + n));
                    int bl = Math.max(0, Math.min(255, (base & 0xFF) + n));
                    img.setRGB(x, y, 0xFF000000 | (r << 16) | (g << 8) | bl);
                }
            }
            ImageIO.write(img, "png", file.toFile());
        }
    }

    private static void setPack(String name, boolean on) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var manager = mc.getResourcePackManager();
        manager.scanPacks();
        if (on) manager.enable("file/" + name);
        else manager.disable("file/" + name);
        mc.options.refreshResourcePacks(manager);
    }

    private static void deleteDir(Path dir) {
        if (!Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
            // left for the next run to overwrite
        }
    }

    public static void addHires(List<Case> CASES) {
        CASES.add(new Case("color.hires_pack_timing", 254,
            () -> { },
            () -> {
                step = 0;
                hiError = "";
                long[] base = timeFaces();
                baseFacesMs = base[0];
                faceCount = (int) base[1];
                baseTableMs = timeTable();
                var sprites = buildingSprites();
                hiSprites = sprites.size();
                try {
                    writeHires(MinecraftClient.getInstance().runDirectory.toPath().resolve("resourcepacks").resolve(HIRES), sprites);
                } catch (IOException e) {
                    hiError = "pack not written: " + e;
                }
                generationBefore = BlockFaceTable.generation();
                sentBefore = BlockColorUpload.sentCount();
                BlockColorUpload.resetLongestTick();
                setPack(HIRES, true);
            },
            () -> { },
            () -> {
                MinecraftClient mc = MinecraftClient.getInstance();
                switch (step) {
                    case 0 -> {
                        if (BlockFaceTable.generation() == generationBefore || mc.getOverlay() != null) return false;
                        // the upload measures every face a slice a tick before sending: the longest tick it took
                        if (BlockColorUpload.sentCount() <= sentBefore) return false;
                        hiLongestTickMs = BlockColorUpload.longestTickMs();
                        // read at 256px: the stone's sprite is that size now
                        var sprite = mc.getBlockRenderManager().getModel(Blocks.STONE.getDefaultState())
                            .getQuads(Blocks.STONE.getDefaultState(), Direction.UP, net.minecraft.util.math.random.Random.create(42L));
                        int w = sprite.isEmpty() ? -1 : sprite.get(0).getSprite().getContents().getWidth();
                        if (w != HIRES_SIZE) hiError += " stone sprite " + w + "px, not " + HIRES_SIZE;
                        long[] hi = timeFaces();
                        hiFacesMs = hi[0];
                        hiTableMs = timeTable();
                        generationBefore = BlockFaceTable.generation();
                        setPack(HIRES, false);
                        step = 1;
                        return false;
                    }
                    case 1 -> {
                        return BlockFaceTable.generation() != generationBefore && mc.getOverlay() == null;
                    }
                    default -> {
                        return true;
                    }
                }
            },
            () -> {
                deleteDir(MinecraftClient.getInstance().runDirectory.toPath().resolve("resourcepacks").resolve(HIRES));
                if (hiLongestTickMs > MAX_TICK_MS) hiError += String.format(Locale.ROOT, " the upload held a tick %.1f ms", hiLongestTickMs);
                boolean ok = hiError.isEmpty();
                return (ok ? "PASS" : "FAIL") + String.format(Locale.ROOT,
                    " %d faces of the building blocks: default pack %d ms, every one of their %d sprites at %dpx %d ms"
                        + " (x%.1f); the colour table %d ms, at %dpx %d ms; the upload's longest tick at %dpx %.1f ms",
                    faceCount, baseFacesMs, hiSprites, HIRES_SIZE, hiFacesMs, baseFacesMs == 0 ? 0.0 : hiFacesMs / (double) baseFacesMs,
                    baseTableMs, HIRES_SIZE, hiTableMs, HIRES_SIZE, hiLongestTickMs) + (ok ? "" : " |" + hiError);
            }, 0));
    }

    private static String id(BlockPos p) {
        return onServer(sv -> Registries.BLOCK.getId(sv.getOverworld().getBlockState(p).getBlock()).getPath(), "?");
    }

    /** Turns the test pack on (on top) or off and reloads the resources. */
    private static void setPack(boolean on) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var manager = mc.getResourcePackManager();
        manager.scanPacks();
        String id = "file/" + PACK;
        if (on && !manager.getIds().contains(id)) seen.add("! pack not found among " + manager.getIds());
        if (on) manager.enable(id);
        else manager.disable(id);
        mc.options.refreshResourcePacks(manager);
    }

    private static void checkFacesWithPack(String me) {
        FaceFeatures stone = BlockFaceTable.face(Blocks.STONE.getDefaultState(), Direction.UP);
        FaceFeatures dirt = BlockFaceTable.face(Blocks.DIRT.getDefaultState(), Direction.UP);
        FaceFeatures planks = BlockFaceTable.face(Blocks.OAK_PLANKS.getDefaultState(), Direction.UP);
        expect("stone top", stone.rgb, STONE);
        expect("dirt top (32px)", dirt.rgb, DIRT);
        // 64px stripes 4 high: their linear mean; on the 16 grid every other row (half the pairs differ), at 64px
        // only the 15 boundaries of 64 rows (960 of 8064 pairs)
        Oklab.Mean m = new Oklab.Mean();
        m.add(PLANK_A >> 16 & 0xFF, PLANK_A >> 8 & 0xFF, PLANK_A & 0xFF);
        m.add(PLANK_B >> 16 & 0xFF, PLANK_B >> 8 & 0xFF, PLANK_B & 0xFF);
        expect("oak planks (64px) mean", planks.rgb, m.rgb());
        double de = Oklab.distance(PLANK_A, PLANK_B);
        if (Math.abs(planks.dLocal - de / 2) > 0.5) seen.add(String.format(Locale.ROOT, "! planks 16-grid roughness %.2f, not %.2f", planks.dLocal, de / 2));
        if (Math.abs(planks.dFine - de * 960 / 8064) > 0.5) seen.add(String.format(Locale.ROOT, "! planks 64px roughness %.2f, not %.2f", planks.dFine, de * 960 / 8064));
        if (planks.periodShift != 2) seen.add("! planks repeat every " + planks.periodShift + " cells, not 2");
        seen.add(String.format(Locale.ROOT, "planks rough %.2f / fine %.2f / repeat %.2f@%d", planks.dLocal, planks.dFine, planks.pPeriod, planks.periodShift));
        BlockColorTable mine = BlockColorTable.forPlayer(me);
        expect("server, this player's red wool", mine.top("minecraft:red_wool"), WOOL);
        expect("server, this player's dirt", mine.top("minecraft:dirt"), DIRT);
        expect("server default table's stone", BlockColorTable.vanilla().top("minecraft:stone"), 0x7E7E7E);
    }

    private static void checkFacesWithout(String me) {
        expect("stone top after", BlockFaceTable.face(Blocks.STONE.getDefaultState(), Direction.UP).rgb, 0x7E7E7E);
        expect("server, this player's stone after", BlockColorTable.forPlayer(me).top("minecraft:stone"), 0x7E7E7E);
        expect("server, this player's red wool after", BlockColorTable.forPlayer(me).top("minecraft:red_wool"),
            BlockColorTable.vanilla().top("minecraft:red_wool"));
    }

    private static void expect(String what, int got, int want) {
        if (got != want) seen.add(String.format(Locale.ROOT, "! %s %06X, not %06X", what, got, want));
    }

    private static void writePack(Path dir) throws IOException {
        Path tex = dir.resolve("assets/minecraft/textures/block");
        Files.createDirectories(tex);
        Files.writeString(dir.resolve("pack.mcmeta"),
            "{\"pack\":{\"pack_format\":34,\"description\":\"BuildPali test pack\"}}", StandardCharsets.UTF_8);
        solid(tex.resolve("stone.png"), 16, STONE);
        solid(tex.resolve("dirt.png"), 32, DIRT);
        solid(tex.resolve("red_wool.png"), 16, WOOL);
        BufferedImage planks = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) planks.setRGB(x, y, 0xFF000000 | ((y / 4) % 2 == 0 ? PLANK_A : PLANK_B));
        ImageIO.write(planks, "png", tex.resolve("oak_planks.png").toFile());
    }

    private static void solid(Path file, int size, int rgb) throws IOException {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) img.setRGB(x, y, 0xFF000000 | rgb);
        ImageIO.write(img, "png", file.toFile());
    }

    private static void deletePack() {
        Path dir = MinecraftClient.getInstance().runDirectory.toPath().resolve("resourcepacks").resolve(PACK);
        if (!Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
            // left for the next run to overwrite
        }
    }
}

