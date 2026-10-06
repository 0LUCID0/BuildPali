# BuildPali 별칭(Alias) 시스템 가이드

> 최종 업데이트: 2026-10-06

---

## 별칭이란?

자주 쓰는 명령 한 줄에 짧은 이름을 붙여 두는 기능입니다. 인자를 받을 자리를 정해 둘 수 있습니다.

```bash
/bp sys alias add tower bp gen cylinder {block:pattern} {r:int=4} 20
/bp tower stone_bricks          # → /bp gen cylinder stone_bricks 4 20
/tower stone_bricks r=6         # 루트 명령으로도 (다른 모드가 이름을 쓰지 않을 때)
```

- 별칭은 **명령 하나**를 실행합니다. 여러 명령을 이어서 하려면 매크로(`/bp sys macro`)를 씁니다.
- 별칭을 실행하는 길은 두 가지이고, 인자 처리는 똑같습니다.
  - `/bp <이름> ...`
  - `/<이름> ...`: 루트 명령. 이름이 다른 모드나 게임의 명령과 겹치지 않을 때만 생깁니다.

---

## 명령어

| 명령 | 하는 일 |
|---|---|
| `/bp sys alias add <이름> <명령>` | 별칭 만들기. 없는 타입(`{b:myBlocks}`)이면 거절 |
| `/bp sys alias info <이름>` | 명령, 사용법, 루트 명령 여부, 자동으로 채우는 값, 소유자, 공개/공유 |
| `/bp sys alias list` / `listall` | 내 별칭 / 모든 별칭(관리자) |
| `/bp sys alias remove <이름>` | 삭제 |
| `/bp sys alias rename <옛 이름> <새 이름>` | 이름 바꾸기 |
| `/bp sys alias share <이름> <플레이어>` / `unshare` | 특정 플레이어와 공유 |
| `/bp sys alias global <이름>` / `unglobal` | 모두가 쓰게 공개(관리자) |
| `/bp sys alias root <이름>` / `unroot` / `listroot` | 루트 명령 추가/제거/목록. 목록은 등록하지 못한 이름과 이유도 보여 줌 |
| `/bp sys alias run <이름> [인자]` | 실행 |
| `/bp sys alias export <이름들\|all>` | 내보내기(아래) |
| `/bp sys alias import <JSON 한 줄\|파일 이름>` | 가져오기(아래) |

편집기의 명령 팔레트(Ctrl+P)에도 실행할 수 있는 별칭이 사용법과 함께 나옵니다. 고르면 입력창에 `/bp <이름> `이 들어갑니다.

---

## 인자 자리

| 쓰는 법 | 뜻 |
|---|---|
| `{이름}` | 필수 인자(문자열) |
| `{이름:타입}` | 타입이 있는 필수 인자 |
| `{이름=기본값}`, `{이름:타입=기본값}` | 안 넣으면 기본값 |
| `{0}`, `{1}` | 입력한 단어를 위치로 가리킴 (이름 있는 자리는 그다음 단어부터) |
| `{@pos}` `{@pos1}` `{@pos2}` `{@facing}` `{@hand}` `{@player}` | 자동으로 채우는 값: 내 위치, 선택 꼭짓점, 바라보는 방향, 손에 든 블록, 내 이름 |

**타입**: `int`, `double`, `bool`, `word`(한 단어), `string`, `pattern`(블록 패턴), `player`(접속 중인 플레이어)

**넣는 법**
- **순서대로:** `/bp tower stone 6`
- **이름으로:** `/bp tower r=6 stone`. 순서와 상관없고, 앞쪽 기본값을 건너뛸 수 있습니다.
- **따옴표:** 공백이 든 값은 따옴표로 묶어 한 인자로 넘깁니다. `"a b"` 또는 `'a b'`
- **자리 없는 별칭:** 자리가 없는 별칭은 입력한 단어를 명령 뒤에 그대로 붙입니다. `/bp p1 10 64 -3` → `/bp sel pos1 10 64 -3`
- **변수를 기본값으로:** 기본값에 `$변수`를 쓸 수 있습니다. `{block=$terrain}`. 별칭을 먼저 채운 뒤 `$`를 바꿉니다.

**잘못 넣으면** 실행하지 않고 무엇이 틀렸는지와 사용법을 보여 줍니다.
```
인자 <radius:int>이(가) 필요합니다. 사용법: /bp tower <block:pattern> [r:int=4]
```
- 필수 인자가 빠졌을 때
- 자리보다 인자가 많을 때
- 타입이 맞지 않을 때(숫자 아님, 블록 패턴 아님, 접속하지 않은 플레이어)
- 같은 `이름=`을 두 번 넣었을 때
- 자동 값이 지금 없을 때(선택 영역 없음, 빈손)

**자동완성**은 커서가 있는 자리에 맞춰 제안합니다.
- 패턴: 블록 ID와 `$변수`
- 플레이어: 접속자
- 기본값이 있는 자리: 그 값
- 아직 넣지 않은 `이름=`

---

## 누가 어떤 별칭을 쓰나 (조회 순서)

같은 이름이 여러 개 있으면 아래 순서로 처음 찾은 것을 씁니다(`CommandAliasRegistry#lookup`).

1. 내 별칭
2. 다른 플레이어가 나에게 공유한 별칭
3. 공개(global) 별칭. 기본 제공 프리셋도 공개 별칭입니다.
4. 관리자만: 다른 플레이어의 별칭

---

## 내보내기 / 가져오기 (서버 간 공유)

```bash
/bp sys alias export tower ball      # JSON 한 줄. 채팅에서 [클릭해서 복사]
/bp sys alias export all             # 내 별칭 전부
/bp sys alias import {"buildpali_aliases":1,"aliases":{"p1":"bp sel pos1"}}
/bp sys alias import aliases-Steve-1791260237.json
```

- 내보낸 줄은 `config/buildpali/alias_exports/` 폴더에 파일로도 저장됩니다.
- 채팅 명령은 256자에서 잘리므로, 긴 묶음은 파일을 그 폴더로 옮긴 뒤 파일 이름으로 가져옵니다.
- 이미 가진 이름, 예약어, 없는 타입은 건너뛰고 그 이름을 알려 줍니다.

---

## 제한사항

- **예약어:** 기본 명령 이름(`set`, `sphere`, `undo`, `copy`, `paste` 등)은 별칭 이름으로 쓸 수 없습니다.
- **루트 명령이 안 되는 이름:** 다른 모드(예: WorldEdit)나 게임이 쓰는 이름은 루트 명령이 되지 않고 `/bp <이름>`으로만 실행됩니다. `info`와 `listroot`가 어느 쪽인지 알려 줍니다.

---

## 저장 위치

| 파일 | 내용 |
|---|---|
| `config/buildpali_aliases.json` | 플레이어 별칭, 공개 여부, 공유 대상. 프리셋은 저장하지 않고 매번 프리셋 파일에서 읽음 |
| `config/buildpali/presets/we_compat.json` | 기본 프리셋 |
| `config/buildpali_args.json` | `$변수` (플레이어 변수, 관리자가 바꾼 전역 변수) |

> 2026-10-06 이전에는 저장 파일이 소유자를 기록하지 못해, 재시작하면 사용자 별칭이 사라졌습니다.

---

## `$변수`와 함께 쓰기

```bash
/bp sys args add mix 50%stone,30%andesite,20%gravel
/bp edit set $mix            # 목록 전체
/bp edit set $mix[2]         # 두 번째 항목(andesite)
/bp edit set $mix?           # 비율에 따라 하나를 무작위로
/bp edit set 50%$mix,dirt    # 단어 안에서도 바뀜
/bp util say $$5             # 문자 그대로의 $는 $$
```

없는 변수(`$오타`)는 그대로 두고 채팅으로 알려 줍니다.
