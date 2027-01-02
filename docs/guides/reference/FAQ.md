# 자주 묻는 질문 (FAQ)

빌드빨리(BuildPali) 설치, 게임 모드, 타 모드 호환성, 권한, 설계도, AI 연동에서 가장 자주 나오는 질문과 해결 방법을 모았습니다.

---

## 설치 · 모듈 · 멀티플레이

??? question "멀티플레이 서버에 설치할 때 클라이언트도 반드시 모드를 깔아야 하나요?"
    **아니요.** 서버에 `buildpali-core`(와 Fabric API)만 설치하면, 모드가 없는 플레이어도 접속해 `/bp` 명령, 완드, 브러시, 클립보드, 되돌리기를 씁니다. 편집하려면 권한(OP 또는 권한 모드)과 크리에이티브 모드가 필요합니다([서버 관리 가이드](../user-guides/SERVER_ADMIN_GUIDE.md)).

    `Right Shift` 에디터, 선택 상자 외곽선, 기즈모, 붙여넣기 미리보기는 플레이어의 게임에 `buildpali-core`와 `buildpali-gui`를 모두 설치해야 보입니다. 에디터를 여는 `/bp system gui`와 결과를 화면에 겹쳐 보여 주는 `/bp schematic verify`도 그렇습니다.

??? question "모드 없이 접속했는데 `/bp` 명령의 일부가 빨갛게 보여요"
    `/bp selection pos1 aim`이나 `pos1`처럼 좌표 자리에 쓰는 낱말은 모드가 없는 게임이 알지 못해 빨갛게 칠하지만, 그대로 Enter를 누르면 서버가 실행합니다. 숫자 좌표, `~` 좌표, `#logs`, 공백이 든 따옴표 패턴은 빨갛게 보이지 않습니다.

??? question "Core 외에 3DIO·Terrain·AI 모듈은 꼭 다 설치해야 하나요?"
    필요한 기능만 골라 설치할 수 있습니다.
    - **Core** (필수): 모든 핵심 `/bp` 카테고리와 서버 엔진
    - **GUI** (권장, 클라이언트): 통합 3D 에디터와 시각화
    - **3DIO** (선택): `.schem`, `.litematic`, `.schematic` 입출력 및 `/bp schematic verify`
    - **Terrain** (선택): `/bp generate terrain` 및 고급 지형 브러시
    - **AI** (선택): `/bp ai` 자연어 건축 에이전트 및 MCP 서버

---

## 게임 모드 · 권한

??? question "OP인데 서바이벌 모드에서 나무 도끼 완드와 `/bp`가 작동하지 않아요"
    의도된 안전 설계입니다. 빌드빨리는 크리에이티브·관전 모드 전용이며, 서바이벌 모드에서는 야생 플레이를 방해하지 않도록 나무 도끼와 나침반이 평범한 아이템으로 돌아갑니다. 서바이벌에서도 사용하려면 LuckPerms 같은 권한 모드에서 `buildpali.survival` 노드를 명시적으로 허용하세요(OP 레벨만으로는 열리지 않습니다).

??? question "싱글플레이에서 치트 허용을 끄고 만든 월드에서도 쓸 수 있나요?"
    네. 싱글플레이 월드 주인은 크리에이티브 모드에서 치트 설정과 무관하게 에디터와 모든 기능을 사용할 수 있습니다. LAN으로 접속한 다른 플레이어는 서버 권한 규칙(기본 OP 레벨 2)을 따릅니다.

---

## 타 모드 공존 (WorldEdit · Axiom · Sodium · ScalableLux)

??? question "WorldEdit와 함께 설치해도 충돌하지 않나요?"
    충돌 없이 함께 쓸 수 있습니다. WorldEdit가 감지되면 빌드빨리의 `we_compat` 별칭 묶음이 자동으로 꺼지므로 `//set` 등은 WorldEdit가, `/bp ...`는 빌드빨리가 담당합니다. 두 모드의 되돌리기 기록은 별도로 관리됩니다.

??? question "Axiom과 함께 설치했는데 `Right Shift`를 누르니 Axiom이 열려요"
    Axiom이 `Right Shift`를 점유하는 환경을 감지하면 빌드빨리 에디터 단축키가 자동으로 **`B`**로 전환됩니다. 설정에서 원하는 키로 언제든 바꿀 수 있습니다.

??? question "Sodium이나 ScalableLux(조명 최적화 모드)와 함께 써도 되나요?"
    네. 빌드빨리는 Sodium의 청크 리빌드와 ScalableLux의 공개 조명 갱신 경로에 맞춰 연동되며, 자세한 호환 규칙은 [외부 모드 호환성 가이드](../MOD_COMPATIBILITY.md)에 정리되어 있습니다.

---

## 명령 · 편집 · 설계도 · AI

??? question "명령을 쳤는데 0블록이 바뀌었다고 나와요"
    가장 흔한 원인은 **전역 마스크(`/bp mask set`)**가 남아 있는 경우입니다. 하단 상태바의 마스크 위젯을 확인하거나 `/bp mask set none`으로 초기화하세요.

??? question "대형 편집을 실행했는데 서버가 멈추지 않고 천천히 바뀌어요"
    정상 동작입니다. 빌드빨리는 서버 틱 예산(`tickTimeBudgetMs`, 기본 40ms) 안에서 비동기 배치로 블록을 커밋해 TPS 급락을 방지합니다. 진행 상황은 `/bp system job status`, 중지는 `/bp system job stop`, 취소 롤백은 `/bp system job cancel`로 제어합니다.

??? question "AI 에이전트(`/bp ai`)를 쓰려면 유료 API 키가 꼭 필요한가요?"
    아니요. **Ollama**나 **LM Studio** 같은 무료 로컬 LLM을 우선 지원합니다. 또한 MCP 서버(`/bp ai mcp start`)는 로컬호스트(`127.0.0.1`)에서만 열리며, 권한이 허락된 플레이어가 접속해 있을 때만 작동하고 `/op` 같은 서버 관리 명령은 실행할 수 없습니다.

---

## 버그 제보 및 진단 보고서

문제를 제보할 때는 게임 안에서 `/bp system report`를 실행해 생성된 진단 보고서(모드 버전, 설치된 모드 목록, 설정 요약)를 함께 첨부해 [GitHub Issues](https://github.com/0LUCID0/BuildPali/issues)에 올려 주세요.
