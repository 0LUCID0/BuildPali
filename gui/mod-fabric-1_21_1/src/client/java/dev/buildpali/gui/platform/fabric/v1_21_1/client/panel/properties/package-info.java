/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link ItemPropertyDataSync}</strong> - 아이템 속성 데이터 동기화 관리자 (ItemPropertyDataSync) 책임: Minecraft 1.21.1 DataComponentTypes 및 NBT 직렬화/역직렬화, 변경사항 유효성 반영, 해시 기반 외부 변경 감지 전담
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>reloadItemData()</code>, <code>applyChanges()</code>, <code>computeItemHash()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ItemPropertyInputEditor}</strong> - 아이템 속성 텍스트/입력 필드 편집기 (ItemPropertyInputEditor) 책임: 편집 중인 필드 상태 관리 및 키보드 타이핑, 백스페이스, 엔터 입력 버퍼 처리 전담
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>clear()</code>, <code>handleKeyPress()</code>, <code>handleCharTyped()</code>, <code>isInField()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ItemPropertyScrollHandler}</strong> - 아이템 속성 패널 스크롤 핸들러 (ItemPropertyScrollHandler) 책임: 속성 패널의 가로/세로 뷰포트 스크롤 오프셋 계산, 마우스 휠, 스크롤바 드래그 전담
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>reset()</code>, <code>updateMaxScroll()</code>, <code>handleScrollbarClicks()</code>, <code>handleMouseDrag()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ItemPropertyValidator}</strong> - 아이템 속성 유효성 검증기 (ItemPropertyValidator) 책임: 개수, 내구도, 이름, Lore, NBT 데이터의 형식 및 제약조건 검증 전담
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>validateCount()</code>, <code>validateDurability()</code>, <code>validateDisplayName()</code>, <code>validateLore()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.properties;