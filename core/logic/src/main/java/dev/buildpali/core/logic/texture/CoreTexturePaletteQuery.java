package dev.buildpali.core.logic.texture;

import dev.buildpali.api.world.TexturePaletteQuery;
import dev.buildpali.core.logic.edit.BlockColorTable;
import dev.buildpali.core.logic.edit.Oklab;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure Java 8 implementation of {@link TexturePaletteQuery} utilizing {@link BlockColorTable} and {@link Oklab}.
 * Can run standalone in headless servers, CLI environments, and unit tests without Minecraft client rendering.
 */
public class CoreTexturePaletteQuery implements TexturePaletteQuery {

    private static final Set<String> NON_BUILDING = new HashSet<String>();

    static {
        NON_BUILDING.add("minecraft:air");
        NON_BUILDING.add("minecraft:cave_air");
        NON_BUILDING.add("minecraft:void_air");
        NON_BUILDING.add("minecraft:barrier");
        NON_BUILDING.add("minecraft:structure_void");
        NON_BUILDING.add("minecraft:structure_block");
        NON_BUILDING.add("minecraft:jigsaw");
        NON_BUILDING.add("minecraft:command_block");
        NON_BUILDING.add("minecraft:chain_command_block");
        NON_BUILDING.add("minecraft:repeating_command_block");
        NON_BUILDING.add("minecraft:bedrock");
        NON_BUILDING.add("minecraft:light");
    }

    private final BlockColorTable colorTable;

    public CoreTexturePaletteQuery() {
        this(BlockColorTable.vanilla());
    }

    public CoreTexturePaletteQuery(BlockColorTable table) {
        this.colorTable = table != null ? table : BlockColorTable.vanilla();
    }

    @Override
    public List<String> findSimilarBlocks(String blockId, String mode, int limit) {
        if (blockId == null || blockId.trim().isEmpty() || limit <= 0) {
            return Collections.emptyList();
        }

        String normId = normalizeId(blockId);
        int targetRgb = colorTable.top(normId);
        if (targetRgb < 0) {
            return Collections.emptyList();
        }

        final double[] targetLab = Oklab.fromRgb(targetRgb);
        final double targetContrast = colorTable.contrast(normId);
        final SideKinds.Kind targetKind = colorTable.sideKind(normId);
        final boolean textureOnly = "texture".equalsIgnoreCase(mode);

        class Candidate {
            final String id;
            final double distance;

            Candidate(String id, double distance) {
                this.id = id;
                this.distance = distance;
            }
        }

        List<Candidate> candidates = new ArrayList<Candidate>();

        for (String id : colorTable.ids()) {
            if (id.equals(normId) || NON_BUILDING.contains(id)) {
                continue;
            }

            int rgb = colorTable.top(id);
            if (rgb < 0) {
                continue;
            }

            double dist;
            if (textureOnly) {
                double contrastDiff = targetContrast >= 0 && colorTable.contrast(id) >= 0
                        ? Math.abs(targetContrast - colorTable.contrast(id))
                        : 2.0;
                double sidePenalty = (targetKind != null && colorTable.sideKind(id) != null && targetKind != colorTable.sideKind(id))
                        ? 10.0 : 0.0;
                double colorTieBreaker = Math.sqrt(Oklab.pickDistanceSq(targetLab, Oklab.fromRgbCached(rgb))) * 0.05;
                dist = (contrastDiff * 5.0) + sidePenalty + colorTieBreaker;
            } else {
                double colorDist = Math.sqrt(Oklab.pickDistanceSq(targetLab, Oklab.fromRgbCached(rgb)));
                double contrastDiff = targetContrast >= 0 && colorTable.contrast(id) >= 0
                        ? Math.abs(targetContrast - colorTable.contrast(id))
                        : 0.0;
                dist = colorDist + (contrastDiff * 1.5);
            }

            candidates.add(new Candidate(id, dist));
        }

        Collections.sort(candidates, new Comparator<Candidate>() {
            @Override
            public int compare(Candidate a, Candidate b) {
                return Double.compare(a.distance, b.distance);
            }
        });

        int take = Math.min(limit, candidates.size());
        List<String> result = new ArrayList<String>(take);
        for (int i = 0; i < take; i++) {
            result.add(candidates.get(i).id);
        }
        return result;
    }

    @Override
    public List<String> generateGradient(String fromBlock, String toBlock, int steps) {
        if (fromBlock == null || toBlock == null) {
            return Collections.emptyList();
        }

        String normFrom = normalizeId(fromBlock);
        String normTo = normalizeId(toBlock);

        if (steps <= 1) {
            List<String> single = new ArrayList<String>();
            single.add(normFrom);
            return single;
        }

        int c1 = colorTable.top(normFrom);
        int c2 = colorTable.top(normTo);

        if (c1 < 0 || c2 < 0) {
            List<String> pair = new ArrayList<String>();
            pair.add(normFrom);
            pair.add(normTo);
            return pair;
        }

        double[] lab1 = Oklab.fromRgb(c1);
        double[] lab2 = Oklab.fromRgb(c2);

        List<String> ladder = new ArrayList<String>(steps);
        String previousBlock = null;

        for (int k = 0; k < steps; k++) {
            if (k == 0) {
                ladder.add(normFrom);
                previousBlock = normFrom;
                continue;
            }
            if (k == steps - 1) {
                ladder.add(normTo);
                break;
            }

            double t = (double) k / (steps - 1);
            double targetL = lab1[0] * (1.0 - t) + lab2[0] * t;
            double targetA = lab1[1] * (1.0 - t) + lab2[1] * t;
            double targetB = lab1[2] * (1.0 - t) + lab2[2] * t;
            double[] targetLab = new double[]{targetL, targetA, targetB};

            String bestId = null;
            double bestDist = Double.MAX_VALUE;
            String secondBestId = null;
            double secondBestDist = Double.MAX_VALUE;

            for (String id : colorTable.ids()) {
                if (NON_BUILDING.contains(id)) {
                    continue;
                }
                int rgb = colorTable.top(id);
                if (rgb < 0) {
                    continue;
                }

                double d = Oklab.pickDistanceSq(targetLab, Oklab.fromRgbCached(rgb));
                if (d < bestDist) {
                    secondBestDist = bestDist;
                    secondBestId = bestId;
                    bestDist = d;
                    bestId = id;
                } else if (d < secondBestDist) {
                    secondBestDist = d;
                    secondBestId = id;
                }
            }

            String chosen = bestId;
            if (chosen != null && chosen.equals(previousBlock) && secondBestId != null) {
                chosen = secondBestId;
            }
            if (chosen == null) {
                chosen = normTo;
            }

            ladder.add(chosen);
            previousBlock = chosen;
        }

        return ladder;
    }

    private static String normalizeId(String id) {
        String trimmed = id.trim().toLowerCase(Locale.ROOT);
        if (trimmed.indexOf(':') < 0) {
            return "minecraft:" + trimmed;
        }
        return trimmed;
    }
}
