package dev.buildpali.core.platform.fabric.v1_21_1.io;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.LightingProvider;

/**
 * Stateless section-level lighting predicates used by {@link FabricBulkPlacementHelper} to choose the minimal relight
 * scope for uniform and mixed section writes.
 */
final class SectionLightAnalysis {

    private SectionLightAnalysis() {}

    static FabricBulkPlacementHelper.SkyChange skyChange(WorldChunk chunk, BlockPos.Mutable bp,
                                                         BlockState old, BlockState st) {
        SectionLightPlan.LightKind kind = lightKindOf(chunk, bp, st);
        if (kind == SectionLightPlan.LightKind.OPAQUE_DARK) return FabricBulkPlacementHelper.SkyChange.COVERS;
        return kind == SectionLightPlan.LightKind.CLEAR_DARK
            && lightKindOf(chunk, bp, old) == SectionLightPlan.LightKind.OPAQUE_DARK
            ? FabricBulkPlacementHelper.SkyChange.OPENS
            : FabricBulkPlacementHelper.SkyChange.OTHER;
    }

    static boolean hasAnyLuminance(BlockState[] states, int len) {
        for (int i = 0; i < len; i++) {
            if (states[i] != null && states[i].getLuminance() > 0) return true;
        }
        return false;
    }

    static boolean sectionAndNeighborsBlockLightZero(LightingProvider light, int cx, int sy, int cz) {
        var blockView = light.get(LightType.BLOCK);
        return isAllZero(blockView.getLightSection(ChunkSectionPos.from(cx, sy, cz)))
            && isAllZero(blockView.getLightSection(ChunkSectionPos.from(cx - 1, sy, cz)))
            && isAllZero(blockView.getLightSection(ChunkSectionPos.from(cx + 1, sy, cz)))
            && isAllZero(blockView.getLightSection(ChunkSectionPos.from(cx, sy - 1, cz)))
            && isAllZero(blockView.getLightSection(ChunkSectionPos.from(cx, sy + 1, cz)))
            && isAllZero(blockView.getLightSection(ChunkSectionPos.from(cx, sy, cz - 1)))
            && isAllZero(blockView.getLightSection(ChunkSectionPos.from(cx, sy, cz + 1)));
    }

    static SectionLightPlan.LightKind lightKindOf(WorldChunk chunk, BlockPos.Mutable bp, BlockState st) {
        return SectionLightPlan.classify(st.getOpacity(chunk, bp), st.getLuminance(), st.hasSidedTransparency());
    }

    static boolean sectionHasInternalLight(LightingProvider light, int baseX, int baseY, int baseZ) {
        ChunkSectionPos secPos = ChunkSectionPos.from(baseX >> 4, baseY >> 4, baseZ >> 4);
        if (!isAllZero(light.get(LightType.BLOCK).getLightSection(secPos))) {
            return true;
        }
        return !isAllZeroOrFifteen(light.get(LightType.SKY).getLightSection(secPos));
    }

    static boolean isAllZero(ChunkNibbleArray nib) {
        if (nib == null || nib.isUninitialized(0)) return true;
        if (nib.isArrayUninitialized()) return false;
        byte[] raw = nib.asByteArray();
        if (raw == null) return true;
        for (byte b : raw) {
            if (b != 0) return false;
        }
        return true;
    }

    static boolean isAllZeroOrFifteen(ChunkNibbleArray nib) {
        if (nib == null || nib.isUninitialized(0) || nib.isUninitialized(15)) return true;
        if (nib.isArrayUninitialized()) return false;
        byte[] raw = nib.asByteArray();
        if (raw == null || raw.length == 0) return true;
        byte first = raw[0];
        if (first != 0 && first != (byte) 0xFF) return false;
        for (int i = 1; i < raw.length; i++) {
            if (raw[i] != first) return false;
        }
        return true;
    }

    static SectionLightPlan.LightKind commonLightKind(WorldChunk chunk, BlockPos.Mutable bp,
                                                      BlockState[] states, int count) {
        if (count <= 0) return SectionLightPlan.LightKind.OTHER;
        SectionLightPlan.LightKind acc = lightKindOf(chunk, bp, states[0]);
        if (acc == SectionLightPlan.LightKind.OTHER) return SectionLightPlan.LightKind.OTHER;
        for (int i = 1; i < count; i++) {
            acc = SectionLightPlan.combine(acc, lightKindOf(chunk, bp, states[i]));
            if (acc == SectionLightPlan.LightKind.OTHER) return SectionLightPlan.LightKind.OTHER;
        }
        return acc;
    }
}
