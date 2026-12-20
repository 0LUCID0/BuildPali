package dev.buildpali.core.platform.fabric.v1_21_1.io;

import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.world.chunk.PalettedContainer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;

/** Pins that sections from a partial fast fill each grow their own palette, so later edits store the right blocks. */
class PartialSectionContainerTest {
    @BeforeAll
    static void boot() {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
    }

    @Test
    void aSectionGrowsPastSixteenKindsWithoutTouchingAnother() {
        BlockState stone = Blocks.STONE.getDefaultState(), glass = Blocks.GLASS.getDefaultState();
        PalettedContainer<BlockState> one = FabricBulkPlacementHelper.partialContainer(stone, glass, 0, 0, 0, 15, 7, 15);
        PalettedContainer<BlockState> two = FabricBulkPlacementHelper.partialContainer(stone, glass, 0, 0, 0, 15, 7, 15);
        List<BlockState> kinds = new ArrayList<>();
        for (Block b : Registries.BLOCK) {
            BlockState st = b.getDefaultState();
            if (st.isAir() || st == stone || st == glass) continue;
            kinds.add(st);
            if (kinds.size() == 20) break;   // with stone and glass: 22 kinds, past a 4-bit palette's 16
        }
        // what a later edit in the world does to the section: the 17th kind grows its palette
        for (int i = 0; i < kinds.size(); i++) one.swap(i, 12, 0, kinds.get(i));
        for (int i = 0; i < kinds.size(); i++) assertSame(kinds.get(i), one.get(i, 12, 0), "kind " + i);
        assertSame(glass, one.get(3, 3, 3));
        for (int i = 0; i < kinds.size(); i++) assertSame(stone, two.get(i, 12, 0), "other section, cell " + i);
        assertSame(glass, two.get(3, 3, 3));
    }
}
