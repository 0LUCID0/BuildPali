/**
 * BuildPali 3D I/O Schematic 패키지.
 *
 * <p>Sponge Schematic 형식 (.schem) 파일의 읽기/쓰기를 담당한다.</p>
 *
 * <h2>주요 클래스</h2>
 * <ul>
 *   <li>{@link dev.buildpali.io.logic.schematic.SchematicFormat} - Sponge Schematic v2 포맷 구현</li>
 *   <li>{@link dev.buildpali.io.logic.schematic.SchematicManager} - 스케매틱 파일 관리</li>
 * </ul>
 *
 * <h2>사용 예시</h2>
 * <pre>{@code
 * SchematicManager manager = new SchematicManager(
 *     schematicsDir,
 *     blockFactory,
 *     clipboardFactory
 * );
 *
 * // 저장
 * manager.save(clipboard, "my_schematic");
 *
 * // 로드
 * Clipboard loaded = manager.load("my_schematic");
 * }</pre>
 *
 * @since 0.2.0
 */
package dev.buildpali.io.logic.schematic;

