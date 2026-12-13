package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.network.ServerPlayerEntity;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Grey images for heightmaps, from {@code buildpali/heightmaps/} in the game folder: the
 * heightmap brush and {@code /bp generate heightmap}. A pixel's value is its brightness times its
 * opacity, 0 (black or clear) to 1 (white). Only plain file names are read.
 */
public final class Heightmaps {

    private static final java.util.regex.Pattern NAME = java.util.regex.Pattern.compile("[A-Za-z0-9_][A-Za-z0-9_.\\-]{0,63}");
    private static final String[] EXTENSIONS = {"", ".png", ".jpg", ".jpeg", ".bmp", ".gif"};
    /** Largest heightmap generation (blocks). */
    public static final long MAX_BLOCKS = 5_000_000L;

    private record Cached(long modified, double[][] grey) {}

    private static final Map<Path, Cached> CACHE = new ConcurrentHashMap<>();

    private Heightmaps() {}

    public static Path dir() {
        return FabricLoader.getInstance().getGameDir().resolve("buildpali").resolve("heightmaps");
    }

    /** The image files there, for suggestions. */
    public static List<String> list() {
        List<String> out = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir())) {
            files.map(p -> p.getFileName().toString()).filter(n -> n.matches("(?i).*\\.(png|jpe?g|bmp|gif)")).sorted().forEach(out::add);
        } catch (IOException ignored) {
            // no folder yet
        }
        return out;
    }

    /**
     * grey[x][z] of the image called {@code name} ("hills" finds hills.png).
     *
     * @throws IllegalArgumentException for a name that isn't a plain file name
     * @throws IOException when there is no such image or it can't be read
     */
    public static double[][] load(String name) throws IOException {
        Path file = file(name);
        long modified = Files.getLastModifiedTime(file).toMillis();
        Cached c = CACHE.get(file);
        if (c != null && c.modified() == modified) return c.grey();
        int[][] argb = argb(file);
        double[][] grey = new double[argb.length][argb.length == 0 ? 0 : argb[0].length];
        for (int x = 0; x < grey.length; x++) {
            for (int z = 0; z < grey[x].length; z++) {
                int p = argb[x][z];
                double a = ((p >>> 24) & 0xFF) / 255.0;
                double lum = (0.299 * ((p >> 16) & 0xFF) + 0.587 * ((p >> 8) & 0xFF) + 0.114 * (p & 0xFF)) / 255.0;
                grey[x][z] = lum * a;
            }
        }
        CACHE.put(file, new Cached(modified, grey));
        return grey;
    }

    /**
     * argb[x][y] of the image called {@code name}, in colour: pictures made of blocks.
     *
     * @throws IllegalArgumentException for a name that isn't a plain file name
     * @throws IOException when there is no such image or it can't be read
     */
    public static int[][] loadArgb(String name) throws IOException {
        return argb(file(name));
    }

    /** The image file called {@code name} in the folder ("hills" finds hills.png). */
    private static Path file(String name) throws IOException {
        if (name == null || !NAME.matcher(name).matches() || name.contains("..")) {
            throw new IllegalArgumentException("not a plain file name: " + name);
        }
        Path dir = dir();
        Files.createDirectories(dir);
        for (String ext : EXTENSIONS) {
            Path file = dir.resolve(name + ext).normalize();
            if (file.startsWith(dir) && Files.isRegularFile(file)) return file;
        }
        throw new IOException("no image " + name + " in buildpali/heightmaps (png, jpg, bmp, gif)");
    }

    private static int[][] argb(Path file) throws IOException {
        BufferedImage img = ImageIO.read(file.toFile());
        if (img == null) throw new IOException(file.getFileName() + " isn't an image Java can read");
        int[][] out = new int[img.getWidth()][img.getHeight()];
        for (int x = 0; x < img.getWidth(); x++) {
            for (int y = 0; y < img.getHeight(); y++) {
                out[x][y] = img.getRGB(x, y);
            }
        }
        return out;
    }

    /**
     * {@code /bp generate heightmap <image> <pattern> [maxHeight] [x y z]}: columns of the pattern,
     * each as high as its pixel's value times maxHeight, from the base up. Over the selection's
     * footprint (the image stretched to it, from its lowest layer) when there is a selection and
     * no coordinates; else the image's own size centred on x y z (or the placement position).
     */
    public static int generate(ServerPlayerEntity player, String name, String patternSpec, int maxHeight, int[] coords) {
        double[][] grey;
        Pattern pattern;
        try {
            grey = load(name);
            pattern = PatternParser.parse(patternSpec, ShapeBlockResolver::resolveBlock);
        } catch (IOException | RuntimeException e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.heightmap.failed", "detail", e)), false);
            return 0;
        }
        int w = grey.length, h = grey[0].length;
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        int x0, z0, sx, sz, baseY;
        if (coords == null && sel != null && sel.isComplete()) {
            BlockPos3i min = sel.getMin(), max = sel.getMax();
            x0 = min.getX(); z0 = min.getZ(); sx = max.getX() - x0 + 1; sz = max.getZ() - z0 + 1; baseY = min.getY();
        } else {
            BlockPos3i c = coords != null ? BlockPos3i.of(coords[0], coords[1], coords[2]) : Placement.resolve(player);
            sx = w; sz = h; x0 = c.getX() - w / 2; z0 = c.getZ() - h / 2; baseY = c.getY();
        }
        if ((long) sx * sz * maxHeight > MAX_BLOCKS) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.heightmap.too_big", "width", sx, "depth", sz, "height", maxHeight, "max", MAX_BLOCKS)), false);
            return 0;
        }
        var world = player.getServerWorld();
        final int fx0 = x0, fz0 = z0, fsx = sx, fsz = sz, fbase = baseY;
        SessionEditRunner.apply(player, session -> {
            int placed = 0;
            for (int i = 0; i < fsx; i++) {
                for (int k = 0; k < fsz; k++) {
                    int ix = Math.min(w - 1, (int) ((long) i * w / fsx)), iz = Math.min(h - 1, (int) ((long) k * h / fsz));
                    int height = (int) Math.round(grey[ix][iz] * maxHeight);
                    for (int dy = 0; dy < height; dy++) {
                        int y = fbase + dy;
                        if (y < world.getBottomY() || y >= world.getTopY()) continue;
                        session.setBlockWithPattern(BlockPos3i.of(fx0 + i, y, fz0 + k), pattern);
                        placed++;
                    }
                }
            }
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.heightmap.done", "name", name, "count", String.valueOf(placed),
                "w", String.valueOf(fsx), "d", String.valueOf(fsz), "max", String.valueOf(maxHeight)), false);
        });
        return 1;
    }
}
