---
title: 빌드빨리 문서
hide:
  - navigation
  - toc
---

<div class="bp-hero" markdown>

<p class="bp-hero-meta"><span class="bp-hero-meta-dot" aria-hidden="true"></span>Fabric 건축 · 지형 · 객체 · AI 통합 엔진</p>

# 빌드빨리 (BuildPali)

<p class="bp-hero-lead">
수백 개의 흩어진 단축 명령 대신 <code>/bp &lt;카테고리&gt; &lt;동작&gt;</code> 한 가지 규칙으로 모든 건축 도구를 통합했습니다.
<kbd>Right Shift</kbd> 3D 에디터 GUI의 버튼·기즈모·브러시까지 똑같은 서버 권위 명령으로 실행됩니다.
</p>

<div class="bp-hero-actions" markdown>
[5분 빠른 시작](guides/user-guides/GETTING_STARTED.md){ .md-button .md-button--primary }
[에디터 GUI 둘러보기](guides/user-guides/EDITOR_GUI_GUIDE.md){ .md-button }
<span class="bp-hero-links" markdown>[전체 명령어 표](spec/COMMANDS.md) · [GitHub](https://github.com/0LUCID0/BuildPali)</span>
</div>

<div class="bp-commands"></div>

<figure class="bp-shot" markdown>
![빌드빨리 통합 에디터 GUI — 좌측 도구 작업공간, 중앙 3D 선택 상자와 기즈모, 우측 월드·작업 도크, 하단 상태바](assets/images/shot-editor-hero.png#only-dark)
![빌드빨리 통합 에디터 GUI — 좌측 도구 작업공간, 중앙 3D 선택 상자와 기즈모, 우측 월드·작업 도크, 하단 상태바](assets/images/shot-editor-hero-light.png#only-light)
<figcaption>실제 게임 안에서 실행 중인 빌드빨리 통합 에디터 GUI — 클릭하여 원본 해상도로 확대</figcaption>
</figure>

</div>

<div class="bp-stats">
  <div class="bp-stat"><strong>18</strong><span>체계적인 /bp 카테고리</span></div>
  <div class="bp-stat"><strong>1:1</strong><span>명령어 ↔ GUI 대칭</span></div>
  <div class="bp-stat"><strong>40+</strong><span>브러시 · 조형 · 생성 도구</span></div>
  <div class="bp-stat"><strong>5</strong><span>설계도 포맷 (.nbt · .schem · .litematic · .schematic · .bpobj)</span></div>
</div>

---

## 명령어와 GUI는 하나의 거울입니다 (1:1 대칭)

WorldEdit은 명령어 중심이고 화면은 선택 표시(CUI) 정도이며, Axiom은 화면 조작 중심입니다. 빌드빨리는 **명령어(`/bp`)와 에디터 GUI(`Right Shift`)가 완전히 같은 엔진을 양쪽에서 다루는 1:1 대칭 구조**입니다.

- GUI에서 누른 버튼·기즈모·브러시는 하단 상태바에 **정식 `/bp` 명령**으로 표시되며, 클릭 한 번으로 복사해 별칭·매크로·`for=` 반복으로 이어 갈 수 있습니다.
- 명령으로 만든 `$변수`·별칭·프리셋은 에디터의 **패턴 편집기와 `Ctrl+P` 명령 팔레트**에 즉시 나타납니다.

<figure class="bp-shot" markdown>
![명령어(CLI)와 에디터 GUI의 1:1 대칭 구조 다이어그램](assets/images/cli-gui-symmetry.svg)
<figcaption>클릭하여 확대 — 왼쪽 명령어(CLI)와 오른쪽 에디터 GUI가 동일한 서버 권위 엔진·권한·프리셋·분기형 기록을 공유합니다</figcaption>
</figure>

### 직접 조작해 보는 CLI ↔ GUI 1:1 미러 (애니메이션 좌측 도크)

좌측 도크의 접기/펼치기(`«` / `»`), 도구 전환(`Maze` · `Sculpt` · `Select` · `Entities`), `▸ 고급` 펼치기, 슬라이더·토글을 직접 움직여 보세요. 모든 조작이 실시간으로 정식 `/bp` 명령어에 반영됩니다.

<div class="bp-playground" data-lang="ko" data-default-tool="maze"></div>

### 실제 화면으로 보는 CLI ↔ GUI 대칭

<div class="bp-symmetry" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · 명령어</span>

**패턴 조합 및 `$변수` 저장**

```bash
# 자주 쓰는 혼합 패턴을 $wall로 저장
/bp custom arguments add wall weight(3,stone_bricks),mossy_stone_bricks,cracked_stone_bricks

# 어느 명령에서나 $wall로 재사용
/bp edit walls $wall seed=42
```

[패턴 문법 레퍼런스 →](guides/reference/PATTERNS_REFERENCE.md)
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · 패턴 편집기</span>

**상단바 팔레트 아이콘 또는 재료 칸 클릭**

<div class="bp-sym-scroll" markdown>
![패턴 편집기 화면](assets/images/shot-editor-pattern-panel.png#only-dark)
![패턴 편집기 화면](assets/images/shot-editor-pattern-panel-light.png#only-light)
</div>

블록 검색·색상/형태 필터·슬롯 1~6을 골라 `Save $`로 저장하면 채팅의 `$이름`과 즉시 공유됩니다(이미지 클릭 시 확대).
</div>
</div>

<div class="bp-symmetry bp-symmetry--panel" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · 명령어</span>

**미로 생성 및 모든 인자 1:1 대칭**

```bash
# 25×25 원형 미로 · 통로 3 · 벽 두께 1 · 높이 4 · 순환 0.15 · 시드 고정
/bp generate maze stone_bricks,mossy_stone_bricks 25 25 3 1 shape=circle height=4 width=2 loops=0.15 levels=1 up=0.02 entrances=n,s goal=gold_block path=red_carpet seed=42
```

| GUI 패널 항목 (`v More` 전체) | 대응 `/bp` 인자 |
|---|---|
| `Square / Round / Half / Quarter` | `shape=` |
| `Size (W x D)` · `Levels` | `<너비> <깊이>` · `levels=` |
| `Corridor Width` · `Wall thickness` · `Wall height` | `<통로>` · `<벽 두께>` · `height=` |
| `Doorway width` · `Loops` · `Upward from below` | `width=` · `loops=` · `up=` |
| `New seed` · `Symmetry` · `Material` | `seed=` · `/bp tool symmetry` · `<패턴>` |

[생성 가이드 (`generate`) →](guides/user-guides/GENERATE_GUIDE.md)
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · 미로 도구 (전체 인자)</span>

<div class="bp-panel-pair" markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Maze · v More 전체</span><span>스크롤 ↕</span></div>
<div class="bp-panel-scroll" markdown>
![미로 도구 전체 인자 스크롤 패널](assets/images/panel-maze-full.png#only-dark)
![미로 도구 전체 인자 스크롤 패널](assets/images/panel-maze-full-light.png#only-light)
</div>
</div>
<div markdown>
![미로 도구 전체 뷰포트 화면](assets/images/shot-maze-tool.png#only-dark)
![미로 도구 전체 뷰포트 화면](assets/images/shot-maze-tool-light.png#only-light)

좌측 패널을 아래로 스크롤해 `v More`로 펼친 **모든 미로 인자**를 확인하세요. 클릭하면 원본 해상도로 확대됩니다.
</div>
</div>
</div>
</div>

<div class="bp-symmetry bp-symmetry--panel" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · 명령어</span>

**디스플레이 · 갑옷 거치대 전체 인자 1:1 대칭**

```bash
# 블록·아이템·텍스트 디스플레이 & 갑옷 거치대 배치
/bp entity place block gold_block scale=1.5 yaw=35
/bp entity place armorstand arms=true head=0,-25,0 left_arm=-10,0,-10 right_arm=-15,0,10 left_leg=-1,0,-1 right_leg=1,0,1

# 정밀 이동 · 중심 회전 · 복제 · 초기화 · 목록 · 아이템 정리
/bp entity move @e[type=armor_stand,distance=..5] 0 0.25 0
/bp entity rotate @e[type=armor_stand,distance=..5] 22.5 y
/bp entity list 16
/bp near remove entity item 40
```

| GUI 패널 항목 (`Entities` 전체) | 대응 `/bp` 인자 |
|---|---|
| `Make` (`Block / Item / Text / Armor stand`) | `/bp entity place` (`block` · `item` · `text` · `armorstand`) |
| `Duplicate` · `Delete` · `Position` · `Turn` | `clone` · `delete` · `move` · `rotate` |
| `Show Arms` · `Head / Body / Arm / Leg` | `arms=true` · `head=` `body=` `left_arm=` 등 |
| `Reset pose` · `Nearby entities` · `Clear Dropped Items` | `reset` · `list` · `/bp near remove entity item` |

[오브젝트·엔티티 가이드 (`object` · `entity`) →](guides/user-guides/OBJECT_AND_ENTITY_GUIDE.md)
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · Entities 작업공간 (전체 인자)</span>

<div class="bp-panel-pair" markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Entities · 전체 패널</span><span>스크롤 ↕</span></div>
<div class="bp-panel-scroll" markdown>
![엔티티 작업공간 전체 인자 스크롤 패널](assets/images/panel-entity-full.png#only-dark)
![엔티티 작업공간 전체 인자 스크롤 패널](assets/images/panel-entity-full-light.png#only-light)
</div>
</div>
<div markdown>
![엔티티 작업공간 3D 기즈모 및 우측 인스펙터](assets/images/shot-entity-gizmo.png#only-dark)
![엔티티 작업공간 3D 기즈모 및 우측 인스펙터](assets/images/shot-entity-gizmo-light.png#only-light)

생성·좌표·회전·토글 5종·관절 6축·포즈 슬롯·NBT·주변 목록까지 좌측 패널을 스크롤해 전체 인자를 확인하세요.
</div>
</div>
</div>
</div>

---

## 실전 스크린샷 갤러리 (가로 스크롤 · 클릭 확대)

<div class="bp-carousel-wrap" markdown>
<div class="bp-carousel-header">
  <span class="bp-carousel-hint">좌우로 스크롤하거나 화살표로 넘겨 보세요. 이미지를 클릭하면 원본 크기로 확대됩니다.</span>
  <div class="bp-carousel-nav">
    <button type="button" class="bp-carousel-prev" aria-label="이전">‹</button>
    <button type="button" class="bp-carousel-next" aria-label="다음">›</button>
  </div>
</div>
<div class="bp-carousel" markdown>

<figure markdown>
![에디터 명령 팔레트(Ctrl+P)](assets/images/shot-editor-palette.png#only-dark)
![에디터 명령 팔레트(Ctrl+P)](assets/images/shot-editor-palette-light.png#only-light)
<figcaption><strong>명령 팔레트 (Ctrl+P)</strong> — 도구·패널·별칭 검색과 <code>/bp</code> 명령 즉시 실행</figcaption>
</figure>

<figure markdown>
![선택 도구(Box)와 고급 옵션 펼침 화면](assets/images/shot-select-tool.png#only-dark)
![선택 도구(Box)와 고급 옵션 펼침 화면](assets/images/shot-select-tool-light.png#only-light)
<figcaption><strong>selection</strong> — 좌측 <code>Box</code> 도구 <code>v More</code> 고급 옵션과 3D 선택 영역 외곽선</figcaption>
</figure>

<figure markdown>
![조각 도구(Sculpt Raise)와 브러시 반경 미리보기](assets/images/shot-sculpt-tool.png#only-dark)
![조각 도구(Sculpt Raise)와 브러시 반경 미리보기](assets/images/shot-sculpt-tool-light.png#only-light)
<figcaption><strong>near · tool</strong> — 좌측 <code>Sculpt › Raise</code> 전체 옵션과 실시간 브러시 링</figcaption>
</figure>

<figure markdown>
![Perlin 노이즈 성벽과 블루 디더 그라디언트 탑](assets/images/shot-edit-patterns.png)
<figcaption><strong>edit · mask</strong> — Perlin 풍화 성벽과 블루 디더 수직 그라디언트 쌍둥이 탑</figcaption>
</figure>

<figure markdown>
![원형 미로와 3D 도형 생성 결과](assets/images/shot-generate-shapes.png)
<figcaption><strong>generate</strong> — 원형 미로(정답 카펫)·석영 토러스·피라미드·구리 원뿔·유리 돔</figcaption>
</figure>

<figure markdown>
![주변 지형 조각과 식생 꾸미기](assets/images/shot-near-sculpt.png)
<figcaption><strong>near</strong> — 선택 영역 없이 <code>near sculpt</code>·<code>layer</code>·<code>dress</code>로 만든 언덕과 숲</figcaption>
</figure>

<figure markdown>
![클립보드 복사·회전·붙여넣기 비교](assets/images/shot-clipboard-paste.png)
<figcaption><strong>clipboard</strong> — 선택 영역 복사 후 <code>rotate 90</code>으로 옆에 회전 복제한 모습</figcaption>
</figure>

<figure markdown>
![에디터 우측 Library / Schematics 도크](assets/images/shot-editor-blueprints.png#only-dark)
![에디터 우측 Library / Schematics 도크](assets/images/shot-editor-blueprints-light.png#only-light)
<figcaption><strong>schematic · history</strong> — 우측 Library 도크의 설계도·클립보드·기록·내보내기 관리</figcaption>
</figure>

<figure markdown>
![월드 오브젝트와 디스플레이 엔티티 전시](assets/images/shot-object-entity.png)
<figcaption><strong>object · entity</strong> — 비파괴 기울임 원기둥, 블록·아이템·텍스트 디스플레이, 갑옷 거치대</figcaption>
</figure>

</div>
</div>

---

## 빌드빨리의 정체성: `/bp <카테고리> <동작>`

<figure class="bp-shot" markdown>
![빌드빨리 통합 명령 구조: /bp 카테고리 동작 인자 공통옵션](assets/images/command-anatomy.svg)
<figcaption>클릭하여 확대 — 앞 단어(카테고리)만 보면 선택·주변·생성·클립보드·오브젝트 중 어디에 작용하는지 즉시 구분됩니다</figcaption>
</figure>

---

## 나에게 맞는 시작점 고르기

<div class="grid cards" markdown>

-   :material-rocket-launch:{ .lg .middle } **처음 설치했다면**

    ---

    모듈 구성(Core·GUI·3DIO·Terrain·AI)부터 첫 선택, 채우기, 되돌리기까지 5분 안에 익힙니다.

    [:octicons-arrow-right-24: 설치 및 5분 빠른 시작](guides/user-guides/GETTING_STARTED.md)

-   :material-monitor-dashboard:{ .lg .middle } **3D 화면으로 작업하고 싶다면**

    ---

    5영역 도킹 작업 공간, CLI↔GUI 1:1 대응표, 3D 기즈모, 명령 팔레트와 단축키를 안내합니다.

    [:octicons-arrow-right-24: 에디터 GUI 가이드](guides/user-guides/EDITOR_GUI_GUIDE.md)

-   :material-swap-horizontal:{ .lg .middle } **WorldEdit · FAWE · Axiom 사용자**

    ---

    기본 탑재된 `we_compat` 묶음으로 `//set`, `/br`을 그대로 쓰거나 Axiom 화면을 매핑합니다.

    [:octicons-arrow-right-24: WorldEdit 안내](guides/user-guides/FROM_WORLDEDIT.md) · [Axiom 안내](guides/user-guides/FROM_AXIOM.md)

-   :material-robot-outline:{ .lg .middle } **AI · 로컬 LLM · MCP 연동** <small>준비 중</small>

    ---

    Ollama·LM Studio·OpenAI 기반 `/bp ai` 에이전트와 외부 AI를 연결하는 MCP 서버를 설정합니다.

    [:octicons-arrow-right-24: AI 에이전트 가이드](guides/ai/AI_AGENT_GUIDE.md)

-   :material-server-security:{ .lg .middle } **멀티플레이 서버 운영**

    ---

    LuckPerms 권한 노드, `config/buildpali-core.json` 전체 키, 땅 보호와 성능 튜닝을 확인하세요.

    [:octicons-arrow-right-24: 서버 관리](guides/user-guides/SERVER_ADMIN_GUIDE.md) · [설정 레퍼런스](guides/reference/SERVER_CONFIG_REFERENCE.md)

-   :material-code-braces:{ .lg .middle } **개발자 API · 기여자 가이드**

    ---

    MIT 라이선스 `:api` 확장 SPI와 PR·테스트·클린룸 기여 규칙을 확인하세요.

    [:octicons-arrow-right-24: 개발자 API](guides/reference/DEVELOPER_API_GUIDE.md) · [기여자 가이드라인](guides/reference/CONTRIBUTING_GUIDE.md)

</div>

---

## 18개 카테고리 전체 지도

### 1. 영역 · 편집

<div class="grid cards" markdown>

-   :material-selection-drag:{ .lg .middle } <span class="bp-cat">selection</span> **선택 영역**

    ---

    직육면체·구·원기둥·타원체·올가미·마술봉 선택, 합/교/차 연산, 영역 저장, 걷기·물·중력 물리 검사.

    [:octicons-arrow-right-24: 선택 영역 가이드](guides/user-guides/SELECTION_GUIDE.md)

-   :material-wall:{ .lg .middle } <span class="bp-cat">edit</span> <span class="bp-cat">mask</span> **선택 편집 · 패턴 · 마스크**

    ---

    채우기, 재질·형태 유지 치환, 지형 다듬기, 최소 광원 자동 배치, 수식·광석·동굴, 패턴·마스크 함수와 전역 필터.

    [:octicons-arrow-right-24: 편집 가이드](guides/user-guides/EDIT_GUIDE.md) · [패턴](guides/reference/PATTERNS_REFERENCE.md) · [마스크](guides/reference/MASKS_REFERENCE.md)

-   :material-radar:{ .lg .middle } <span class="bp-cat">near</span> **선택 없는 주변 즉시 편집**

    ---

    선택 영역 없이 내 위치 또는 `at=aim` 반경에 바로 적용하는 배수, 지형 조각 10종, 식생 꾸미기, 표지판·상태 수정.

    [:octicons-arrow-right-24: 주변 즉시 편집 가이드](guides/user-guides/NEAR_GUIDE.md)

</div>

### 2. 생성 · 도구

<div class="grid cards" markdown>

-   :material-shape-plus:{ .lg .middle } <span class="bp-cat">generate</span> **도형 · 미로 · 이미지 · 경로**

    ---

    3D 도형 9종과 비파괴 `object=true`, 다층·원형 미로, 곡선·곡면, 사진·지도 픽셀아트, 높이맵, 나무·바닐라 구조물.

    [:octicons-arrow-right-24: 생성 가이드](guides/user-guides/GENERATE_GUIDE.md)

-   :material-brush:{ .lg .middle } <span class="bp-cat">tool</span> **브러시 · 완드 · 대칭**

    ---

    손에 든 아이템에 40종 이상의 브러시·완드·명령 도구 연결, 좌/우클릭 분리, 휠 동작, 대칭 축 반복.

    [:octicons-arrow-right-24: 브러시·도구 가이드](guides/user-guides/BRUSH_GUIDE.md)

</div>

### 3. 복사 · 설계도 · 객체 · 엔티티

<div class="grid cards" markdown>

-   :material-content-copy:{ .lg .middle } <span class="bp-cat">clipboard</span> **클립보드**

    ---

    엔티티 포함 복사·잘라내기·지연 복사, 유령 미리보기 붙여넣기, 회전·반전·배율 조정, 플레이어 간 공유.

    [:octicons-arrow-right-24: 클립보드 가이드](guides/user-guides/CLIPBOARD_GUIDE.md)

-   :material-file-cad:{ .lg .middle } <span class="bp-cat">schematic</span> <span class="bp-cat">history</span> **설계도 · 기록**

    ---

    `.nbt`·`.schem`·`.litematic`·`.bpobj` 입출력, 공유 코드, 시공 검증, 분기형·멀티플레이 안전 되돌리기와 스냅샷·롤백.

    [:octicons-arrow-right-24: 설계도·기록 가이드](guides/user-guides/SCHEMATIC_AND_HISTORY_GUIDE.md)

-   :material-pine-tree:{ .lg .middle } <span class="bp-cat">object</span> <span class="bp-cat">entity</span> **월드 객체화 · 디스플레이**

    ---

    땅을 남긴 채 나무·건물 자동 분리, 자유 각도 회전·수종 교체, 블록·아이템·글자 디스플레이와 갑옷 거치대 제어.

    [:octicons-arrow-right-24: 오브젝트·엔티티 가이드](guides/user-guides/OBJECT_AND_ENTITY_GUIDE.md)

</div>

### 4. 자동화 · 월드 · 이동 · AI · 레퍼런스

<div class="grid cards" markdown>

-   :material-script-text-outline:{ .lg .middle } <span class="bp-cat">custom</span> <span class="bp-cat">run</span> **별칭 · 매크로 · 바닐라 연동**

    ---

    타입 인자 별칭, `$변수`, 작업 녹화 매크로, 프리셋 팩 공유, `/bp run`으로 바닐라·타 모드 명령 되돌리기.

    [:octicons-arrow-right-24: 자동화·월드 가이드](guides/user-guides/AUTOMATION_AND_WORLD_GUIDE.md) · [수식·함수](guides/reference/EXPRESSIONS_REFERENCE.md)

-   :material-earth:{ .lg .middle } <span class="bp-cat">world</span> <span class="bp-cat">navigate</span> <span class="bp-cat">system</span> **월드 · 이동 · 작업 제어**

    ---

    청크 조명 재계산·사전 생성, 벽 통과·층 이동과 나침반, 비동기 작업 큐 일시정지/취소, 고속 모드·출력 제어.

    [:octicons-arrow-right-24: 자동화·월드 가이드](guides/user-guides/AUTOMATION_AND_WORLD_GUIDE.md#3-월드-관리-bp-world)

-   :material-console:{ .lg .middle } <span class="bp-cat">ai</span> **AI 에이전트 · MCP 서버** <small>준비 중</small>

    ---

    로컬 LLM(Ollama·LM Studio)과 클라우드 모델로 건축 계획·승인 실행, 다단계 플래너, 외부 AI MCP 연동.

    [:octicons-arrow-right-24: AI 에이전트 가이드](guides/ai/AI_AGENT_GUIDE.md)

-   :material-help-circle-outline:{ .lg .middle } <span class="bp-cat">help</span> **레퍼런스 · FAQ**

    ---

    전체 명령어 트리 표, 통합 FAQ, WorldEdit·FAWE·Axiom 기능 비교표와 성능 벤치마크.

    [:octicons-arrow-right-24: 전체 명령어 표](spec/COMMANDS.md) · [FAQ](guides/reference/FAQ.md) · [기능 비교](FEATURE_COMPARISON.md)

</div>

---

> **명칭 안내**: 한글 공식 명칭은 **"빌드빨리"**이며, 영문 명칭 **`BuildPali`**는 발음과 명령어 표기를 위해 '빨리'를 `Pali`로 의역한 이름입니다. 개발자용 아키텍처·명세 문서는 [GitHub 저장소 문서 색인](https://github.com/0LUCID0/BuildPali/blob/develop/docs/README.md)을 참고하세요.
