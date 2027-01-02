package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.core.logic.materials.NumberIds;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.command.argument.BlockArgumentParser;
import net.minecraft.registry.Registries;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The old block numbers against the game's blocks: each one the table names must be a block and a state that exist. */
class NumberIdsInGameTest {

    @BeforeAll
    static void game() {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
    }

    @Test
    void everyNumberNamesABlockTheGameHas() {
        List<String> wrong = new ArrayList<>();
        int known = 0;
        for (int id = 0; id < 256; id++) {
            for (int data = 0; data < 16; data++) {
                String block = NumberIds.block(id + ":" + data);
                if (block == null) continue;
                known++;
                try {
                    BlockArgumentParser.block(Registries.BLOCK.getReadOnlyWrapper(), block, false);
                } catch (Exception e) {
                    wrong.add(id + ":" + data + " " + block + " (" + e.getMessage() + ")");
                }
            }
        }
        assertTrue(known > 250, "only " + known + " numbers");
        assertEquals(List.of(), wrong);
    }
}
