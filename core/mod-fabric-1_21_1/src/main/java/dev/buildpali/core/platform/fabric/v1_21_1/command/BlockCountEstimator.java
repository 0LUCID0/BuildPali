package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.*;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SelectionService;

import java.util.Locale;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Estimates block count based on command type and parameters.
 * Extracted from BuildPaliCommandRegistry for modularity.
 */
public final class BlockCountEstimator {
    private static final java.util.regex.Pattern WHITESPACE_PATTERN = java.util.regex.Pattern.compile("\\s+");
    private static final java.util.regex.Pattern COMMA_OR_X_PATTERN = java.util.regex.Pattern.compile("[,x]");

    private BlockCountEstimator() {}

    public static int estimate(String command, SelectionService sel) {
        if (command == null || command.isEmpty()) return 0;

        String[] parts = WHITESPACE_PATTERN.split(command.trim());
        if (parts.length == 0) return 0;

        String cmdName = parts[0].toLowerCase(Locale.ROOT);

        try {
            switch (cmdName) {
                case "sphere", "hsphere" -> {
                    if (parts.length >= 3) {
                        double radius = Double.parseDouble(parts[2]);
                        boolean hollow = parts.length >= 4 && isHollow(parts[3]);
                        SphereShape shape = new SphereShape(radius, hollow);
                        return (int) shape.generatePositions().count();
                    }
                }
                case "cuboid", "hcuboid" -> {
                    if (parts.length >= 5) {
                        int width = Integer.parseInt(parts[2]);
                        int height = Integer.parseInt(parts[3]);
                        int depth = Integer.parseInt(parts[4]);
                        boolean hollow = parts.length >= 6 && isHollow(parts[5]);
                        CuboidShape shape = new CuboidShape(width, height, depth, hollow);
                        return (int) shape.generatePositions().count();
                    }
                }
                case "cylinder", "cyl", "hcylinder", "hcyl" -> {
                    if (parts.length >= 4) {
                        double radius = Double.parseDouble(parts[2]);
                        int height = Integer.parseInt(parts[3]);
                        boolean hollow = parts.length >= 5 && isHollow(parts[4]);
                        CylinderShape shape = new CylinderShape(radius, height, hollow);
                        return (int) shape.generatePositions().count();
                    }
                }
                case "pyramid", "hpyramid" -> {
                    if (parts.length >= 3) {
                        int size = Integer.parseInt(parts[2]);
                        boolean hollow = parts.length >= 4 && isHollow(parts[3]);
                        PyramidShape shape = new PyramidShape(size, size, hollow);
                        return (int) shape.generatePositions().count();
                    }
                }
                case "cone", "hcone" -> {
                    if (parts.length >= 4) {
                        double radius = Double.parseDouble(parts[2]);
                        int height = Integer.parseInt(parts[3]);
                        boolean hollow = parts.length >= 5 && isHollow(parts[4]);
                        ConeShape shape = new ConeShape(radius, height, hollow);
                        return (int) shape.generatePositions().count();
                    }
                }
                case "torus" -> {
                    if (parts.length >= 4) {
                        double majorRadius = Double.parseDouble(parts[2]);
                        double minorRadius = Double.parseDouble(parts[3]);
                        boolean hollow = parts.length >= 5 && isHollow(parts[4]);
                        TorusShape shape = new TorusShape(majorRadius, minorRadius, hollow);
                        return (int) shape.generatePositions().count();
                    }
                }
                case "dome" -> {
                    if (parts.length >= 3) {
                        double radius = Double.parseDouble(parts[2]);
                        boolean hollow = parts.length >= 4 && isHollow(parts[3]);
                        DomeShape shape = new DomeShape(radius, hollow);
                        return (int) shape.generatePositions().count();
                    }
                }
                case "ellipsoid" -> {
                    if (parts.length >= 5) {
                        double rx = Double.parseDouble(parts[2]);
                        double ry = Double.parseDouble(parts[3]);
                        double rz = Double.parseDouble(parts[4]);
                        boolean hollow = parts.length >= 6 && isHollow(parts[5]);
                        EllipsoidShape shape = new EllipsoidShape(rx, ry, rz, hollow);
                        return (int) shape.generatePositions().count();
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
                        return (int) shape.generatePositions().count();
                    }
                }
                case "walls" -> {
                    if (sel != null && sel.isComplete()) {
                        BlockPos3i p1 = sel.getPos1();
                        BlockPos3i p2 = sel.getPos2();
                        int sizeX = Math.abs(p2.getX() - p1.getX()) + 1;
                        int sizeY = Math.abs(p2.getY() - p1.getY()) + 1;
                        int sizeZ = Math.abs(p2.getZ() - p1.getZ()) + 1;
                        return 2 * sizeY * sizeX + 2 * sizeY * sizeZ - 4 * sizeY;
                    }
                }
                case "floor", "ceil" -> {
                    if (sel != null && sel.isComplete()) {
                        BlockPos3i p1 = sel.getPos1();
                        BlockPos3i p2 = sel.getPos2();
                        int sizeX = Math.abs(p2.getX() - p1.getX()) + 1;
                        int sizeZ = Math.abs(p2.getZ() - p1.getZ()) + 1;
                        return sizeX * sizeZ;
                    }
                }
                case "outline" -> {
                    if (sel != null && sel.isComplete()) {
                        BlockPos3i p1 = sel.getPos1();
                        BlockPos3i p2 = sel.getPos2();
                        int sizeX = Math.abs(p2.getX() - p1.getX()) + 1;
                        int sizeY = Math.abs(p2.getY() - p1.getY()) + 1;
                        int sizeZ = Math.abs(p2.getZ() - p1.getZ()) + 1;
                        int total = sizeX * sizeY * sizeZ;
                        int inner = (sizeX - 2) * (sizeY - 2) * (sizeZ - 2);
                        return Math.max(0, total - Math.max(0, inner));
                    }
                }
                case "line" -> {
                    if (sel != null && sel.isComplete()) {
                        BlockPos3i p1 = sel.getPos1();
                        BlockPos3i p2 = sel.getPos2();
                        int dx = Math.abs(p2.getX() - p1.getX());
                        int dy = Math.abs(p2.getY() - p1.getY());
                        int dz = Math.abs(p2.getZ() - p1.getZ());
                        return Math.max(dx, Math.max(dy, dz)) + 1;
                    }
                }
                case "set", "fill" -> {
                    if (sel != null && sel.isComplete()) {
                        return getSelectionVolume(sel);
                    }
                }
                case "maze" -> {
                    if (sel != null && sel.isComplete()) {
                        return estimateMazeBlocks(parts, sel);
                    }
                }
            }
        } catch (Exception e) {
            return 0;
        }

        // Default: use selection volume if available
        if (sel != null && sel.isComplete()) {
            return getSelectionVolume(sel);
        }

        return 0;
    }

    private static boolean isHollow(String s) {
        return s.equalsIgnoreCase("h") || s.equalsIgnoreCase("hollow");
    }

    private static int getSelectionVolume(SelectionService sel) {
        BlockPos3i p1 = sel.getPos1();
        BlockPos3i p2 = sel.getPos2();
        int sizeX = Math.abs(p2.getX() - p1.getX()) + 1;
        int sizeY = Math.abs(p2.getY() - p1.getY()) + 1;
        int sizeZ = Math.abs(p2.getZ() - p1.getZ()) + 1;
        return sizeX * sizeY * sizeZ;
    }

    private static boolean containsDigit(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            if (Character.isDigit(s.charAt(i))) return true;
        }
        return false;
    }

    private static int estimateMazeBlocks(String[] parts, SelectionService sel) {
        BlockPos3i p1 = sel.getPos1();
        BlockPos3i p2 = sel.getPos2();
        int sizeX = Math.abs(p2.getX() - p1.getX()) + 1;
        int sizeY = Math.abs(p2.getY() - p1.getY()) + 1;
        int sizeZ = Math.abs(p2.getZ() - p1.getZ()) + 1;

        int wallThickness = 1;
        int roomSize = 5;
        String algorithm = "dfs";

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

        for (int i = 0; i < parts.length - 1; i++) {
            if (parts[i].equalsIgnoreCase("-a")) {
                algorithm = parts[i + 1].toLowerCase(Locale.ROOT);
                break;
            }
        }

        int totalVolume = sizeX * sizeY * sizeZ;
        int cellSize = roomSize + wallThickness;

        return switch (algorithm) {
            case "bsp", "grow" -> (int) (totalVolume * 0.45);
            case "div" -> (int) (totalVolume * 0.65);
            default -> {
                double wallRatio = (double) (wallThickness * 2) / cellSize;
                int wallBlocks = (int) (sizeX * sizeZ * sizeY * wallRatio);
                if (sizeY > 2) {
                    wallBlocks += sizeX * sizeZ * 2;
                }
                yield Math.min(wallBlocks, totalVolume);
            }
        };
    }
}



