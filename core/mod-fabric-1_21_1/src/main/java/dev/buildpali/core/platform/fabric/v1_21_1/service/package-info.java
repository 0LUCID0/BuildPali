/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.service</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.service.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ArgsService}</strong> - 커스텀 인자/플래그 관리 서비스 플레이어가 자주 사용하는 값을 변수로 저장하고 명령어에서 사용할 수 있습니다. 예: /bp args add blocks stone,dirt,grass_block /bp edit set $blocks  -> stone,dirt,grass_block 으...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getInstance()</code>, <code>setArg()</code>, <code>getArg()</code>, <code>removeArg()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BrushHistoryService}</strong> - Manages brush binding history for undo/redo of brush changes.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>recordBrushChange()</code>, <code>undo()</code>, <code>redo()</code>, <code>clearHistory()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliExtensionLoader}</strong> - 리플렉션을 통한 BuildPali 확장 모듈(3dio, terrain, ai 등) 동적 탐색 및 로더.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>loadExtensions()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CompassService}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>isCompassEnabled()</code>, <code>sendCompassMessage()</code>, <code>toggleCompassForPlayer()</code>, <code>shutdown()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EditOperations}</strong> - EditOperations contains the block manipulation and world-mutating algorithms (drain, fill, removeabove, removebelow, extinguish, fall, butcher, expandvert, f...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>isFluid()</code>, <code>isFire()</code>, <code>resolveBlock()</code>, <code>drain()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FabricWorldService}</strong> - Fabric 월드 접근 서비스
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>withPlayer()</code>, <code>getBlock()</code>, <code>setBlock()</code>, <code>getWorldName()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link LocalizationService}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>msg()</code>, <code>getLocalizedString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MacroService}</strong> - 매크로 녹화/재생 서비스 플레이어가 입력한 명령어를 녹화하고 재생할 수 있습니다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getInstance()</code>, <code>startRecording()</code>, <code>isRecording()</code>, <code>getRecordingName()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PermissionService}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>hasPermission()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionHistoryService}</strong> - Manages selection history for undo/redo of selection changes.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>recordSelection()</code>, <code>hasSelectionUndo()</code>, <code>hasSelectionRedo()</code>, <code>undo()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionOperations}</strong> - SelectionOperations contains the mathematical and algorithmic logic for selection manipulation (expand, contract, shift, inset, outset, smart face, grow).
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>p1</code>, <code>p2</code>, <code>count</code>, <code>targetBlockId</code></li>
 *       <li><strong>Key Methods:</strong> <code>resolveDirection()</code>, <code>getDirectionDelta()</code>, <code>expand()</code>, <code>contract()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionPersistenceService}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>registerPersistenceHooks()</code>, <code>startPersistenceAutosave()</code>, <code>onServerStarted()</code>, <code>onServerStopping()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionService}</strong> - 플레이어 선택 영역 관리
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>name</code>, <code>p2</code></li>
 *       <li><strong>Key Methods:</strong> <code>setPos1()</code>, <code>setPos2()</code>, <code>setHPos1()</code>, <code>setHPos2()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionStorage}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>load()</code>, <code>save()</code>, <code>saveAtomic()</code>, <code>saveAtomicWithResult()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ServerClipboardHandler}</strong> - 서버 사이드 클립보드 조작 및 BatchQueue 기반 비동기 붙여넣기 전담 핸들러.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getPlayerClipboard()</code>, <code>setPlayerClipboard()</code>, <code>getClipboardSize()</code>, <code>copyToClipboard()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ServerPreflightManager}</strong> - 대용량 블록 작업 사전 확인(Preflight) 및 제한 경고 전담 매니저.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>checkAndWarnLimit()</code>, <code>queuePreflightAction()</code>, <code>confirmPendingAction()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ServerSculptHandler}</strong> - 서버 사이드 조각/지형 변형 액션 처리기. 클라이언트로부터 전달된 SculptActionPayload를 권한 및 레이트 리밋 검사 후 메시 엔진을 통해 적용합니다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>handleSculptAction()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ServerSelectionCoordinator}</strong> - 서버 사이드 플레이어 영역 선택 조율자. 플레이어별 SelectionService 관리 및 클라이언트 S2C 비주얼라이저 패킷 전송을 전담합니다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getPlayerSelections()</code>, <code>getPlayerSelection()</code>, <code>setPlayerPos1()</code>, <code>setPlayerPos2()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ServerWandActionHandler}</strong> - C2S WandActionPayload 패킷 수신 시 완드 관련 액션(컴퍼스, hpos, pos1, pos2, jumpto, thru, confirm 등)을 라우팅하는 핸들러.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>handleWandAction()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UnifiedHistoryService}</strong> - Unified history service that tracks both block edits and selection changes. Provides smart undo/redo that prioritizes the most recent operation type.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getType()</code>, <code>createBlockEdit()</code>, <code>createSelectionChange()</code>, <code>recordSelectionChange()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.service;