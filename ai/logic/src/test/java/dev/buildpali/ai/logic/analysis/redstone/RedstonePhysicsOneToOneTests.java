package dev.buildpali.ai.logic.analysis.redstone;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins vanilla redstone rules in the simulator: quasi-connectivity, weak/strong power, slopes, repeater lock, comparators, torches. */
class RedstonePhysicsOneToOneTests {

    @Test
    @DisplayName("1:1 Physics: Quasi-Connectivity (QC) activates piston from block above (y+1)")
    void testQuasiConnectivity() {
        VirtualRedstoneSimulator sim = new VirtualRedstoneSimulator();

        // Piston at (0, 64, 0). Power placed at (0, 66, 0) powering block at (0, 65, 0)
        // No block or wire touching (0, 64, 0) directly!
        sim.addNode(0, 66, 0, "minecraft:lever", VirtualRedstoneSimulator.ComponentKind.SOURCE, 1);
        sim.addNode(0, 65, 0, "minecraft:stone", VirtualRedstoneSimulator.ComponentKind.SOLID_BLOCK, 1);
        sim.addNode(0, 64, 0, "minecraft:piston", VirtualRedstoneSimulator.ComponentKind.ACTUATOR, 1);

        VirtualRedstoneSimulator.SimulationResult res = sim.simulate(0, 66, 0, 0, 64, 0, 5);
        assertTrue(res.isTargetPowered(), "Piston must activate via Java Edition Quasi-Connectivity");
        assertTrue(res.isQuasiConnectivityTriggered(), "Quasi-Connectivity flag must be set");
    }

    @Test
    @DisplayName("1:1 Physics: Solid block weak vs strong power conduction")
    void testWeakVsStrongPowering() {
        VirtualRedstoneSimulator sim = new VirtualRedstoneSimulator();

        // Source -> Wire -> Solid Block (weakly powered) -> Repeater (should activate)
        // Solid Block does NOT power adjacent Wire directly without strong power!
        sim.addNode(0, 64, 0, "minecraft:lever", VirtualRedstoneSimulator.ComponentKind.SOURCE, 1);
        sim.addNode(1, 64, 0, "minecraft:redstone_wire", VirtualRedstoneSimulator.ComponentKind.WIRE, 1);
        sim.addNode(2, 64, 0, "minecraft:stone", VirtualRedstoneSimulator.ComponentKind.SOLID_BLOCK, 1);
        sim.addNode(3, 64, 0, "minecraft:repeater", VirtualRedstoneSimulator.ComponentKind.REPEATER, 1, VirtualRedstoneSimulator.Direction.EAST);
        sim.addNode(4, 64, 0, "minecraft:redstone_lamp", VirtualRedstoneSimulator.ComponentKind.ACTUATOR, 1);

        VirtualRedstoneSimulator.SimulationResult res = sim.simulate(0, 64, 0, 4, 64, 0, 6);
        assertTrue(res.isTargetPowered(), "Repeater facing away from weakly powered block must pull signal and power lamp");
    }

    @Test
    @DisplayName("1:1 Physics: Slope step transmission and solid block line-cutting")
    void testSlopeTransmissionAndLineCutting() {
        // A. Clear slope transmission down 1 block
        VirtualRedstoneSimulator clearSim = new VirtualRedstoneSimulator();
        clearSim.addNode(0, 65, 0, "minecraft:lever", VirtualRedstoneSimulator.ComponentKind.SOURCE, 1);
        clearSim.addNode(1, 65, 0, "minecraft:redstone_wire", VirtualRedstoneSimulator.ComponentKind.WIRE, 1);
        clearSim.addNode(2, 64, 0, "minecraft:redstone_wire", VirtualRedstoneSimulator.ComponentKind.WIRE, 1); // slope down
        clearSim.addNode(3, 64, 0, "minecraft:redstone_lamp", VirtualRedstoneSimulator.ComponentKind.ACTUATOR, 1);

        VirtualRedstoneSimulator.SimulationResult clearRes = clearSim.simulate(0, 65, 0, 3, 64, 0, 5);
        assertTrue(clearRes.isTargetPowered(), "Unobstructed slope wire must transmit signal down");

        // B. Obstructed slope with solid block cutting the wire path at (2, 65, 0)
        VirtualRedstoneSimulator cutSim = new VirtualRedstoneSimulator();
        cutSim.addNode(0, 65, 0, "minecraft:lever", VirtualRedstoneSimulator.ComponentKind.SOURCE, 1);
        cutSim.addNode(1, 65, 0, "minecraft:redstone_wire", VirtualRedstoneSimulator.ComponentKind.WIRE, 1);
        cutSim.addNode(2, 65, 0, "minecraft:stone", VirtualRedstoneSimulator.ComponentKind.SOLID_BLOCK, 1); // cuts the slope wire!
        cutSim.addNode(2, 64, 0, "minecraft:redstone_wire", VirtualRedstoneSimulator.ComponentKind.WIRE, 1);
        cutSim.addNode(3, 64, 0, "minecraft:redstone_lamp", VirtualRedstoneSimulator.ComponentKind.ACTUATOR, 1);

        VirtualRedstoneSimulator.SimulationResult cutRes = cutSim.simulate(0, 65, 0, 3, 64, 0, 5);
        assertFalse(cutRes.isTargetPowered(), "Solid block directly above slope wire must cut the connection!");
    }

    @Test
    @DisplayName("1:1 Physics: Repeater side locking prevents output state change")
    void testRepeaterLocking() {
        VirtualRedstoneSimulator sim = new VirtualRedstoneSimulator();

        // Main repeater facing EAST at (2, 64, 0)
        sim.addNode(0, 64, 0, "minecraft:lever", VirtualRedstoneSimulator.ComponentKind.SOURCE, 1);
        sim.addNode(1, 64, 0, "minecraft:redstone_wire", VirtualRedstoneSimulator.ComponentKind.WIRE, 1);
        sim.addNode(2, 64, 0, "minecraft:repeater", VirtualRedstoneSimulator.ComponentKind.REPEATER, 1, VirtualRedstoneSimulator.Direction.EAST);
        sim.addNode(3, 64, 0, "minecraft:redstone_lamp", VirtualRedstoneSimulator.ComponentKind.ACTUATOR, 1);

        // Locking repeater pointing into side of main repeater from NORTH (2, 64, -1) facing SOUTH
        sim.addNode(2, 64, -2, "minecraft:redstone_block", VirtualRedstoneSimulator.ComponentKind.SOURCE, 1);
        sim.addNode(2, 64, -1, "minecraft:repeater", VirtualRedstoneSimulator.ComponentKind.REPEATER, 1, VirtualRedstoneSimulator.Direction.SOUTH);

        VirtualRedstoneSimulator.SimulationResult res = sim.simulate(0, 64, 0, 3, 64, 0, 8);
        // Because the locking repeater is powered before/during, it locks the unpowered main repeater
        assertFalse(res.isTargetPowered(), "Locked unpowered repeater must reject main input and keep lamp OFF");
    }

    @Test
    @DisplayName("1:1 Physics: Comparator container fullness reading and subtraction mode")
    void testComparatorContainerAndSubtract() {
        VirtualRedstoneSimulator sim = new VirtualRedstoneSimulator();

        // Container (Chest with full items = 1728 items out of 1728 -> signal 15) at (0, 64, 0)
        sim.addNode(0, 64, 0, "minecraft:chest", VirtualRedstoneSimulator.ComponentKind.SOLID_BLOCK, 1);
        sim.setComparatorConfig(0, 64, 0, VirtualRedstoneSimulator.ComparatorMode.COMPARE, 1728, 1728);

        // Comparator reading container rear at (1, 64, 0) facing EAST in SUBTRACT mode
        sim.addNode(1, 64, 0, "minecraft:comparator", VirtualRedstoneSimulator.ComponentKind.COMPARATOR, 1, VirtualRedstoneSimulator.Direction.EAST);
        sim.setComparatorConfig(1, 64, 0, VirtualRedstoneSimulator.ComparatorMode.SUBTRACT, 1728, 1728);

        // Side subtract input: lever at (1, 64, 3) -> wire at (1, 64, 2) [sig 14] -> wire at (1, 64, 1) [sig 13]
        sim.addNode(1, 64, 3, "minecraft:lever", VirtualRedstoneSimulator.ComponentKind.SOURCE, 1);
        sim.addNode(1, 64, 2, "minecraft:redstone_wire", VirtualRedstoneSimulator.ComponentKind.WIRE, 1);
        sim.addNode(1, 64, 1, "minecraft:redstone_wire", VirtualRedstoneSimulator.ComponentKind.WIRE, 1);

        // Target actuator at (2, 64, 0): 15 (container) - 13 (side wire) = 2 > 0 -> turns ON!
        sim.addNode(2, 64, 0, "minecraft:redstone_lamp", VirtualRedstoneSimulator.ComponentKind.ACTUATOR, 1);

        VirtualRedstoneSimulator.SimulationResult res = sim.simulate(1, 64, 3, 2, 64, 0, 6);
        assertTrue(res.isTargetPowered(), "Container (15) - Side wire (13) = 2; lamp must be powered in subtract mode");
    }

    @Test
    @DisplayName("1:1 Physics: Redstone torch 1-tick delay inverter")
    void testTorchInversion() {
        VirtualRedstoneSimulator sim = new VirtualRedstoneSimulator();

        // Lever -> Solid Block -> Torch attached to side -> Lamp
        sim.addNode(0, 64, 0, "minecraft:lever", VirtualRedstoneSimulator.ComponentKind.SOURCE, 1);
        sim.addNode(1, 64, 0, "minecraft:stone", VirtualRedstoneSimulator.ComponentKind.SOLID_BLOCK, 1);
        sim.addNode(2, 64, 0, "minecraft:redstone_torch", VirtualRedstoneSimulator.ComponentKind.TORCH, 1);
        sim.setTorchAttachment(2, 64, 0, VirtualRedstoneSimulator.Direction.WEST); // attached to stone at (1, 64, 0)
        sim.addNode(2, 65, 0, "minecraft:stone", VirtualRedstoneSimulator.ComponentKind.SOLID_BLOCK, 1); // block directly above torch
        sim.addNode(3, 65, 0, "minecraft:redstone_lamp", VirtualRedstoneSimulator.ComponentKind.ACTUATOR, 1);

        // When stone is powered, torch turns OFF
        VirtualRedstoneSimulator.SimulationResult res = sim.simulate(0, 64, 0, 3, 65, 0, 6);
        assertFalse(res.isTargetPowered(), "Torch attached to powered block must turn OFF and keep lamp dark");
    }

    @Test
    @DisplayName("1:1 Physics: Observer state change detection emits 1-tick pulse")
    void testObserverPulse() {
        VirtualRedstoneSimulator sim = new VirtualRedstoneSimulator();

        // Note block or wire in front of observer at (0, 64, 0)
        sim.addNode(0, 64, 0, "minecraft:lever", VirtualRedstoneSimulator.ComponentKind.SOURCE, 1);
        // Observer at (1, 64, 0) facing WEST (observing (0, 64, 0))
        sim.addNode(1, 64, 0, "minecraft:observer", VirtualRedstoneSimulator.ComponentKind.OBSERVER, 1, VirtualRedstoneSimulator.Direction.WEST);
        // Actuator at rear (2, 64, 0)
        sim.addNode(2, 64, 0, "minecraft:sticky_piston", VirtualRedstoneSimulator.ComponentKind.ACTUATOR, 1);

        VirtualRedstoneSimulator.SimulationResult res = sim.simulate(0, 64, 0, 2, 64, 0, 6);
        assertTrue(res.isTargetPowered(), "Observer must pulse and trigger sticky piston upon detecting front state change");
    }
}
