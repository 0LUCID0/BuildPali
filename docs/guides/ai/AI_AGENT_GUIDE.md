# AI Agent 명령어 및 히스토리 시스템 가이드

## 개요

AI 모듈에 두 가지 주요 기능이 있습니다:

1. **AI Agent** (`/bp ai agent`): AI가 자동으로 명령어를 생성하고 실행하는 명령어
2. **AI 명령어 히스토리**: 실행된 AI 명령어의 히스토리 관리 시스템

---

##  AI Agent 명령어

### 명령어 형식
```
/bp ai agent <프롬프트>
```

### 특징
- **자동 실행**: 순차적으로 자동으로 명령어를 실행합니다
- **진행 상황 표시**: 실시간으로 각 단계의 진행 상황을 보여줍니다
- **히스토리 기록**: 실행된 모든 명령어를 히스토리에 자동으로 기록합니다
- **빠른 건축**: 여러 단계의 건축 명령어를 한 번에 자동 실행합니다

### 사용 예시

#### 예시 1: 간단한 건축
```
/bp ai agent "큰 돌 구조물을 만들어줘"
```
결과:
```
[AI] 건축 계획:
 1. gen sphere stone 20
 2. edit set cobblestone
 
[AI] (1/2) 장식 요소를 추가하고 있습니다... /bp shape sphere stone 20
[AI] (2/2) 마감재를 적용하고 있습니다... /bp edit set cobblestone
[AI] 건축 완료! 멋진 건축물이 만들어졌습니다! 
[AI] /bp ai history로 언제든 되돌릴 수 있습니다.
```

#### 예시 2: 복잡한 건축
```
/bp ai agent "2층 목재 집을 지어줘"
```

#### 예시 3: 건축 수정
```
/bp ai agent "이전 구조에 창문을 추가해줘"
```

---

##  AI 명령어 히스토리

### 히스토리 명령어 형식
```
/bp ai history <subcommand>
```

### 서브 명령어

#### 1. 히스토리 보기
```
/bp ai history list
```
예시 결과:
```
[AI] 명령어 히스토리:
[AI] Undo: 5 | Redo: 0
[AI] 1. [14:30:25] gen sphere stone 20 (gen sphere stone 20)
[AI] 2. [14:31:10] edit set cobblestone (edit set cobblestone)
[AI] 3. [14:32:45] gen cylinder oak_log 5 10 (gen cylinder oak_log 5 10)
[AI] 4. [14:33:20] shape stairs stone 5 (shape stairs stone 5)
[AI] 5. [14:34:00] edit fill dirt (edit fill dirt)
```

#### 2. 마지막 명령어 되돌리기
```
/bp ai history undo
```
결과:
```
[AI] 되돌림: [14:34:00] edit fill dirt (edit fill dirt)
[AI] 실행된 명령어: /bp edit set dirt
[AI] 이 명령어는 /bp history로 확인할 수 있습니다.
```

#### 3. 마지막 되돌린 명령어 다시 실행
```
/bp ai history redo
```
결과:
```
[AI] 다시 실행: [14:34:00] edit fill dirt (edit fill dirt)
[AI] 명령어 재실행 완료.
```

#### 4. 히스토리 초기화
```
/bp ai history clear
```
결과:
```
[AI] 명령어 히스토리가 초기화되었습니다.
```

---

##  사용 시나리오

### 시나리오 1: 반복적인 수정

```bash
# 1단계: Agent로 초기 건축
/bp ai agent "돌 집을 지어줘"

# 2단계: 결과 확인
(게임 내에서 결과 확인)

# 3단계: 마음에 안 들면 되돌리기
/bp ai history undo

# 4단계: 다른 요청으로 다시 실행
/bp ai agent "나무 집을 지어줘"

# 5단계: 히스토리에서 이전 명령어 다시 실행
/bp ai history redo
```

### 시나리오 2: 복잡한 프로젝트

```bash
# 1단계: 큰 구조 생성
/bp ai agent "5x5x5 크기의 성을 지어줘"

# 2단계: 히스토리 확인
/bp ai history list

# 3단계: 개별 단계별로 되돌리기
/bp ai history undo
/bp ai history undo

# 4단계: 수정된 버전으로 다시 진행
/bp ai agent "5x5x5 성에 문을 추가해줘"
```

---

##  다중 사용 시나리오

###  추천하는 사용법
1. **작은 작업부터 시작**: 처음에는 제한된 영역에서 시작
2. **히스토리 확인**: 자주 `/bp ai history list`로 상태 확인
3. **정기적 초기화**: 완료된 프로젝트는 `/bp ai history clear`로 초기화
4. **선택 영역 활용**: 큰 영역에서는 미리 선택 영역 지정 후 ai agent 사용

### ️ 주의사항
1. **자동 실행**: agent 명령어는 승인 없이 즉시 실행되므로 실수할 수 있음
2. **대량 변경**: 큰 건축은 generate로 미리 확인 후 실행 권장
3. **백업**: 중요한 건축은 미리 클립보드에 저장해두기
4. **명령어 이해**: AI가 생성하는 명령어가 정확한지 히스토리로 확인

---

##  기술 사양

### 히스토리 저장
- **최대 크기**: 플레이어당 100개 명령어
- **정보 저장**: 명령어, 타임스탬프, 설명
- **메모리**: 플레이어별로 따로 관리

### 성능
- **응답 시간**: < 50ms
- **메모리 오버헤드**: 플레이어당 약 10KB
- **스레드 안전**: 모든 히스토리 작업은 동기화됨

---

##  향후 계획

- [ ] 명령어별 예상 실행 시간 표시
- [ ] 부분 되돌리기 (특정 명령어만 선택)
- [ ] 히스토리 저장/로드 (세션 유지)
- [ ] 다중 브랜치 히스토리 (여러 경로 탐색)
- [ ] AI 예측 모드 (AI가 다음 단계 제안)

---

##  문제 해결

### Q: agent 명령어가 실행되지 않음
A: 다음을 확인하세요:
1. OpenAI API 키 설정: `/bp ai config apiKey <키>`
2. 또는 로컬 LLM 활성화: `/bp ai config useLocal true`
3. 상태 확인: `/bp ai status`

### Q: 히스토리가 비어있음
A: 아직 agent 명령어를 실행하지 않았을 수 있습니다. 
- 먼저 `/bp ai agent "간단한 작업"`을 실행해보세요.

### Q: 실수로 잘못된 명령어 실행함
A: `/bp ai history undo`로 마지막 명령어를 되돌릴 수 있습니다.
- 여러 단계 되돌리기: 여러 번 실행

---

## ️ 7계층 AI 아키텍처 파이프라인 (`:ai:logic` & `:ai:mod-fabric-1_21_1`)

`:ai:logic`은 오직 `:api`에만 의존하며 다음 7계층 파이프라인으로 동작합니다:

1. **Context & Memory (`context/`, `memory/`)**: 월드 컨텍스트 수집(`FabricWorldVoxelReader`, 메인 스레드 스냅샷 + 로드된 청크 가드) 및 `SemanticMemoryStore` 기반 스타일/사용자 선호도 검색.
2. **Intent & Spatial Planning (`agent/MasterSubagentOrchestrator`, `spatial/`)**: 프롬프트를 분석해 지형(`TerrainSubagent`), 구조(`StructureSubagent`), 디테일(`DetailSubagent`), 레드스톤(`RedstoneSubagent`) 서브에이전트 작업 그래프로 분해.
3. **Procedural Grammar & Terrain (`grammar/`, `terrain/`)**: `SplitGrammarEngine`과 `:api`의 노이즈/지형 계약(`NoiseGenerator`, `ProceduralTerrainGenerator`)을 결합해 구조물 뼈대와 지형 적응형 기초(`FoundationAdapter`) 생성.
4. **Constraint Solving (`wfc/`, `solver/`)**: Wave Function Collapse(`WaveFunctionCollapseSolver`)와 아키텍처 제약 해결기로 모듈 타일링 및 인테리어 배치(`InteriorRoomPlanner`).
5. **Physics & Redstone Verification (`physics/`, `redstone/`)**: `StructuralIntegrityAnalyzer`로 중력/지지력 검증 및 `VirtualRedstoneSimulator`로 회로 상태 시뮬레이션.
6. **VLM Critique & Anti-Bias Evaluation (`critique/`)**: `MultiAngleCritiquePipeline` 및 `AntiBiasBuildEvaluator`로 대칭성·재질 다양성·비율을 채점하고 결함 영역(`BoundingBox`)을 도출하여 클라이언트 `VlmCritiqueOverlayRenderer`에 3D 와이어프레임으로 표시. (`AiService`는 `PNG`/`JPEG`/`WEBP`/`GIF` 매직 바이트를 자동 판별하여 VLM에 전송)
7. **Preview & Transactional Execution (`ExecutionBridge`, `AiStructureGhostPreview`)**: `BuildProposal`을 인게임 3D 고스트 프리뷰(`preview3d`)와 단계별(`stepPlay`) 트랜잭션(`EditSession` 연동 Undo/Redo 지원)으로 안전하게 실행.
