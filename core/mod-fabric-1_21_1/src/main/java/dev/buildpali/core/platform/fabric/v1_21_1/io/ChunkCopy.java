package dev.buildpali.core.platform.fabric.v1_21_1.io;

import java.util.List;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.PalettedContainer;

/**
 * Snapshot copy of a chunk's block states, block entities, and section version stamps for off-thread reads and swaps.
 */
record ChunkCopy(long key, long version, int bottomSection,
                 List<PalettedContainer<BlockState>> sections,
                 ChunkSection[] liveSections,
                 long[] sectionVersions,
                 Map<BlockPos, NbtCompound> blockEntities) {}
