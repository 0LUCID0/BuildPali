package dev.buildpali.ai.logic.collection;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 건축 샘플 자동 추출 및 수집 시스템
 */
public final class BuildSampleCollector {

    /**
     * 추출된 건축 샘플
     */
    public static class BuildSample {
        public final String sampleId;
        public final String buildStyle;
        public final List<String> commandSequence;
        public final Map<String, Integer> blockComposition;
        public final BuildQuality quality;
        public final StructureType structureType;
        public final long collectionTime;
        public volatile String notes = "";
        public volatile boolean verified = false;

        public BuildSample(String sampleId, String buildStyle, List<String> commands,
                         Map<String, Integer> blocks, BuildQuality quality,
                         StructureType structureType) {
            this.sampleId = sampleId;
            this.buildStyle = buildStyle;
            this.commandSequence = Collections.unmodifiableList(new ArrayList<>(commands));
            this.blockComposition = Collections.unmodifiableMap(new HashMap<>(blocks));
            this.quality = quality;
            this.structureType = structureType;
            this.collectionTime = System.currentTimeMillis();
        }

        public boolean isLearnable() {
            return verified && quality.ordinal() >= BuildQuality.GOOD.ordinal();
        }
    }

    /**
     * 건축 품질 분류 (학습용)
     */
    public enum BuildQuality {
        POOR(0, "Very Low - Lacking foundation"),
        FAIR(1, "Low - Basic structure only"),
        GOOD(2, "Medium - Functional"),
        EXCELLENT(3, "High - Detailed");

        public final int level;
        public final String description;

        BuildQuality(int level, String description) {
            this.level = level;
            this.description = description;
        }

        public int getScoreRange() {
            switch (this) {
                case POOR:      return (0 + 25) / 2;
                case FAIR:      return (25 + 50) / 2;
                case GOOD:      return (50 + 75) / 2;
                case EXCELLENT: return (75 + 100) / 2;
                default:        return 0;
            }
        }
    }

    /**
     * 구조 유형 분류
     */
    public enum StructureType {
        SYMMETRICAL("Symmetric", "Left-right/top-bottom symmetry"),
        ASYMMETRICAL("Asymmetric", "Natural asymmetry"),
        MODULAR("Modular", "Repeating pattern"),
        ORGANIC("Organic", "Natural curves"),
        HYBRID("Mixed", "Mixed types");

        public final String displayName;
        public final String description;

        StructureType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }
    }

    private final List<BuildSample> collectedSamples = new ArrayList<>();
    private final Map<String, Integer> qualityDistribution = new HashMap<>();

    /**
     * 현재 선택 영역에서 샘플 추출
     */
    public BuildSample extractFromSelection(
        String selectionHash,
        String detectedStyle,
        List<String> commandHistory,
        Map<String, Integer> blockCounts,
        int estimatedQuality
    ) {
        // 품질 스코어로부터 등급 결정
        BuildQuality quality;
        if (estimatedQuality >= 85) quality = BuildQuality.EXCELLENT;
        else if (estimatedQuality >= 70) quality = BuildQuality.GOOD;
        else if (estimatedQuality >= 50) quality = BuildQuality.FAIR;
        else quality = BuildQuality.POOR;

        // 구조 유형 감지
        StructureType structureType = detectStructureType(blockCounts, commandHistory);

        // 샘플 생성
        String sampleId = generateSampleId(detectedStyle, quality);
        BuildSample sample = new BuildSample(
            sampleId,
            detectedStyle,
            commandHistory,
            blockCounts,
            quality,
            structureType
        );

        // 통계 업데이트
        qualityDistribution.put(quality.name(),
            qualityDistribution.getOrDefault(quality.name(), 0) + 1);

        collectedSamples.add(sample);
        return sample;
    }

    /**
     * 구조 유형 자동 감지
     */
    private StructureType detectStructureType(Map<String, Integer> blocks, List<String> commands) {
        // 명령어 패턴 분석
        long repetitionCount = commands.stream()
            .filter(cmd -> cmd.contains("repeat") || cmd.contains("//"))
            .count();

        // 블록 구성 분석
        int uniqueBlocks = (int) blocks.values().stream()
            .filter(count -> count > 10)
            .count();

        if (repetitionCount > commands.size() * 0.3) {
            return StructureType.MODULAR;
        }
        if (uniqueBlocks > 8) {
            return StructureType.HYBRID;
        }

        // 블록 분포 대칭성 (단순화)
        boolean hasSymmetry = blocks.values().stream()
            .mapToInt(Integer::intValue)
            .average()
            .orElse(0) > 50;

        return hasSymmetry ? StructureType.SYMMETRICAL : StructureType.ASYMMETRICAL;
    }

    private String generateSampleId(String style, BuildQuality quality) {
        return String.format(Locale.ROOT, "%s-%s-%d",
            style.toLowerCase(Locale.ROOT),
            quality.name().toLowerCase(Locale.ROOT),
            System.nanoTime() % 10000);
    }

    /**
     * 배치 검증 (사람의 동의 필요)
     */
    public void verifyBatch(List<String> verifiedSampleIds) {
        for (String id : verifiedSampleIds) {
            collectedSamples.stream()
                .filter(s -> s.sampleId.equals(id))
                .forEach(s -> s.verified = true);
        }
    }

    /**
     * 학습 가능한 샘플 추출
     */
    public List<BuildSample> getLearnableSamples() {
        return collectedSamples.stream()
            .filter(BuildSample::isLearnable)
            .collect(Collectors.toList());
    }

    /**
     * 통계
     */
    public String getCollectionStats() {
        return String.format(
            "📊 Collection Statistics:\n" +
            "  • Total samples: %d\n" +
            "  • Validated: %d\n" +
            "  • Trainable: %d\n" +
            "  • Quality distribution:\n%s",
            collectedSamples.size(),
            (int) collectedSamples.stream().filter(s -> s.verified).count(),
            getLearnableSamples().size(),
            formatQualityDistribution()
        );
    }

    private String formatQualityDistribution() {
        StringBuilder sb = new StringBuilder();
        qualityDistribution.forEach((quality, count) ->
            sb.append(String.format("    - %s: %d\n", quality, count)));
        return sb.toString();
    }

    /**
     * 스타일별 샘플 조회
     */
    public List<BuildSample> getSamplesByStyle(String style) {
        return collectedSamples.stream()
            .filter(s -> s.buildStyle.equals(style) && s.verified)
            .collect(Collectors.toList());
    }

    /**
     * 내보내기 (학습용)
     */
    public List<TrainingData> exportForTraining() {
        return getLearnableSamples().stream()
            .map(sample -> new TrainingData(
                sample.sampleId,
                sample.buildStyle,
                sample.commandSequence,
                sample.quality.level,
                sample.blockComposition,
                sample.structureType.name()
            ))
            .collect(Collectors.toList());
    }

    /**
     * 학습 데이터 포맷
     */
    public static class TrainingData {
        public final String id;
        public final String style;
        public final List<String> commands;
        public final int qualityLevel;
        public final Map<String, Integer> blocks;
        public final String structureType;

        TrainingData(String id, String style, List<String> commands, int qualityLevel,
                    Map<String, Integer> blocks, String structureType) {
            this.id = id;
            this.style = style;
            this.commands = commands;
            this.qualityLevel = qualityLevel;
            this.blocks = blocks;
            this.structureType = structureType;
        }

        public String toJsonLine() {
            return String.format(
                "{\"id\":\"%s\",\"style\":\"%s\",\"quality\":%d,\"structure\":\"%s\",\"commands_count\":%d}",
                id, style, qualityLevel, structureType, commands.size()
            );
        }
    }
}
