# 패턴 자동완성 구현 (PatternSuggestionProvider)

> 최종 업데이트: 2025-12-31

`/bp edit set`, `/bp gen ...` 등 패턴 문자열을 받는 명령에 대해 WorldEdit 스타일의 자동완성을 제공합니다. 공백 전까지 입력한 토큰을 해석해 블록 ID, 쉼표 패턴, 가중치 패턴을 제안합니다.

---

## 개요
- Brigadier `suggests()` 훅을 사용해 패턴 문자열을 동적으로 제안.
- 단일 블록, 쉼표 구분 패턴, 가중치(`50%stone`) 모두 지원.
- 네임스페이스(`minecraft:`), 언더스코어, 하이픈 등 복합 문자를 허용.

---

## 핵심 구성
**위치**: `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/PatternSuggestionProvider.java`

동작 방식:
- 쉼표(`,`)로 토큰 분리 후 마지막 토큰에 대해 제안.
- `%`가 포함되면 숫자 부분(가중치)과 블록 이름 부분을 구분해 추천.
- `minecraft:` 등 모드 네임스페이스가 입력되면 해당 프리픽스로 시작하는 블록 ID를 제안.

---

## 명령 적용 예시
```java
.then(argument("pattern", PatternArgumentType.pattern())
    .suggests(PatternSuggestionProvider::suggestPattern)
    .executes(...)
)
```

---

## 사용 예시 (자동완성)
```bash
/bp edit set sto<TAB>
# -> minecraft:stone

/bp edit set minecraft:stone,di<TAB>
# -> minecraft:stone,minecraft:dirt

/bp edit set 50%minecraft:sto<TAB>
# -> 50%minecraft:stone

/bp edit set minecraft:stone,<TAB>
# -> 50%, 30%, 20%, 10% (가중치 템플릿)

/bp edit set create:<TAB>
# -> create:andesite_casing, create:cogwheel ...
```

---

## 추천 로직 메모
- 토큰 기준 분리: 마지막 토큰만 대상으로 제안.
- 가중치가 없으면 기본 `50%/30%/20%/10%` 템플릿 제안.
- `%`가 입력된 경우 숫자 부분 보완(`70%` 등) 후 블록 이름 자동완성.
- 네임스페이스가 포함되면 해당 prefix를 갖는 블록만 필터링.

---

## 테스트 체크리스트
- [ ] 단일 블록 제안이 정상 동작하는가?
- [ ] 쉼표 패턴에서 마지막 토큰만 적절히 제안되는가?
- [ ] 가중치 입력(`50%stone`)이 올바르게 완성되는가?
- [ ] 모드 네임스페이스(`modid:block`) 필터링이 작동하는가?
- [ ] `/bp edit set`, `/bp gen ...` 등 모든 패턴 입력 명령에 적용되었는가?

---

## 참고
- `CUSTOM_ARGUMENT_IMPL.md` – PatternArgumentType 파서
- `SET_PATTERN_IMPL.md` – 패턴 파싱/배치 로직
- `COMMAND_UTILS_IMPL.md` – 명령 등록 공통 유틸
