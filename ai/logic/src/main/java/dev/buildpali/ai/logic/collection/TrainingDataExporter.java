package dev.buildpali.ai.logic.collection;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 학습 데이터 내보내기/임포트 시스템
 */
public final class TrainingDataExporter {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-ai");

    private final Path exportDir;

    private static void writeFile(Path path, String content) throws IOException {
        Files.write(path, content.getBytes(StandardCharsets.UTF_8));
    }

    public TrainingDataExporter(Path exportDir) throws IOException {
        this.exportDir = exportDir;
        Files.createDirectories(exportDir);
    }

    /**
     * 학습 데이터를 JSONL 형식으로 내보내기
     */
    public String exportToJsonL(
        List<BuildSampleCollector.TrainingData> trainingData,
        String filename
    ) throws IOException {
        Path outputFile = exportDir.resolve(filename);

        try (BufferedWriter writer = Files.newBufferedWriter(
                outputFile,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING)) {

            for (BuildSampleCollector.TrainingData data : trainingData) {
                writer.write(data.toJsonLine());
                writer.newLine();
            }
        }

        return String.format("✅ Exported %d samples to %s", trainingData.size(), filename);
    }

    /**
     * CSV 형식으로 내보내기 (분석용)
     */
    public String exportToCsv(
        List<BuildSampleCollector.BuildSample> samples,
        String filename
    ) throws IOException {
        Path outputFile = exportDir.resolve(filename);

        try (BufferedWriter writer = Files.newBufferedWriter(
                outputFile,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING)) {

            // 헤더
            writer.write("ID,style,quality,structure_type,block_count,command_count,validation_status");
            writer.newLine();

            // 데이터
            for (BuildSampleCollector.BuildSample sample : samples) {
                writer.write(String.format(
                    "%s,%s,%s,%s,%d,%d,%s",
                    sample.sampleId,
                    sample.buildStyle,
                    sample.quality.name(),
                    sample.structureType.name(),
                    sample.blockComposition.size(),
                    sample.commandSequence.size(),
                    sample.verified ? "O" : "X"
                ));
                writer.newLine();
            }
        }

        return String.format("✅ Exported %d samples to %s", samples.size(), filename);
    }

    /**
     * 학습 데이터셋 요약 생성
     */
    public String generateDatasetSummary(
        List<BuildSampleCollector.BuildSample> samples
    ) throws IOException {
        StringBuilder summary = new StringBuilder();

        // 기본 통계
        summary.append("=== Dataset Summary ===\n\n");
        summary.append(String.format("Total samples: %d\n", samples.size()));
        summary.append(String.format("Validated: %d\n",
            samples.stream().filter(s -> s.verified).count()));
        summary.append(String.format("Trainable: %d\n\n",
            samples.stream().filter(BuildSampleCollector.BuildSample::isLearnable).count()));

        // 스타일별 분포
        Map<String, Long> styleDistribution = samples.stream()
            .collect(Collectors.groupingBy(s -> s.buildStyle, Collectors.counting()));

        summary.append("Distribution by style:\n");
        styleDistribution.forEach((style, count) ->
            summary.append(String.format("  • %s: %d\n", style, count)));

        // 품질 분포
        Map<String, Long> qualityDistribution = samples.stream()
            .collect(Collectors.groupingBy(s -> s.quality.name(), Collectors.counting()));

        summary.append("\nQuality distribution:\n");
        qualityDistribution.forEach((quality, count) ->
            summary.append(String.format("  • %s: %d\n", quality, count)));

        // 구조 유형 분포
        Map<String, Long> structureDistribution = samples.stream()
            .collect(Collectors.groupingBy(s -> s.structureType.name(), Collectors.counting()));

        summary.append("\nStructure type distribution:\n");
        structureDistribution.forEach((type, count) ->
            summary.append(String.format("  • %s: %d\n", type, count)));

        // 파일 저장
        Path summaryFile = exportDir.resolve("dataset_summary.txt");
        Files.write(summaryFile, summary.toString().getBytes(StandardCharsets.UTF_8));

        return summary.toString();
    }

    /**
     * 학습 가능 샘플 목록 생성
     */
    public String generateLearnableList(
        List<BuildSampleCollector.BuildSample> samples
    ) throws IOException {
        List<BuildSampleCollector.BuildSample> learnable = samples.stream()
            .filter(BuildSampleCollector.BuildSample::isLearnable)
            .collect(Collectors.toList());

        StringBuilder list = new StringBuilder();
        list.append("📚 Trainable Sample List\n\n");
        list.append(String.format("Total %d (%.1f%% of all)\n\n",
            learnable.size(),
            100.0 * learnable.size() / samples.size()));

        for (BuildSampleCollector.BuildSample sample : learnable) {
            list.append(String.format(
                "%s | %s | %s | %d blocks | %d cmds\n",
                sample.sampleId,
                sample.buildStyle,
                sample.quality.name(),
                sample.blockComposition.size(),
                sample.commandSequence.size()
            ));
        }

        // 파일 저장
        Path listFile = exportDir.resolve("learnable_samples.txt");
        Files.write(listFile, list.toString().getBytes(StandardCharsets.UTF_8));

        return list.toString();
    }

    /**
     * 검증이 필요한 샘플 인수 생성
     */
    public String generateVerificationPrompt(
        List<BuildSampleCollector.BuildSample> unverifiedSamples,
        int batchSize
    ) throws IOException {
        StringBuilder prompt = new StringBuilder();
        prompt.append("=== Samples Requiring Validation ===\n\n");
        prompt.append(String.format("Validate %d samples in batches of %d\n\n",
            unverifiedSamples.size(),
            batchSize));

        int batchNumber = 1;
        for (int i = 0; i < unverifiedSamples.size(); i += batchSize) {
            prompt.append(String.format("--- Batch %d ---\n", batchNumber++));

            int endIdx = Math.min(i + batchSize, unverifiedSamples.size());
            for (int j = i; j < endIdx; j++) {
                BuildSampleCollector.BuildSample sample = unverifiedSamples.get(j);
                prompt.append(String.format(
                    "[%d] %s\n    Style: %s | Expected quality: %s | Structure: %s\n    Approve: [ Y / N / ?]\n\n",
                    j - i + 1,
                    sample.sampleId,
                    sample.buildStyle,
                    sample.quality.name(),
                    sample.structureType.displayName
                ));
            }
            prompt.append("\n");
        }

        // 파일 저장
        Path promptFile = exportDir.resolve("verification_prompt.txt");
        Files.write(promptFile, prompt.toString().getBytes(StandardCharsets.UTF_8));

        return prompt.toString();
    }

    /**
     * 학습 시작 가이드 생성
     */
    public String generateTrainingGuide(
        List<BuildSampleCollector.BuildSample> samples,
        List<AutoClassifier.ClassificationResult> classifications
    ) throws IOException {
        long learnable = samples.stream().filter(BuildSampleCollector.BuildSample::isLearnable).count();

        StringBuilder guide = new StringBuilder();
        guide.append("🎓 AI Training Start Guide\n\n");

        guide.append("1️⃣ Data Preparation\n");
        guide.append(String.format("   • Collected samples: %d\n", samples.size()));
        guide.append(String.format("   • Trainable: %d (%.1f%%)\n\n",
            learnable, 100.0 * learnable / samples.size()));

        guide.append("2️⃣ Classification Results\n");
        long avgConfidence = Math.round(
            classifications.stream()
                .mapToDouble(c -> c.confidenceScore)
                .average()
                .orElse(0) * 100
        );
        guide.append(String.format("   • Avg confidence: %d%%\n", avgConfidence));
        guide.append(String.format("   • Recommendation rate: %.1f%%\n\n",
            100.0 * classifications.stream().filter(c -> c.recommendForLearning).count() / classifications.size()));

        guide.append("3️⃣ Next Steps\n");
        guide.append("   a) Download training_data.jsonl\n");
        guide.append("   b) Upload to fine-tuning model\n");
        guide.append("   c) Train for 3-5 epochs\n");
        guide.append("   d) Validate with evaluation set\n");
        guide.append("   e) Upload to production model\n\n");

        guide.append("4️⃣ Expected Impact\n");
        guide.append(String.format("   • Success rate: 50-60%% → 65-75%%\n"));
        guide.append(String.format("   • Avg quality: 55-65 → 70-80\n"));
        guide.append("   • Learning: acquire specific style patterns\n\n");

        // 파일 저장
        Path guideFile = exportDir.resolve("training_guide.txt");
        Files.write(guideFile, guide.toString().getBytes(StandardCharsets.UTF_8));

        return guide.toString();
    }

    /**
     * 데이터 내보내기 완전 패키지
     */
    public void exportComplete(
        List<BuildSampleCollector.BuildSample> samples,
        List<AutoClassifier.ClassificationResult> classifications
    ) throws IOException {
        List<BuildSampleCollector.TrainingData> trainingData = samples.stream()
            .filter(BuildSampleCollector.BuildSample::isLearnable)
            .map(s -> new BuildSampleCollector.TrainingData(
                s.sampleId,
                s.buildStyle,
                s.commandSequence,
                s.quality.level,
                s.blockComposition,
                s.structureType.name()
            ))
            .collect(Collectors.toList());

        LOG.info("{}", exportToJsonL(trainingData, "training_data.jsonl"));
        LOG.info("{}", exportToCsv(samples, "all_samples.csv"));
        LOG.info("{}", generateDatasetSummary(samples));
        LOG.info("{}", generateLearnableList(samples));

        List<BuildSampleCollector.BuildSample> unverified = samples.stream()
            .filter(s -> !s.verified)
            .collect(Collectors.toList());
        if (!unverified.isEmpty()) {
            LOG.info("{}", generateVerificationPrompt(unverified, 5));
        }

        LOG.info("{}", generateTrainingGuide(samples, classifications));
    }
}
