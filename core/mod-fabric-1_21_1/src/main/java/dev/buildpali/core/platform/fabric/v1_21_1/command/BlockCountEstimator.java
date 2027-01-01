package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.*;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import java.util.Locale;
import dev.buildpali.api.world.BlockPos3i;
import java.util.regex.Pattern;

/**
 * Estimates block count based on command type and parameters.
 * Extracted from BuildPaliCommandRegistry for modularity.
 */
public final class BlockCountEstimator {
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");
    private static final Pattern COMMA_OR_X_PATTERN = Pattern.compile("[,x]");

    private BlockCountEstimator() {}

    public static int estimate(String command, SelectionService sel) {
        return saturateToInt(estimateLong(command, sel));
    }

    /** As {@link #estimate(String, SelectionService)}, for the box {@code p1}..{@code p2} (null: no selection). */
    public static int estimate(String command, BlockPos3i p1, BlockPos3i p2) {
        return saturateToInt(estimateLong(command, p1, p2));
    }

    /** Overflow-safe 64-bit block count estimate for limit and preflight checks. */
    public static long estimateLong(String command, SelectionService sel) {
        boolean complete = sel != null && sel.isComplete();
        return estimateLong(command, complete ? sel.getPos1() : null, complete ? sel.getPos2() : null);
    }

    /** Overflow-safe 64-bit block count estimate for the box {@code p1}..{@code p2} (null: no selection). */
    public static long estimateLong(String command, BlockPos3i p1, BlockPos3i p2) {
        if (command == null || command.isEmpty()) return 0L;

        String[] parts = WHITESPACE_PATTERN.split(command.trim());
        if (parts.length == 0) return 0L;

        String cmdName = parts[0].toLowerCase(Locale.ROOT);

        try {
            switch (cmdName) {
                case "sphere", "hsphere" -> {
                    if (parts.length >= 3) {
                        double radius = Double.parseDouble(parts[2]);
                        boolean hollow = parts.length >= 4 && isHollow(parts[3]);
                        SphereShape shape = new SphereShape(radius, hollow);
                        return shape.generatePositions().count();
                    }
                }
                case "cuboid", "hcuboid" -> {
                    if (parts.length >= 5) {
                        long width = Math.max(0L, Long.parseLong(parts[2]));
                        long height = Math.max(0L, Long.parseLong(parts[3]));
                        long depth = Math.max(0L, Long.parseLong(parts[4]));
                        boolean hollow = cmdName.equals("hcuboid") || (parts.length >= 6 && isHollow(parts[5]));
                        long total = safeMul(safeMul(width, height), depth);
                        if (!hollow || width <= 2 || height <= 2 || depth <= 2) return total;
                        long inner = safeMul(safeMul(width - 2L, height - 2L), depth - 2L);
                        return Math.max(0L, total - inner);
                    }
                }
                case "cylinder", "cyl", "hcylinder", "hcyl" -> {
                    if (parts.length >= 4) {
                        double radius = Double.parseDouble(parts[2]);
                        int height = Integer.parseInt(parts[3]);
                        boolean hollow = parts.length >= 5 && isHollow(parts[4]);
                        CylinderShape shape = new CylinderShape(radius, height, hollow);
                        return shape.generatePositions().count();
                    }
                }
                case "pyramid", "hpyramid" -> {
                    if (parts.length >= 3) {
                        int size = Integer.parseInt(parts[2]);
                        boolean hollow = parts.length >= 4 && isHollow(parts[3]);
                        PyramidShape shape = new PyramidShape(size, size, hollow);
                        return shape.generatePositions().count();
                    }
                }
                case "cone", "hcone" -> {
                    if (parts.length >= 4) {
                        double radius = Double.parseDouble(parts[2]);
                        int height = Integer.parseInt(parts[3]);
                        boolean hollow = parts.length >= 5 && isHollow(parts[4]);
                        ConeShape shape = new ConeShape(radius, height, hollow);
                        return shape.generatePositions().count();
                    }
                }
                case "torus" -> {
                    if (parts.length >= 4) {
                        double majorRadius = Double.parseDouble(parts[2]);
                        double minorRadius = Double.parseDouble(parts[3]);
                        boolean hollow = parts.length >= 5 && isHollow(parts[4]);
                        TorusShape shape = new TorusShape(majorRadius, minorRadius, hollow);
                        return shape.generatePositions().count();
                    }
                }
                case "dome" -> {
                    if (parts.length >= 3) {
                        double radius = Double.parseDouble(parts[2]);
                        boolean hollow = parts.length >= 4 && isHollow(parts[3]);
                        DomeShape shape = new DomeShape(radius, hollow);
                        return shape.generatePositions().count();
                    }
                }
                case "ellipsoid" -> {
                    if (parts.length >= 5) {
                        double rx = Double.parseDouble(parts[2]);
                        double ry = Double.parseDouble(parts[3]);
                        double rz = Double.parseDouble(parts[4]);
                        boolean hollow = parts.length >= 6 && isHollow(parts[5]);
                        EllipsoidShape shape = new EllipsoidShape(rx, ry, rz, hollow);
                        return shape.generatePositions().count();
                    }
                }
                case "circle" -> {
                    if (parts.length >= 3) {
                        double radius = Double.parseDouble(parts[2]);
                        String axis = "y";
                        boolean hollow = false;
                        for (int i = 3; i < parts.length; i++) {
                            String part = parts[i].toLowerCase(Locale.ROOT);
                            if (part.equals("x") || part.equals("y") || part.equals("z")) {
                                axis = part;
                            } else if (isHollow(part)) {
                                hollow = true;
                            }
                        }
                        CircleShape shape = new CircleShape(radius, axis, hollow);
                        return shape.generatePositions().count();
                    }
                }
                case "walls" -> {
                    if (p1 != null && p2 != null) {
                        long sizeX = span(p1.getX(), p2.getX());
                        long sizeY = span(p1.getY(), p2.getY());
                        long sizeZ = span(p1.getZ(), p2.getZ());
                        if (sizeX <= 2 || sizeZ <= 2) return safeMul(safeMul(sizeX, sizeY), sizeZ);
                        long perimeter = safeAdd(safeMul(2L, sizeX), safeMul(2L, sizeZ - 2L));
                        return safeMul(perimeter, sizeY);
                    }
                }
                case "floor", "ceil" -> {
                    if (p1 != null && p2 != null) {
                        long sizeX = span(p1.getX(), p2.getX());
                        long sizeZ = span(p1.getZ(), p2.getZ());
                        return safeMul(sizeX, sizeZ);
                    }
                }
                case "faces", "outline" -> {
                    if (p1 != null && p2 != null) {
                        long sizeX = span(p1.getX(), p2.getX());
                        long sizeY = span(p1.getY(), p2.getY());
                        long sizeZ = span(p1.getZ(), p2.getZ());
                        long total = safeMul(safeMul(sizeX, sizeY), sizeZ);
                        if (sizeX <= 2 || sizeY <= 2 || sizeZ <= 2) return total;
                        long inner = safeMul(safeMul(sizeX - 2L, sizeY - 2L), sizeZ - 2L);
                        return Math.max(0L, total - inner);
                    }
                }
                case "line" -> {
                    if (p1 != null && p2 != null) {
                        long dx = Math.abs((long) p2.getX() - p1.getX());
                        long dy = Math.abs((long) p2.getY() - p1.getY());
                        long dz = Math.abs((long) p2.getZ() - p1.getZ());
                        return Math.max(dx, Math.max(dy, dz)) + 1L;
                    }
                }
                case "set", "fill" -> {
                    if (p1 != null && p2 != null) {
                        return getSelectionVolume(p1, p2);
                    }
                }
                case "maze" -> {
                    if (p1 != null && p2 != null) {
                        return estimateMazeBlocks(parts, p1, p2);
                    }
                }
            }
        } catch (Exception e) {
            return 0L;
        }

        // Default: use selection volume if available
        if (p1 != null && p2 != null) {
            return getSelectionVolume(p1, p2);
        }

        return 0L;
    }

    private static boolean isHollow(String s) {
        return s.equalsIgnoreCase("h") || s.equalsIgnoreCase("hollow");
    }

    private static long span(int a, int b) {
        return Math.abs((long) b - a) + 1L;
    }

    private static long safeMul(long a, long b) {
        if (a <= 0L || b <= 0L) return 0L;
        return a > Long.MAX_VALUE / b ? Long.MAX_VALUE : a * b;
    }

    private static long safeAdd(long a, long b) {
        return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
    }

    private static int saturateToInt(long value) {
        if (value <= 0L) return 0;
        return value > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
    }

    private static long getSelectionVolume(BlockPos3i p1, BlockPos3i p2) {
        long sizeX = span(p1.getX(), p2.getX());
        long sizeY = span(p1.getY(), p2.getY());
        long sizeZ = span(p1.getZ(), p2.getZ());
        return safeMul(safeMul(sizeX, sizeY), sizeZ);
    }

    private static boolean containsDigit(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            if (Character.isDigit(s.charAt(i))) return true;
        }
        return false;
    }

    private static long estimateMazeBlocks(String[] parts, BlockPos3i p1, BlockPos3i p2) {
        long sizeX = span(p1.getX(), p2.getX());
        long sizeY = span(p1.getY(), p2.getY());
        long sizeZ = span(p1.getZ(), p2.getZ());

        int wallThickness = 1;
        int roomSize = 5;
        String algorithm = dev.buildpali.core.logic.shape.maze.MazeAlgorithmKind.DFS.word();

        if (parts.length >= 3) {
            try {
                String sizeSpec = parts[2];
                if (containsDigit(sizeSpec)) {
                    int dash = sizeSpec.indexOf('-');
                    if (dash > 0) {
                        roomSize = (Integer.parseInt(sizeSpec.substring(0, dash)) +
                                    Integer.parseInt(sizeSpec.substring(dash + 1))) / 2;
                    } else if (sizeSpec.contains(",") || sizeSpec.contains("x")) {
                        String[] dims = COMMA_OR_X_PATTERN.split(sizeSpec);
                        roomSize = (Integer.parseInt(dims[0]) + Integer.parseInt(dims[1])) / 2;
                    } else {
                        roomSize = Integer.parseInt(sizeSpec);
                    }
                }
            } catch (Exception ignored) {}
        }
        if (parts.length >= 4) {
            try {
                wallThickness = Integer.parseInt(parts[3]);
            } catch (Exception ignored) {}
        }

        String shape = "rect";
        int levels = 1, door = 2, wallHeight = 0;
        double loops = 0;
        boolean path = false, goal = false;
        for (String part : parts) {
            int eq = part.indexOf('=');
            if (eq < 1) continue;
            String name = part.substring(0, eq).toLowerCase(Locale.ROOT), value = part.substring(eq + 1).toLowerCase(Locale.ROOT);
            if (name.equals("algo")) {
                dev.buildpali.core.logic.shape.maze.MazeAlgorithmKind kind = dev.buildpali.core.logic.shape.maze.MazeAlgorithmKind.of(value);
                algorithm = kind != null ? kind.word() : value;
            }
            else if (name.equals("shape")) shape = value;
            else if (name.equals("levels")) {
                try { levels = Math.max(1, Integer.parseInt(value)); } catch (NumberFormatException ignored) {}
            } else if (name.equals("height")) {
                try { wallHeight = Math.max(1, Integer.parseInt(value)); } catch (NumberFormatException ignored) {}
            } else if (name.equals("loops")) {
                try { loops = Math.max(0, Math.min(100, Double.parseDouble(value))) / 100; } catch (NumberFormatException ignored) {}
            } else if (name.equals("width")) {
                try { door = Math.max(1, Integer.parseInt(value)); } catch (NumberFormatException ignored) {}
            } else if (name.equals("path")) {
                path = true;
            } else if (name.equals("goal")) {
                goal = true;
            }
        }

        // the maze's footprint: the box, or the round, half or quarter round fitted into it
        double footprint;
        switch (shape) {
            case "circle", "round" -> footprint = Math.PI * Math.pow(Math.min(sizeX, sizeZ) / 2.0, 2);
            case "half", "semicircle" -> footprint = Math.PI * Math.pow(Math.min(sizeX / 2.0, sizeZ), 2) / 2;
            case "quarter" -> footprint = Math.PI * Math.pow(Math.min(sizeX, sizeZ), 2) / 4;
            default -> footprint = (double) sizeX * sizeZ;
        }
        if (wallHeight > 0) sizeY = Math.min(sizeY, wallHeight * levels);   // -h: the walls that tall, not the selection
        int cellSize = roomSize + wallThickness;
        // a cell is its room and its share of the walls round it, less about one doorway (a tree has one passage per
        // cell); each wall stands the full height
        // loops open about a third of the cells' dead ends (a tree has about that many) by one more doorway each
        double wallShare = (cellSize * (double) cellSize - roomSize * (double) roomSize
            - Math.min(door, roomSize) * (double) wallThickness * (1 + loops / 3)) / (cellSize * (double) cellSize);
        long blocks;
        if (shape.equals("rect") && levels == 1 && (algorithm.equals("bsp") || algorithm.equals("grow") || algorithm.equals("division"))) {
            blocks = (long) (footprint * sizeY * (algorithm.equals("division") ? 0.65 : 0.45));
        } else {
            blocks = (long) (footprint * sizeY * wallShare);
            if (levels > 1) blocks += (long) (footprint * (levels - 1));   // the slabs between levels
        }
        if (path) {
            // the way from the goal out, one block on the walking layer: measured at about a sixth of the walking floor on
            // one level (0.09 to 0.2 by size and shape) and a fifteenth over several (ways up are shortcuts)
            double floor = footprint * levels * (roomSize * (double) roomSize) / (cellSize * (double) cellSize);
            blocks += (long) (floor * (levels == 1 ? 0.16 : 0.07));
        }
        if (goal) blocks++;
        return Math.min(blocks, safeMul(safeMul(sizeX, sizeY), sizeZ));
    }
}



