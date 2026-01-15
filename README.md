# 🏗️ BuildPali

> **고성능 비동기 마인크래프트 월드 편집 모드**  
> 최종 업데이트: 2025-12-27

[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-green.svg)](https://minecraft.net)
[![Fabric](https://img.shields.io/badge/Fabric-Latest-blue.svg)](https://fabricmc.net)
[![Java](https://img.shields.io/badge/Java-21-orange.svg)](https://adoptium.net)

---

## 카테고리 기반 명령 안내
- `/bp <category> <subcommand>` 구조로 호출합니다.
- 주요 카테고리: `sel`, `edit`, `clip`, `shape`, `gen`, `brush`, `tool`, `schem`, `util`, `nav`, `history`, `job`, `alias`, `macro`, `args`, `sys`.
- 예시: `bp shape sphere stone 20`, `bp sel wand`, `bp edit set stone`, `bp clip copy`, `bp job status`, `bp util speed auto`.

---

## 🎯 주요 기능

### 도형 생성
```bash
/bp shape sphere stone 20              # 구
/bp shape cylinder glass 10 30         # 원기둥
/bp shape pyramid gold_block 15        # 피라미드
/bp shape cone diamond_block 10 25     # 원뿔
/bp shape torus quartz_block 15 5      # 도넛

/bp shape hsphere glass 30             # 중공 구
/bp shape hcylinder oak_log 5 20       # 중공 원기둥
```

### 선택 영역
```bash
/bp sel wand                     # 선택 도구
# 좌클릭/우클릭: pos1/pos2 (블록 직접 클릭)
# Shift+클릭: hpos1/hpos2 (장거리 레이트레이싱)
/bp edit set stone               # 영역 채우기
/bp edit set 50%stone,50%dirt    # 패턴 채우기
```

### 영역 조작
```bash
/bp sel expand 10 up             # 확장
/bp sel contract 5 north         # 축소
/bp sel shift 3 east             # 이동
```

### 클립보드
```bash
/bp clip copy                    # 복사
/bp clip paste                   # 붙여넣기
/bp clip rotate 90               # 회전
/bp clip flip north              # 뒤집기
```

### 별칭
```bash
/bp alias add stone10 "shape sphere stone 10"
/bp stone10                      # 실행
```

### 작업 관리
```bash
/bp job status                   # 작업 큐 상태
/bp job pause all                # 모든 작업 일시정지
/bp job resume all               # 모든 작업 재개
/bp util speed auto              # 이동 속도 자동 조절
/bp history undo / /bp history redo  # 실행취소/다시 실행
```

---

## 📚 문서

| 문서 | 설명 |
|------|------|
| [명령어 가이드](docs/COMMAND_GUIDE.md) | 전체 명령어 레퍼런스 |
| [TODO](docs/TODO.md) | 개발 진행상황 및 계획 |
| [별칭 가이드](docs/guides/ALIAS_GUIDE.md) | 별칭 시스템 상세 |
| [도형 가이드](docs/guides/SHAPE_GUIDE.md) | 도형 생성 상세 |
| [테스트 가이드](docs/guides/MINECRAFT_TEST_GUIDE.md) | 테스트 방법 |

---

## 🚀 빠른 시작

### 빌드
```bash
./gradlew build
```

### 실행
```bash
./gradlew :core:mod-fabric-1_21_1:runClient
```

### 모드 JAR 위치
```
core/mod-fabric-1_21_1/build/libs/buildpali-core-*.jar
```

---

## 프로젝트 구조

```
buildpali/
├── api/           # 공통 인터페이스
├── core/
│   ├── logic/     # 순수 비즈니스 로직
│   └── mod-fabric-1_21_1/  # Fabric 플랫폼
├── 3dio/          # 3D 입출력 (스케매틱 등)
├── ai/            # AI 아키텍트
├── gui/           # GUI 시스템
└── docs/          # 문서
```

---

## ⚠️ 중요

- **WorldEdit과 별개 모드** - `/bp` 명령어만 사용
- 모든 명령어는 OP 권한 필요
- 큰 작업은 `/bp speed` 조절 권장

---

**BuildPali - 빠르고 안전한 월드 편집**

