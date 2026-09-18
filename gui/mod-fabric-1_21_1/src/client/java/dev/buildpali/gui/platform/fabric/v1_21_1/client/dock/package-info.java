/**
 * Package {@code dev.buildpali.gui.platform.fabric.v1_21_1.client.dock}.
 *
 * <h2>🧭 Architectural Scope & Role</h2>
 * <p>이 패키지는 BuildPali 메인 에디터 화면({@code BuildPaliOwoMainScreen})의
 * 4대 주요 영역({@code HEADER_BAR}, {@code LEFT_DOCK}, {@code VIEWPORT}, {@code RIGHT_DOCK}) 판정,
 * 정규 도크 배치 매핑, 그리고 탭/패널의 영속적 레이아웃 저장 및 복원을 전담합니다.</p>
 *
 * <h3>주요 구성 요소:</h3>
 * <ul>
 *   <li>{@link dev.buildpali.gui.platform.fabric.v1_21_1.client.dock.DockZoneManager}:
 *       화면 좌표 기반 영역 히트테스트, 정규 도크 타입 매핑({@code LEFT_CANONICAL_TYPES}, {@code RIGHT_CANONICAL_TYPES}),
 *       양방향 영역 순환 알고리즘({@code cycleZone}).</li>
 *   <li>{@link dev.buildpali.gui.platform.fabric.v1_21_1.client.dock.DockLayoutStore}:
 *       JSON 및 설정 파일 기반 좌/우측 도크 패널 활성화 상태, 순서 및 너비 영속화, 패널 타입 별칭 파서.</li>
 * </ul>
 *
 * <h3>⚠️ 구분 주의:</h3>
 * <p>본 {@code dock} 패키지는 메인 owo-ui UI 트리의 표준 고정/확장 도크 시스템을 관리합니다.
 * 반면 {@code dev.buildpali.gui.platform.fabric.v1_21_1.client.docking} 패키지는
 * 3D 뷰포트 위의 플로팅 캔버스 윈도우 및 드래그 분할 엔진을 담당하는 별개의 서브시스템입니다.</p>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.dock;
