/**
 * Package <code>dev.buildpali.ai.platform.fabric.v1_21_1.command.support</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.platform.fabric.v1_21_1.command.support.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AiBuildingRequestFactory}</strong> - Builds structured generation requests and catalogs block registry snapshots for AI building pipelines.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>discoverBlockRegistry()</code>, <code>toRequestArtifact()</code>, <code>appendRequestSummary()</code>, <code>formatTopCounts()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiCommandRunner}</strong> - AI 에이전트가 생성한 명령 시퀀스의 실행 파이프라인.  AiCommands에서 분리된 항목:    commandExecutors — 플레이어별 진행상태 트래커 맵   executeCommandsSequentially / executeNextCommand — 순차 실행 루프   r...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>runSingleCommand()</code>, <code>applyFinalUpdates()</code>, <code>recordToHistoryService()</code>, <code>getPlayerWorkQueue()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiContextSupport}</strong> - Context gathering, localization, and response execution support for AI commands. Delegates spatial operations to AiSpatialAnchorHelper and schema operations ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getPlayerLocaleCode()</code>, <code>handleChatResponse()</code>, <code>sendAiChatMessage()</code>, <code>runCommands()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiLocaleSupport}</strong> - AI 프롬프트용 locale i18n 해석 유틸.  전체 locale(예: zh_cn)를 먼저 조회하고, 없으면 언어 코드(예: zh)로 fallback 한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>resolvePromptLanguage()</code>, <code>normalizeLocale()</code>, <code>normalizeLocaleOrDefault()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiPromptSupport}</strong> - Plan/멀티스텝 LLM 프롬프트 빌더 및 텍스트 파서.  모두 외부 의존성 없이 순수 String 변환만 수행한다.  원본 텍스트 블록은 의도적으로 LLM 동작에 영향을 주지 않도록 verbatim 유지된다.  dev.buildpali.ai.platform.fabric.v1_21...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>normalizePlanText()</code>, <code>parsePlanIntoSteps()</code>, <code>buildPlanStartPrompt()</code>, <code>buildPlanRefinePrompt()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiSpatialAnchorHelper}</strong> - Handles spatial anchor resolution, offset command transformation, and terrain height detection.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>applyOffsetCommand()</code>, <code>detectGroundLevel()</code>, <code>resolveAnchor()</code>, <code>getSelectionBounds()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiStructureSupport}</strong> - AI 컨텍스트용 구조물/Selection 분석 헬퍼.  AiCommands에서 분리된 항목:    StructureInfo (구조물 메타데이터 컨테이너) + #analyzeStructure   #isNaturalBlock / #estimateWallThickness / #deter...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>hasStructure</code>, <code>buildingType</code>, <code>width</code>, <code>height</code></li>
 *       <li><strong>Key Methods:</strong> <code>analyzeStructure()</code>, <code>isNaturalBlock()</code>, <code>estimateWallThickness()</code>, <code>determineBuildingType()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiTextSupport}</strong> - 결합도 0인 순수 유틸리티(시간/지면/진행 메시지).  dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommands에서 점진적으로 이동될 첫 번째 그룹.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getTimeOfDayDescription()</code>, <code>getProgressMessage()</code>, <code>findGroundLevel()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link LocalModelCache}</strong> - Ollama 로컬 모델 목록 캐시 + Brigadier suggestion 헬퍼.  dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommands에서 분리되었다. TTL은 호출자가 LongSupplier로 주입한다(런타임 설정 의존성 제거).
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>ttlSecondsSupplier</code></li>
 *       <li><strong>Key Methods:</strong> <code>isLocalModelCacheStale()</code>, <code>refreshLocalModelCache()</code>, <code>getCached()</code>, <code>fetchLocalModelList()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;