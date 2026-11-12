package dev.buildpali.ai.logic.design;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Calculates and carves out stairwell headroom clearance voids (minimum 2.5 ~ 3 blocks)
 * for multi-story buildings, preventing head collisions with upper floor slabs.
 */
public class StairwellClearanceEngine {

    public enum StairDirection {
        NORTH(0, -1, "north"),
        SOUTH(0, 1, "south"),
        EAST(1, 0, "east"),
        WEST(-1, 0, "west");

        public final int dx, dz;
        public final String facing;

        StairDirection(int dx, int dz, String facing) {
            this.dx = dx;
            this.dz = dz;
            this.facing = facing;
        }
    }

    public static class StairwellResult {
        private final List<String> stairCommands;
        private final List<String> voidCarveCommands;
        private final List<String> railingCommands;
        private final int totalSteps;
        private final int carvedAirBlocks;

        public StairwellResult(List<String> stairCommands, List<String> voidCarveCommands,
                               List<String> railingCommands, int totalSteps, int carvedAirBlocks) {
            this.stairCommands = Collections.unmodifiableList(new ArrayList<String>(stairCommands));
            this.voidCarveCommands = Collections.unmodifiableList(new ArrayList<String>(voidCarveCommands));
            this.railingCommands = Collections.unmodifiableList(new ArrayList<String>(railingCommands));
            this.totalSteps = totalSteps;
            this.carvedAirBlocks = carvedAirBlocks;
        }

        public List<String> getStairCommands() { return stairCommands; }
        public List<String> getVoidCarveCommands() { return voidCarveCommands; }
        public List<String> getRailingCommands() { return railingCommands; }
        public int getTotalSteps() { return totalSteps; }
        public int getCarvedAirBlocks() { return carvedAirBlocks; }

        public List<String> getAllCommands() {
            List<String> all = new ArrayList<String>();
            all.addAll(voidCarveCommands);
            all.addAll(stairCommands);
            all.addAll(railingCommands);
            return all;
        }

        public String formatSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("Stairwell Clearance Void Synthesis:\n");
            sb.append("  • Total Steps: ").append(totalSteps).append('\n');
            sb.append("  • Ceiling Void Carved Air Blocks: ").append(carvedAirBlocks).append('\n');
            sb.append("  • Stair Placement Commands: ").append(stairCommands.size()).append('\n');
            sb.append("  • Protective Railing Commands: ").append(railingCommands.size()).append('\n');
            return sb.toString().trim();
        }
    }

    /**
     * Synthesizes a staircase from (startX, startY, startZ) rising upward to targetFloorY.
     * Guarantees at least 3 blocks of vertical air headroom above every step.
     */
    public StairwellResult constructStaircaseWithClearance(int startX, int startY, int startZ,
                                                           int targetFloorY,
                                                           StairDirection dir,
                                                           int width,
                                                           String stairMaterial,
                                                           String fenceMaterial) {
        List<String> stairs = new ArrayList<String>();
        List<String> carves = new ArrayList<String>();
        List<String> railings = new ArrayList<String>();

        if (stairMaterial == null || stairMaterial.trim().isEmpty()) {
            throw new IllegalArgumentException("stairMaterial must be specified (no hardcoded default block).");
        }
        String stairBlock = stairMaterial.trim();
        String fenceBlock = (fenceMaterial != null && !fenceMaterial.trim().isEmpty())
                ? fenceMaterial.trim() : null;

        int heightDiff = targetFloorY - startY;
        if (heightDiff <= 0) {
            return new StairwellResult(stairs, carves, railings, 0, 0);
        }

        int totalCarved = 0;
        int currentX = startX;
        int currentZ = startZ;

        // Direction vector for width (perpendicular to stair ascent)
        int perpX = -dir.dz;
        int perpZ = dir.dx;

        // 1. Build steps and carve headroom void (3 blocks above each step)
        for (int step = 0; step < heightDiff; step++) {
            int stepY = startY + step;

            for (int w = 0; w < width; w++) {
                int px = currentX + (w * perpX);
                int pz = currentZ + (w * perpZ);

                // Place stair step facing forward
                stairs.add(String.format("setblock %d %d %d %s[facing=%s,half=bottom,shape=straight]",
                        px, stepY, pz, stairBlock, dir.facing));

                // Headroom: clear 3 blocks above this step to prevent ceiling collisions
                for (int dy = 1; dy <= 3; dy++) {
                    int clearY = stepY + dy;
                    if (clearY >= targetFloorY) {
                        carves.add(String.format("setblock %d %d %d minecraft:air", px, clearY, pz));
                        totalCarved++;
                    }
                }
            }

            currentX += dir.dx;
            currentZ += dir.dz;
        }

        // 2. Landing clearance at top floor
        for (int w = 0; w < width; w++) {
            int px = currentX + (w * perpX);
            int pz = currentZ + (w * perpZ);
            carves.add(String.format("setblock %d %d %d minecraft:air", px, targetFloorY + 1, pz));
            carves.add(String.format("setblock %d %d %d minecraft:air", px, targetFloorY + 2, pz));
            totalCarved += 2;
        }

        // 3. Protective railing along the sides of the upper floor opening (only when fenceBlock is provided)
        if (fenceBlock != null) {
            int openStartX = startX;

            // Left and right railings along stairwell opening on targetFloorY
            for (int step = 0; step < heightDiff; step++) {
                int sx = openStartX + (step * dir.dx);
                int sz = startZ + (step * dir.dz);

                // Left side railing
                int leftX = sx + (-1 * perpX);
                int leftZ = sz + (-1 * perpZ);
                railings.add(String.format("setblock %d %d %d %s", leftX, targetFloorY + 1, leftZ, fenceBlock));

                // Right side railing
                int rightX = sx + (width * perpX);
                int rightZ = sz + (width * perpZ);
                railings.add(String.format("setblock %d %d %d %s", rightX, targetFloorY + 1, rightZ, fenceBlock));
            }
        }

        return new StairwellResult(stairs, carves, railings, heightDiff, totalCarved);
    }
}
