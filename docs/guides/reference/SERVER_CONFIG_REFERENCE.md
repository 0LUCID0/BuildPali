# 서버 및 개인 설정 레퍼런스 (`config/buildpali-core.json`)

빌드빨리의 모든 서버 설정은 `config/buildpali-core.json`에 저장되며, OP 레벨 4 또는 `buildpali.config` 권한이 있으면 게임 안에서 `/bp system configuration <키> <값>`으로 즉시 조회·수정하고 반영할 수 있습니다. 개인 세션 설정(`fast`, `output.*`, `performance.*` 등)은 권한 없이 플레이어마다 독립적으로 바꿀 수 있습니다.

---

## 1. 서버 전역 설정 (`config/buildpali-core.json`)

### 1.1 도구 · 시선 · 언어

| 키 | 타입 | 기본값 | 범위 / 설명 |
|---|---|---|---|
| `wandItemId` | string | `"minecraft:wooden_axe"` | 기본 선택 완드 아이템 ID |
| `navWandItemId` | string | `"minecraft:compass"` | 기본 이동 나침반 아이템 ID |
| `rayTraceDistance` | double | `256.0` | 완드·원거리 클릭 시선 탐색 거리 (`16.0..1024.0` 블록) |
| `includeFluids` | boolean | `false` | 원거리 시선 탐색이 물·용암을 맞출지 여부 |
| `enableLocalization` | boolean | `true` | 클라이언트 언어별 번역 메시지 활성화 |
| `fallbackLocale` | string | `"en_us"` | 번역 키 누락 시 기본 언어 |

### 1.2 성능 · 틱 예산 · 네트워크 패킷 페이싱

| 키 | 타입 | 기본값 | 범위 / 설명 |
|---|---|---|---|
| `tickTimeBudgetMs` | int | `40` | 서버 틱당 편집 작업에 허용하는 최대 시간 (`5..45` ms; 50ms 틱의 최대 90%) |
| `maxClientChunksPerTick` | int | `64` | 틱당 관전 클라이언트에 전송하는 최대 갱신 청크 수 (`1..256`, 느린 클라이언트 자동 하한 16) |
| `maxClientBytesPerTick` | int | `1048576` (1 MiB) | 틱당 클라이언트 청크/섹션 패킷 전송 최대 바이트 (`16384..16777216`) |
| `fastEdits` | boolean | `true` | 청크 섹션 직접 기록 고속 배치 기본 활성화 여부 |
| `maxSelectionVolume` | int | `10000000` (1,000만) | 복사·선택 편집의 기본 최대 부피 제한 |
| `maxConcurrentJobs` | int | `4` | 플레이어 1명이 동시에 대기·실행할 수 있는 최대 비동기 작업 수 |
| `landProtection` | boolean | `true` | 땅 보호 모드와 연동해 보호 구역 블록을 건너뛸지 여부 |

### 1.3 기록(History) · 클립보드 저장소

| 키 | 타입 | 기본값 | 범위 / 설명 |
|---|---|---|---|
| `historyPersistenceMode` | enum | `HYBRID` | 기록 저장 방식: `MEMORY`(메모리 전용), `HYBRID`(최근 작업은 메모리, 나머지는 디스크), `DISK`(디스크 중심) |
| `historyDiskPath` | string | `"buildpali/history"` | 기록·스냅샷 디스크 저장 경로 |
| `historyMaxSize` | int | `20` | 기본 기록 보유 크기 |
| `historyMaxUndoCount` | int | `20` | 플레이어당 보관할 최대 되돌리기 단계 수 |
| `historyMaxInMemory` | int | `4` | `HYBRID` 모드에서 메모리에 유지할 최근 단계 수 (`1..1000`) |
| `historyMaxMemoryMb` | int | `32` | 기록 메모리 상한 (`4..2048` MiB) |
| `historyMaxDiskMb` | int | `1024` | 월드당 기록 디스크 상한 (`16..1048576` MiB; 스냅샷 별도 동일 한도) |
| `historyKeepDays` | int | `30` | 디스크 기록 자동 만료 일수 (`1..3650`일) |
| `clipboardMaxBlocks` | int | `500000` | 클립보드 최대 블록 수 |
| `clipboardDiskThreshold` | int | `100000` | 이 블록 수를 넘는 클립보드는 디스크로 스필(Spill) |

### 1.4 구형 설계도 매핑 · 그룹별 한도

| 키 | 타입 | 기본값 | 설명 |
|---|---|---|---|
| `unknownMappingPolicy` | enum | `WARN_AND_FALLBACK` | `.schematic` 구형 숫자 ID 매핑 실패 시 처리 정책 |
| `unknownMappingFallback` | string | `"minecraft:air"` | 매핑 실패 시 대체할 블록 ID |
| `groupLimits` | object | `{}` | 권한 그룹(`buildpali.limits.<그룹>`)별 한도 표 |

`groupLimits`의 한 줄은 그룹 이름과 그 그룹의 한도입니다. 적지 않은 한도는 서버 값을 그대로 씁니다. `maxBlocksPerEdit`은 붙여넣기, 설계도, 브러시, 숲, 재생성, 스냅샷 복원까지 모든 블록 편집에 걸리고, 넘는 편집은 아무것도 바꾸지 않습니다. 실행 취소와 다시 실행에는 걸리지 않습니다. `/bp run`, 조각 브러시, 빛·바이옴·엔티티 편집은 세지 않으므로, 막으려면 그 권한을 주지 마세요.
```json
"groupLimits": {
  "builder": { "maxBlocksPerEdit": 2000000, "maxBrushRadius": 32, "maxUndoSteps": 50, "maxJobs": 4 }
}
```
- 쓸 수 있는 한도: `maxBlocksPerEdit`(편집 한 번의 블록 수), `maxBrushRadius`, `maxShapeRadius`, `maxSearchRadius`, `maxWorkloadRadius`, `maxBiomeRadius`, `maxUndoSteps`(되돌릴 수 있는 단계), `maxJobs`(실행 중이거나 기다리는 편집 수)
- 권한 모드에서 `buildpali.limits.builder`를 허용하면 그 그룹에 듭니다. OP 레벨로는 들지 않습니다.
- 그룹이 여럿이면 한도마다 가장 큰 값을 씁니다. 그룹이 없으면 서버 값을 쓰며, 편집 한 번의 블록 수와 편집 수에는 한도가 없습니다.

---

## 2. 개인 세션 설정 (`/bp system configuration <키> [값]`)

서버 관리 권한 없이 플레이어 각자가 자기 세션의 동작과 채팅 출력량을 조절할 수 있습니다.

| 키 | 허용 값 | 설명 |
|---|---|---|
| `fast` | `on` \| `off` \| `toggle` | 내 편집의 고속 배치 모드 켜기/끄기 |
| `physics` | `on` \| `off` \| `toggle` | 배치 시 블록 물리 갱신 여부 |
| `limit` | `<블록 수>` (최대 2천만) \| `unlimited` | 개인 편집 블록 상한(실수 방지용 안전장치) |
| `timeout` | `<밀리초>` (`0..3600000`) | 내 편집 작업 제한 시간 |
| `placement` | `toggle` \| `player` \| `pos1` \| `min` \| `max` \| `world` | 도형 등 생성 명령의 기본 배치 기준점 |
| `performance.lighting` | `on` \| `off` \| `delayed` | 편집 중 조명 갱신 시점 제어 |
| `performance.neighbors` / `update` / `validation` / `entity_ai` / `all` | `on` \| `off` | 이웃 블록 갱신·모양 검증·엔티티 AI 등 배치 부작용 개별 제어 |
| `output` | `reset` | 내 출력 설정 요약 보기 또는 기본값 초기화 |
| `output.alias_expand` | `first` \| `always` \| `off` | 별칭 실행 시 정식 `/bp` 명령 표시 여부 (기본 처음 3회) |
| `output.result` | `summary` \| `verbose` \| `off` | 완료 메시지 자세함(속도 포함 등) |
| `output.progress` | `actionbar` \| `chat` \| `off` | 비동기 작업 진행률 표시 위치 |
| `output.coalesce` | `on` \| `off` \| `toggle` | 반복 완료 메시지를 액션바로 묶어 채팅 도배 방지 |
| `output.error_hints` | `on` \| `off` \| `toggle` | 명령 오류 시 허용 옵션 힌트 함께 표시 |

```bash
# 현재 전체 설정 확인
/bp system configuration

# 서버 틱 예산 조정 (OP 4 / buildpali.config)
/bp system configuration tickTimeBudgetMs 25

# 개인 출력 설정을 깔끔하게 조정
/bp system configuration output.progress actionbar
/bp system configuration output.coalesce on

# config/buildpali-core.json 및 functions.json 수동 편집 후 즉시 반영
/bp system reload
```

---

## 관련 문서

- [서버 관리 가이드](../user-guides/SERVER_ADMIN_GUIDE.md) — LuckPerms 권한 노드, 서바이벌 보호, 땅 보호 연동
- [자동화·월드·시스템 가이드](../user-guides/AUTOMATION_AND_WORLD_GUIDE.md) — 작업 큐 제어(`/bp system job`)
