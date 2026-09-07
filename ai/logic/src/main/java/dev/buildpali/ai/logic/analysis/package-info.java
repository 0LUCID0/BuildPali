/**
 * Package <code>dev.buildpali.ai.logic.analysis</code>.
 *
 *
 * <h2>🧭 Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2>📦 Responsibilities</h2>
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.analysis.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link MaterialClassifier}</strong> - 블록을 재료 타입별로 분류합니다. AI가 건축 스타일과 재료를 이해하기 위한 분류 시스템.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>role()</code>, <code>family()</code>, <code>subtype()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PatternRecognition}</strong> - Selection 영역의 반복 패턴을 인식합니다. AI가 건축물의 구조적 특징을 이해하기 위한 패턴 분석 도구.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getDisplayName()</code>, <code>getType()</code>, <code>getConfidence()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionAnalyzer}</strong> - Selection 영역 내부의 블록 구성을 분석합니다. AI가 선택된 영역을 이해하기 위한 정보: - 주요 재료 구성 - 빈 공간 비율 - 건축 특성 감지
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>z</code></li>
 *       <li><strong>Key Methods:</strong> <code>getTotalBlocks()</code>, <code>getFilledBlocks()</code>, <code>getBlockCounts()</code>, <code>getTopMaterials()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SymmetryAnalysis}</strong> - Selection 영역의 대칭성을 분석합니다. AI가 건축물의 패턴과 구조적 특성을 이해하기 위한 분석 도구.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getDisplayName()</code>, <code>getAxis()</code>, <code>getSymmetryScore()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TreeAnalyzer}</strong> - 원목이 자연적인 나무인지 건축물의 기둥인지 분석하는 유틸리티.  분석 기준:     자연적인 나무: 잎사귀와 연결, 수직 성장, 불규칙한 패턴   건축 기둥: 주변에 건축 블록, 규칙적 패턴, 잎사귀 없음
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>z</code></li>
 *       <li><strong>Key Methods:</strong> <code>offset()</code>, <code>equals()</code>, <code>hashCode()</code>, <code>getType()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TreeNaturalnessScorer}</strong> - 나무 자연성 점수를 계산하는 전담 모듈. TreeAnalyzer의 분석 로직을 여러 개의 작은 체크로 분리했습니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>naturalScore</code>, <code>structuralScore</code>, <code>reasons</code></li>
 *       <li><strong>Key Methods:</strong> <code>getTotalScore()</code>, <code>calculateScores()</code>, <code>countVerticalConnectedLogs()</code>, <code>countHorizontalLogs()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.analysis;