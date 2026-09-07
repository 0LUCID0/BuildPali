/**
 * Package <code>dev.buildpali.api.spi</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.api.spi.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link Brush}</strong> - 브러시 인터페이스. 브러시는 특정 위치에서 월드를 수정하는 도구이다.
 *   </li>
 *   <li><strong>{@link BrushRegistry}</strong> - 브러시 레지스트리 인터페이스. 확장 모듈이 커스텀 브러시를 등록할 수 있다.
 *   </li>
 *   <li><strong>{@link BuildPaliExtension}</strong> - BuildPali 확장 모듈 인터페이스.  다른 모듈(3dio, terrain, gui, ai)이 core에 기능을 등록하기 위해 구현한다. ServiceLoader를 통해 자동으로 발견되고 로드된다.   사용 예시    public class TerrainExtension imp...
 *   </li>
 *   <li><strong>{@link ClipboardAccess}</strong> - 플레이어 클립보드 접근 인터페이스.
 *   </li>
 *   <li><strong>{@link ConfigAccess}</strong> - 설정 접근 인터페이스.
 *   </li>
 *   <li><strong>{@link CoreServices}</strong> - Core 모듈이 확장 모듈에 제공하는 서비스 인터페이스.  확장 모듈은 이 인터페이스를 통해 core의 기능에 접근한다.
 *   </li>
 *   <li><strong>{@link SelectionAccess}</strong> - 플레이어 선택 영역 접근 인터페이스.
 *   </li>
 * </ul>
 */
package dev.buildpali.api.spi;