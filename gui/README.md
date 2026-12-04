# 빌드빨리 (BuildPali) GUI 모듈 패키지 지도

클라이언트 에디터(Dear ImGui) 모듈의 패키지 지도입니다. 패키지마다 맡는 일과 경계는 그 패키지의 `package-info.java`에, 파일마다 무엇인지는 [파일 지도](../docs/files/gui.md)에 있습니다(둘 다 원본은 코드, AGENT.md "Docs"). 이 문서에는 패키지 이름과 묶음만 둡니다.

화면 구조와 목표는 [GUI 화면 명세](../docs/guides/gui-development/GUI_SCREEN_SPEC.md)를 따릅니다.

## 모듈

| 모듈 | 내용 |
|---|---|
| `gui/common` | Minecraft·로더 타입이 없는 에디터 보조 코드(배치·색 계산, 검색, 토스트, 매크로). 헤드리스 단위 테스트 |
| `gui/mod-fabric-1_21_1` | Fabric 1.21.1 클라이언트 모드: ImGui 에디터, 뷰포트 오버레이, 입력, 게임 내 하네스 |
| `gui/mod-forge-1_21_1` | Forge 포트 골격(지원 대상 아님) |

## `gui/mod-fabric-1_21_1` 패키지

경로는 `src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/` 아래입니다.

| 묶음 | 패키지 |
|---|---|
| 에디터 화면 | `screen`, `screen.activity`, `screen.color`, `screen.command`, `screen.dock`, `screen.modal`, `screen.palette`, `screen.settings` |
| ImGui | `imgui`, `imgui.panels` |
| 도구와 편집 | `tool`, `gizmo`, `deform`, `pattern`, `creative`, `panel`, `panel.properties` |
| 입력 | `input`, `input.inventory`, `focus`, `contextmenu`, `autocomplete` |
| 뷰포트 그리기 | `render`, `render.creative`, `render.inventory`, `hud`, `ui` |
| 카메라·배치 | `camera`, `layout`, `dock`, `docking`, `tab` |
| 상태·설정 | `state`, `config`, `lifecycle`, `i18n` |
| AI·채팅 | `ai`, `ai.project`, `chat`, `vlm` |
| 그 밖의 기능 | `inventory`, `io`, `menu`, `tutorial`, `validation` |
| 게임 연결 | `mixin`, `accessor` |
| 성능·도우미 | `performance`, `pool`, `util` |
| 게임 내 하네스 | `util.testing`, `util.testing.bench`, `util.testing.cases.core`, `util.testing.cases.system`, `util.testing.cases.tools`, `util.testing.cases.ui` |

`src/client/java/dev/buildpali/gui/` 바로 아래의 `fabric`(진입점), `integration`(서버로 보내는 `/bp` 명령과 패킷)도 이 모듈에 속합니다.
