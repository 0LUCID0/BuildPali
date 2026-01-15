/**
 * BuildPali 서비스 제공자 인터페이스(SPI) 패키지.
 *
 * <p>이 패키지는 확장 모듈(3dio, terrain, gui, ai)이
 * core 모듈과 통신하기 위한 인터페이스를 제공한다.</p>
 *
 * <h2>주요 인터페이스</h2>
 * <ul>
 *   <li>{@link dev.buildpali.api.spi.BuildPaliExtension} - 확장 모듈 진입점</li>
 *   <li>{@link dev.buildpali.api.spi.CoreServices} - Core가 제공하는 서비스</li>
 *   <li>{@link dev.buildpali.api.spi.BrushRegistry} - 브러시 등록</li>
 *   <li>{@link dev.buildpali.api.spi.SelectionAccess} - 선택 영역 접근</li>
 *   <li>{@link dev.buildpali.api.spi.ClipboardAccess} - 클립보드 접근</li>
 * </ul>
 *
 * <h2>확장 모듈 구현 방법</h2>
 * <pre>
 * 1. BuildPaliExtension 구현
 * 2. META-INF/services/dev.buildpali.api.spi.BuildPaliExtension 파일 생성
 * 3. 해당 파일에 구현 클래스 전체 경로 작성
 * </pre>
 *
 * @since 0.2.0
 */
package dev.buildpali.api.spi;

