package dev.buildpali.ai.logic.interaction;

import dev.buildpali.ai.logic.analysis.redstone.VirtualRedstoneSimulator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Procedural synthesizer for interactive Minecraft mechanisms (Redstone Survival, Adventure Command Blocks, Hybrid).
 * Automatically conforms to the target game version's capabilities (1.13 through 1.21.4+ and 1.22+).
 */
public class InteractiveContraptionSynthesizer {

    public enum ContraptionType {
        SECRET_DOOR,
        CALIBRATED_SCULK_SECURITY,
        AUTOMATED_CRAFTER_STATION,
        ADVENTURE_INTERACTIVE_NPC
    }

    public static class BlockPlacement {
        public final int x, y, z;
        public final String blockId;
        public final String blockState;

        public BlockPlacement(int x, int y, int z, String blockId, String blockState) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.blockId = blockId != null ? blockId : "minecraft:stone";
            this.blockState = blockState != null ? blockState : "";
        }

        public String toFullBlockSpec() {
            if (blockState.isEmpty()) return blockId;
            return blockId + "[" + blockState + "]";
        }
    }

    public static class SynthesisResult {
        private final boolean success;
        private final String message;
        private final List<BlockPlacement> blocks;
        private final List<String> commands;
        private final VirtualRedstoneSimulator.SimulationResult simulationResult;

        public SynthesisResult(boolean success, String message, List<BlockPlacement> blocks,
                               List<String> commands, VirtualRedstoneSimulator.SimulationResult simResult) {
            this.success = success;
            this.message = message;
            this.blocks = blocks != null ? Collections.unmodifiableList(new ArrayList<BlockPlacement>(blocks)) : Collections.<BlockPlacement>emptyList();
            this.commands = commands != null ? Collections.unmodifiableList(new ArrayList<String>(commands)) : Collections.<String>emptyList();
            this.simulationResult = simResult;
        }

        public boolean isSuccess() { return success; }
        public String getMessage() { return message; }
        public List<BlockPlacement> getBlocks() { return blocks; }
        public List<String> getCommands() { return commands; }
        public VirtualRedstoneSimulator.SimulationResult getSimulationResult() { return simulationResult; }

        public String formatSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("Interactive Contraption Synthesis: ").append(success ? "SUCCESS" : "FAILED").append('\n');
            sb.append("  • Info: ").append(message).append('\n');
            sb.append("  • Total Blocks to Place: ").append(blocks.size()).append('\n');
            if (!commands.isEmpty()) {
                sb.append("  • Commands Generated: ").append(commands.size()).append('\n');
            }
            if (simulationResult != null) {
                sb.append("  • Simulation Status: ").append(simulationResult.isTargetPowered() ? "VERIFIED (Signal Reached Actuator)" : "UNVERIFIED").append('\n');
            }
            return sb.toString().trim();
        }
    }

    /**
     * Synthesizes a requested contraption at the given coordinates with version-aware mechanics.
     */
    public SynthesisResult synthesize(ContraptionType type, int originX, int originY, int originZ,
                                      String facing, String gameVersion, String wallBlock) {
        if (type == null) {
            return new SynthesisResult(false, "Contraption type is required.", null, null, null);
        }
        String ver = gameVersion != null && !gameVersion.trim().isEmpty() ? gameVersion : "1.21.1";
        String wall = (wallBlock != null && !wallBlock.trim().isEmpty()) ? wallBlock.trim() : null;
        String dir = facing != null ? facing.toLowerCase(Locale.ROOT) : "north";

        switch (type) {
            case SECRET_DOOR:
                if (wall == null) {
                    return new SynthesisResult(false, "wallBlock is required for SECRET_DOOR contraptions.", null, null, null);
                }
                return synthesizeSecretDoor(originX, originY, originZ, dir, ver, wall);
            case CALIBRATED_SCULK_SECURITY:
                return synthesizeSculkSecurity(originX, originY, originZ, dir, ver, wall);
            case AUTOMATED_CRAFTER_STATION:
                return synthesizeCrafterStation(originX, originY, originZ, dir, ver);
            case ADVENTURE_INTERACTIVE_NPC:
                if (wall == null) {
                    return new SynthesisResult(false, "wallBlock is required for ADVENTURE_INTERACTIVE_NPC pedestal.", null, null, null);
                }
                return synthesizeInteractiveNpc(originX, originY, originZ, dir, ver, wall);
            default:
                return new SynthesisResult(false, "Unknown contraption type: " + type, null, null, null);
        }
    }

    private SynthesisResult synthesizeSecretDoor(int x, int y, int z, String facing, String version, String wall) {
        List<BlockPlacement> blocks = new ArrayList<BlockPlacement>();
        boolean hasCopperBulb = VersionLogicMatrix.isAtLeast(version, "1.21");
        boolean hasChiseledBookshelf = VersionLogicMatrix.isAtLeast(version, "1.20");

        // 1. Secret Trigger block (Chiseled Bookshelf if 1.20+, otherwise Stone Button / Lever hidden behind wall)
        String triggerBlock = hasChiseledBookshelf ? "minecraft:chiseled_bookshelf" : "minecraft:stone_button";
        String triggerState = hasChiseledBookshelf ? "facing=" + facing : "facing=" + facing + ",face=wall";
        blocks.add(new BlockPlacement(x, y + 1, z, triggerBlock, triggerState));

        // 2. Comparator reading the trigger block behind it
        int backX = x;
        int backZ = "north".equals(facing) ? z + 1 : ("south".equals(facing) ? z - 1 : z);
        blocks.add(new BlockPlacement(backX, y, backZ, "minecraft:smooth_stone", ""));
        blocks.add(new BlockPlacement(backX, y + 1, backZ, "minecraft:comparator", "facing=" + facing));

        // 3. Toggle mechanism / T-Flip-Flop: Copper bulb in 1.21+; Redstone repeater in pre-1.21
        int wireZ = "north".equals(facing) ? backZ + 1 : ("south".equals(facing) ? backZ - 1 : backZ);
        blocks.add(new BlockPlacement(backX, y, wireZ, "minecraft:smooth_stone", ""));

        if (hasCopperBulb) {
            blocks.add(new BlockPlacement(backX, y + 1, wireZ, "minecraft:copper_bulb", "lit=false"));
            // Comparator reading copper bulb state
            blocks.add(new BlockPlacement(backX + 1, y, wireZ, "minecraft:smooth_stone", ""));
            blocks.add(new BlockPlacement(backX + 1, y + 1, wireZ, "minecraft:comparator", "facing=west"));
        } else {
            blocks.add(new BlockPlacement(backX, y + 1, wireZ, "minecraft:redstone_wire", "power=0"));
            blocks.add(new BlockPlacement(backX + 1, y, wireZ, "minecraft:smooth_stone", ""));
            blocks.add(new BlockPlacement(backX + 1, y + 1, wireZ, "minecraft:repeater", "facing=west"));
        }

        // Connecting wire routing to piston
        blocks.add(new BlockPlacement(backX + 2, y, wireZ, "minecraft:smooth_stone", ""));
        blocks.add(new BlockPlacement(backX + 2, y + 1, wireZ, "minecraft:redstone_wire", "power=0"));
        blocks.add(new BlockPlacement(backX + 2, y, wireZ - 1, "minecraft:smooth_stone", ""));
        blocks.add(new BlockPlacement(backX + 2, y + 1, wireZ - 1, "minecraft:redstone_wire", "power=0"));

        // 4. Sticky pistons and flush doorway blocks
        int doorX = x + 1;
        blocks.add(new BlockPlacement(doorX, y + 1, z, wall, ""));
        blocks.add(new BlockPlacement(doorX, y + 2, z, wall, ""));
        blocks.add(new BlockPlacement(doorX + 1, y + 1, z, "minecraft:sticky_piston", "facing=west"));
        blocks.add(new BlockPlacement(doorX + 1, y + 2, z, "minecraft:sticky_piston", "facing=west"));

        // Simulate circuit timing
        VirtualRedstoneSimulator sim = new VirtualRedstoneSimulator();
        sim.addNode(x, y + 1, z, triggerBlock, VirtualRedstoneSimulator.ComponentKind.SOURCE, 1);
        sim.addNode(backX, y + 1, backZ, "minecraft:comparator", VirtualRedstoneSimulator.ComponentKind.COMPARATOR, 1);
        if (hasCopperBulb) {
            sim.addNode(backX, y + 1, wireZ, "minecraft:copper_bulb", VirtualRedstoneSimulator.ComponentKind.COPPER_BULB, 1);
            sim.addNode(backX + 1, y + 1, wireZ, "minecraft:comparator", VirtualRedstoneSimulator.ComponentKind.COMPARATOR, 1);
        } else {
            sim.addNode(backX, y + 1, wireZ, "minecraft:redstone_wire", VirtualRedstoneSimulator.ComponentKind.WIRE, 1);
            sim.addNode(backX + 1, y + 1, wireZ, "minecraft:repeater", VirtualRedstoneSimulator.ComponentKind.REPEATER, 1);
        }
        sim.addNode(backX + 2, y + 1, wireZ, "minecraft:redstone_wire", VirtualRedstoneSimulator.ComponentKind.WIRE, 1);
        sim.addNode(backX + 2, y + 1, wireZ - 1, "minecraft:redstone_wire", VirtualRedstoneSimulator.ComponentKind.WIRE, 1);
        sim.addNode(doorX + 1, y + 1, z, "minecraft:sticky_piston", VirtualRedstoneSimulator.ComponentKind.ACTUATOR, 1);

        VirtualRedstoneSimulator.SimulationResult simResult = sim.simulate(x, y + 1, z, doorX + 1, y + 1, z, 10);

        String desc = String.format(Locale.ROOT,
            "Synthesized %s Secret Door at (%d, %d, %d) using %s trigger and %s.",
            hasCopperBulb ? "1.21+ Copper Bulb" : (hasChiseledBookshelf ? "1.20+ Bookshelf" : "Classic"),
            x, y, z, triggerBlock, hasCopperBulb ? "Copper Bulb T-Flip-Flop" : "Redstone Torch Inverter");

        return new SynthesisResult(true, desc, blocks, Collections.<String>emptyList(), simResult);
    }

    private SynthesisResult synthesizeSculkSecurity(int x, int y, int z, String facing, String version, String wall) {
        if (!VersionLogicMatrix.isAtLeast(version, "1.20")) {
            return new SynthesisResult(false, "Calibrated sculk sensors require Minecraft 1.20+ (current target: " + version + ").", null, null, null);
        }

        List<BlockPlacement> blocks = new ArrayList<BlockPlacement>();

        // 1. Amethyst resonance block below
        blocks.add(new BlockPlacement(x, y, z, "minecraft:amethyst_block", ""));

        // 2. Calibrated Sculk Sensor
        blocks.add(new BlockPlacement(x, y + 1, z, "minecraft:calibrated_sculk_sensor", "facing=" + facing));

        // 3. Frequency calibration input (Chiseled bookshelf + comparator setting frequency 12 = player vibrations)
        int inX = "east".equals(facing) ? x - 1 : ("west".equals(facing) ? x + 1 : x);
        int inZ = "south".equals(facing) ? z - 1 : ("north".equals(facing) ? z + 1 : z);
        blocks.add(new BlockPlacement(inX, y, inZ, "minecraft:smooth_stone", ""));
        blocks.add(new BlockPlacement(inX, y + 1, inZ, "minecraft:comparator", "facing=" + facing));

        // 4. Actuator: Redstone Lamp Alarm & Bell
        int outX = "east".equals(facing) ? x + 1 : ("west".equals(facing) ? x - 1 : x);
        int outZ = "south".equals(facing) ? z + 1 : ("north".equals(facing) ? z - 1 : z);
        blocks.add(new BlockPlacement(outX, y + 1, outZ, "minecraft:redstone_lamp", ""));
        blocks.add(new BlockPlacement(outX, y + 2, outZ, "minecraft:bell", "attachment=floor"));

        VirtualRedstoneSimulator sim = new VirtualRedstoneSimulator();
        sim.addNode(x, y + 1, z, "minecraft:calibrated_sculk_sensor", VirtualRedstoneSimulator.ComponentKind.SOURCE, 1);
        sim.addNode(outX, y + 1, outZ, "minecraft:redstone_lamp", VirtualRedstoneSimulator.ComponentKind.ACTUATOR, 1);
        VirtualRedstoneSimulator.SimulationResult simResult = sim.simulate(x, y + 1, z, outX, y + 1, outZ, 6);

        String desc = String.format(Locale.ROOT,
            "Synthesized 1.20+ Calibrated Sculk Vibration Alarm at (%d, %d, %d) targeting player detection (Freq 12).",
            x, y, z);

        return new SynthesisResult(true, desc, blocks, Collections.<String>emptyList(), simResult);
    }

    private SynthesisResult synthesizeCrafterStation(int x, int y, int z, String facing, String version) {
        if (!VersionLogicMatrix.isAtLeast(version, "1.21")) {
            return new SynthesisResult(false, "Automated Crafter stations require Minecraft 1.21+ (current target: " + version + ").", null, null, null);
        }

        List<BlockPlacement> blocks = new ArrayList<BlockPlacement>();

        // 1. Output chest & hopper underneath
        blocks.add(new BlockPlacement(x, y, z, "minecraft:chest", "facing=" + facing));
        blocks.add(new BlockPlacement(x, y + 1, z, "minecraft:hopper", "facing=down"));

        // 2. 1.21+ Crafter
        blocks.add(new BlockPlacement(x, y + 2, z, "minecraft:crafter", "facing=" + facing + ",crafting=false"));

        // 3. Input hopper on top
        blocks.add(new BlockPlacement(x, y + 3, z, "minecraft:hopper", "facing=down"));
        blocks.add(new BlockPlacement(x, y + 4, z, "minecraft:chest", "facing=" + facing));

        // 4. Comparator fullness feedback & pulse clock
        blocks.add(new BlockPlacement(x + 1, y + 1, z, "minecraft:smooth_stone", ""));
        blocks.add(new BlockPlacement(x + 1, y + 2, z, "minecraft:comparator", "facing=west"));
        blocks.add(new BlockPlacement(x + 2, y + 2, z, "minecraft:redstone_wire", "power=0"));
        blocks.add(new BlockPlacement(x + 2, y + 3, z, "minecraft:observer", "facing=down"));

        VirtualRedstoneSimulator sim = new VirtualRedstoneSimulator();
        sim.addNode(x + 1, y + 2, z, "minecraft:comparator", VirtualRedstoneSimulator.ComponentKind.COMPARATOR, 1);
        sim.addNode(x + 2, y + 2, z, "minecraft:redstone_wire", VirtualRedstoneSimulator.ComponentKind.WIRE, 1);
        sim.addNode(x, y + 2, z, "minecraft:crafter", VirtualRedstoneSimulator.ComponentKind.ACTUATOR, 1);
        VirtualRedstoneSimulator.SimulationResult simResult = sim.simulate(x + 1, y + 2, z, x, y + 2, z, 6);

        String desc = String.format(Locale.ROOT,
            "Synthesized 1.21+ Automated Crafter Factory Station at (%d, %d, %d).", x, y, z);

        return new SynthesisResult(true, desc, blocks, Collections.<String>emptyList(), simResult);
    }

    private SynthesisResult synthesizeInteractiveNpc(int x, int y, int z, String facing, String version, String pedestalBlock) {
        if (!VersionLogicMatrix.isAtLeast(version, "1.19.4")) {
            return new SynthesisResult(false, "Adventure interaction entities require Minecraft 1.19.4+ (current target: " + version + ").", null, null, null);
        }

        List<BlockPlacement> blocks = new ArrayList<BlockPlacement>();
        List<String> commands = new ArrayList<String>();

        // Pedestal / decorative stand
        blocks.add(new BlockPlacement(x, y, z, pedestalBlock, ""));

        // 1.19.4+ minecraft:interaction entity
        String summonInteraction = String.format(Locale.ROOT,
            "summon minecraft:interaction %d.5 %d %d.5 {width:1.0,height:2.0,response:true,Tags:[\"buildpali_npc\"]}",
            x, y + 1, z);
        commands.add(summonInteraction);

        // Holographic text display dialogue above
        String summonTextDisplay = String.format(Locale.ROOT,
            "summon minecraft:text_display %d.5 %d.3 %d.5 {billboard:\"center\",text:'{\"text\":\"[NPC] Click to Interact\",\"color\":\"gold\",\"bold\":true}',Tags:[\"buildpali_dialogue\"]}",
            x, y + 2, z);
        commands.add(summonTextDisplay);

        String desc = String.format(Locale.ROOT,
            "Synthesized 1.19.4+ Adventure Interaction Entity Station at (%d, %d, %d) with 3D text display billboard.",
            x, y, z);

        return new SynthesisResult(true, desc, blocks, commands, null);
    }
}
