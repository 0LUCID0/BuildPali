# 변경 로그 – 2025-12-30

> 최종 업데이트: 2025-12-30

코드 리팩터링 및 기능 변경 요약입니다. 주요 내용은 스레드 관리 개선과 `/bp threads` 명령 추가, BuildPaliCoreFabricMod 리팩터링, 변환/스키마틱 관련 메모입니다.

---

## 주요 변경사항

1) **ThreadManager 추가 (core.logic)**  
   - ForkJoinPool 기반 스레드 관리자. 기본 풀 크기: `max(1, CPU코어-2)`.  
   - API: `getInstance()`, `getCurrentThreads()`, `submit(Runnable)`, `resizePool(int)`(graceful shutdown).

2) **`/bp threads [count]` 명령 (platform/fabric)**  
   - 인자 없음: 현재 스레드 수 표시.  
   - count 지정: 1..하드웨어 코어 범위에서 스레드 풀 리사이즈.

3) **BuildPaliCoreFabricMod 리팩터링**  
   - 불필요한 reflection/메서드 검색 최소화.  
   - `Objects.toString` 등 표준 API 사용.  
   - 필드 불변(특히 final)화 및 `instanceof` 패턴 매칭 활용.

4) **변환/스키마틱 메모**  
   - `/bp transforms to schematic <name>` 커맨드 초안: transform → schematic 저장/백업 시나리오.  
   - 현재 schematic I/O는 `SchematicReader`, `SchematicWriter`, `BlockEntityTransformer` 경로를 사용하며, TransformRegistry/ITransform 등과 연계 필요.  
   - 구현/마이그레이션은 3dio 모듈(또는 동등한 I/O) 확인 후 진행 예정.

---

## 코드 위치
- `core/logic/src/main/java/dev/buildpali/core/logic/concurrency/ThreadManager.java`
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/ThreadsCommand.java`
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/BuildPaliCoreFabricMod.java`
- 변환/스키마틱: `core/logic/.../clipboard/schematic/*`, `core/logic/.../clipboard/transform/*`

---

## 주의/추가 작업
- `/bp threads`는 관리 목적 명령이므로 무분별한 스레드 증설을 피하고, 서버 성능에 맞춰 사용.  
- schematic 관련 마이그레이션은 3dio 모듈 상태를 먼저 확인한 뒤 진행.  
- 필요 시 관련 문서/코드 업데이트를 이어갈 것.
