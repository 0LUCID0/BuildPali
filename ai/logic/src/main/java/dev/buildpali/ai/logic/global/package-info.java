/**
 * Package <code>dev.buildpali.ai.logic.global</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.logic.global.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link CultureProfile}</strong> - 문화 프로필 지역별 건축 문화와 미학적 특성을 정의합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>code</code>, <code>displayName</code>, <code>symmetryPreference</code>, <code>decorationLevel</code></li>
 *       <li><strong>Key Methods:</strong> <code>getStyleWeight()</code>, <code>getColorPreference()</code>, <code>getMaterialWeight()</code>, <code>getAIAdjustments()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GlobalDeploymentManager}</strong> - 글로벌 배포 관리자 다중 리전에 동시 배포하고 자동 페일오버를 관리합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>version</code>, <code>deployTime</code>, <code>regionStatuses</code>, <code>allSuccessful</code></li>
 *       <li><strong>Key Methods:</strong> <code>getStatus()</code>, <code>getLatency()</code>, <code>toString()</code>, <code>addRegion()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link LanguageDetector}</strong> - 언어 감지기 사용자 입력과 설정을 통해 사용 언어를 감지합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>code</code>, <code>displayName</code></li>
 *       <li><strong>Key Methods:</strong> <code>fromCode()</code>, <code>detectLanguage()</code>, <code>setUserLanguage()</code>, <code>detectFromText()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MultilingualAI}</strong> - 다언어 AI 시스템 언어 감지, 번역, 처리를 통합 관리합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>originalInput</code>, <code>result</code>, <code>translationConfidence</code>, <code>processingTimeMs</code></li>
 *       <li><strong>Key Methods:</strong> <code>processMultilingualInput()</code>, <code>setUserLanguage()</code>, <code>processWithCulturalContext()</code>, <code>toString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PromptTranslator}</strong> - 프롬프트 번역기 AI 프롬프트를 언어 간 번역합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>originalText</code>, <code>translatedText</code>, <code>confidence</code>, <code>translationTimeMs</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RegionConfig}</strong> - 리전 설정 각 배포 리전의 지리적 및 기술적 정보
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>id</code>, <code>displayName</code>, <code>latitude</code>, <code>longitude</code></li>
 *       <li><strong>Key Methods:</strong> <code>getDistanceTo()</code>, <code>estimatedLatencyMs()</code>, <code>updateHealth()</code>, <code>getRegionId()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RegionRouter}</strong> - 리전 라우터 사용자 위치와 리전 상태를 기반으로 최적의 리전 선택
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>addRegion()</code>, <code>selectOptimalRegion()</code>, <code>getRoutingStatistics()</code>, <code>getRoutingReport()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.logic.global;