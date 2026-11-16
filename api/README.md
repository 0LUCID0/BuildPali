# 빌드빨리 (BuildPali) API Module (`:api`)

`dev.buildpali.api`: 모듈끼리 공유하는 순수 Java 계약(인터페이스·DTO)입니다. Minecraft와 Fabric에 의존하지 않습니다. 모든 `*:logic` 모듈은 `:api`에만 의존합니다.

각 패키지의 책임은 그 패키지의 `package-info.java`가 원본입니다. 아래는 찾아가기 위한 지도입니다.

## 패키지 지도

| 영역 | 패키지 |
|------|--------|
| 확장·서비스 | `spi`, `capabilities`, `annotations`, `platform` |
| 월드 접근 | `world`(`biome`, `geom`, `impl`), `io`, `nbt`, `identity` |
| 선택 영역 | `region`, `shape` |
| 편집 | `edit/operation`, `edit/brush`, `edit/mask`, `edit/pattern`, `concurrency` |
| 히스토리 | `history` |
| 클립보드 | `clipboard`(`impl`, `schematic`) |
| 명령 | `command/model`, `command/spi`, `command/syntax`, `command/alias`, `macro`, `preset` |
| 생성 | `terrain/noise`, `terrain/gen`, `terrain/brush`, `maze`, `object`, `materials` |
| 기타 | `math`, `msg`, `network`, `ui` |

## 의존성 규칙

- 외부 플랫폼(Minecraft, Fabric, Netty 등)에 의존하지 않습니다.
- 모든 서브모듈의 `:logic`과 `:mod-*` 모듈에서 참조할 수 있습니다.
