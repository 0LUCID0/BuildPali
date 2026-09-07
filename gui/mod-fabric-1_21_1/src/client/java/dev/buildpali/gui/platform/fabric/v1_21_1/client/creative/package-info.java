/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.creative</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BlockHistoryManager}</strong> - 히스토리 및 핫바 타임머신 기능 5: History & Undo - 최근 사용한 블록을 최신순으로 모아 표시 - Ctrl+Z를 통해 핫바 상태를 이전으로 되돌림
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>block</code>, <code>timestamp</code>, <code>action</code>, <code>timestamp</code></li>
 *       <li><strong>Key Methods:</strong> <code>restore()</code>, <code>recordUsage()</code>, <code>getRecentBlocks()</code>, <code>getAllHistory()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BlockPropertyFilter}</strong> - 시각적 속성 필터 패널 기능 6: Visual Property Filter - 슬라이더, 콤보박스, 토글 UI로 블록 필터링 - 빛 밝기, 폭발 저항, 재질, 불타는 여부 등
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>minLightLevel</code>, <code>maxLightLevel</code>, <code>filterByLight</code>, <code>minBlastResistance</code></li>
 *       <li><strong>Key Methods:</strong> <code>reset()</code>, <code>hasActiveFilters()</code>, <code>getSettings()</code>, <code>getFilteredBlocks()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BlockStateInspector}</strong> - 인게임 BlockState/NBT 실시간 에디터 기능 10: Inspector Mode - 블록을 꺼내기 전에 방향, 속성 등을 미리 세팅 - BlockState 속성 실시간 편집
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>property</code>, <code>allowedValues</code>, <code>currentValue</code>, <code>displayName</code></li>
 *       <li><strong>Key Methods:</strong> <code>cycleValue()</code>, <code>setValue()</code>, <code>getName()</code>, <code>inspect()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BlockViewport3D}</strong> - 3D 뷰포트 실시간 미리보기 기능 3: 3D Model Viewport - 블록의 3D 형태와 방향을 미니 캔버스에서 확인 - 마우스 드래그로 회전
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>render()</code>, <code>startDrag()</code>, <code>updateDrag()</code>, <code>endDrag()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ColorFilterSystem}</strong> - 색상 및 재질 동적 필터링 시스템 기능 1: Color & Material Picker - 스포이드로 색상 선택 - 유사도 순으로 블록 정렬 및 추천
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>red</code>, <code>green</code>, <code>blue</code>, <code>material</code></li>
 *       <li><strong>Key Methods:</strong> <code>getSimilarity()</code>, <code>getBlockColor()</code>, <code>getSortedBlocksByColor()</code>, <code>clearCache()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CustomCollectionManager}</strong> - 사용자 커스텀 폴더 시스템 기능 8: Custom Collections - 나만의 폴더 생성 - 드래그 앤 드롭으로 블록 수집 - 프로젝트별 블록 관리
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>name</code>, <code>blockIds</code>, <code>description</code>, <code>createdAt</code></li>
 *       <li><strong>Key Methods:</strong> <code>addBlock()</code>, <code>removeBlock()</code>, <code>getBlocks()</code>, <code>contains()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EnhancedCreativeTabManager}</strong> - 개선된 크리에이티브 탭 통합 관리자 10가지 핵심 기능을 통합 관리: 1. ColorFilterSystem - 색상 및 재질 동적 필터링 2. PalettePresetManager - 건축 팔레트 프리셋 3. BlockViewport3D - 3D 뷰포트 실시간 미리보기 4. Gra...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>colorFilter</code>, <code>palettePresets</code>, <code>viewport3D</code>, <code>gradientBuilder</code></li>
 *       <li><strong>Key Methods:</strong> <code>getInstance()</code>, <code>initialize()</code>, <code>getHistoryManager()</code>, <code>getPropertyFilter()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GradientBuilder}</strong> - 블록 그라데이션 자동 생성 기능 4: Gradient Builder - 시작 블록과 끝 블록 지정 - 두 색상 사이를 자연스럽게 이어주는 중간 블록 자동 계산
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>blocks</code>, <code>weights</code></li>
 *       <li><strong>Key Methods:</strong> <code>buildCircularGradient()</code>, <code>buildBrightnessGradient()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PalettePresetManager}</strong> - 건축 팔레트 프리셋 저장소 기능 2: Palette Presets - 자주 사용하는 블록 조합(10~15개) 저장 - 커스텀 슬롯에서 한 번에 불러오기
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>name</code>, <code>blockIds</code>, <code>createdAt</code>, <code>description</code></li>
 *       <li><strong>Key Methods:</strong> <code>getBlocks()</code>, <code>initialize()</code>, <code>savePreset()</code>, <code>getPreset()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PaletteShareCodec}</strong> - 문자열 기반 팔레트 공유 기능 9: String Import/Export - 폴더나 핫바 블록 배열을 Base64 코드로 변환 - 다른 유저와 복사/붙여넣기로 공유
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>encode()</code>, <code>decode()</code>, <code>encodeItemStacks()</code>, <code>encodeCollection()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RadialVariationMenu}</strong> - 방사형 베리에이션 퀵 메뉴 기능 7: Radial Menu - 블록 우클릭으로 원형 메뉴 표시 - 해당 블록의 파생형(계단, 반블록, 담장 등) 즉시 선택
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>block</code>, <code>type</code>, <code>angle</code></li>
 *       <li><strong>Key Methods:</strong> <code>activate()</code>, <code>deactivate()</code>, <code>isActive()</code>, <code>updateSelection()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;