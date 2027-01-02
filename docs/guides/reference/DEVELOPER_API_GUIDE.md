# 개발자 · 애드온 API 가이드 (`:api`)

빌드빨리의 `:api` 모듈(`dev.buildpali.api`)은 **MIT 라이선스**로 배포되는 순수 Java 계약 모듈입니다. Minecraft, Fabric, Netty에 전혀 의존하지 않으며 Java 8 바이트코드 호환성을 유지하므로, 어떤 라이선스의 애드온 모드라도 부담 없이 의존해 브러시·설계도 형식·패턴·마스크·편집 이벤트 리스너를 확장할 수 있습니다.

---

## 1. 모듈 의존성과 라이선스 경계

| 모듈 | 라이선스 | 플랫폼 의존 | 역할 |
|---|---|---|---|
| **`:api`** | **MIT** | 없음 (순수 Java 8) | 확장 SPI(`BuildPaliExtension`, `CoreServices`), 패턴·마스크·브러시·클립보드·기록 계약 |
| **`:core` · `:gui` · `:terrain` · `:3dio` · `:ai`** | **LGPL-3.0** | `:logic` 없음 / `:mod-*` Fabric | 구현 모듈. 외부 애드온은 가급적 `:api` SPI만 의존하는 것을 권장 |

---

## 2. 확장 모듈 진입점 (`BuildPaliExtension`)

`BuildPaliExtension`을 구현하고 `META-INF/services/dev.buildpali.api.spi.BuildPaliExtension` 파일에 구현 클래스의 전체 이름을 등록하면, 코어 시작 시 Java `ServiceLoader`가 우선순위(`getPriority()`, 낮을수록 먼저) 순서대로 자동 로드합니다.

```java
package com.example.myaddon;

import dev.buildpali.api.spi.BuildPaliExtension;
import dev.buildpali.api.spi.CoreServices;

public final class MyBuildAddon implements BuildPaliExtension {

    @Override
    public String getModuleId() {
        return "my_addon";
    }

    @Override
    public String getDisplayName() {
        return "My Build Addon";
    }

    @Override
    public void onEnable(CoreServices services) {
        // 브러시, 도형, 명령, 설계도 형식, 이벤트 리스너 등록
    }

    @Override
    public void onDisable() {
        // 종료 시 리소스 정리
    }
}
```

### `CoreServices`가 제공하는 서비스 목록

| 메서드 | 반환 타입 | 용도 |
|---|---|---|
| `getSelection(playerId)` | `SelectionAccess` | 플레이어별 선택 영역 조회·수정 |
| `getClipboard(playerId)` | `ClipboardAccess` | 플레이어별 클립보드 읽기·쓰기 |
| `getHistoryService()` | `HistoryService` | 실행 취소·다시 실행 기록 연동 |
| `createBatchQueue(worldAccess)` | `BatchQueue` | MSPT 예산을 지키는 비동기 블록 커밋 큐 생성 |
| `getCommandRegistry()` | `CommandRegistry` | `/bp` 명령 트리 등록 |
| `getBrushRegistry()` | `BrushRegistry` | 사용자 정의 브러시 등록 |
| `getShapeRegistry()` | `ShapeRegistry` | 사용자 정의 도형 등록 |
| `getScheduler()` | `Scheduler` | 메인/작업 스레드 스케줄링 |
| `getConfig()` | `ConfigAccess` | 모드 설정 읽기 |

---

## 3. 커스텀 설계도 형식 등록 (`ClipboardIO` · `ClipboardFormats`)

`:3dio` 모듈이 `.schem`, `.schematic`, `.litematic`을 등록하는 방식과 동일하게, 새 설계도 형식을 `ClipboardFormats.register(...)`로 등록하면 `/bp schematic list`, `/bp schematic load`, 에디터 설계도 브라우저가 자동으로 새 형식을 인식합니다. `/bp schematic save tower`로 클립보드를 저장할 때는 `.nbt`를 씁니다.

```java
import dev.buildpali.api.clipboard.ClipboardData;
import dev.buildpali.api.clipboard.ClipboardFormats;
import dev.buildpali.api.clipboard.ClipboardIO;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class CustomBlueprintIO implements ClipboardIO {

    @Override
    public String getFormatId() {
        return "custom_bp";
    }

    @Override
    public String getFileExtension() {
        return "mybp";
    }

    @Override
    public void write(ClipboardData data, OutputStream output) throws IOException {
        // 직렬화 구현
    }

    @Override
    public ClipboardData read(InputStream input) throws IOException {
        // 역직렬화 구현
        return null;
    }
}

// onEnable(...) 내부에서 등록:
ClipboardFormats.register(new CustomBlueprintIO());
```

읽기 전용 형식이라면 `canWrite()`를 `false`로 오버라이드하세요. 같은 확장자로 다시 등록하면 기존 형식을 교체합니다.

---

## 4. 커스텀 패턴(`Pattern`)과 마스크(`Mask`)

패턴과 마스크는 **무상태(stateless)**로 구현해야 하며, 모든 월드·난수·좌표 정보는 `PatternContext` / `MaskContext`를 통해 읽어야 합니다.

```java
import dev.buildpali.api.edit.mask.Mask;
import dev.buildpali.api.edit.mask.MaskContext;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

public final class CheckerPattern implements Pattern {
    private final Block a;
    private final Block b;

    public CheckerPattern(Block a, Block b) {
        this.a = a;
        this.b = b;
    }

    @Override
    public String getId() {
        return "checker";
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        return ((pos.getX() + pos.getY() + pos.getZ()) & 1) == 0 ? a : b;
    }
}

public final class EvenYMask implements Mask {
    @Override
    public String getId() {
        return "even_y";
    }

    @Override
    public boolean test(MaskContext ctx, BlockPos3i pos, Block currentBlock) {
        return (pos.getY() & 1) == 0;
    }
}
```

!!! warning "성능·스냅샷 계약 메서드"
    - `Pattern.readsCurrentBlock()`: `currentBlock`을 실제로 참조할 때만 `true`를 반환하세요(`false`이면 오프-스레드 계획 시 불필요한 월드 조회를 생략합니다).
    - `Pattern.readDistance()` / `Mask.readDistance()`: 이웃 블록을 읽는 경우 체비쇼프 반경을 선언하면 편집 세션이 편집 전 스냅샷을 안전하게 유지합니다.
    - `Pattern.needsAllCells()`: `exact(...)`처럼 전체 칸 목록을 모은 뒤 배분해야 하는 패턴만 `true`를 반환하세요.

---

## 5. 편집 생명주기 이벤트 수신 (`EditEvents`)

외부 로깅 모드, 보호 플러그인, 자동화 러너는 `EditEvents.addListener(...)`로 편집 시작·완료·취소·시드·섹션 직접 교체 이벤트를 구독할 수 있습니다.

```java
import dev.buildpali.api.history.EditEvents;

EditEvents.Listener listener = new EditEvents.Listener() {
    @Override
    public void started(String sourceId, String editId) {
        // 비동기 작업이 블록 쓰기를 시작할 때
    }

    @Override
    public void finished(String sourceId, String editId, EditEvents.Status status, int changed) {
        // status: RECORDED | REVERTED | EMPTY
    }

    @Override
    public void sectionReplaced(String worldName, int sx, int sy, int sz, int changedBlocks) {
        // 고속 청크 섹션 직접 교체 알림 (외부 블록 로깅 모드 연동용)
    }
};

EditEvents.addListener(listener);
// 종료 시 반드시 해제:
// EditEvents.removeListener(listener);
```

!!! note "리스너 스레드 규약"
    `EditEvents.Listener` 콜백은 편집을 마무리한 스레드에서 동기 호출되므로 무거운 I/O나 블로킹 없이 빠르게 반환해야 합니다.

---

## 관련 문서

- [기여자 가이드라인](CONTRIBUTING_GUIDE.md)
- [GitHub 저장소 아키텍처 규칙 (`docs/STRUCTURE.md`)](https://github.com/0LUCID0/BuildPali/blob/develop/docs/STRUCTURE.md)
