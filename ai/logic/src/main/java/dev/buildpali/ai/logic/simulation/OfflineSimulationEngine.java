package dev.buildpali.ai.logic.simulation;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 오프라인 시뮬레이션 엔진
 *
 * 실제 게임 없이 AI 명령어의 예상 결과를 시뮬레이션합니다.
 * Phase 4: 자동 평가 & 피드백 루프의 핵심 컴포넌트
 */
public class OfflineSimulationEngine {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-ai");

    private static final java.util.regex.Pattern WHITESPACE_PATTERN = java.util.regex.Pattern.compile("\\s+");

    private final Map<String, VirtualWorldContext> simulationContexts = new HashMap<>();
    private VirtualWorldContext currentContext;
    private OfflineBlockPlacer blockPlacer;
    private SimulationMetrics metrics;

    /**
     * 새로운 시뮬레이션 시작
     */
    public void startSimulation(String simulationId) {
        this.currentContext = new VirtualWorldContext(simulationId);
        this.metrics = new SimulationMetrics();
        this.blockPlacer = new OfflineBlockPlacer(currentContext, metrics);
        this.simulationContexts.put(simulationId, currentContext);
    }

    /**
     * 시뮬레이션 종료 및 결과 반환
     */
    public SimulationResult endSimulation() {
        if (currentContext == null) {
            throw new IllegalStateException("No active simulation");
        }

        SimulationResult result = createResult();
        currentContext = null;
        blockPlacer = null;
        return result;
    }

    /**
     * AI 명령어 실행 시뮬레이션
     * 예: "/bp generate sphere stone 20"
     */
    public void executeCommand(String command) {
        if (currentContext == null) {
            throw new IllegalStateException("No active simulation");
        }

        try {
            long startTime = System.currentTimeMillis();

            if (command.startsWith("/bp generate ")) {
                executeShapeCommand(command);
            } else if (command.startsWith("/bp fill ")) {
                executeFillCommand(command);
            } else if (command.startsWith("/bp wand")) {
                executeWandCommand(command);
            } else if (command.startsWith("/bp selection ")) {
                executeSelectionCommand(command);
            } else if (command.startsWith("/bp mirror")) {
                executeMirrorCommand(command);
            } else if (command.startsWith("/bp clipboard")) {
                executeClipboardCommand(command);
            } else {
                metrics.recordFailure();
                return;
            }

            // 대칭성 및 스타일 분석
            updateQualityMetrics();

        } catch (Exception e) {
            metrics.recordFailure();
            LOG.warn("Command execution failed", e);
        }
    }

    /**
     * 다중 명령어 실행
     */
    public void executeCommands(List<String> commands) {
        for (String command : commands) {
            executeCommand(command);
        }
    }

    /**
     * 도형 생성 명령어
     * /bp generate <type> <material> <param>...
     */
    private void executeShapeCommand(String command) {
        // 파싱: /bp generate sphere stone 20
        String[] parts = WHITESPACE_PATTERN.split(command);
        if (parts.length < 4) {
            metrics.recordFailure();
            return;
        }

        String shapeType = parts[2];
        String material = parts[3];
        VirtualWorldContext.BlockPos center = new VirtualWorldContext.BlockPos(0, 0, 0);

        try {
            switch (shapeType.toLowerCase(Locale.ROOT)) {
                case "sphere":
                    if (parts.length >= 5) {
                        int radius = Integer.parseInt(parts[4]);
                        blockPlacer.placeSphere(center, material, radius);
                    }
                    break;

                case "cylinder":
                    if (parts.length >= 6) {
                        int radius = Integer.parseInt(parts[4]);
                        int height = Integer.parseInt(parts[5]);
                        blockPlacer.placeCylinder(center, material, radius, height);
                    }
                    break;

                case "box":
                case "cube":
                    if (parts.length >= 6) {
                        int size = Integer.parseInt(parts[4]);
                        blockPlacer.placeBox(
                            center,
                            new VirtualWorldContext.BlockPos(size, size, size),
                            material
                        );
                    }
                    break;

                case "wall":
                    if (parts.length >= 6) {
                        int length = Integer.parseInt(parts[4]);
                        int height = Integer.parseInt(parts[5]);
                        blockPlacer.placeWall(center, material, length, height);
                    }
                    break;

                case "pyramid":
                    if (parts.length >= 5) {
                        int size = Integer.parseInt(parts[4]);
                        blockPlacer.placeStructure("pyramid", center, size);
                    }
                    break;

                default:
                    metrics.recordFailure();
            }
        } catch (NumberFormatException e) {
            metrics.recordFailure();
        }
    }

    /**
     * 채우기 명령어
     * /bp fill <pattern> or /bp fill all <material>
     */
    private void executeFillCommand(String command) {
        String[] parts = WHITESPACE_PATTERN.split(command, 3);
        if (parts.length < 3) {
            metrics.recordFailure();
            return;
        }

        String pattern = parts[2];
        VirtualWorldContext.BlockPos min = new VirtualWorldContext.BlockPos(0, 0, 0);
        VirtualWorldContext.BlockPos max = new VirtualWorldContext.BlockPos(10, 10, 10);

        blockPlacer.fillWithPattern(min, max, pattern);
    }

    /**
     * 선택 도구 명령어
     * /bp wand
     */
    private void executeWandCommand(String command) {
        // 선택 도구 활성화 - 시뮬레이션에서는 기본 선택 영역 설정
        VirtualWorldContext.BlockPos min = new VirtualWorldContext.BlockPos(-10, 0, -10);
        VirtualWorldContext.BlockPos max = new VirtualWorldContext.BlockPos(10, 20, 10);
        currentContext.setSelection(min, max);
        metrics.recordSuccess();
    }

    /**
     * 선택 영역 명령어
     * /bp selection expand <distance> | /bp selection contract <distance>
     */
    private void executeSelectionCommand(String command) {
        String[] parts = WHITESPACE_PATTERN.split(command);
        if (parts.length < 3) {
            metrics.recordFailure();
            return;
        }

        String action = parts[2];
        try {
            // 선택 영역 자체는 변경하지 않음 (시뮬레이션에서 단순화)
            metrics.recordSuccess();
        } catch (Exception e) {
            metrics.recordFailure();
        }
    }

    /**
     * 대칭 복제 명령어
     * /bp mirror <axis>
     */
    private void executeMirrorCommand(String command) {
        String[] parts = WHITESPACE_PATTERN.split(command);
        if (parts.length < 3) {
            metrics.recordFailure();
            return;
        }

        String axis = parts[2];
        blockPlacer.mirrorSelection(axis.charAt(0));
    }

    /**
     * 클립보드 명령어
     * /bp clipboard copy | /bp clipboard paste
     */
    private void executeClipboardCommand(String command) {
        String[] parts = WHITESPACE_PATTERN.split(command);
        if (parts.length < 3) {
            metrics.recordFailure();
            return;
        }

        String action = parts[2];
        switch (action.toLowerCase(Locale.ROOT)) {
            case "copy":
                metrics.recordSuccess();
                break;
            case "paste":
                metrics.recordSuccess();
                break;
            default:
                metrics.recordFailure();
        }
    }

    /**
     * 품질 지표 업데이트
     */
    private void updateQualityMetrics() {
        // 대칭성 분석
        double symmetry = currentContext.analyzeSymmetryX() * 100;
        metrics.setSymmetryScore(symmetry);

        // 스타일 일치도 (블록 구성 분석)
        Map<String, Integer> composition = currentContext.getBlockComposition();
        double styleConsistency = calculateStyleConsistency(composition);
        metrics.setStyleConsistency(styleConsistency);

        // 패턴 인식
        double pattern = detectPatterns(composition);
        metrics.setPatternRecognition(pattern);
    }

    /**
     * 스타일 일치도 계산
     */
    private double calculateStyleConsistency(Map<String, Integer> composition) {
        if (composition.isEmpty()) return 50.0;

        // 블록 타입 다양성 분석
        // 일반적으로 좋은 건축은 3-5가지 재료를 주로 사용
        int uniqueBlocks = composition.size();

        if (uniqueBlocks < 2) return 60.0;  // 너무 단조로움
        if (uniqueBlocks < 5) return 85.0;  // 좋음
        if (uniqueBlocks < 10) return 75.0; // 제법
        return 65.0;  // 너무 다양함
    }

    /**
     * 패턴 감지
     */
    private double detectPatterns(Map<String, Integer> composition) {
        if (composition.isEmpty()) return 0.0;

        // 블록 비율의 규칙성 분석
        int total = composition.values().stream().mapToInt(Integer::intValue).sum();

        // 가장 많은 블록의 비율
        int maxCount = composition.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        double dominanceRatio = (double) maxCount / total * 100;

        // 균형잡힌 비율이 가장 좋음 (40-60%)
        if (dominanceRatio >= 40 && dominanceRatio <= 60) {
            return 85.0;
        } else if (dominanceRatio >= 30 && dominanceRatio <= 70) {
            return 75.0;
        } else {
            return 60.0;
        }
    }

    /**
     * 시뮬레이션 결과 생성
     */
    private SimulationResult createResult() {
        return new SimulationResult(
            currentContext.getWorldId(),
            currentContext.getTotalBlockCount(),
            currentContext.getBlockComposition(),
            metrics
        );
    }

    /**
     * 배치된 블록 상태 조회
     */
    public VirtualWorldContext.VirtualBlockState getBlock(int x, int y, int z) {
        return currentContext.getBlock(new VirtualWorldContext.BlockPos(x, y, z));
    }

    /**
     * 현재 선택 영역의 부피
     */
    public int getSelectionVolume() {
        return currentContext.getSelectionVolume();
    }

    /**
     * 메트릭 조회
     */
    public SimulationMetrics getMetrics() {
        return metrics;
    }

    /**
     * 현재 월드 컨텍스트 조회
     */
    public VirtualWorldContext getCurrentContext() {
        return currentContext;
    }

    /**
     * 시뮬레이션 결과 데이터 클래스
     */
    public static class SimulationResult {
        public final String simulationId;
        public final int totalBlocks;
        public final Map<String, Integer> blockComposition;
        public final SimulationMetrics metrics;

        public SimulationResult(String id, int blocks, Map<String, Integer> composition, SimulationMetrics m) {
            this.simulationId = id;
            this.totalBlocks = blocks;
            this.blockComposition = new HashMap<>(composition);
            this.metrics = m;
        }

        @Override
        public String toString() {
            return String.format(
                "SimulationResult[%s] blocks=%d confidence=%.1f success_rate=%.1f%%",
                simulationId, totalBlocks, metrics.getConfidenceScore(), metrics.getSuccessRate()
            );
        }
    }
}

