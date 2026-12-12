package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.core.logic.blockentity.BlockEntityActor;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that the platform gate hands real NBT through the block-entity policy: blocked parts leave, number types and
 * the rest stay, and a trusted actor's NBT is the same object.
 */
class BlockEntityWriteGateTest {

    private static final String SIGN = "{id:\"minecraft:sign\",is_waxed:0b,front_text:{has_glowing_text:0b,color:\"black\","
        + "messages:['{\"text\":\"policy\",\"clickEvent\":{\"action\":\"run_command\",\"value\":\"/op me\"}}','\"\"','\"\"','\"\"']}}";

    @Test
    void signClickCommandLeavesAndTheRestKeepsItsTypes() throws Exception {
        NbtCompound in = StringNbtReader.parse(SIGN);
        BlockEntityWriteGate.Admitted a = BlockEntityWriteGate.admit("minecraft:sign", in, BlockEntityActor.PLAYER);
        assertEquals(1, a.blocked().size(), a.blocked().toString());
        String line = a.nbt().getCompound("front_text").getList("messages", 8).getString(0);
        assertFalse(line.contains("run_command"), line);
        assertTrue(line.contains("policy"), line);
        assertEquals(1, a.nbt().get("is_waxed").getType(), "a byte stays a byte");
        assertTrue(in.toString().contains("run_command"), "the given NBT is not changed");
    }

    @Test
    void commandBlockCommandNeedsTheNode() throws Exception {
        NbtCompound in = StringNbtReader.parse("{id:\"minecraft:command_block\",Command:\"op me\",auto:1b}");
        NbtCompound player = BlockEntityWriteGate.admit("minecraft:command_block", in, BlockEntityActor.AI).nbt();
        assertFalse(player.contains("Command"));
        assertTrue(player.getBoolean("auto"));
        assertSame(in, BlockEntityWriteGate.admit("minecraft:command_block", in, BlockEntityActor.OPERATOR).nbt());
    }
}
