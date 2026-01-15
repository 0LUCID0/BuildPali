# BuildPali 마인크래프트 테스트 가이드

> 최종 업데이트: 2025-12-25

---

## 요구사항

- Minecraft 1.21.1 (Java Edition)
- Fabric Loader 0.17.2 이상
- Java 21 이상

---

## 빠른 시작

### 개발 환경에서 실행 (권장)
```powershell
cd C:\Users\kjm28\아무거나\Workspace\projects\buildpali
.\gradlew.bat :core:mod-fabric-1_21_1:runClient
```

### 수동 빌드 및 설치
```powershell
# 빌드
.\gradlew.bat :core:mod-fabric-1_21_1:build -x test

# JAR 위치
core\mod-fabric-1_21_1\build\libs\buildpali-core-fabric-1_21_1-*.jar

# mods 폴더에 복사
%APPDATA%\.minecraft\mods\
```

---

## 테스트 체크리스트

### 1. 모드 로드 확인
- [ ] 게임 시작 → Mods 목록에 "BuildPali Core" 표시
- [ ] 로그에 "BuildPali Core initialized successfully!" 메시지

### 2. 기본 명령어 테스트
```bash
/bp help              # 도움말 표시되면 성공
/bp info              # 모드 정보 표시
```

### 3. 선택 영역 테스트
```bash
/bp sel wand              # 나무 도끼 받기
# 좌클릭: pos1, 우클릭: pos2 설정
/bp sel               # 선택 영역 정보 표시
```

### 4. 도형 생성 테스트
```bash
/bp gen sphere stone 5    # 돌 구 생성
/bp gen cylinder glass 3 10  # 유리 원기둥
```

### 5. 영역 채우기 테스트
```bash
# 먼저 영역 선택 후
/bp edit set stone         # 돌로 채우기
/bp edit set 50%stone,50%dirt  # 패턴
```

### 6. 클립보드 테스트
```bash
# 영역 선택 후
/bp clip copy              # 복사
/bp clip paste             # 붙여넣기
/bp clip rotate 90         # 회전
/bp clip flip north        # 뒤집기
```

### 7. Undo/Redo 테스트
```bash
/bp history undo              # 되돌리기
/bp history redo              # 다시 실행
```

### 8. 별칭 테스트
```bash
/bp alias add test "sphere stone 5"
/bp test              # 별칭 실행
/bp alias list        # 목록 확인
/bp alias remove test # 삭제
```

---

## 예상 결과

### 정상 동작
- 명령어 입력 시 즉시 피드백 메시지
- 액션바에 진행률 표시
- 블록이 올바른 위치에 생성

### 로그 메시지 (정상)
```
[BuildPali] BuildPali Core initialized successfully!
```

---

## 문제 해결

### "Unknown command" 오류
1. OP 권한 확인 (레벨 2 이상 필요)
2. 싱글플레이: `/op <닉네임>` 실행
3. 모드 로드 확인: `/bp info`

### 명령어가 작동하지 않음
1. 로그 확인: `run/logs/latest.log`
2. "[BuildPali]" 검색하여 오류 확인

### 서버 렉
```bash
/bp sys speed 500         # 속도 낮추기
/bp sys cancel all        # 모든 작업 취소
```

---

## 개발 모드 실행

### IntelliJ
```
Gradle → core:mod-fabric-1_21_1 → Tasks → fabric-loom → runClient
```

### 명령줄
```powershell
.\gradlew.bat :core:mod-fabric-1_21_1:runClient   # 클라이언트
.\gradlew.bat :core:mod-fabric-1_21_1:runServer   # 서버
```

---

*문제 발생 시 `run/logs/latest.log` 파일을 첨부해주세요*

