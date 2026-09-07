/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.util</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.util.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BuildPaliKeybindingManager}</strong> - BuildPali 실시간 전역 단축키 매니저 (Ctrl / Shift / Alt 조합키 지원). 각 키는 스코프(전역 / 특정 창)를 가지며, 충돌 감지는 같은 스코프 안에서만 이뤄진다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>display</code>, <code>id</code>, <code>name</code>, <code>scope</code></li>
 *       <li><strong>Key Methods:</strong> <code>get()</code>, <code>getKeyDisplay()</code>, <code>sameCombo()</code>, <code>hasConflict()</code>, <code>hasAnyConflict()</code>, <code>takeSnapshot()</code>, <code>restoreSnapshot()</code>, <code>isDirty()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link KeymapPresetManager}</strong> - Blender / WorldEdit & Axiom / VS Code / BuildPali 키셋 프리셋 매니저
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>title</code>, <code>desc</code></li>
 *       <li><strong>Key Methods:</strong> <code>applyPreset()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MacroManager}</strong> - 명령 매크로 시스템.  기능     명령 시퀀스 녹화 (record/stop)   녹화된 매크로 재생 (play)   매크로 저장/불러오기 (이름 기반)   내장 매크로 (build_prep, terrain_quick 등)     OwoMacroScreen에서 사용   MacroM...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>startRecording()</code>, <code>stopRecording()</code>, <code>onCommandSent()</code>, <code>playMacro()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MirrorModeManager}</strong> - X/Y/Z 미러(대칭) 빌딩 모드 관리자.  미러 모드가 활성화된 경우, 명령 실행 시 대칭 축에 해당하는 추가 명령을 자동으로 전송한다.   동작 방식    mirrorX 켜짐 + //fill stone 실행 → 원래 영역에 fill → 선택 영역을 X축 대칭으로 flip 후 f...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>applyMirrorFill()</code>, <code>toggleX()</code>, <code>toggleY()</code>, <code>toggleZ()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ModuleAvailabilityRegistry}</strong> - 런타임에 어떤 BuildPali 선택적 모듈이 로드되어 있는지 확인하는 레지스트리.  모듈 분류      필수 종속 : buildpali-core — gui가 core에 종속이므로 항상 로드됨    선택적 : buildpali-ai, buildpali-terrain, buildpa...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>isCoreLoaded()</code>, <code>isAiLoaded()</code>, <code>isTerrainLoaded()</code>, <code>is3dioLoaded()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PivotCalculator}</strong> - Voxel 기반 3D 피봇(Pivot Point) 정밀 계산기 선택 영역(AABB), 조준 블록, 연결된 블록 뭉치(Cluster)의 3D 공간 중심축을 산출한다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>calculateSelectionPivot()</code>, <code>calculateRaycastPivot()</code>, <code>calculateClusterPivot()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ServerResponseParser}</strong> - BuildPali 서버 응답 메시지 파싱.  파싱 대상 메시지 예시    "Set 1024 blocks in 0.12s" "Replaced 512 stone with granite" "Selection: (100, 64, 200) → (116, 72, 216) [1024 block...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>parseOverlayMessage()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ToolPresetManager}</strong> - : 도구 프리셋 관리자.  현재 도구 설정(브러시 타입/반경, 선택 타입 등)을 저장하고 나중에 한 번에 불러올 수 있다. 1~9 숫자 키로 빠르게 전환 가능.   내장 프리셋     1 — 부드럽게 브러시 (smooth r=5)   2 — 침식 브러시 (erode r=4)   3...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>activatePreset()</code>, <code>saveCurrentTool()</code>, <code>getAllPresets()</code>, <code>getPreset()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;