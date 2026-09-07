/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.render</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.render.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AlphaOverrideVertexConsumer}</strong> - : 알파 오버라이드 VertexConsumer 래퍼. 블록 렌더링 시 알파 채널을 지정한 값으로 교체한다.
 *   </li>
 *   <li><strong>{@link BlockColorHelper}</strong> - 블록 ID → 대표 색상 매핑.  패턴 팔레트 슬롯, 자동완성 드롭다운 등에서 블록을 색상으로 시각적으로 구분하는 데 사용.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getColor()</code>, <code>getTextColor()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BrushCircleRenderer}</strong> - 브러시 반경 원형 HUD 렌더러.  브러시 모드가 활성화된 경우 플레이어가 바라보는 블록 위에 브러시 반경에 해당하는 원을 그린다. VoxelSniper/Axiom의 브러시 시각화 기능과 동일한 UX.   색상 코딩     sphere/smooth — 파란 원   flatten/f...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GhostBlockRenderer}</strong> - : 반투명 고스트 블록 렌더러.  두 단계 렌더링     실제 MC 블록 텍스처 + AlphaOverrideVertexConsumer (가능한 경우)   폴백: 색상 큐브 (항상 작동)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GhostPreviewRenderer}</strong> - 도형 고스트 프리뷰 렌더러.  구현 방식   Axiom의 진짜 반투명 블록 렌더링 대신, 도형 표면 블록 위치마다 와이어프레임 박스를 그려 동일한 시각 효과를 낸다. 캐싱으로 매 프레임 재계산 없이 설정 변경 시에만 재계산.   지원 도형     sphere — 구 (반지름 기반)...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>invalidateCache()</code>, <code>getCachedPositions()</code>, <code>getCachedType()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GuiRenderDispatcher}</strong> - GUI 렌더링 디스패처 책임: render() 메서드에서 각 렌더링 모듈 호출만 담당
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setSkipChrome()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PanelContentRenderer}</strong> - 패널 콘텐츠 렌더러 - 퍼사드 패턴 단일 책임 원칙(SRP)을 준수하여 리팩토링됨: - 이 클래스는 단순히 호출을 각 전문 클래스에 위임하는 역할만 수행 - 실제 렌더링과 로직은 각 책임별 클래스에서 처리 책임 분리: - CreativeInventoryRenderer: 크리에이티브...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>setStateManager()</code>, <code>handleCreativeSearchInput()</code>, <code>clearCreativeSearch()</code>, <code>renderHandSwapButton()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PlayerInfoRenderer}</strong> - 플레이어 정보 렌더링 책임: 플레이어 위치, 회전, 핫바 정보 표시
 *   </li>
 *   <li><strong>{@link PlayerMannequinRenderer}</strong> - 플레이어 마네킹 렌더러 - 인벤토리 시스템의 3D 시각화 ============================================================ 중요: 마네킹은 인벤토리의 일부입니다! ==========================================...
 *   </li>
 *   <li><strong>{@link RenderBatchManager}</strong> - 렌더링 배치 관리 모듈 같은 종류의 렌더링을 묶어서 드로우 콜을 최소화
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>addRectangle()</code>, <code>addText()</code>, <code>renderAllBatches()</code>, <code>clearBatches()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RenderCacheManager}</strong> - 렌더링 캐시 관리 모듈 정적 콘텐츠를 캐시하여 불필요한 재렌더링 방지
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>put()</code>, <code>get()</code>, <code>isValid()</code>, <code>markDirty()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RenderingModule}</strong> - GUI 렌더링 로직 모듈화 - UIThemeManager 통합 Axiom 스타일의 세련된 렌더링 구현
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>renderSpinner()</code>, <code>renderPulseEffect()</code>, <code>showToast()</code>, <code>shouldShowToast()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SculptPreviewRenderer}</strong> - Real-time sculpt/mesh-deform preview renderer. Green = block added, Red = block removed.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>setEnabled()</code>, <code>isEnabled()</code>, <code>onClientTick()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionBoxRenderer}</strong> - 3D 오버레이 렌더러.    선택 박스 (파란 와이어프레임)   도형 프리뷰 (주황 바운딩 박스)   클립보드 붙여넣기 위치 (초록 바운딩 박스)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SlotRenderer}</strong> - 슬롯 렌더링 유틸리티 클래스
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>renderItemSlot()</code>, <code>renderEmptySlot()</code>, <code>renderDeleteSlot()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VerificationRenderer}</strong> - In-game schematic verification renderer.  Reads the expected block map from VerificationStore and continuously compares it against the live ClientWorld. Rend...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>invalidateCache()</code>, <code>toggleShowCorrect()</code>, <code>isShowCorrect()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ZoomRenderer}</strong> - 줌 렌더링 관리 책임: 프레임버퍼 기반 확대/축소 렌더링
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;