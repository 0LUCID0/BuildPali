package dev.buildpali.io.platform.fabric.v1_21_1.format;

import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.clipboard.StoredBlock;
import net.minecraft.nbt.NbtCompound;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Pins block-entity NBT round trips through clipboard blocks, null on bad SNBT, and sorted state strings for unknown ids. */
class NbtBlocksTest {

    @Test
    void blockAndBlockEntityNbtRoundTrip() {
        NbtCompound be = new NbtCompound();
        be.putString("id", "minecraft:chest");
        be.putInt("x", 1);

        Block b = NbtBlocks.block("minecraft:chest[facing=north,waterlogged=false]", be);
        assertNotNull(b);
        assertEquals("minecraft:chest", b.getId());
        assertEquals("north", b.getProperties().get("facing"));

        NbtCompound parsed = NbtBlocks.blockEntityNbt(b);
        assertNotNull(parsed);
        assertEquals("minecraft:chest", parsed.getString("id"));
        assertEquals(1, parsed.getInt("x"));
    }

    @Test
    void blockEntityNbtReturnsNullForNullEmptyOrMalformedSnbt() {
        assertNull(NbtBlocks.blockEntityNbt(null));
        assertNull(NbtBlocks.blockEntityNbt(StoredBlock.parse("minecraft:stone", null)));
        assertNull(NbtBlocks.blockEntityNbt(StoredBlock.parse("minecraft:stone", "")));
        assertNull(NbtBlocks.blockEntityNbt(StoredBlock.parse("minecraft:stone", "{not valid snbt")));
    }

    @Test
    void stateStringFallbackSortsPropertiesWithoutRegistryLookup() {
        // Non-lowercase id skips Registries.BLOCK lookup and exercises the deterministic fallback formatter.
        Block custom = StoredBlock.parse("CustomMod:Pillar[z=3,a=1,m=2]", null);
        assertEquals("CustomMod:Pillar[a=1,m=2,z=3]", NbtBlocks.stateString(custom));

        Block simple = StoredBlock.parse("CustomMod:Plain", null);
        assertEquals("CustomMod:Plain", NbtBlocks.stateString(simple));
    }
}
