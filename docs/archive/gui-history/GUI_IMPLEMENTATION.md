# BuildPali GUI 모듈 구현 가이드

> **최종 업데이트**: 2026-05-28  
> **상태**: ✅ 초기 구현 완료 (빌드 성공)

## 📋 개요

BuildPali GUI 모듈은 모든 핵심 기능을 직관적인 탭 기반 그래픽 인터페이스로 제공합니다.

### 특징

- 🎨 **탭 기반 인터페이스**: 6개의 주요 기능을 탭으로 구분
- 🎯 **직관적인 컨트롤**: 슬라이더, 드롭다운, 텍스트 입력 등 위젯 지원
- 🔗 **명령어 자동 변환**: GUI 액션 → BuildPali 명령어 자동 변환
- ⌨️ **키보드 단축키**: 기본 `B` 키로 GUI 토글

---

## 🏗️ 아키텍처

```
GUI 계층
├── GuiManager                      # 중앙 관리자
├── MainGuiScreen                   # 메인 화면 (탭 관리)
│   └── BasePanel (추상 클래스)
│       ├── ShapePanel              # 도형 생성
│       ├── SelectionPanel          # 선택 도구
│       ├── ClipboardPanel          # 클립보드
│       ├── HistoryPanel            # 히스토리
│       ├── AiPanel                 # AI 어시스턴트
│       └── SettingsPanel           # 설정
│
├── 위젯 계층
│   ├── GuiWidget (인터페이스)
│   └── 구체적 위젯들
│       ├── LabelWidget             # 텍스트 라벨
│       ├── SliderWidget            # 슬라이더
│       ├── DropdownWidget          # 드롭다운
│       ├── TextInputWidget         # 텍스트 입력
│       ├── TextAreaWidget          # 다중행 텍스트
│       ├── ButtonWidget            # 버튼
│       ├── ToggleWidget            # 토글/체크박스
│       └── ScrollableListWidget    # 스크롤 리스트
│
└── 통합 계층
    ├── GuiEventHandler             # Fabric 이벤트
    ├── GuiClientInitializer        # 클라이언트 진입점
    └── CommandBuilder              # GUI → 명령어 변환
```

---

## 🎯 각 탭 기능

### 1. 도형 생성 (Shape Panel)

**기능:**
- 도형 타입 선택 (구, 원기둥, 원뿔, 피라미드, 토러스 등)
- 블록 재질 선택
- 반경/높이 슬라이더 조정
- 미리보기 및 적용

**명령어 예시:**
```
/bp shape sphere stone 10
/bp shape cylinder glass 15 30
/bp shape pyramid gold_block 20
```

---

## 🎮 사용 방법

### 1. GUI 열기

**방법 1: 키보드 단축키**
```
기본 키: B
```

**방법 2: 게임 설정에서 변경**
- Controls → 검색 "BuildPali"
- "Open BuildPali GUI" 키 변경

---

## 🔌 플랫폼 통합

### Fabric 클라이언트 초기화

```java
// GuiClientInitializer.java
@Environment(EnvType.CLIENT)
public class GuiClientInitializer implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        GuiManager.initialize(MinecraftClient.getInstance());
        GuiEventHandler.initialize();
    }
}
```

### fabric.mod.json 설정

```json
{
  "entrypoints": {
    "client": [
      "dev.buildpali.gui.fabric.GuiClientInitializer"
    ]
  }
}
```

---

## 🔗 명령어 변환 시스템

GUI 액션이 자동으로 BuildPali 명령어로 변환됩니다:

### CommandBuilder의 역할

```java
// 예: ShapePanel의 "적용" 버튼
CommandBuilder.sendShapeCommand("sphere", "stone", 10.0, 0);

// 변환 결과
/bp shape sphere stone 10.0
```

### 지원하는 명령어들

| 액션 | 명령어 | 예시 |
|------|--------|------|
| 도형 생성 | `shape` | `/bp shape sphere stone 10` |
| 선택 | `sel wand` | `/bp sel wand` |
| 선택 확대 | `sel expand` | `/bp sel expand 5` |
| 복사 | `clip copy` | `/bp clip copy` |
| 붙여넣기 | `clip paste` | `/bp clip paste` |
| 회전 | `clip rotate` | `/bp clip rotate 90` |
| 실행 취소 | `history undo` | `/bp history undo` |
| 다시 실행 | `history redo` | `/bp history redo` |
| AI | `ai agent` | `/bp ai agent "프롬프트" "style=modern"` |

---

## 📦 파일 구조

```
gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/
├── GuiManager.java                 # 중앙 관리자
├── MainGuiScreen.java              # 메인 화면
├── BasePanel.java                  # 패널 기본 클래스
├── GuiWidget.java                  # 위젯 인터페이스
│
├── panels/                         # 각 탭 패널
│   ├── ShapePanel.java
│   ├── SelectionPanel.java
│   ├── ClipboardPanel.java
│   ├── HistoryPanel.java
│   ├── AiPanel.java
│   └── SettingsPanel.java
│
├── widgets/                        # 위젯 구현
│   ├── LabelWidget.java
│   ├── SliderWidget.java
│   ├── DropdownWidget.java
│   ├── TextInputWidget.java
│   ├── TextAreaWidget.java
│   ├── ButtonWidget.java
│   ├── ToggleWidget.java
│   └── ScrollableListWidget.java
│
├── fabric/                         # Fabric 통합
│   ├── GuiEventHandler.java
│   └── GuiClientInitializer.java
│
└── integration/                    # 명령어 시스템
    └── CommandBuilder.java
```

---

**작성자**: BuildPali 개발팀  
**최종 업데이트**: 2026-05-28 (Phase 4 시작)

