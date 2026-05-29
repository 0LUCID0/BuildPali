# 개선된 크리에이티브 탭 사용 가이드

BuildPali GUI 모듈의 크리에이티브 탭이 10가지 혁신적인 기능으로 대폭 개선되었습니다.

## 📋 기능 목록

### 1. 색상 및 재질 동적 필터링 (Color & Material Picker)
스포이드나 색상 팔레트에서 특정 색을 선택하면 유사도 순으로 블록을 정렬 및 추천합니다.

**핵심 클래스**: `ColorFilterSystem`

**사용 예시**:
```java
// 빨간색 블록 찾기
List<Block> redBlocks = ColorFilterSystem.getSortedBlocksByColor(255, 0, 0, null);

// 돌 재질만 필터링
List<Block> redStones = ColorFilterSystem.getSortedBlocksByColor(
    255, 0, 0, 
    ColorFilterSystem.MaterialType.STONE
);
```

---

### 2. 건축 팔레트 프리셋 저장소 (Palette Presets)
자주 사용하는 블록 조합(10~15개)을 커스텀 슬롯에 저장하고 필요할 때 한 번에 불러옵니다.

**핵심 클래스**: `PalettePresetManager`

**사용 예시**:
```java
// 프리셋 저장
PalettePresetManager.savePreset(
    "나의 팔레트",
    Arrays.asList(block1, block2, block3),
    "설명"
);

// 프리셋 불러오기
PalettePreset preset = PalettePresetManager.getPreset("나의 팔레트");
List<Block> blocks = preset.getBlocks();
```

---

### 3. 3D 뷰포트 실시간 미리보기 (3D Model Viewport)
설치 전 블록의 3D 형태와 방향을 인벤토리 내 미니 캔버스에서 마우스 드래그로 돌려가며 확인합니다.

**핵심 클래스**: `BlockViewport3D`

**사용 예시**:
```java
BlockViewport3D viewport = new BlockViewport3D();

// 블록 렌더링
viewport.render(context, block, x, y, size);

// 마우스 드래그로 회전
viewport.startDrag(mouseX, mouseY);
viewport.updateDrag(mouseX, mouseY);
viewport.endDrag();
```

---

### 4. 블록 그라데이션 자동 생성 (Gradient Builder)
시작 블록과 끝 블록을 지정하면 두 색상 사이를 자연스럽게 이어주는 중간 블록들을 자동 계산합니다.

**핵심 클래스**: `GradientBuilder`

**사용 예시**:
```java
// 2색 그라데이션
GradientResult gradient = GradientBuilder.buildGradient(
    Blocks.WHITE_CONCRETE,
    Blocks.BLACK_CONCRETE,
    10,  // 단계 수
    null
);

// 무지개 그라데이션
GradientResult rainbow = GradientBuilder.buildCircularGradient(14, MaterialType.WOOL);
```

---

### 5. 히스토리 및 핫바 타임머신 (History & Undo)
최근 사용한 블록을 최신순으로 모아 보여주고, Ctrl+Z를 통해 핫바 상태를 이전으로 되돌립니다.

**핵심 클래스**: `BlockHistoryManager`

**사용 예시**:
```java
BlockHistoryManager history = EnhancedCreativeTabManager.getInstance().getHistoryManager();

// 블록 사용 기록
history.recordUsage(block, "placed");

// 최근 사용한 블록
List<Block> recent = history.getRecentBlocks(10);

// 핫바 실행 취소
HotbarSnapshot snapshot = history.undoHotbar();
```

---

### 6. 시각적 속성 필터 패널 (Visual Property Filter)
슬라이더, 콤보박스, 토글 UI로 빛 밝기, 폭발 저항, 재질, 불타는 여부 등을 필터링합니다.

**핵심 클래스**: `BlockPropertyFilter`

**사용 예시**:
```java
BlockPropertyFilter filter = new BlockPropertyFilter();
FilterSettings settings = filter.getSettings();

// 광원 블록만
settings.filterByLight = true;
settings.minLightLevel = 1;

// 필터 적용
filter.markDirty();
List<Block> filtered = filter.getFilteredBlocks();
```

---

### 7. 방사형 베리에이션 퀵 메뉴 (Radial Menu)
블록 우클릭으로 원형 메뉴가 펼쳐져 파생형(계단, 반블록, 담장 등)을 즉시 선택합니다.

**핵심 클래스**: `RadialVariationMenu`

**사용 예시**:
```java
RadialVariationMenu menu = EnhancedCreativeTabManager.getInstance().getRadialMenu();

// 메뉴 활성화
menu.activate(block, mouseX, mouseY);

// 선택된 블록
Block selected = menu.getSelectedBlock();
```

---

### 8. 사용자 커스텀 폴더 시스템 (Custom Collections)
나만의 폴더를 만들고 프로젝트에 필요한 블록들을 드래그 앤 드롭으로 모아둡니다.

**핵심 클래스**: `CustomCollectionManager`

**사용 예시**:
```java
// 컬렉션 생성
CustomCollectionManager.createCollection(
    "내 프로젝트",
    "성 건축용",
    "#FF5722"
);

// 블록 추가
CustomCollectionManager.addBlockToCollection("내 프로젝트", block);
```

---

### 9. 문자열 기반 팔레트 공유 (String Import/Export)
팔레트를 짧은 Base64 코드로 변환하여 다른 유저와 공유합니다.

**핵심 클래스**: `PaletteShareCodec`

**사용 예시**:
```java
// 인코딩
String code = PaletteShareCodec.encode(blockList);

// 디코딩
List<Block> blocks = PaletteShareCodec.decode(code);
```

**코드 형식**: `BPPAL:<Base64>`

---

### 10. 인게임 BlockState/NBT 실시간 에디터 (Inspector Mode)
블록을 꺼내기 전에 방향, 물빠짐, 켜짐/꺼짐 등 속성을 미리 세팅합니다.

**핵심 클래스**: `BlockStateInspector`

**사용 예시**:
```java
BlockStateInspector inspector = EnhancedCreativeTabManager.getInstance().getStateInspector();

// 블록 검사
inspector.inspect(Blocks.FURNACE);

// 속성 변경
inspector.setFacing("north");
inspector.setLit(true);

// 현재 상태
BlockState state = inspector.getCurrentState();
```

---

## 🚀 빠른 시작

### 초기화

클라이언트 초기화 시 자동으로 `EnhancedCreativeTabManager`가 초기화됩니다.

```java
EnhancedCreativeTabManager manager = EnhancedCreativeTabManager.getInstance();
```

### 통합 사용

```java
// 히스토리 접근
BlockHistoryManager history = manager.getHistoryManager();

// 속성 필터 접근
BlockPropertyFilter filter = manager.getPropertyFilter();

// 상태 인스펙터 접근
BlockStateInspector inspector = manager.getStateInspector();

// 3D 뷰포트 접근
BlockViewport3D viewport = manager.getViewport3D();

// 방사형 메뉴 접근
RadialVariationMenu radialMenu = manager.getRadialMenu();
```

---

## 💾 데이터 저장 위치

```
.minecraft/
└── buildpali/
    ├── palette_presets/    # 팔레트 프리셋
    └── collections/        # 커스텀 컬렉션
```

---

## 📝 주요 기능 조합 예시

### 예시 1: 색상 기반 건축 팔레트 만들기

```java
// 1. 빨간색 돌 블록 찾기
List<Block> redStones = ColorFilterSystem.getSortedBlocksByColor(
    180, 50, 50,
    MaterialType.STONE
);

// 2. 상위 10개를 프리셋으로 저장
List<Block> top10 = redStones.subList(0, Math.min(10, redStones.size()));
PalettePresetManager.savePreset("빨간 돌", top10, "빨간색 돌 팔레트");

// 3. 공유 코드 생성
String shareCode = PaletteShareCodec.encode(top10);
System.out.println("공유 코드: " + shareCode);
```

### 예시 2: 그라데이션 벽 만들기

```java
// 1. 흰색에서 검은색 그라데이션
GradientResult gradient = GradientBuilder.buildGradient(
    Blocks.WHITE_CONCRETE,
    Blocks.BLACK_CONCRETE,
    15,
    MaterialType.CONCRETE
);

// 2. 컬렉션에 저장
CustomCollectionManager.createCollection("그라데이션 벽", "", "#000000");
for (Block block : gradient.blocks) {
    CustomCollectionManager.addBlockToCollection("그라데이션 벽", block);
}

// 3. 사용 기록
BlockHistoryManager history = EnhancedCreativeTabManager.getInstance().getHistoryManager();
for (Block block : gradient.blocks) {
    history.recordUsage(block, "gradient");
}
```

### 예시 3: 커스텀 블록 상태로 건축하기

```java
// 1. 블록 검사
BlockStateInspector inspector = EnhancedCreativeTabManager.getInstance().getStateInspector();
inspector.inspect(Blocks.FURNACE);

// 2. 북쪽 향하도록 설정
inspector.setFacing("north");

// 3. 불 켜진 상태로
inspector.setLit(true);

// 4. 최종 상태 가져오기
BlockState customState = inspector.getCurrentState();
```

---

## 🎯 성능 최적화 팁

1. **색상 캐시**: `ColorFilterSystem`은 자동으로 색상 데이터를 캐시합니다.
2. **필터 캐시**: `BlockPropertyFilter`는 결과를 캐시하며, 설정 변경 시 `markDirty()` 호출 필요.
3. **히스토리 크기**: 기본 100개 제한, 필요시 조정 가능.
4. **핫바 스냅샷**: 최대 20개 제한.

---

## ⚠️ 주의사항

1. 프리셋은 최대 15개 블록까지 저장 가능합니다.
2. 컬렉션은 최대 50개까지 생성 가능합니다.
3. 공유 코드는 긴 팔레트의 경우 압축 버전 사용을 권장합니다.
4. BlockState 편집은 해당 블록이 지원하는 속성만 가능합니다.

---

## 🔗 관련 문서

- [STRUCTURE.md](../../../../../../docs/STRUCTURE.md) - 전체 프로젝트 구조
- [GUI 시스템 가이드](../../../../../../docs/guides/) - 기타 GUI 기능

---

**버전**: 1.0.0  
**마인크래프트**: 1.21.1 (Fabric)  
**작성일**: 2026-02-12

