package dev.buildpali.gui.integration;

import net.minecraft.util.math.BlockPos;
import java.util.Locale;
import java.util.Map;
import dev.buildpali.core.logic.shape.maze.MazeOptionNames;
import net.minecraft.client.MinecraftClient;

/**
 * Handles procedural generation commands (trees, ores, noise, heightmaps, caves, mazes, biomes).
 */
public final class GenCommandHelper {

    private GenCommandHelper() {}

    public static void sendGenTreeCommand(String type) {
        sendGenTreeCommand(type, 0L);
    }

    public static void sendGenTreeCommand(String type, long salt) {
        String coords = CommandContextHelper.crosshairCoords();
        String cmd = "gen tree " + type;
        if (!coords.isEmpty()) {
            cmd += " " + coords;
            if (salt != 0L) cmd += " " + salt;
        }
        CommandContextHelper.sendCommand(cmd);
    }

    public static void sendGenOreCommand(String block, int size, int count) {
        String coords = CommandContextHelper.crosshairCoords();
        String cmd = String.format("gen ore %s %d %d", CommandContextHelper.sanitizeCommandToken(block), size, count);
        if (!coords.isEmpty()) cmd += " " + coords;
        CommandContextHelper.sendCommand(cmd);
    }

    public static void sendGenNoiseCommand(String type, double scale) {
        String coords = CommandContextHelper.crosshairCoords();
        String cmd = String.format(Locale.ROOT, "gen noise %s %.2f", type, scale);   // "0,05" in a German locale
        if (!coords.isEmpty()) cmd += " " + coords;
        CommandContextHelper.sendCommand(cmd);
    }

    public static void sendGenHeightmapCommand(String expr) {
        CommandContextHelper.sendCommand(String.format("gen generate stone \"%s\"", expr));
    }

    public static void sendGenVoronoiCommand(double scale) {
        CommandContextHelper.sendCommand(String.format(Locale.ROOT, "gen noise voronoi %.2f", scale));
    }

    public static void sendGenCavesCommand(double density) {
        String coords = CommandContextHelper.crosshairCoords();
        String cmd = String.format(Locale.ROOT, "gen caves %.2f", density);
        if (!coords.isEmpty()) cmd += " " + coords;
        CommandContextHelper.sendCommand(cmd);
    }

    public static void sendBiomeSetCommand(String biome) {
        String coords = CommandContextHelper.crosshairCoords();
        String cmd = String.format("gen generatebiome %s", CommandContextHelper.sanitizeCommandToken(biome));
        if (!coords.isEmpty()) cmd += " " + coords;
        CommandContextHelper.sendCommand(cmd);
    }

    public static void sendBiomeListCommand() {
        CommandContextHelper.sendCommand("world biomelist");   // "gen generatebiome list" painted a biome called "list"
    }

    /**
     * The maze with the options exactly as given (letter to value), as the maze panel and its preview have them; a half
     * or quarter faces the block under the crosshair.
     */
    public static void sendGenMazeCommand(String wallBlock, int roomSize, int wallThickness, Map<Character, String> options) {
        String coords = CommandContextHelper.crosshairCoords();
        CommandContextHelper.sendCommand(mazeCommand(wallBlock, roomSize, wallThickness, options)
            + (coords.isEmpty() ? "" : " facing=" + coords.trim().replace(' ', ',')));
    }

    /** The maze command line (no "/bp", no aim point) for the walls' pattern, sizes and options. */
    public static String mazeCommand(String wallPattern, int roomSize, int wallThickness, Map<Character, String> options) {
        StringBuilder cmd = new StringBuilder(String.format("gen maze %s %d %d",
            CommandContextHelper.patternToken(wallPattern), roomSize, wallThickness));
        for (Map.Entry<Character, String> o : options.entrySet()) {
            // what the command's option values take (block names keep their _ and namespace :)
            cmd.append(' ').append(MazeOptionNames.name(o.getKey())).append('=').append(o.getValue().replaceAll("[^a-zA-Z0-9_,./:%-]", ""));
        }
        return cmd.toString();
    }

    public static void sendGenMazeCommand(String wallBlock, int roomSize, int wallThickness, String algorithm) {
        sendGenMazeCommand(wallBlock, roomSize, wallThickness, algorithm, "rect");
    }

    public static void sendGenMazeCommand(String wallBlock, int roomSize, int wallThickness, String algorithm, String shape) {
        sendGenMazeCommand(wallBlock, roomSize, wallThickness, algorithm, shape, "");
    }

    /**
     * {@code shape}: rect, circle, half or quarter; a half or quarter faces the block under the crosshair.
     * {@code ways}: the ways in - blank for one at random, a count, or places such as "n,s", "45d", "120/-45", "in".
     */
    public static void sendGenMazeCommand(String wallBlock, int roomSize, int wallThickness, String algorithm, String shape,
                                          String ways) {
        sendGenMazeCommand(wallBlock, roomSize, wallThickness, algorithm, shape, ways, 1);
    }

    /** {@code levels}: floors stacked in the selection's height, joined by scaffolding (1 = one floor). */
    public static void sendGenMazeCommand(String wallBlock, int roomSize, int wallThickness, String algorithm, String shape,
                                          String ways, int levels) {
        sendGenMazeCommand(wallBlock, roomSize, wallThickness, algorithm, shape, ways, levels, -1, 0, "");
    }

    /**
     * {@code upPercent}: share of rooms with a way up (-1 for the usual); {@code door}: doorway width (0 for the usual);
     * {@code seed}: blank for a new maze, or a number to build the same one again.
     */
    public static void sendGenMazeCommand(String wallBlock, int roomSize, int wallThickness, String algorithm, String shape,
                                          String ways, int levels, int upPercent, int door, String seed) {
        String coords = CommandContextHelper.crosshairCoords();
        String cmd = String.format("gen maze %s %d %d algo=%s",
            CommandContextHelper.sanitizeCommandToken(wallBlock), roomSize, wallThickness, algorithm);
        if (shape != null && !shape.equals("rect")) cmd += " shape=" + shape;
        String w = ways == null ? "" : ways.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9,./-]", "");
        if (!w.isEmpty()) cmd += " entrances=" + w;
        if (levels > 1) cmd += " levels=" + levels;
        if (levels > 1 && upPercent >= 0) cmd += " up=" + upPercent;
        if (door > 0) cmd += " width=" + door;
        String r = seed == null ? "" : seed.trim();
        if (r.matches("-?\\d{1,18}")) cmd += " seed=" + r;
        if (!coords.isEmpty()) cmd += " facing=" + coords.trim().replace(' ', ',');
        CommandContextHelper.sendCommand(cmd);
    }

    public static void sendGenHeightmapFileCommand(String file, String pattern, int maxHeight) {
        String coords = CommandContextHelper.crosshairCoords();
        String cmd = String.format("gen heightmap %s %s %d",
            CommandContextHelper.sanitizeCommandToken(file), CommandContextHelper.sanitizeCommandToken(pattern), maxHeight);
        if (!coords.isEmpty()) cmd += " " + coords;
        CommandContextHelper.sendCommand(cmd);
    }

    public static void sendGenLayersCommand(String layers) {
        CommandContextHelper.sendCommand("gen layers " + layers);
    }

    public static void sendRecipeCommand(String kind, int a, int b, String material, BlockPos at) {
        var player = MinecraftClient.getInstance().player;
        String facing = player == null ? "north" : player.getHorizontalFacing().asString();
        String block = material == null || material.isBlank() ? "stone" : CommandContextHelper.patternToken(material);
        BlockPos base = at.up();
        CommandContextHelper.sendCommand("gen recipe " + kind + " " + a + ("spiral".equals(kind) ? " " + b : "") + " " + block
            + " " + base.getX() + " " + base.getY() + " " + base.getZ()
            + ("arch".equals(kind) || "wall".equals(kind) ? " " + facing : ""));
    }
}
