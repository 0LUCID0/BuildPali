/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AccordionSection}</strong> - IDE/Blender 스타일 아코디언 접이식 접힘/펼침 섹션 컴포넌트
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>toggle()</code>, <code>getBody()</code>, <code>getContainer()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiAgentSettingsPanel}</strong> - Category 6: AI 에이전트 모델 프로바이더 & 안전 제약 설정 패널 (EditorState 영구 바인딩)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>buildPanel()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildingSettingsPanel}</strong> - Category 3: 블록 배치, 3D 그리드 스냅 & 브러시 스컬프팅 정밀 패널 (EditorState 영구 바인딩)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>buildPanel()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CameraSettingsPanel}</strong> - Category 2: 3D 뷰포트 시점 & 카메라 제어 정밀 설정 패널 (EditorState 영구 바인딩)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>buildPanel()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CustomColorPicker}</strong> - 최고의 UI/UX 커스텀 컬러 피커 컴포넌트 - Hex / RGB 듀얼 포맷 스위처 - 최근 사용한 색상 8개 히스토리 핀 보존 - 5대 명품 테마 팔레트 (Nord, Dracula, Blender, Tokyo Night, Catppuccin) - 월드 스포이드 툴
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getLayout()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link KeybindingsSettingsPanel}</strong> - ⌨ 1순위: 단축키 커스텀 & 실시간 리바인딩 & 웰컴 온보딩 프리셋 전담 패널
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>buildPanel()</code>, <code>isListening()</code>, <code>handleRebindKey()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link Models3DioSettingsPanel}</strong> - Category 5: 3D 모델, 스키매틱 변환 & I/O 입출력 설정 패널 (EditorState 영구 바인딩)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>buildPanel()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ModuleInfoSettingsPanel}</strong> - ℹ Category 8: BuildPali 서브모듈 동적 버전 및 런타임 매트릭스 패널
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>buildPanel()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PerformanceSettingsPanel}</strong> - ⚡ Category 7: GPU 가속, 멀티스레드 큐 & 성능 시스템 정밀 패널 (EditorState 영구 바인딩)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>buildPanel()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SettingsCategoryPanel}</strong> - ⚙ 설정창 개별 카테고리 패널 인터페이스 (SRP)
 *   </li>
 *   <li><strong>{@link TerrainSettingsPanel}</strong> - ⛰ Category 4: 지형 생성, 절차적 노이즈 알고리즘 & 수면 설정 패널 (EditorState 영구 바인딩)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>buildPanel()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UiThemeSettingsPanel}</strong> - Category 1: 2D IDE 패널 + 3D 월드 커스텀 Hex/팔레트 색상 피커 패널
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>buildPanel()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;