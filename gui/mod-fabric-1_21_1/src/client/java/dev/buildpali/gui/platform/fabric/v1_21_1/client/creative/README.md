# 개선된 크리에이티브 탭 - 10가지 핵심 기능

BuildPali GUI 모듈의 크리에이티브 탭이 다음 10가지 혁신적인 기능으로 대폭 개선되었습니다.

## 📋 목차

1. [색상 및 재질 동적 필터링](#1-색상-및-재질-동적-필터링)
2. [건축 팔레트 프리셋 저장소](#2-건축-팔레트-프리셋-저장소)
3. [3D 뷰포트 실시간 미리보기](#3-3d-뷰포트-실시간-미리보기)
4. [블록 그라데이션 자동 생성](#4-블록-그라데이션-자동-생성)
5. [히스토리 및 핫바 타임머신](#5-히스토리-및-핫바-타임머신)
6. [시각적 속성 필터 패널](#6-시각적-속성-필터-패널)
7. [방사형 베리에이션 퀵 메뉴](#7-방사형-베리에이션-퀵-메뉴)
8. [사용자 커스텀 폴더 시스템](#8-사용자-커스텀-폴더-시스템)
9. [문자열 기반 팔레트 공유](#9-문자열-기반-팔레트-공유)
10. [인게임 BlockState/NBT 실시간 에디터](#10-인게임-blockstatenbt-실시간-에디터)

---

## 1. 색상 및 재질 동적 필터링
**클래스**: `ColorFilterSystem`

### 기능 설명
스포이드나 색상 팔레트에서 특정 색을 선택하면 유사도 순으로 블록을 정렬하고 추천합니다.

### 주요 API
```java
// 색상으로 블록 검색
List<Block> blocks = ColorFilterSystem.getSortedBlocksByColor(
    red, green, blue, 
    MaterialType.STONE  // 재질 필터 (옵션)
);

// 블록의 색상 정보 가져오기
BlockColorData colorData = ColorFilterSystem.getBlockColor(block);
double similarity = colorData.getSimilarity(otherColor);
```

### 지원 재질 타입
- WOOD (나무)
- STONE (돌)
- METAL (금속)
- GLASS (유리)
- WOOL (양털)
- CONCRETE (콘크리트)
- TERRACOTTA (테라코타)
- DIRT (흙)
- SAND (모래)
- ORGANIC (유기물)

---

## 2. 건축 팔레트 프리셋 저장소
**클래스**: `PalettePresetManager`

### 기능 설명
자주 사용하는 블록 조합(10~15개)을 커스텀 슬롯에 저장하고 필요할 때 한 번에 불러옵니다.

### 주요 API
```java
// 프리셋 저장
PalettePresetManager.savePreset(
    "Medieval Stone",  // 이름
    blockList,         // 블록 리스트 (최대 15개)
    "중세 건축용 돌 팔레트"  // 설명
);

// 프리셋 불러오기
PalettePreset preset = PalettePresetManager.getPreset("Medieval Stone");
List<Block> blocks = preset.getBlocks();

// 모든 프리셋 보기
List<PalettePreset> allPresets = PalettePresetManager.getAllPresets();
```

### 기본 프리셋
- **Medieval Stone**: 중세 건축용 돌 팔레트
- **Modern Concrete**: 현대 건축용 콘크리트 팔레트
- **Nature**: 자연 지형 팔레트

---

## 3. 3D 뷰포트 실시간 미리보기
**클래스**: `BlockViewport3D`

### 기능 설명
설치 전 블록의 3D 형태와 방향을 인벤토리 내 미니 캔버스에서 마우스 드래그로 돌려가며 확인할 수 있습니다.

### 주요 API
```java
BlockViewport3D viewport = new BlockViewport3D();

// 블록 렌더링
viewport.render(context, block, x, y, size);

// 마우스 드래그로 회전
viewport.startDrag(mouseX, mouseY);
viewport.updateDrag(mouseX, mouseY);
viewport.endDrag();

// 줌 인/아웃
viewport.zoom(delta);

// 리셋
viewport.reset();
```

### 컨트롤
- **마우스 드래그**: 블록 회전
- **마우스 휠**: 줌 인/아웃
- **더블 클릭**: 뷰 리셋

---

## 4. 블록 그라데이션 자동 생성
**클래스**: `GradientBuilder`

### 기능 설명
시작 블록과 끝 블록을 지정하면 두 색상 사이를 자연스럽게 이어주는 중간 색상의 블록들을 수학적으로 자동 계산합니다.

### 주요 API
```java
// 2색 그라데이션
GradientResult gradient = GradientBuilder.buildGradient(
    startBlock, 
    endBlock, 
    10,  // 단계 수
    MaterialType.STONE  // 재질 제한 (옵션)
);

// 다중 색상 그라데이션 (3개 이상)
GradientResult multiGradient = GradientBuilder.buildMultiGradient(
    Arrays.asList(block1, block2, block3),
    20,  // 총 단계 수
    null  // 재질 제한 없음
);

// 무지개 그라데이션
GradientResult rainbow = GradientBuilder.buildCircularGradient(
    14,  // 단계 수
    MaterialType.WOOL  // 양털로 제한
);

// 밝기 기반 그라데이션 (어두움 -> 밝음)
GradientResult brightness = GradientBuilder.buildBrightnessGradient(
    MaterialType.CONCRETE,
    10
);
```

---

## 5. 히스토리 및 핫바 타임머신
**클래스**: `BlockHistoryManager`

### 기능 설명
최근 사용한 블록을 최신순으로 모아 보여주고, Ctrl+Z를 통해 실수로 날아간 핫바 상태를 이전으로 되돌립니다.

### 주요 API
```java
BlockHistoryManager history = new BlockHistoryManager();

// 블록 사용 기록
history.recordUsage(block, "placed");

// 최근 사용한 블록
List<Block> recent = history.getRecentBlocks(10);

// 핫바 스냅샷 저장
history.saveHotbarSnapshot(hotbarItems, "빌드 시작 전");

// 실행 취소/재실행
HotbarSnapshot snapshot = history.undoHotbar();  // Ctrl+Z
snapshot = history.redoHotbar();  // Ctrl+Shift+Z

// 특정 시점으로 이동
snapshot = history.jumpToSnapshot(3);
```

### 통계 기능
```java
// 가장 많이 사용한 블록
List<Block> mostUsed = history.getMostUsedBlocks(5);
```

---

## 6. 시각적 속성 필터 패널
**클래스**: `BlockPropertyFilter`

### 기능 설명
텍스트 검색 대신 슬라이더, 콤보박스, 토글 UI를 조작하여 빛 밝기, 폭발 저항, 재질, 불타는 여부 등을 직관적으로 필터링합니다.

### 주요 API
```java
BlockPropertyFilter filter = new BlockPropertyFilter();
FilterSettings settings = filter.getSettings();

// 밝기 필터
settings.filterByLight = true;
settings.minLightLevel = 10;
settings.maxLightLevel = 15;

// 폭발 저항 필터
settings.filterByBlastResistance = true;
settings.minBlastResistance = 10.0f;

// 재질 필터
settings.filterByMaterial = true;
settings.allowedMaterials.add(MaterialType.STONE);

// 속성 필터
settings.requiresTransparent = true;
settings.requiresSolid = true;

// 필터 적용
filter.markDirty();
List<Block> filtered = filter.getFilteredBlocks();
```

### 프리셋
```java
filter.applyPreset(FilterPreset.LIGHT_SOURCES);      // 광원 블록
filter.applyPreset(FilterPreset.EXPLOSION_RESISTANT); // 폭발 저항
filter.applyPreset(FilterPreset.BUILDING_BLOCKS);     // 건축용
filter.applyPreset(FilterPreset.TRANSPARENT);         // 투명 블록
```

---

## 7. 방사형 베리에이션 퀵 메뉴
**클래스**: `RadialVariationMenu`

### 기능 설명
블록을 우클릭 상태로 꾹 누르면 마우스 주변으로 원형 메뉴가 펼쳐져, 해당 블록의 파생형(계단, 반블록, 담장 등)을 즉시 선택할 수 있습니다.

### 주요 API
```java
RadialVariationMenu radialMenu = new RadialVariationMenu();

// 메뉴 활성화
radialMenu.activate(block, mouseX, mouseY);

// 선택 업데이트
radialMenu.updateSelection(mouseX, mouseY);

// 선택된 블록 가져오기
Block selected = radialMenu.getSelectedBlock();

// 메뉴 비활성화
radialMenu.deactivate();
```

### 지원 베리에이션
- Stairs (계단)
- Slab (반블록)
- Wall (담장)
- Fence (울타리)
- Fence Gate (울타리 문)
- Button (버튼)
- Pressure Plate (압력판)
- Door (문)
- Trapdoor (다락문)

---

## 8. 사용자 커스텀 폴더 시스템
**클래스**: `CustomCollectionManager`

### 기능 설명
좌측 도킹 패널에 나만의 폴더를 만들고, 진행 중인 건축 프로젝트에 필요한 블록들만 드래그 앤 드롭으로 모아둡니다.

### 주요 API
```java
// 컬렉션 생성
BlockCollection collection = CustomCollectionManager.createCollection(
    "현재 프로젝트",
    "진행 중인 성 건축",
    "#FF5722"  // 색상 (hex)
);

// 블록 추가/제거
CustomCollectionManager.addBlockToCollection("현재 프로젝트", block);
CustomCollectionManager.removeBlockFromCollection("현재 프로젝트", block);

// 컬렉션 불러오기
BlockCollection collection = CustomCollectionManager.getCollection("현재 프로젝트");
List<Block> blocks = collection.getBlocks();

// 모든 컬렉션
List<BlockCollection> all = CustomCollectionManager.getAllCollections();
```

### 기본 컬렉션
- **즐겨찾기**: 자주 사용하는 블록
- **현재 프로젝트**: 진행 중인 건축 프로젝트
- **색상 팔레트**: 색상별 블록 모음

---

## 9. 문자열 기반 팔레트 공유
**클래스**: `PaletteShareCodec`

### 기능 설명
내가 세팅한 폴더나 핫바 블록 배열을 짧은 텍스트 코드(Base64)로 내보내어 다른 유저와 복사/붙여넣기로 공유합니다.

### 주요 API
```java
// 인코딩
String code = PaletteShareCodec.encode(blockList);
String compressedCode = PaletteShareCodec.encodeCompressed(blockList);

// 디코딩
List<Block> blocks = PaletteShareCodec.decode(code);
blocks = PaletteShareCodec.decodeAuto(code);  // 자동 감지

// 유효성 검사
boolean valid = PaletteShareCodec.isValidCode(code);

// 핫바 인코딩
String hotbarCode = PaletteShareCodec.encodeItemStacks(hotbarItems);

// 컬렉션 인코딩
String collectionCode = PaletteShareCodec.encodeCollection(collection);
```

### 코드 형식
- **일반**: `BPPAL:<Base64>`
- **압축**: `BPPALC:<Base64>`

### 사용 예시
```
BPPAL:eyJ2ZXJzaW9uIjoidjEiLCJibG9ja3MiOlsibWluZWNyYWZ0OnN0b25lX2JyaWNrcyIsIm1pbmVjcmFmdDpvYWtfcGxhbmtzIl19
```

---

## 10. 인게임 BlockState/NBT 실시간 에디터
**클래스**: `BlockStateInspector`

### 기능 설명
우측 도킹 패널에서 블록을 꺼내기 전에 바라보는 방향, 물빠짐 여부, 켜짐/꺼짐 등 내부 속성을 UI 조작으로 미리 세팅합니다.

### 주요 API
```java
BlockStateInspector inspector = new BlockStateInspector();

// 블록 검사 시작
inspector.inspect(block);

// 속성 변경
inspector.setPropertyValue("facing", "north");
inspector.cyclePropertyValue("axis");  // 다음 값으로 순환

// 편의 메서드
inspector.setFacing("north");
inspector.setWaterlogged(true);
inspector.setPowered(true);
inspector.setLit(true);

// 현재 상태 가져오기
BlockState state = inspector.getCurrentState();

// NBT 편집
inspector.setNbt(customNbt);
NbtCompound nbt = inspector.getNbt();

// 프리셋 적용
inspector.applyPreset(InspectorPreset.NORTH_FACING);
inspector.applyPreset(InspectorPreset.WATERLOGGED);
```

### 지원 프리셋
- **방향**: NORTH, SOUTH, EAST, WEST, UP, DOWN
- **물 침수**: WATERLOGGED, NOT_WATERLOGGED
- **전원**: POWERED, UNPOWERED
- **불**: LIT, UNLIT

---

## 🎯 통합 관리

모든 기능은 `EnhancedCreativeTabManager`를 통해 통합 관리됩니다.

```java
// 싱글톤 인스턴스
EnhancedCreativeTabManager manager = EnhancedCreativeTabManager.getInstance();

// 초기화 (클라이언트 시작 시)
manager.initialize();

// 각 모듈 접근
BlockHistoryManager history = manager.getHistoryManager();
BlockPropertyFilter filter = manager.getPropertyFilter();
RadialVariationMenu radialMenu = manager.getRadialMenu();
BlockStateInspector inspector = manager.getStateInspector();
BlockViewport3D viewport = manager.getViewport3D();

// 상태 확인
FeatureStatus status = manager.getFeatureStatus();
System.out.println("활성 기능: " + status.getActiveCount() + "/10");

// 디버그 정보
String debugInfo = manager.getDebugInfo();
```

---

## 📁 파일 구조

```
gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/creative/
├── ColorFilterSystem.java           # 기능 1: 색상 필터
├── PalettePresetManager.java        # 기능 2: 프리셋 저장소
├── BlockViewport3D.java             # 기능 3: 3D 뷰포트
├── GradientBuilder.java             # 기능 4: 그라데이션
├── BlockHistoryManager.java         # 기능 5: 히스토리
├── BlockPropertyFilter.java         # 기능 6: 속성 필터
├── RadialVariationMenu.java         # 기능 7: 방사형 메뉴
├── CustomCollectionManager.java     # 기능 8: 커스텀 폴더
├── PaletteShareCodec.java           # 기능 9: 공유 코덱
├── BlockStateInspector.java         # 기능 10: 상태 인스펙터
└── EnhancedCreativeTabManager.java  # 통합 관리자
```

---

## 🚀 시작하기

### 1. 초기화

클라이언트 모드 초기화 시점에 다음 코드를 추가:

```java
EnhancedCreativeTabManager.getInstance().initialize();
```

### 2. 기본 사용

```java
// 색상으로 블록 찾기
List<Block> redBlocks = ColorFilterSystem.getSortedBlocksByColor(255, 0, 0, null);

// 프리셋 불러오기
PalettePreset preset = PalettePresetManager.getPreset("Medieval Stone");

// 그라데이션 생성
GradientResult gradient = GradientBuilder.buildGradient(
    Blocks.WHITE_CONCRETE, 
    Blocks.BLACK_CONCRETE, 
    10, 
    null
);

// 블록 검사
BlockStateInspector inspector = EnhancedCreativeTabManager.getInstance().getStateInspector();
inspector.inspect(Blocks.FURNACE);
inspector.setFacing("north");
inspector.setLit(true);
```

---

## 💾 데이터 저장

모든 사용자 데이터는 다음 경로에 저장됩니다:

```
.minecraft/
└── buildpali/
    ├── palette_presets/        # 팔레트 프리셋 (.txt)
    └── collections/            # 커스텀 컬렉션 (.collection)
```

---

## 🎨 향후 계획

- [ ] 색상 피커 UI 통합
- [ ] 드래그 앤 드롭 인터페이스
- [ ] 키보드 단축키 지원
- [ ] 온라인 프리셋 공유 커뮤니티
- [ ] AI 기반 블록 추천
- [ ] 실시간 협업 팔레트 편집

---

## 📝 라이선스

BuildPali 프로젝트의 일부로 동일한 라이선스를 따릅니다.

---

**제작**: BuildPali Team  
**버전**: 1.0.0  
**마인크래프트 버전**: 1.21.1 (Fabric)

