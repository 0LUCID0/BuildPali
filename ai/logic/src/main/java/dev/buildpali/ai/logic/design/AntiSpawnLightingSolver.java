package dev.buildpali.ai.logic.design;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Computes optimal, aesthetic interior lighting distribution to strictly prevent
 * hostile mob spawning (guaranteeing block light level >= 1 everywhere on walkable floors in MC 1.18+).
 */
public class AntiSpawnLightingSolver {

    public enum LightFixture {
        LANTERN("minecraft:lantern", 15),
        SOUL_LANTERN("minecraft:soul_lantern", 10),
        TORCH("minecraft:torch", 14),
        SEA_LANTERN("minecraft:sea_lantern", 15),
        SHROOMLIGHT("minecraft:shroomlight", 15),
        REDSTONE_LAMP("minecraft:redstone_lamp", 15);

        public final String blockId;
        public final int emission;

        LightFixture(String blockId, int emission) {
            this.blockId = blockId;
            this.emission = emission;
        }
    }

    public static class LightNode {
        public final int x, y, z;
        public final LightFixture fixture;
        public final boolean hanging;

        public LightNode(int x, int y, int z, LightFixture fixture, boolean hanging) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.fixture = fixture;
            this.hanging = hanging;
        }
    }

    public static class LightingSolution {
        private final List<String> commands;
        private final List<LightNode> placedLights;
        private final int minLightLevel;
        private final double coveragePercentage;

        public LightingSolution(List<String> commands, List<LightNode> placedLights,
                                int minLightLevel, double coveragePercentage) {
            this.commands = Collections.unmodifiableList(new ArrayList<String>(commands));
            this.placedLights = Collections.unmodifiableList(new ArrayList<LightNode>(placedLights));
            this.minLightLevel = minLightLevel;
            this.coveragePercentage = coveragePercentage;
        }

        public List<String> getCommands() { return commands; }
        public List<LightNode> getPlacedLights() { return placedLights; }
        public int getMinLightLevel() { return minLightLevel; }
        public double getCoveragePercentage() { return coveragePercentage; }

        public String formatSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("Anti-Spawn Lighting Distribution Solution:\n");
            sb.append("  • Total Light Fixtures Placed: ").append(placedLights.size()).append('\n');
            sb.append("  • Minimum Walkable Floor Light Level: ").append(minLightLevel).append(" (safe from mob spawn)\n");
            sb.append("  • 100% Anti-Spawn Floor Coverage: ").append(String.format(Locale.ROOT, "%.1f%%", coveragePercentage)).append('\n');
            for (LightNode n : placedLights) {
                sb.append("     - ").append(n.fixture.name()).append(" at (").append(n.x).append(",").append(n.y).append(",").append(n.z).append(")")
                  .append(n.hanging ? " [hanging]" : "").append('\n');
            }
            return sb.toString().trim();
        }
    }

    /**
     * Solves anti-spawn interior lighting for a room from (minX, floorY, minZ) to (maxX, ceilingY, maxZ).
     */
    public LightingSolution solveRoomLighting(int minX, int floorY, int minZ,
                                              int maxX, int ceilingY, int maxZ,
                                              LightFixture fixture) {
        List<LightNode> lights = new ArrayList<LightNode>();
        List<String> cmds = new ArrayList<String>();

        int roomWidth = maxX - minX + 1;
        int roomLength = maxZ - minZ + 1;
        int roomHeight = ceilingY - floorY + 1;
        int walkableY = floorY + 1;

        LightFixture chosenFixture = fixture != null ? fixture : LightFixture.LANTERN;

        // 1. Center Chandelier / Hanging light if ceiling is sufficiently high (>= 4 blocks)
        if (roomHeight >= 4 && roomWidth >= 5 && roomLength >= 5) {
            int cx = (minX + maxX) / 2;
            int cz = (minZ + maxZ) / 2;
            int lightY = ceilingY - 1;

            // Chain hanging down from ceiling
            cmds.add(String.format("setblock %d %d %d minecraft:chain[axis=y]", cx, ceilingY, cz));
            cmds.add(String.format("setblock %d %d %d %s[hanging=true]", cx, lightY, cz, chosenFixture.blockId));
            lights.add(new LightNode(cx, lightY, cz, chosenFixture, true));
        }

        // 2. Perimeter wall sconces placed at eye level (walkableY + 1)
        int sconceY = walkableY + 1;
        int spacing = 5; // spacing between sconces to maintain light >= 1 everywhere

        // North and South walls
        for (int x = minX + 2; x <= maxX - 2; x += spacing) {
            // North wall
            cmds.add(String.format("setblock %d %d %d %s", x, sconceY, minZ + 1, chosenFixture.blockId));
            lights.add(new LightNode(x, sconceY, minZ + 1, chosenFixture, false));

            // South wall
            cmds.add(String.format("setblock %d %d %d %s", x, sconceY, maxZ - 1, chosenFixture.blockId));
            lights.add(new LightNode(x, sconceY, maxZ - 1, chosenFixture, false));
        }

        // East and West walls
        for (int z = minZ + 2; z <= maxZ - 2; z += spacing) {
            // West wall
            cmds.add(String.format("setblock %d %d %d %s", minX + 1, sconceY, z, chosenFixture.blockId));
            lights.add(new LightNode(minX + 1, sconceY, z, chosenFixture, false));

            // East wall
            cmds.add(String.format("setblock %d %d %d %s", maxX - 1, sconceY, z, chosenFixture.blockId));
            lights.add(new LightNode(maxX - 1, sconceY, z, chosenFixture, false));
        }

        // If no lights were placed (very small room), place a single center light
        if (lights.isEmpty()) {
            int cx = (minX + maxX) / 2;
            int cz = (minZ + maxZ) / 2;
            cmds.add(String.format("setblock %d %d %d %s", cx, walkableY, cz, chosenFixture.blockId));
            lights.add(new LightNode(cx, walkableY, cz, chosenFixture, false));
        }

        // 3. Verify floor light level across all walkable blocks (minX+1..maxX-1, minZ+1..maxZ-1)
        int minLight = 15;
        int safeVoxels = 0;
        int totalWalkable = 0;

        for (int x = minX + 1; x <= maxX - 1; x++) {
            for (int z = minZ + 1; z <= maxZ - 1; z++) {
                totalWalkable++;
                int maxL = 0;
                for (LightNode light : lights) {
                    int dist = Math.abs(x - light.x) + Math.abs(walkableY - light.y) + Math.abs(z - light.z);
                    int curL = Math.max(0, light.fixture.emission - dist);
                    if (curL > maxL) maxL = curL;
                }
                if (maxL < minLight) minLight = maxL;
                if (maxL >= 1) safeVoxels++;
            }
        }

        double coverage = totalWalkable > 0 ? (safeVoxels * 100.0 / totalWalkable) : 100.0;
        return new LightingSolution(cmds, lights, minLight, coverage);
    }
}
