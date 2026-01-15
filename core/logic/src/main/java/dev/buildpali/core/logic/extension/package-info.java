/**
 * BuildPali 확장 모듈 로더 패키지.
 *
 * <p>ServiceLoader를 통해 {@link dev.buildpali.api.spi.BuildPaliExtension} 구현체를
 * 자동으로 발견하고 로드한다.</p>
 *
 * <h2>주요 클래스</h2>
 * <ul>
 *   <li>{@link dev.buildpali.core.logic.extension.ExtensionLoader} - 확장 모듈 로더</li>
 *   <li>{@link dev.buildpali.core.logic.extension.CoreServicesImpl} - CoreServices 구현체</li>
 * </ul>
 *
 * @since 0.2.0
 */
package dev.buildpali.core.logic.extension;

