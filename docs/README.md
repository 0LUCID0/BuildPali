# 📚 BuildPali 문서

> 최종 업데이트: 2025-12-27

---

## 📖 시작하기

| 문서 | 설명 |
|------|------|
| [README.md](../README.md) | 프로젝트 개요 |
| [**ADVANTAGES.md**](ADVANTAGES.md) | **🚀 WorldEdit/FAWE/Axiom 대비 개선점** |
| [TODO.md](TODO.md) | 개발 진행상황 및 계획 |
| [STRUCTURE.md](STRUCTURE.md) | 프로젝트 구조 |
| [TROUBLESHOOTING.md](TROUBLESHOOTING.md) | 문제 해결 |

---

## 📚 명령 구조 안내
- `/bp <category> <subcommand>` 형식으로 모든 명령이 등록됩니다.
- 주요 카테고리: `sel`, `edit`, `clip`, `shape`, `gen`, `brush`, `tool`, `schem`, `util`, `nav`, `history`, `job`, `alias`, `macro`, `args`, `sys`.
- 예시: `bp shape sphere stone 20`, `bp sel wand`, `bp edit set stone`, `bp job status`, `bp util speed auto`.

---

## 🎓 사용자 가이드

| 문서 | 설명 |
|------|------|
| [COMMAND_GUIDE.md](COMMAND_GUIDE.md) | **전체 명령어 레퍼런스 (최신 업데이트: 2026-01-07)** |
| [도형 가이드](guides/SHAPE_GUIDE.md) | 구, 원기둥, 피라미드 등 |
| [별칭 시스템](guides/ALIAS_GUIDE.md) | 명령어 별칭 |
| [오프라인 이름 캐시](guides/OFFLINE_NAME_CACHE_GUIDE.md) | 닉네임 캐시 시스템 |
| [테스트 가이드](guides/MINECRAFT_TEST_GUIDE.md) | 게임 내 테스트 |
| [모드 업데이트](guides/MOD_UPDATE_GUIDE.md) | 모드 업데이트 방법 |

---

## 🏗️ 아키텍처

| 문서 | 설명 |
|------|------|
| [아키텍처 명세](architecture/ARCHITECTURE_SPEC.md) | 아키텍처 명세 |
| [기술 상세](architecture/TECHNICAL_DETAILS.md) | 구현 상세 |

---

## 🔧 구현 문서

| 문서 | 설명 |
|------|------|
| [비동기 편집](implementation/ASYNC_EDIT_IMPL.md) | AsyncEditSession |
| [작업 큐](implementation/WORK_QUEUE_IMPL.md) | 플레이어별 작업 관리 |
| [프로그레스바](implementation/PROGRESS_BAR_IMPL.md) | 진행률 표시 |
| [자동 성능 조절](implementation/AUTO_PERFORMANCE_IMPL.md) | TPS 기반 조절 |
| [블록 배치 최적화](implementation/BLOCK_PLACEMENT_IMPL.md) | 청크 배칭 |
| [Undo/Redo](implementation/UNDO_REDO_IMPL.md) | 히스토리 시스템 |
| [패턴 자동완성](implementation/PATTERN_AUTOCOMPLETE_IMPL.md) | 탭 완성 |
| [다중 진행 표시](implementation/MULTI_PROGRESS_IMPL.md) | 다중 작업 UI |
| [완료 시간 표시](implementation/COMPLETION_TIME_IMPL.md) | ETA 계산 |
| [Set 명령어](implementation/SET_COMMAND_IMPL.md) | Set 구현 |
| [Set 패턴](implementation/SET_PATTERN_IMPL.md) | 패턴 지원 |
| [커스텀 인자](implementation/CUSTOM_ARGUMENT_IMPL.md) | ArgumentType |
| [Packed API](implementation/PACKED_API_IMPL.md) | Zero-GC 구현 |
| [**Wand Tool**](implementation/WAND_TOOL_IMPL.md) | **선택 도구 구현** |
| [**네트워킹**](implementation/NETWORKING_IMPL.md) | **C2S 패킷 통신** |
| [**CommandUtils**](implementation/COMMAND_UTILS_IMPL.md) | **영역/위치 인자 패턴** |

---

## 문서 구조

```
docs/
├── COMMAND_GUIDE.md       # 명령어 레퍼런스
├── TODO.md                # 개발 계획
├── STRUCTURE.md           # 프로젝트 구조
├── TROUBLESHOOTING.md     # 문제 해결
├── architecture/          # 아키텍처 문서
│   ├── ARCHITECTURE_SPEC.md
│   └── TECHNICAL_DETAILS.md
├── guides/                # 사용자 가이드
│   ├── ALIAS_GUIDE.md
│   ├── SHAPE_GUIDE.md
│   └── ...
└── implementation/        # 구현 상세 (*_IMPL.md)
```

---

*BuildPali 문서 인덱스*
