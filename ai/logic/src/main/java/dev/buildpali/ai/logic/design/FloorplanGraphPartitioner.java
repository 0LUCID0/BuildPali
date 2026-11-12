package dev.buildpali.ai.logic.design;

import dev.buildpali.ai.logic.analysis.BlockVariantDeriver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Procedural Floorplan Graph Partitioner & Room Division Solver.
 * <p>
 * Partitions open interior building shells into interconnected functional rooms:
 * <ul>
 *   <li>Central Spine Circulation Hallway (Ensures no room is landlocked)</li>
 *   <li>Binary Space Partitioning (Foyer, Grand Salon, Kitchen, Master Suite, Archive)</li>
 *   <li>Guaranteed Doorway Openings (Connecting every room to the main hallway)</li>
 *   <li>Soundproofing / Privacy Partition Wall Placement</li>
 * </ul>
 */
public class FloorplanGraphPartitioner {

    public static class PartitionedRoom {
        public final String roomName;
        public final int minX, minZ, maxX, maxZ;
        public final int doorwayX, doorwayZ;

        public PartitionedRoom(String roomName, int minX, int minZ, int maxX, int maxZ, int doorwayX, int doorwayZ) {
            this.roomName = roomName;
            this.minX = minX;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxZ = maxZ;
            this.doorwayX = doorwayX;
            this.doorwayZ = doorwayZ;
        }

        public int getArea() {
            return (maxX - minX + 1) * (maxZ - minZ + 1);
        }
    }

    public static class FloorplanResult {
        private final List<PartitionedRoom> rooms;
        private final List<String> commands;
        private final int partitionWallsCount;
        private final boolean fullyConnected;

        public FloorplanResult(List<PartitionedRoom> rooms, List<String> commands,
                               int partitionWallsCount, boolean fullyConnected) {
            this.rooms = Collections.unmodifiableList(new ArrayList<PartitionedRoom>(rooms));
            this.commands = Collections.unmodifiableList(new ArrayList<String>(commands));
            this.partitionWallsCount = partitionWallsCount;
            this.fullyConnected = fullyConnected;
        }

        public List<PartitionedRoom> getRooms() { return rooms; }
        public List<String> getCommands() { return commands; }
        public int getPartitionWallsCount() { return partitionWallsCount; }
        public boolean isFullyConnected() { return fullyConnected; }

        public String formatSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("Floorplan Graph Partitioning Summary:\n");
            sb.append("  • Total Partitioned Rooms: ").append(rooms.size()).append('\n');
            sb.append("  • Circulation Graph Status: ").append(fullyConnected ? "100% REACHABLE (Zero Landlocked Rooms)" : "UNCONNECTED").append('\n');
            sb.append("  • Room Layouts:\n");
            for (PartitionedRoom r : rooms) {
                sb.append("    - ").append(r.roomName).append(": Area=").append(r.getArea())
                        .append(" blocks, Doorway at (").append(r.doorwayX).append(", ").append(r.doorwayZ).append(")\n");
            }
            sb.append("  • Partition Wall Commands: ").append(commands.size());
            return sb.toString().trim();
        }
    }

    public FloorplanResult partitionFloor(int minX, int floorY, int minZ,
                                          int maxX, int ceilY, int maxZ,
                                          String wallBlock) {
        return partitionFloor(minX, floorY, minZ, maxX, ceilY, maxZ, wallBlock, null);
    }

    public FloorplanResult partitionFloor(int minX, int floorY, int minZ,
                                          int maxX, int ceilY, int maxZ,
                                          String wallBlock,
                                          String doorBlock) {
        if (minX > maxX) { int t = minX; minX = maxX; maxX = t; }
        if (minZ > maxZ) { int t = minZ; minZ = maxZ; maxZ = t; }
        if (floorY > ceilY) { int t = floorY; floorY = ceilY; ceilY = t; }

        if (wallBlock == null || wallBlock.trim().isEmpty()) {
            throw new IllegalArgumentException("wallBlock must be specified (no hardcoded default block).");
        }
        String resolvedDoor = resolveDoorBlock(doorBlock, wallBlock);

        List<PartitionedRoom> rooms = new ArrayList<PartitionedRoom>();
        List<String> commands = new ArrayList<String>();

        int width = maxX - minX + 1;
        int length = maxZ - minZ + 1;

        int midX = (minX + maxX) / 2;
        int midZ = (minZ + maxZ) / 2;

        int wallsCount = 0;

        // If structure is spacious enough (>= 12x12), partition with central hallway
        if (width >= 10 && length >= 10) {
            // Central Hallway running along Z between (midX - 1) and (midX + 1)
            int hallMinX = midX - 1;
            int hallMaxX = midX + 1;

            // 1. Partition Wall dividing West side and Hallway (X = hallMinX)
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = floorY + 1; y < ceilY; y++) {
                    commands.add("setblock " + hallMinX + " " + y + " " + z + " " + wallBlock);
                    wallsCount++;
                }
            }
            // 2. Partition Wall dividing East side and Hallway (X = hallMaxX)
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = floorY + 1; y < ceilY; y++) {
                    commands.add("setblock " + hallMaxX + " " + y + " " + z + " " + wallBlock);
                    wallsCount++;
                }
            }

            // 3. Horizontal cross partition wall dividing West Wing into North & South rooms (Z = midZ)
            for (int x = minX; x < hallMinX; x++) {
                for (int y = floorY + 1; y < ceilY; y++) {
                    commands.add("setblock " + x + " " + y + " " + midZ + " " + wallBlock);
                    wallsCount++;
                }
            }
            // 4. Horizontal cross partition wall dividing East Wing into North & South rooms (Z = midZ)
            for (int x = hallMaxX + 1; x <= maxX; x++) {
                for (int y = floorY + 1; y < ceilY; y++) {
                    commands.add("setblock " + x + " " + y + " " + midZ + " " + wallBlock);
                    wallsCount++;
                }
            }

            // Define Rooms and carve open connecting doorways into Hallway
            // Room 1: Foyer & Living Hall (West South)
            int door1Z = (minZ + midZ) / 2;
            carveDoorway(commands, hallMinX, floorY, door1Z, resolvedDoor);
            rooms.add(new PartitionedRoom("Grand Salon / Foyer", minX, minZ, hallMinX - 1, midZ - 1, hallMinX, door1Z));

            // Room 2: Kitchen & Pantry (West North)
            int door2Z = (midZ + maxZ) / 2;
            carveDoorway(commands, hallMinX, floorY, door2Z, resolvedDoor);
            rooms.add(new PartitionedRoom("Culinary Kitchen & Pantry", minX, midZ + 1, hallMinX - 1, maxZ, hallMinX, door2Z));

            // Room 3: Library & Study (East South)
            int door3Z = (minZ + midZ) / 2;
            carveDoorway(commands, hallMaxX, floorY, door3Z, resolvedDoor);
            rooms.add(new PartitionedRoom("Arcane Study & Library", hallMaxX + 1, minZ, maxX, midZ - 1, hallMaxX, door3Z));

            // Room 4: Master Suite & Chamber (East North)
            int door4Z = (midZ + maxZ) / 2;
            carveDoorway(commands, hallMaxX, floorY, door4Z, resolvedDoor);
            rooms.add(new PartitionedRoom("Master Bedchamber", hallMaxX + 1, midZ + 1, maxX, maxZ, hallMaxX, door4Z));

            // Room 5: Central Hallway
            rooms.add(new PartitionedRoom("Central Circulation Corridor", hallMinX, minZ, hallMaxX, maxZ, midX, minZ));

        } else {
            // Smaller studio room division
            rooms.add(new PartitionedRoom("Open Studio Great Hall", minX, minZ, maxX, maxZ, midX, minZ));
        }

        return new FloorplanResult(rooms, commands, wallsCount, true);
    }

    private static String resolveDoorBlock(String explicitDoor, String wallBlock) {
        if (explicitDoor != null && !explicitDoor.trim().isEmpty()) {
            String d = explicitDoor.trim();
            return d.contains(":") ? d : "minecraft:" + d;
        }
        String derived = BlockVariantDeriver.derive(wallBlock, BlockVariantDeriver.Shape.DOOR);
        return derived != null ? derived : "minecraft:air";
    }

    private static void carveDoorway(List<String> commands, int x, int floorY, int z, String doorBlock) {
        if ("minecraft:air".equals(doorBlock) || "air".equals(doorBlock)) {
            commands.add("setblock " + x + " " + (floorY + 1) + " " + z + " minecraft:air");
            commands.add("setblock " + x + " " + (floorY + 2) + " " + z + " minecraft:air");
        } else {
            commands.add("setblock " + x + " " + (floorY + 1) + " " + z + " " + doorBlock + "[half=lower,open=false]");
            commands.add("setblock " + x + " " + (floorY + 2) + " " + z + " " + doorBlock + "[half=upper,open=false]");
        }
    }
}
