# 🔍 BuildPali 문제 해결 가이드

> 최종 업데이트: 2026-01-07

---

## 증상별 해결 방법

### 1. "Unknown command" 에러
```
Unknown command: /bp gen sphere
```

**원인**: 모드가 로드되지 않음

**해결**:
1. 서버 로그 확인: `run/logs/latest.log`
2. "BuildPali Core initialized successfully!" 메시지 확인
3. 없으면 모드 재설치

### 2. 명령어는 인식되지만 아무 일도 안 일어남

**원인**: 비동기 처리 중 예외 발생

**해결**:
1. 콘솔 로그에서 "[BuildPali]" 검색
2. 스택트레이스 확인

### 3. "Unknown block" 에러

**원인**: 블록 이름 해석 실패

**해결**:
```bash
# 전체 네임스페이스 사용
/bp gen sphere minecraft:stone 10

# 탭 자동완성 사용
/bp gen sphere [TAB]
```

### 4. "No selection" 에러

**원인**: `/bp set` 명령어는 선택 영역 필요

**해결**:
```bash
/bp sel wand              # 선택 도구 받기
# 좌클릭: pos1, 우클릭: pos2 (블록 직접 클릭)
# Shift+클릭: 장거리 선택 (레이트레이싱)
/bp edit set stone         # 실행
```

### 5. 도형이 이상한 위치에 생성됨

**해결**: 도형은 **플레이어 위치** 기준으로 생성됩니다. 
좌표를 직접 지정하려면:
```bash
/bp gen sphere stone 10 -at 100 64 200
```

### 6. 서버 렉 발생

**해결**:
```bash
/bp sys speed 500         # 속도 낮추기
/bp sys cancel            # 현재 작업 취소
/bp sys cancel all        # 모든 작업 취소
```

### 7. Wand로 멀리 있는 블록 선택이 안됨

**원인**: 일반 클릭은 블록을 직접 클릭해야 함

**해결**:
- **Shift+왼쪽 클릭**: hpos1 (최대 512블록)
- **Shift+오른쪽 클릭**: hpos2 (최대 512블록)
- 에어를 바라보면 선택되지 않음 (블록이 있어야 함)

### 8. ClassCastException (패킷 관련)

```
ClassCastException: ...WandPacketPayload cannot be cast to ...
```

**원인**: 클라이언트/서버에서 다른 패킷 클래스 사용

**해결**:
- `src/main/java/.../network/WandActionPayload.java` 공유 클래스 확인
- 클라이언트에서 `PayloadTypeRegistry` 중복 등록하지 않음

### 9. "Packet type already registered" 에러

```
Packet type Id[id=buildpali:wand_action] is already registered!
```

**원인**: 클라이언트에서 패킷 타입 중복 등록

**해결**:
- 서버(`BuildPaliCoreFabricMod`)에서만 `PayloadTypeRegistry.playC2S().register()` 호출
- 클라이언트에서는 등록하지 않음

---

## 디버깅 방법

### 로그 확인
```powershell
# Windows
Get-Content run\logs\latest.log | Select-String "BuildPali"
```

**정상 시작 메시지**:
```
[BuildPali] BuildPali Core initialized successfully!
```

### 명령어 등록 확인
```bash
/bp help              # 도움말 표시
/bp help 2            # 2페이지
/bp help set          # set 명령어 도움말
```

### 상태 확인 명령어
```bash
/bp queue             # 작업 큐 상태
/bp sys speed             # 현재 속도
/bp perf              # 서버 성능
/bp sel               # 선택 영역 정보
```

---

## 테스트 시나리오

### 기본 도형
```bash
/bp gen sphere stone 5
/bp gen cylinder oak_log 3 10
/bp gen pyramid sandstone 5
```

### 패턴
```bash
/bp gen sphere stone,dirt 5           # 균등 혼합
/bp gen sphere 50%stone,50%dirt 5     # 가중치 혼합
```

### 선택 영역
```bash
/bp sel wand                          # 도구 받기
# 좌클릭 + 우클릭으로 범위 선택
/bp sel                           # 선택 확인
/bp edit set stone                     # 채우기
```

### 클립보드
```bash
/bp clip copy                          # 복사
/bp clip paste                         # 붙여넣기
/bp clip rotate 90                     # 회전
/bp clip flip north                    # 뒤집기
```

### 별칭
```bash
/bp alias add test "sphere stone 5"
/bp alias list
/bp test
```

---

## 긴급 문제 해결

### 모든 명령어가 작동하지 않음
```powershell
# 모드 재빌드
.\gradlew.bat :core:mod-fabric-1_21_1:build -x test

# 개발 환경에서 바로 실행
.\gradlew.bat :core:mod-fabric-1_21_1:runClient
```

### 작업이 멈춤
```bash
/bp sys cancel all        # 모든 작업 취소
/bp pause             # 일시정지
/bp resume            # 재개
```

### AI 관련 명령어가 작동하지 않음

**원인**: AI 아키텍트 초기화 실패 또는 데이터셋 로드 오류

**해결**:
1. 서버 로그 확인: `run/logs/latest.log`
2. "[AIArchitect] Initialization complete" 메시지 확인
3. 없으면 AI 데이터셋 경로 확인: `config/buildpali/ai/`
4. 데이터셋이 없으면 `docs/implementation/AI_SETUP.md`를 참조하여 설정

---

## 알려진 제한사항

1. **WorldEdit 별개 모드**: `/bp` 명령어만 사용 (`//` 지원 안 함)
2. **선택 영역 필수**: `/bp set`은 pos1/pos2 필요
3. **OP 권한 필요**: 모든 명령어는 OP 레벨 2 이상 필요
4. **별칭 예약어**: set, sphere 등 기본 명령어 이름은 별칭으로 사용 불가
5. **AI 데이터셋 필요**: AI 명령어는 `config/buildpali/ai/`에 데이터셋이 있어야 작동
6. **AI 초기화 시간**: 서버 시작 시 AI 초기화에 최대 30초 소요될 수 있음

---

## 문제 보고 시 포함할 정보

1. **증상**: 무엇이 작동하지 않는가?
2. **명령어**: 입력한 명령어
3. **에러 메시지**: 화면에 표시된 메시지
4. **로그**: `run/logs/latest.log`의 "[BuildPali]" 관련 줄
5. **환경**: Minecraft 버전, Fabric 버전, Java 버전
6. **AI 상태**: `/bp ai status` 출력 결과
7. **AI 로그**: `run/logs/latest.log`의 "[AIArchitect]" 관련 줄

---

*문제가 계속되면 로그 파일을 첨부해주세요!*
