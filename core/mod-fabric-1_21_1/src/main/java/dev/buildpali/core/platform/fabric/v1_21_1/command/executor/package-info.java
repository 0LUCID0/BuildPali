/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.command.executor</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.command.executor.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AliasCommandExecutor}</strong> - Executor for alias commands. Contains all alias command logic without depending on BuildPaliCommandRegistry.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeAliasAdd()</code>, <code>executeAliasList()</code>, <code>executeAliasListAll()</code>, <code>executeAliasRemove()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BrushCommandExecutor}</strong> - Executes brush commands and coordinates player tool bindings.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>resolveBindingContext()</code>, <code>getPlayerId()</code>, <code>getBrushManager()</code>, <code>getHeldItemId()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BrushLifecycleHandler}</strong> - Handles brush lifecycle: binding inspection, listing, parameter tuning (size/mask), unbinding, undo/redo history, and direct application.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeBrushUnbind()</code>, <code>executeBrushInfo()</code>, <code>executeBrushList()</code>, <code>executeBrushMask()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link NavCommandExecutor}</strong> - 플레이어 내비게이션(Jumpto, Thru, Ascend, Descend, Up, Ceil, Unstuck) 명령어 실행기. 단일 책임 원칙(SRP)에 따라 안전 위치 검사는 NavSafetyHelper, 관통 탐색은 NavThruHandler, 수직 이동은 NavVerticalH...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeJumpto()</code>, <code>executeJumptoDirect()</code>, <code>executeThru()</code>, <code>executeThruDirect()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link NavSafetyHelper}</strong> - 네비게이션 텔레포트 시 안전 착지 위치 및 충돌체 검사 전담 유틸리티.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getRayStep()</code>, <code>getDebugEnabled()</code>, <code>getPreferDownEnabled()</code>, <code>isCollisionEmpty()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link NavThruHandler}</strong> - 벽 관통(Thru) 광선 추적 및 안전 에어 포켓 탐색 전담 핸들러.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeThru()</code>, <code>executeThruDirect()</code>, <code>findThruSafePosition()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link NavVerticalHandler}</strong> - 수직 이동(Ascend, Descend, Up, Ceil) 및 층/천장 탐색 전담 핸들러.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeAscend()</code>, <code>executeDescend()</code>, <code>executeUp()</code>, <code>executeCeil()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ProceduralBrushHandler}</strong> - Handles creation and binding of advanced/procedural terrain brushes (erosion, gravity, gradient, noise, layer, texture, scatter, etc.).
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeBrushGravity()</code>, <code>executeBrushExtinguish()</code>, <code>executeBrushRaise()</code>, <code>executeBrushLower()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelCommandExecutor}</strong> - 영역 선택(Selection) 관련 명령어 실행기. 단일 책임 원칙(SRP)에 따라 기하 선택, 변형, 올가미, 영역 저장은 SelGeometryHandler, SelTransformHandler, SelLassoHandler, SelStorageHandler로 위임합니다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>SelectionContext()</code>, <code>requirePlayer()</code>, <code>requireSelection()</code>, <code>recordSelectionHistory()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelGeometryHandler}</strong> - 구형(Sphere), 원통(Cylinder), 타원체(Ellipsoid) 기하 선택 및 인터랙티브 완드 클릭 모드 전담 핸들러.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getSelMode()</code>, <code>handleInteractiveClick()</code>, <code>executeSelMode()</code>, <code>executeSelSphere()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelLassoHandler}</strong> - 2D 다각형 올가미(Lasso), 3D 볼록 껍질(Convex-Hull) 올가미 및 스마트 페이스 탐지 전담 핸들러.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeLassoInfo()</code>, <code>executeLassoAdd()</code>, <code>executeLassoFinish()</code>, <code>executeLassoClear()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelStorageHandler}</strong> - 선택 영역 저장/조회/삭제 및 불리언(합집합, 교집합, 차집합) 연산 전담 핸들러.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeStoreRegion()</code>, <code>executeListRegions()</code>, <code>executeRemoveRegion()</code>, <code>executeClearRegions()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelTransformHandler}</strong> - 선택 영역 변형(Expand, Contract, Shift, Inset, Outset, Grow, Fuzzy, Chunk) 전담 핸들러.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>executeChunk()</code>, <code>executeChunkExpand()</code>, <code>executeExpandVert()</code>, <code>executeExpand()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ShapeBiomeGhostHelper}</strong> - Handles Minecraft-specific biome generation operations and clipboard ghost-block network syncing.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>findSetMethod()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ShapeBlockResolver}</strong> - Resolves block names and legacy ID:meta notations into Fabric Block implementations.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>tryParseIdentifier()</code>, <code>resolveBlock()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ShapeCommandExecutor}</strong> - Executes shape commands asynchronously with progress tracking. Extracted from BuildPaliCommandRegistry for modularity.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>execute()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ShapeProgressCoordinator}</strong> - Coordinates asynchronous job progress, rate-limiting adaptation, actionbar updates, and completion/cancellation lifecycle.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>cancelSpeedFuture()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UtilCommandExecutor}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>isFastMode()</code>, <code>getPlayerLimit()</code>, <code>getCenterCoords()</code>, <code>executeWithCenterCoords()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;