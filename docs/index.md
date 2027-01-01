---
hide:
  - navigation
  - toc
---

<div class="bp-hero" markdown>

<span class="bp-hero-eyebrow">:material-cube-scan: Fabric 건축 · 지형 · 객체 · AI 통합 모드</span>

# 빌드빨리 (BuildPali)

<p class="bp-hero-lead">
수백 개의 흩어진 단축 명령 대신 <code>/bp &lt;카테고리&gt; &lt;동작&gt;</code> 한 가지 규칙으로 모든 건축 도구를 통합했습니다.
<code>Right Shift</code> 3D 에디터 GUI의 버튼·기즈모·브러시까지 똑같은 서버 권위 명령으로 실행됩니다.
</p>

<div class="bp-hero-actions" markdown>
[:material-rocket-launch: 5분 빠른 시작](guides/user-guides/GETTING_STARTED.md){ .md-button .md-button--primary }
[:material-monitor-dashboard: 에디터 GUI 둘러보기](guides/user-guides/EDITOR_GUI_GUIDE.md){ .md-button }
[:fontawesome-brands-github: GitHub](https://github.com/0LUCID0/BuildPali){ .md-button }
</div>

<figure class="bp-shot" markdown>
![빌드빨리 통합 에디터 GUI — 좌측 도구 작업공간, 중앙 3D 선택 상자와 기즈모, 우측 월드·작업 도크, 하단 상태바](assets/images/shot-editor-hero.png)
<figcaption>실제 게임 안에서 실행 중인 빌드빨리 통합 에디터 GUI — 선택 상자, 3축 이동·회전 기즈모, 뷰포트 선택 바, 명령 팔레트(Ctrl+P)</figcaption>
</figure>

</div>

<div class="bp-stats">
  <div class="bp-stat"><strong>18개</strong><span>체계적인 /bp 카테고리</span></div>
  <div class="bp-stat"><strong>1 : 1</strong><span>GUI ↔ 명령어 완전 동기화</span></div>
  <div class="bp-stat"><strong>40+</strong><span>브러시 · 조형 · 생성 도구</span></div>
  <div class="bp-stat"><strong>5종</strong><span>.nbt · .schem · .litematic · .schematic · .bpobj</span></div>
</div>

---

## 나에게 맞는 시작점 고르기

<div class="grid cards" markdown>

-   :material-rocket-launch:{ .lg .middle } **처음 설치했다면**

    ---

    모듈 구성(Core·GUI·3DIO·Terrain·AI)부터 첫 선택, 채우기, 되돌리기까지 5분 안에 익힙니다.

    [:octicons-arrow-right-24: 설치 및 5분 빠른 시작](guides/user-guides/GETTING_STARTED.md)

-   :material-monitor-dashboard:{ .lg .middle } **3D 화면으로 작업하고 싶다면**

    ---

    5영역 도킹 작업 공간, 3D 기즈모, 단면 보기, 명령 팔레트, 단축키와 테마 설정을 안내합니다.

    [:octicons-arrow-right-24: 에디터 GUI 가이드](guides/user-guides/EDITOR_GUI_GUIDE.md)

-   :material-swap-horizontal:{ .lg .middle } **WorldEdit · FAWE 사용자라면**

    ---

    기본 탑재된 `we_compat` 묶음 덕분에 `//set`, `//copy`, `/br`을 첫날부터 그대로 사용할 수 있습니다.

    [:octicons-arrow-right-24: WorldEdit·FAWE에서 오기](guides/user-guides/FROM_WORLDEDIT.md)

-   :material-cube-outline:{ .lg .middle } **Axiom 사용자라면**

    ---

    에디터 화면·도구 대응표와 GUI 조작을 명령·매크로로 이어 가는 빌드빨리만의 차이를 정리했습니다.

    [:octicons-arrow-right-24: Axiom에서 오기](guides/user-guides/FROM_AXIOM.md)

-   :material-robot-outline:{ .lg .middle } **AI · 로컬 LLM · MCP 연동**

    ---

    Ollama·LM Studio·OpenAI 기반 `/bp ai` 에이전트와 외부 AI를 연결하는 MCP 서버를 설정합니다.

    [:octicons-arrow-right-24: AI 에이전트 가이드](guides/ai/AI_AGENT_GUIDE.md)

-   :material-server-security:{ .lg .middle } **멀티플레이 서버 관리자라면**

    ---

    LuckPerms 권한 노드, 서바이벌 보호, 땅 보호 연동, 작업량 제한과 성능 튜닝을 확인하세요.

    [:octicons-arrow-right-24: 서버 관리 가이드](guides/user-guides/SERVER_ADMIN_GUIDE.md)

</div>

---

## 빌드빨리의 정체성: 카테고리 중심 문법

이름 수백 개를 외우는 대신 **카테고리 이름 하나**로 대상과 범위를 구분합니다. `selection sphere`는 구 모양 선택, `generate sphere`는 구 짓기, `edit rotate`는 제자리 회전, `clipboard rotate`는 클립보드 회전입니다.

<figure class="bp-shot" markdown>
![빌드빨리 통합 명령 구조: /bp 카테고리 동작 인자 공통옵션](assets/images/command-anatomy.svg)
<figcaption>모든 명령이 같은 문법 규칙을 따르며, 에디터 GUI에서 누른 동작도 동일한 정식 명령으로 실행·기록됩니다</figcaption>
</figure>

---

## 실전 결과물 미리보기

아래 장면들은 모두 빌드빨리의 단일 명령 또는 몇 줄의 카테고리 명령으로 실제 월드에 생성한 결과입니다.

<div class="bp-gallery" markdown>

<figure markdown>
![패턴과 그라디언트 편집 결과](assets/images/shot-edit-patterns.png)
<figcaption><strong>edit · mask</strong> — Perlin 노이즈 석조 벽과 수직 블루 디더 그라디언트 탑 (<a href="guides/user-guides/EDIT_GUIDE/">편집 가이드</a>)</figcaption>
</figure>

<figure markdown>
![도형과 원형 미로 생성 결과](assets/images/shot-generate-shapes.png)
<figcaption><strong>generate</strong> — 원형 미로(정답 카펫)·석영 토러스·피라미드·구리 원뿔·유리 돔 (<a href="guides/user-guides/GENERATE_GUIDE/">생성 가이드</a>)</figcaption>
</figure>

<figure markdown>
![주변 지형 조각과 식생 꾸미기 결과](assets/images/shot-near-sculpt.png)
<figcaption><strong>near</strong> — 선택 영역 없이 <code>near sculpt</code>·<code>layer</code>·<code>dress</code>로 만든 언덕 (<a href="guides/user-guides/NEAR_GUIDE/">주변 편집 가이드</a>)</figcaption>
</figure>

<figure markdown>
![월드 오브젝트와 디스플레이 엔티티 결과](assets/images/shot-object-entity.png)
<figcaption><strong>object · entity</strong> — 비파괴 기울임 원기둥, 블록 디스플레이, 갑옷 거치대 (<a href="guides/user-guides/OBJECT_AND_ENTITY_GUIDE/">오브젝트·엔티티 가이드</a>)</figcaption>
</figure>

</div>

---

## 18개 카테고리 전체 지도

원하는 작업 영역의 카드를 클릭하면 실전 레시피, 옵션 표, CLI↔GUI 대응을 포함한 전용 가이드로 이동합니다.

### 1. 영역 · 편집

<div class="grid cards" markdown>

-   :material-selection-drag:{ .lg .middle } <span class="bp-cat">selection</span> **선택 영역**

    ---

    직육면체·구·원기둥·타원체·올가미·마술봉 선택, 합/교/차 연산, 영역 저장, 걷기·물·중력 물리 검사.

    [:octicons-arrow-right-24: 선택 영역 가이드](guides/user-guides/SELECTION_GUIDE.md)

-   :material-wall:{ .lg .middle } <span class="bp-cat">edit</span> <span class="bp-cat">mask</span> **선택 편집 · 패턴 · 마스크**

    ---

    채우기, 재질·형태 유지 치환, 지형 다듬기, 최소 광원 자동 배치, 수식·광석·동굴, 패턴·마스크 함수와 전역 필터.

    [:octicons-arrow-right-24: 편집·패턴·마스크 가이드](guides/user-guides/EDIT_GUIDE.md)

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

### 4. 자동화 · 월드 · 이동 · AI · 시스템

<div class="grid cards" markdown>

-   :material-script-text-outline:{ .lg .middle } <span class="bp-cat">custom</span> <span class="bp-cat">run</span> **별칭 · 매크로 · 바닐라 연동**

    ---

    타입 인자 별칭, `$변수`, 작업 녹화 매크로, 프리셋 팩 공유, 바닐라·타 모드 명령 되돌리기 통합.

    [:octicons-arrow-right-24: 자동화·월드 가이드](guides/user-guides/AUTOMATION_AND_WORLD_GUIDE.md)

-   :material-earth:{ .lg .middle } <span class="bp-cat">world</span> <span class="bp-cat">navigate</span> <span class="bp-cat">system</span> **월드 · 이동 · 작업 제어**

    ---

    청크 조명 재계산·사전 생성, 벽 통과·층 이동과 나침반, 비동기 작업 큐 일시정지/취소, 고속 모드·출력 제어.

    [:octicons-arrow-right-24: 자동화·월드 가이드](guides/user-guides/AUTOMATION_AND_WORLD_GUIDE.md#월드-관리-bp-world)

-   :material-creation:{ .lg .middle } <span class="bp-cat">ai</span> **AI 에이전트 · MCP 서버**

    ---

    로컬 LLM(Ollama·LM Studio)과 클라우드 모델로 건축 계획·승인 실행, 다단계 플래너, 외부 AI MCP 연동.

    [:octicons-arrow-right-24: AI 에이전트 가이드](guides/ai/AI_AGENT_GUIDE.md)

-   :material-book-open-variant:{ .lg .middle } <span class="bp-cat">help</span> **명령어 레퍼런스 · 비교**

    ---

    게임 안 `/bp help`, 전체 명령어 트리 표, WorldEdit·FAWE·Axiom 기능 비교표와 성능 벤치마크.

    [:octicons-arrow-right-24: 전체 명령어 표](spec/COMMANDS.md) · [기능 비교](FEATURE_COMPARISON.md)

</div>

---

> **명칭 안내**: 한글 공식 명칭은 **"빌드빨리"**이며, 영문 명칭 **`BuildPali`**는 발음과 명령어 표기를 위해 '빨리'를 `Pali`로 의역한 이름입니다. 개발자용 아키텍처·명세 문서는 [GitHub 저장소 문서 색인](https://github.com/0LUCID0/BuildPali/blob/develop/docs/README.md)을 참고하세요.
