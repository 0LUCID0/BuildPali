# 에디터 GUI 가이드 (CLI ↔ GUI 1:1 대칭)

빌드빨리(BuildPali) 에디터는 마인크래프트 안에서 마우스와 3D 기즈모로 건축하되, **모든 화면 조작이 서버의 정식 `/bp` 명령과 1:1로 대칭되도록 설계**된 통합 작업 공간입니다.

<figure class="bp-shot" markdown>
![빌드빨리 에디터 GUI 실제 실행 화면](../../assets/images/shot-editor-hero.png#only-dark)
![빌드빨리 에디터 GUI 실제 실행 화면](../../assets/images/shot-editor-hero-light.png#only-light)
<figcaption>클릭하여 확대 — 좌측 도구·재료 도크, 중앙 선택 상자와 3축 기즈모, 뷰포트 선택 바, 우측 월드·작업 도크, 하단 상태바</figcaption>
</figure>

---

## 1. 명령어와 GUI의 1:1 대칭 원리

### 직접 조작해 보는 애니메이션 좌측 도크 + 실시간 `/bp` 미러

실제 에디터처럼 좌측 도크를 접고 펼치거나(`«` / `»`), 도구 탭과 `▸ 고급` 펼치기, 슬라이더·토글을 조작하면 대응하는 정식 `/bp` 명령어 토큰이 즉시 강조됩니다.

<div class="bp-playground" data-lang="ko" data-default-tool="maze"></div>

<figure class="bp-shot" markdown>
![명령어(CLI)와 에디터 GUI의 1:1 대칭 구조](../../assets/images/cli-gui-symmetry.svg)
<figcaption>클릭하여 확대 — 에디터의 버튼·슬라이더·기즈모는 별도 치트 경로가 아니라 정식 <code>/bp</code> 명령을 실행하며, 하단 상태바에서 그대로 복사해 재사용할 수 있습니다</figcaption>
</figure>

| GUI에서 한 일 | 하단 상태바·서버로 가는 정식 `/bp` 명령 | 반대로 CLI에서 만든 것이 GUI에 나타나는 곳 |
|---|---|---|
| 상자 선택 드래그 · 면 끌기 | `/bp selection pos1` · `pos2` · `expand` | `/bp selection sphere`·`connected` 결과가 뷰포트 외곽선으로 즉시 표시 |
| 뷰포트 선택 바 **채우기 / 벽 / 바꾸기 / 속 비우기** | `/bp edit set` · `walls` · `replace` · `hollow` | `/bp mask set` 전역 마스크가 하단 상태바 마스크 위젯에 동기화 |
| **기즈모 이동 / 회전 / 반전** | `/bp edit move` · `rotate` · `flip` | `/bp object scan` 결과가 우측 오브젝트 패널 목록에 즉시 표시 |
| **패턴 편집기** `Save $` 저장 | `/bp custom arguments add <이름> <패턴>` | `/bp custom arguments add`로 만든 `$변수`를 재료 칸에서 바로 입력·호출 |
| **미로 도구** `Generate maze` 클릭 | `/bp edit maze` / `/bp generate maze` | `seed=`가 고정된 미리보기와 서버 생성 결과가 100% 일치 |
| **Entities 탭** 배치·슬라이더·기즈모 | `/bp entity place` · `move` · `rotate` · `scale` | `/bp entity place`로 놓은 디스플레이가 좌측 `Nearby entities` 목록에 즉시 표시 |
| **Library 도크** 저장·불러오기·내보내기 | `/bp schematic save` · `load` · `export` | `/bp clipboard copy`·`/bp schematic load`가 유령 블록 미리보기 갱신 |
| **상단바 Undo / Redo** (++ctrl+z++ / ++ctrl+y++) | `/bp history undo` · `redo` | 채팅에서 실행한 명령도 에디터 ++ctrl+z++ 한 번으로 되돌리기 |
| **명령 팔레트** (++ctrl+p++) | `/`로 시작하면 임의 `/bp` 명령 즉시 실행 | `/bp custom alias add` 사용자 별칭이 명령 팔레트 검색 결과에 자동 등록 |

---

## 2. 에디터 열기·닫기와 기본 조작

| 동작 | 기본 키 | 비고 |
|---|---|---|
| 에디터 열기 / 닫기 | ++rshift++ | Axiom과 함께 설치 시 ++b++로 자동 전환. ++esc++로도 닫힘 |
| 명령으로 열기 | `/bp system gui open` | 특정 화면을 지정해 열 수도 있음 |
| 에디터 튜토리얼 | `/bp system gui tutorial` | 게임 안에서 단계별 안내 실행 |
| 명령 팔레트 검색 | ++ctrl+p++ | 패널·도구·동작·사용자 별칭·`/bp` 명령 즉시 실행 |
| 시점 회전 / 도구 적용 | 왼쪽 드래그 / 오른쪽 클릭 | 설정 › 카메라 및 시점에서 조작 방식 전환·좌우 반전 가능 |
| 카메라 이동 | ++w++ ++a++ ++s++ ++d++ · ++space++ · ++shift++ | 편집 카메라를 움직이면 주변 청크도 함께 로드 |
| 실행 취소 / 다시 실행 | ++ctrl+z++ / ++ctrl+y++ | 에디터 밖과 동일한 `/bp history` 기록 공유 |
| 복사 / 잘라내기 / 붙여넣기 | ++ctrl+c++ / ++ctrl+x++ / ++ctrl+v++ | 붙여넣기는 유령 블록 미리보기를 띄우고, 클릭하면 놓임 |
| 클립보드 회전 / 반전 | ++ctrl+r++ / ++ctrl+f++ | 설정에서 단축키를 용도별로 변경 가능 |

!!! note "권한과 게임 모드"
    멀티플레이에서는 `buildpali.editor` 권한(기본 OP 레벨 2)이 필요하며, 크리에이티브·관전 모드에서 열립니다. 권한이 없는 기능 버튼은 잠금 상태로 표시됩니다.

---

## 3. 화면 구성 — 다섯 영역과 스크롤 가능한 패널 미리보기

에디터는 **기능 하나가 한 자리에만 놓이는 원칙**으로 다섯 영역이 나뉘어 있습니다.

<figure class="bp-scroll-frame" markdown>
<div class="bp-scroll-frame-bar">
  <span>5영역 작업 공간 배치도 (상단바 · 좌측 도크 · 뷰포트/선택 바 · 우측 도크 · 하단 상태바)</span>
  <span class="bp-scroll-frame-hint">스크롤 · 클릭하여 확대</span>
</div>
<div class="bp-scroll-viewport" markdown>
![빌드빨리 에디터 5영역 배치도](../../assets/images/gui-5zone-map.svg)
</div>
<figcaption>배치 편집으로 도크 3분할, 탭 묶기, 독립 창 분리가 가능하며 재시작 후에도 유지됩니다</figcaption>
</figure>

### 핵심 에디터 패널 둘러보기 (가로 스크롤 · 클릭 확대)

<div class="bp-carousel-wrap" markdown>
<div class="bp-carousel-header">
  <span class="bp-carousel-hint">각 패널을 좌우로 넘겨 보거나 클릭해 전체 크기로 확대하세요.</span>
  <div class="bp-carousel-nav">
    <button type="button" class="bp-carousel-prev" aria-label="이전">‹</button>
    <button type="button" class="bp-carousel-next" aria-label="다음">›</button>
  </div>
</div>
<div class="bp-carousel" markdown>

<figure markdown>
![명령 팔레트(Ctrl+P)](../../assets/images/shot-editor-palette.png#only-dark)
![명령 팔레트(Ctrl+P)](../../assets/images/shot-editor-palette-light.png#only-light)
<figcaption><strong>1. 명령 팔레트 (Ctrl+P)</strong> — 도구·패널·별칭 검색과 <code>/bp</code> 명령 직접 실행</figcaption>
</figure>

<figure markdown>
![패턴 편집기](../../assets/images/shot-editor-pattern-panel.png#only-dark)
![패턴 편집기](../../assets/images/shot-editor-pattern-panel-light.png#only-light)
<figcaption><strong>2. 패턴 편집기</strong> — 색상·형태·카테고리 필터, <code>Keep/Hand/Clip</code>, 슬롯 1~6, <code>$프리셋</code> 저장</figcaption>
</figure>

<figure markdown>
![우측 Library / Schematics 도크](../../assets/images/shot-editor-blueprints.png#only-dark)
![우측 Library / Schematics 도크](../../assets/images/shot-editor-blueprints-light.png#only-light)
<figcaption><strong>3. 우측 Library 도크</strong> — 설계도(Schematics), 클립보드, 기록 탭과 내보내기·검색</figcaption>
</figure>

<figure markdown>
![좌측 Select 도구](../../assets/images/shot-select-tool.png#only-dark)
![좌측 Select 도구](../../assets/images/shot-select-tool-light.png#only-light)
<figcaption><strong>4. 좌측 Select (Box) 도구</strong> — <code>v More</code>로 펼친 영역 조작·저장 영역 결합·재질 전체 옵션</figcaption>
</figure>

<figure markdown>
![좌측 Sculpt 도구](../../assets/images/shot-sculpt-tool.png#only-dark)
![좌측 Sculpt 도구](../../assets/images/shot-sculpt-tool-light.png#only-light)
<figcaption><strong>5. 좌측 Sculpt (Raise) 도구</strong> — 반경·강도·마스크·대칭 전체 옵션과 월드 브러시 링 미리보기</figcaption>
</figure>

<figure markdown>
![좌측 Maze 도구](../../assets/images/shot-maze-tool.png#only-dark)
![좌측 Maze 도구](../../assets/images/shot-maze-tool-light.png#only-light)
<figcaption><strong>6. 좌측 Maze 도구</strong> — 모양·크기·층 수와 <code>v More</code> 고급 미로 인자</figcaption>
</figure>

<figure markdown>
![좌측 Entities 작업공간](../../assets/images/shot-entity-gizmo.png#only-dark)
![좌측 Entities 작업공간](../../assets/images/shot-entity-gizmo-light.png#only-light)
<figcaption><strong>7. 좌측 Entities 작업공간</strong> — 3D 회전 기즈모, 갑옷 거치대 관절, 우측 <code>Inspector / Entities</code> 동시 표시</figcaption>
</figure>

</div>
</div>

---

## 4. 단계 노출 — 기본 화면과 고급 화면 (`v More` 전체 인자 스크롤 패널)

처음 사용하는 사람에게는 화면이 복잡해 보이지 않도록, 각 도구 옵션은 **핵심 3가지(모드·크기·주요 옵션)**만 기본으로 표시합니다.

- **패널별 고급 펼치기 (`> More` → `v More`)**: 각 도구 옵션 아래의 `More`를 펼치면 세부 수치, 식, 마스크, 대칭, 시드 칸이 모두 열리며, 펼친 상태는 도구마다 기억됩니다.
- **방금 것에 적용**: 도구로 편집한 뒤 크기나 재료를 바꾸면 도구 옵션 맨 위의 단추가 켜집니다. 누르면 방금 편집을 되돌리고 같은 자리에 새 값으로 다시 합니다. 그 뒤에 다른 편집을 했거나 명령을 직접 입력해 한 편집이면 쓸 수 없습니다.
- **항상 전부 보기**: 설정에서 켜면 모든 고급 옵션과 전문가용 패널이 한 번에 표시됩니다.
- **마스크 입력**: 기본 화면에서는 블록을 칩으로 고르는 `고른 것만 / 고른 것 빼고` 방식을 쓰고, `!air&surface()` 같은 문법 식은 고급 칸에서 입력합니다.

아래 4개 패널은 `v More`를 모두 펼친 실제 좌측 도크를 위에서 아래 끝까지 한 장으로 이어 촬영한 이미지입니다. **각 패널 안을 세로로 스크롤**하거나 **클릭해 확대**하면 빠짐없이 모든 인자를 확인할 수 있습니다.

<div class="bp-panel-shelf" markdown>

<figure markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Select · v More</span><span>스크롤 ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Select 도구 전체 인자 스크롤 패널](../../assets/images/panel-select-full.png#only-dark)
![Select 도구 전체 인자 스크롤 패널](../../assets/images/panel-select-full-light.png#only-light)
</div>
</div>
<figcaption><strong>Select (Box)</strong> — <code>/bp selection</code> · <code>/bp edit</code> 대칭</figcaption>
</figure>

<figure markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Sculpt · v More</span><span>스크롤 ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Sculpt 도구 전체 인자 스크롤 패널](../../assets/images/panel-sculpt-full.png#only-dark)
![Sculpt 도구 전체 인자 스크롤 패널](../../assets/images/panel-sculpt-full-light.png#only-light)
</div>
</div>
<figcaption><strong>Sculpt (Raise)</strong> — <code>/bp near sculpt</code> · <code>/bp tool</code> 대칭</figcaption>
</figure>

<figure markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Maze · v More</span><span>스크롤 ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Maze 도구 전체 인자 스크롤 패널](../../assets/images/panel-maze-full.png#only-dark)
![Maze 도구 전체 인자 스크롤 패널](../../assets/images/panel-maze-full-light.png#only-light)
</div>
</div>
<figcaption><strong>Maze</strong> — <code>/bp generate maze</code> · <code>/bp edit maze</code> 대칭</figcaption>
</figure>

<figure markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Entities · 전체</span><span>스크롤 ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Entities 패널 전체 인자 스크롤 패널](../../assets/images/panel-entity-full.png#only-dark)
![Entities 패널 전체 인자 스크롤 패널](../../assets/images/panel-entity-full-light.png#only-light)
</div>
</div>
<figcaption><strong>Entities</strong> — <code>/bp entity</code> · <code>/bp near remove</code> 대칭</figcaption>
</figure>

</div>

---

## 5. 3D 기즈모 · 단면 보기 · 테마

<div class="grid cards" markdown>

-   :material-axis-arrow:{ .lg .middle } **이동 기즈모**

    ---

    빨강(X)·초록(Y)·파랑(Z) 축 화살표를 끌어 정확히 한 축으로 이동합니다 (`/bp edit move` / `/bp entity move`).

-   :material-rotate-3d-variant:{ .lg .middle } **중심 회전 기즈모**

    ---

    객체 중심을 기준으로 선택한 회전축만 강조되며, 스냅 각도와 자유 각도를 지원합니다 (`/bp edit rotate` / `/bp entity rotate`).

-   :material-resize:{ .lg .middle } **크기 · AABB 8점 핸들**

    ---

    방향별 크기 조절, 8개 꼭짓점 핸들, 단방향 확장과 상대 증분 입력을 지원합니다 (`/bp entity scale` / `/bp object scale`).

-   :material-cube-outline:{ .lg .middle } **단면 보기 · 유령 미리보기 · 테마**

    ---

    X/Y/Z 단면 자르기로 건물 내부를 가려짐 없이 편집하며 `dark`·`cyber`·`minimal`·`light` 4종 테마와 UI 배율을 지원합니다.

</div>

---

## 6. 자주 겪는 문제 해결

??? warning "`Right Shift`를 눌렀는데 에디터가 열리지 않아요"
    1. **게임 모드 확인**: 기본 설정은 크리에이티브·관전 모드 전용입니다. 서바이벌에서는 `buildpali.survival` 권한이 필요합니다.
    2. **Axiom 함께 설치 시**: Axiom이 `Right Shift`를 사용하므로 BuildPali는 자동으로 `B` 키로 전환됩니다.
    3. **멀티플레이 권한**: 서버에서 `buildpali.editor`(기본 OP 레벨 2) 권한이 있는지 확인하세요.

??? warning "도구 옵션에서 마스크 문법 입력 칸이나 세부 설정이 보이지 않아요"
    기본 화면은 핵심 3개 옵션만 표시합니다. 각 도구 옵션 아래의 **고급(`> More`)**을 펼치거나 설정에서 **항상 전부 보기**를 켜면 모든 세부 옵션과 마스크 수식 입력 칸이 열립니다.

??? warning "도크 패널을 잘못 옮겼거나 닫아 버렸어요"
    상단바 양 끝의 도크 접기/펼치기 버튼이나 주 메뉴의 패널 목록, 또는 ++ctrl+p++ 명령 팔레트에서 패널 이름을 검색해 언제든 다시 열 수 있습니다.

---

## 관련 가이드

- [설치 및 5분 빠른 시작](GETTING_STARTED.md)
- [Axiom에서 오기](FROM_AXIOM.md)
- [오브젝트·엔티티 가이드](OBJECT_AND_ENTITY_GUIDE.md)
- [패턴 문법 레퍼런스](../reference/PATTERNS_REFERENCE.md)
