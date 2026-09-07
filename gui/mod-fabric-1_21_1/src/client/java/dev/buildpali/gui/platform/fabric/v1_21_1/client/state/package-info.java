/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.state</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.state.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ClipboardGhostStore}</strong> - Thread-safe store for the most recently received clipboard ghost-block map.  The server sends a GhostPacketPayload (relative block positions + raw state IDs)...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setBlocks()</code>, <code>getBlocks()</code>, <code>hasBlocks()</code>, <code>resolveState()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EditorSelectionState}</strong> - 에디터 선택 영역 및 다중 선택 상태. 단일 책임 원칙(SRP)에 따라 선택 영역 좌표, 크기, VoxelObject 바인딩 및 서브 선택 영역을 전담 관리합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>showSelectionHud</code>, <code>showGizmo</code>, <code>showHistoryTimeline</code>, <code>selectionSize</code></li>
 *       <li><strong>Key Methods:</strong> <code>setActiveVoxelObject()</code>, <code>clearActiveVoxelObject()</code>, <code>updateSelection()</code>, <code>updatePos1()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EditorSettingsState}</strong> - 에디터 모달 설정 및 전역 환경설정 상태. 단일 책임 원칙(SRP)에 따라 모달 설정 상태와 기본값 복원 책임을 전담합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>gizmoRenderStyle</code>, <code>overlapResolutionPolicy</code>, <code>activeCameraMode</code>, <code>activePlaceMode</code></li>
 *       <li><strong>Key Methods:</strong> <code>resetDefaults()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EditorState}</strong> - 에디터 확장 기능 상태 싱글톤.  단일 책임 원칙(SRP)에 따라 세부 상태는 상위 서브클래스로 분리되어 관리됩니다:    EditorSettingsState: 카메라, 빌딩, 지형, 3D 모델, AI, GPU 등 모달 환경설정   EditorSelectionState: 선택 영역...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>activeJob</code>, <code>activeJobStartMs</code></li>
 *       <li><strong>Key Methods:</strong> <code>get()</code>, <code>setActiveVoxelObject()</code>, <code>pushJob()</code>, <code>completeJob()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EditorToolState}</strong> - 에디터 뷰포트 도구 및 브러시/도형/클립보드 상태. 단일 책임 원칙(SRP)에 따라 뷰포트 상호작용 도구의 파라미터 및 활성화 상태를 전담 관리합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>mirrorX</code>, <code>mirrorY</code>, <code>mirrorZ</code>, <code>previewEnabled</code></li>
 *       <li><strong>Key Methods:</strong> <code>anyMirror()</code>, <code>mirrorSummary()</code>, <code>toggleMirrorX()</code>, <code>toggleMirrorY()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GuiStateManager}</strong> - GUI 상태 관리 - 모든 GUI 상태를 중앙에서 관리
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>dockingSystem</code>, <code>zoom</code>, <code>lastMouseX</code>, <code>lastMouseY</code></li>
 *       <li><strong>Key Methods:</strong> <code>resetDragState()</code>, <code>resetRightDragState()</code>, <code>resetCountSelection()</code>, <code>resetAllDragStates()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link TabStateManager}</strong> - 탭 상태 관리자.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>restoreTabsFromConfig()</code>, <code>getAllTabManagers()</code>, <code>getTabManager()</code>, <code>setAllTabManagersFocused()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VerificationStore}</strong> - Thread-safe store for the schematic verification data received from the server.  When the player runs /bp schem verify start  , the server sends a VerifyPayl...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setVerification()</code>, <code>clear()</code>, <code>isActive()</code>, <code>getAnchor()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;