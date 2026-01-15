# 커스텀 ArgumentType 구현 (PatternArgumentType)

> 최종 업데이트: 2025-12-31

Brigadier의 기본 `ArgumentType`으로는 패턴 문자열(랜덤/가중치/네임스페이스)을 완전하게 지원하기 어렵습니다. `PatternArgumentType`을 도입해 `/bp gen ...`, `/bp edit ...` 명령에서 공백 제외 모든 문자를 수용하는 커스텀 파서를 제공합니다.

---

## 배경
- 기본 `StringArgumentType`은 단어/greedyString 등 제한이 있어 `stone,dirt`, `50%stone,50%dirt`, `minecraft:acacia_leaves` 같이 복합 패턴을 편하게 받기 어려움.
- 해결: 공백만 구분자로 보고 나머지 문자를 모두 허용하는 `PatternArgumentType` 구현.

---

## 구현 핵심
```java
public class PatternArgumentType implements ArgumentType<String> {
    public static PatternArgumentType pattern() { return new PatternArgumentType(); }
    public static String getPattern(final CommandContext<?> ctx, final String name) {
        return ctx.getArgument(name, String.class);
    }
    @Override
    public String parse(final StringReader reader) throws CommandSyntaxException {
        final int start = reader.getCursor();
        while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
            reader.skip(); // 공백 전까지 모두 허용
        }
        String pattern = reader.getString().substring(start, reader.getCursor());
        if (pattern.isEmpty()) throw INVALID_PATTERN.createWithContext(reader);
        return pattern;
    }
}
```
- 허용 문자: 콤마(,), 퍼센트(%), 콜론(:), 언더스코어(_), 하이픈(-), 점(.), 숫자/문자 모두.

---

## 명령 적용
### 등록
```java
// BEFORE
.then(argument("block", StringArgumentType.word())
// AFTER
.then(argument("block", PatternArgumentType.pattern())
```
적용 대상: `gen sphere/hsphere/cyl/hcyl/pyramid/hpyramid/cone/hcone/torus`, `edit set`, 기타 패턴 입력이 필요한 명령.

### 실행부
```java
// BEFORE
String blockName = StringArgumentType.getString(ctx, "block");
// AFTER
String blockName = PatternArgumentType.getPattern(ctx, "block");
```

---

## 사용 예시
```bash
# 단일 블록
/bp gen sphere stone 10
/bp gen cyl oak_log 5 20

# 쉼표 패턴
/bp gen sphere stone,dirt,grass_block 10
/bp gen cyl oak_log,spruce_log 5 20

# 가중치 패턴
/bp gen sphere 50%stone,50%dirt 10
/bp gen sphere 30%stone,30%dirt,40%grass_block 15

# 네임스페이스/언더스코어/혼합
/bp gen sphere minecraft:acacia_leaves 10
/bp gen cyl 80%minecraft:acacia_leaves,minecraft:acacia_door 5 20

# 중공 옵션(h/hollow) 조합
/bp gen sphere stone 10 h
/bp gen hsphere glass 20
/bp gen cyl oak_log 5 20 hollow
```

---

## 테스트 체크리스트
- [ ] 단일/쉼표/가중치/네임스페이스 패턴 입력 수용
- [ ] Tab 자동완성(`PatternSuggestionProvider`)과 함께 동작 확인
- [ ] 공백 포함 시 적절한 에러 메시지
- [ ] `gen`/`edit` 주요 명령에서 모두 적용되었는지 확인

---

## 참고
- `PATTERN_AUTOCOMPLETE_IMPL.md` – 패턴 자동완성
- `SET_PATTERN_IMPL.md` – 패턴 파싱/배치
- `COMMAND_UTILS_IMPL.md` – 공통 유틸/셀렉터 처리
