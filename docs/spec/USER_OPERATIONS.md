# 사용자 동작 명세

명령·도구·서버 설정이 보장하는 동작과 검증 근거를 기록합니다. 각 항목의 검증 결과는 명세 상태(`docs/spec/STATUS.md`, `./gradlew specStatus`로 생성)에서 확인합니다.

## 명령어 동작 명세

[사용 가이드](../guides/user-guides/COMMAND_GUIDE.md)

### 명령 입력과 도움말

#### 카테고리 구조

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-TREE-01 | `/bp` 트리는 구조 규칙을 지킨다: 잡동사니 분류(`util`) 없음, 트리에 낱말로 등록한 옵션과 글 한 칸 옵션 없음, 같은 명령 묶음이 두 경로에 없음, 한 부모 아래 짧은 이름·긴 이름 동의어 없음, 거울 명령 없음, 설치된 별칭은 모두 있는 경로에 닿음 | `docs.command_tree_shape`, `CommandTreeLintTest` | `CommandTreeLint`, `ModCommandRegister`, `DocTreeCases` |
| CMD-OPT-01 | 옵션의 원래 형태는 `이름=값` 하나이고 한 글자 플래그는 한 사전에서 정한 그 줄임이다(`-h` = `hollow=true`). 플래그는 묶어 써도(`-ah`) 순서를 바꿔도 같고, 값을 받는 옵션은 글을 그대로 받으며(대괄호 안의 공백 포함), 명령이 선언하지 않은 이름이나 낱말은 그 낱말을 짚어 거절된다 | `CommandOptionsTest` | `CommandOptions`, `FlagDictionary`, `OptionsArgument` |
| CMD-OPT-02 | 플레이어는 `custom flag set·delete·list`로 자기 플래그를 만들고, 그 플래그는 기본 플래그처럼 `이름=값`으로 펼쳐진다. 기본 사전의 글자나 빈 펼침은 거절되고, 지운 플래그는 더 적용되지 않는다 | `CommandOptionsTest` | `FlagStorage`, `CommandOptions`, `FlagCommands` |
| CMD-OPT-03 | 한 글자 플래그는 기본 사전의 10개(`-s` `-a` `-o` `-e` `-b` `-h` `-f` `-c` `-d` `-r`)와 플레이어가 정한 것뿐이다. 새 불리언 옵션은 `이름=값`으로만 받고 글자를 따로 주지 않는다. 명령이 엔진에 넘기는 줄도 그 글자를 같은 뜻으로만 쓰고(`edit move`의 `-s` `-a`), 나머지 옵션은 이름으로 넘긴다(`edit maze`는 `algo=` `shape=` … , 모르는 이름은 받지 않음) | `MazeSelectionCommandTest`, `CommandOptionsTest` | `FlagDictionary`, `MazeOptionNames`, `MazeSelectionCommand`, `GenMazeAndShapeCommandHandler`, `EditCommandExecutors` |
| CMD-OPT-04 | `<opts>`와 주요 인자(`direction`, `axis`, `point`, `mask`, `pattern`)의 탭 완성은 선언에서 직접 생성한다: 불리언 옵션은 `=` 뒤에서 `true`·`false`를 함께 제안하고, `dir=`·`mask=`·`ground=`·`mid=`·`base=`·`at=`·`box=` 및 선언된 선택값(`style=`, `mode=`, `from=`, `rng=`)은 값 후보를 완성하며, 이미 입력된 옵션과 그에 해당하는 플래그는 중복 제안에서 제외하고, 각 후보에 타입·용법 툴팁을 붙인다 | `OptionsCompletionTest`, `CommandOptionsTest`, `PatternCompletionTest` | `OptionsArgument`, `CommandOptions`, `PatternSuggestionProvider`, `PatternCompletion`, `DirectionArgumentType`, `AxisArgumentType`, `PointArgumentType`, `MaskArgumentType` |
| CMD-OPT-05 | 어느 `/bp` 명령이든 `for=(i=1..5)`를 붙이면 `$i`에 수를 하나씩 넣어 그 횟수만큼 실행한다. 범위가 여럿이면 모든 조합이고 뒤의 범위가 먼저 돌며, 뒤의 범위는 앞의 이름을 쓸 수 있고(`r=1..$f`) `where=식`은 식이 0이 아닌 조합만 남긴다(모두 합쳐 4096개까지). 나중에 실행할 글을 저장하는 명령(`custom`, 도구 명령)의 글과 별칭 호출의 `for=`는 풀지 않고 그대로 둔다. 매크로 녹화에는 쓴 그대로 한 줄로 남는다 | `CommandVariablesTest`, `command.repeat_for` | `CommandVariables`, `LineRuns`, `LineVariables`, `ValueTemplate` |
| CMD-OPT-06 | `for=` 줄은 편집 하나다: 모든 줄을 먼저 검사해 하나라도 틀리면 그 줄을 보여 주고 아무것도 실행하지 않으며, 작업 큐로 하는 편집은 되돌리기 한 번에 모두 사라지고, 실행 중에 취소하거나 멈추면 아직 시작하지 않은 나머지도 함께 끝난다. 취소하면 앞줄이 놓은 것도 되돌리고, `stop`은 남긴다 | `command.repeat_for`, `jobs.cancel_takes_back` | `LineRuns`, `PlayerWorkQueue`, `FormReader` |
| CMD-OPT-07 | `for=`를 잘못 쓰면(괄호 없음, `이름=처음..끝`이 아님, 두 번 씀, 남는 조합 없음) 고친 형태나 틀린 부분을 알려 주고 거절한다. 치는 동안에는 다 쓰지 않은 `for=(`도 빨갛게 되지 않고, 옵션을 받는 명령은 탭 완성에서 제안한다 | `CommandVariablesTest`, `LineVariablesTest` | `CommandVariables`, `LineVariables`, `OptionsArgument` |
| CMD-OPT-08 | `for=`·`nbt`·`sign`의 범위 자리에 `name=list(이름)`을 쓰면 서버의 `config/buildpali/lists/이름.txt`를 위에서부터 한 줄씩 값으로 쓴다(빈 줄은 건너뜀). 줄은 0부터 센다: `list(이름,0)`은 첫 줄, `list(이름,3..5)`는 그 줄들, `list(이름,$i)`는 `$wall[$i]`와 같은 번호이고 마지막 줄을 넘는 번호는 빠진다. 음수는 거절한다. 쉼표로 나눈 줄은 `$name[0]`, `$name[1]`로 나눠 쓴다. 줄은 글일 뿐이라 그 안의 `$`는 풀지 않는다. 이름에는 글자·숫자·`_`·`-`만 써서 그 폴더 밖은 읽을 수 없고, 없는 목록, UTF-8이 아니거나 1MB보다 큰 파일은 거절한다 | `ValueListFilesTest`, `command.list_file` | `ValueListFiles`, `ValueTemplate`, `OptionsArgument` |
| CMD-OPT-09 | `for=(block=$이름)`은 변수에 든 목록의 항목을 차례로 쓴다. 항목은 `$이름[0]`과 같고(가중치는 뗌), 값이 하나면 한 번 돈다. 다른 범위나 `where=`와 함께 쓸 수 있다. `$이름` 하나만 쓰면 값이 `1..5`나 `list(…)`처럼 생겼어도 다시 읽지 않고 항목으로 본다. 처음과 끝을 적은 `1..$n`은 범위다 | `ValueTemplateTest`, `ArgsServiceTest`, `command.list_file` | `ValueTemplate`, `ArgsService` |
| CMD-NUM-01 | 높이 인자(`near remove above`/`below`, `shape` 원기둥·원뿔·직육면체, `selection` 원기둥, `tool brush cylinder`)는 1부터 받고, 실행한 월드의 높이(차원 타입의 높이, 데이터팩·모드가 바꾼 값 포함)보다 크면 그 높이를 적어 거절한다. | 수동 | `NumberArguments`, `UtilCommands`, `ShapeCommands`, `SelCommands`, `BrushCommands`, `EditCommands`, `BrushAdvancedCommands` |
| CMD-FORM-01 | 해석된 명령 하나는 표준 형태(경로, 레지스트리 타입이 붙은 자리, 이름순 옵션)가 되고, 그 정규 글을 다시 읽으면 같은 형태다. 플래그는 `이름=값`으로 펼쳐진다(`-h`와 `hollow=true`는 같은 형태). `/bp` 트리의 모든 인자는 레지스트리 타입 하나(범위 포함, 예: `integer(1..4064)`)를 가진다 | `FormReaderTest` | `FormReader`, `CommandForm`, `OptionsArgument`, `BuiltinTypes`, `TypeRegistry` |
| CMD-FORM-02 | GUI 편집기의 작업 단추(채우기·바꾸기·쌓기·선택 변형·클립보드·되돌리기, 손잡이로 하는 제자리 회전·반전·밀어내기)는 서버에서 `/bp` 줄을 만들어 플레이어로 명령 해석기에 넘기므로 채팅에 친 명령과 같은 타입·범위·권한 검사를 받는다. 보내는 줄은 모두 명령 트리에서 해석된다 | `EditorOpCommandTest` | `EditorOpActionDispatcher`, `GuiEditorPackets` |
| CMD-NUM-02 | 비율(밀도, 세기 `slope`·`tension`, `selection refine smooth`의 기준, 미로의 `up=`·`loops=`, `near dress`의 `density=`)은 모든 명령에서 패턴·마스크 함수와 같은 0..1이다. 1보다 크고 100 이하인 수는 거절하고 쓸 값을 알려 준다(`30` → `0.3`) | `RatioArgumentTypeTest`, `OptionsSiblingOrderingTest`, `MazeExtrasTest` | `RatioArgumentType`, `MazeBuilder`, `UtilSubcommandExecutors` |
| CMD-NUM-03 | 명령의 인자 이름은 소문자 한 낱말이고, 두 낱말이 필요하면 `_`로 잇는다. 블록을 채우는 인자는 `pattern`, 반복 횟수는 `iterations`, 거리는 `amount`, 비율은 `density`처럼 같은 뜻에 같은 이름을 쓴다 | `OptionsSiblingOrderingTest` | `EditCommands`, `NearBrushCommands`, `BrushCommands`, `SelCommands` |
| CMD-FORM-03 | 편집기의 점 도구와 선택 편집(일그러뜨리기·깨뜨리기·팔레트 바꾸기·자동 음영·표시 엔티티로 회전, 땅 꾸미기·글자·블록 상태·표지판·대칭·클릭한 곳에 붙여넣기)도 서버가 그 범주의 `/bp` 줄(`edit distort`·`shatter`·`replace pairs`·`autoshade`·`rotate … displays`, `near dress`·`state`·`sign`, `generate text`, `tool symmetry`, `clipboard paste`; 클릭한 블록은 `at=`)로 바꿔 명령 해석기에 넘기고, 같은 줄을 채팅에 쳐도 같은 일을 한다. 선택 붓·올가미·마법봉·영역 결합 획, UUID로 고른 표시·엔티티 편집, 능력 켜기, 패널 목록은 화면에서 고른 것이나 드래그 상태에 묶여 GUI 전용으로 남는다. | `EditorOpCommandTest` | `EditorOpActionDispatcher`, `GuiEditorPackets`, `EditCommands`, `UtilCommands`, `GenMazeAndShapeCommandHandler`, `ToolCommands`, `ClipCommands`, `BlockTextPlacer` |
| CMD-TREE-03 | 범주의 정식 이름은 줄이지 않은 낱말(`generate` `clipboard` `schematic` `system` `navigate`)이고 트리에는 줄임 노드가 없다. 줄임 `sel` `gen` `clip` `schem` `sys` `nav`는 모드에 들어 있는 기본 묶음 `short_names`의 별칭으로 `/bp` 아래에서만 통하며, 묶음은 끌 수 있으나 지울 수 없고 설정 폴더의 같은 이름 파일이 대신한다 | `PresetPackManagerTest`, `ChunkAndToolCommandsTest` | `core/logic/src/main/resources/presets/short_names.json`, `PresetPackManager`, `PresetPackService`, `RootAliasCommands`, `PresetCommands` |
| CMD-TREE-04 | 키워드 인자(방향·축·미로 알고리즘·노이즈)의 집합은 정식 낱말만 가진다. 줄임과 다른 이름(`u` `d` `n` `s` `e` `w`, `div`, `backtracker`, `worley` …)은 별칭 묶음의 `words` 절(낱말 → 정식 낱말)이 맡아 그 낱말을 가진 모든 집합에서 통하고(`s`는 방향 south이자 축 z), 묶음을 끄면 함께 빠진다. 자동 완성은 정식 낱말만 보인다 | `KeywordSetTest`, `PresetPackManagerTest`, `MazeAlgorithmKindTest`, `NoiseKindTest` | `KeywordSet`, `PresetPackManager`, `PresetPackService`, `PresetPackCodec`, `core/logic/src/main/resources/presets/short_names.json` |
| CMD-TREE-02 | `docs/spec/command-tree.txt`(명령 참조 `COMMANDS.md`의 원본)는 코어가 등록하는 `/bp` 명령과 줄마다 같다. 다른 모듈이 실행 중에 더하는 줄은 테스트에 모듈 이름과 함께 적는다 | `CommandTreeDocTest` | `ModCommandRegister`, `FormReader` |
| CMD-GRAMMAR-01 | 타입 붙은 명령 목록에서 GBNF(llama.cpp)와 JSON 스키마(Ollama `format`)를 만든다: 명령 줄 하나가 대안 하나이고, 인자는 타입마다 규칙 하나(키워드 집합은 정식 낱말만, 수치는 범위를 스키마의 최소·최대로). `/bp` 트리 전체로 만든 GBNF는 쓰는 규칙이 모두 정의돼 있다. MCP `command.list`는 같은 목록으로 인자 이름·종류·필수 여부를 싣는다 | `CommandGrammarTest`, `FormReaderTest` | `CommandGrammar`, `CommandCatalog`, `FormReader`, `BpCommandReference` |
| CMD-DIR-01 | 방향 인자의 `me`와 방향을 생략한 명령(이동·쌓기·복제·돌출·선택 영역 늘이기, 도형 `dir=me`)은 명령을 낸 순간 플레이어가 보는 방향 하나로 정해진다: 위아래로 45도 이상 기울면 `up`/`down`, 아니면 가로 방향. `forward` `back` `left` `right`는 위아래로 보든 상관없이 플레이어가 향한 가로 방향의 앞·뒤·왼쪽·오른쪽이고, 방향을 받는 곳이면 어디서나 쓴다(축 인자는 제외). 축 인자(뒤집기·회전 축)의 `me`는 그 방향의 축이다. 명령이 하는 일이 방향이면 위치 인자 `<dir>`(이동·쌓기·복제·돌출·선택 영역 늘이기·줄이기·옮기기), 놓는 모양을 바꾸면 옵션 `dir=`(도형, 아이템 브러시)이다. `dir=`는 방향 낱말 전부와 `me`를 받고, 땅에 세우는 레시피는 `up`/`down`을 이유와 함께 거절하며 `me`는 시선의 가로 방향이다 | `KeywordSetTest`, `OptionsSiblingOrderingTest`, `commands.alias_explain_nested` | `Direction`, `DirectionArgumentType`, `AxisArgumentType`, `SelectionOperations`, `ShapeCommands`, `OptionsArgument`, `BrushAdvancedCommands` |
| CMD-DIR-02 | 방향·축 낱말은 `Direction`·`Axis` 한 곳에서 온다. 이름이 `dir`·`axis`인 명령 인자는 공용 인자 타입을 쓰고, 명령·GUI·AI·지형 코드는 방향 낱말을 손으로 늘어놓지 않는다(벡터는 `Direction.toward`로 방향이 된다) | `staticAudit`, `KeywordSetTest` | `Direction`, `Axis`, `DirectionArgumentType`, `AxisArgumentType`, `CompassService`, `SelectionGrabHandler`, `GuiEventHandler` |

#### 권한

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-PERM-01 | 명령 카테고리는 등록 시 지정한 권한 노드를 검사한다(예: `edit`은 `buildpali.edit`, `selection`은 `buildpali.selection`) | `permissions.mod_answers_decide` | `BuildPaliCoreFabricMod`, `EditCommands`, `GenCommands` |
| CMD-PERM-02 | 블록 엔티티 데이터는 블록 엔티티 종류별 키 허용 목록을 거쳐 쓰인다. 목록 밖의 키(모르는 종류는 `id`·이름·`components` 말고 전부)는 빠지고 블록 자체는 놓인다. 명령 블록의 `Command`, 구조물 블록·직소 블록의 데이터는 `buildpali.blockentity.privileged`(권한 모드가 답하지 않으면 운영자 레벨 2)가 있어야 쓰인다 | `BlockEntityPolicyTest`, `BlockEntityWriteGateTest`, `blockentity.policy_paths_actors` | `BlockEntityPolicy`, `BlockEntityWriteGate`, `FabricBulkPlacementHelper`, `FabricWorldAccess`, `NbtEdit` |
| CMD-PERM-03 | 허용된 키의 값도 검사한다: 텍스트 컴포넌트(표지판 글자, 이름, 책 쪽; JSON 문자열과 컴파운드 둘 다)의 클릭 동작 `run_command`·`open_file`은 빠지고 글자는 남는다(`suggest_command`·`open_url`·`change_page`·`copy_to_clipboard`는 둔다). 상자 같은 보관함 안 아이템은 명령 블록·구조물 블록류 아이템이 빠지고 `block_entity_data`·`entity_data` 컴포넌트(옛 `BlockEntityTag`·`EntityTag`)가 빠진다. 스포너는 허용된 몹 종류만, 종류 말고 다른 엔티티 데이터 없이 남는다 | `BlockEntityPolicyTest`, `blockentity.policy_paths_actors` | `BlockEntityPolicy`, `BlockEntityWriteGate` |
| CMD-PERM-04 | 정책은 행위자 단위다: 노드가 있는 플레이어는 그대로 쓰고, 노드가 없는 플레이어와 AI는 CMD-PERM-02·03을 거친다. AI가 플레이어 대신 명령을 실행하는 동안(명령의 편집이 끝날 때까지) 그 플레이어의 쓰기는 플레이어 권한과 상관없이 AI로 본다. 되돌리기는 월드에 있던 데이터를 그대로 되돌린다 | `BlockEntityPolicyTest`, `blockentity.policy_paths_actors` | `BlockEntityWriteScope`, `BlockEntityWriteGate`, `AiCommandRunner`, `ChangeSetImpl` |
| CMD-PERM-05 | 같은 정책이 블록 엔티티를 쓰는 모든 경로에 걸린다: NBT가 붙은 패턴으로 채우기·바꾸기(채팅과 GUI 둘 다, NBT는 대소문자·공백·쉼표까지 쓴 그대로 읽힘), 클립보드 붙여넣기·설계도 불러오기, 다시 하기·기록 되감기·다시 실행, AI 명령, 에디터 NBT 패널(막은 곳은 채팅으로 알림) | `blockentity.policy_paths_actors`, `CommandCaseTest`, `AliasArgsTest` | `FabricBulkPlacementHelper`, `FabricWorldAccess`, `NbtEdit`, `WorldEditCommands`, `SetSelectionCommand`, `ReplaceSelectionCommand`, `MaskParser`, `AliasArgs` |
| CMD-PERM-06 | `/bp`의 모든 명령은 권한 노드를 검사한다. 권한도 OP 레벨도 없는 사람이 실행할 수 있는 것은 도움말·조회와 자기 설정·자기 작업뿐이고, 그 목록은 이유와 함께 테스트에 있다. 목록에 없는 명령이 검사 없이 생기면 테스트가 실패한다 | `CommandPermissionTest`, `permissions.every_way_in` | `ModCommandRegister`, `PermissionService` |
| CMD-PERM-07 | 명령 대신 아이템·키·패킷으로 도구를 써도 같은 노드를 검사한다: 묶은 도구·브러시·스크롤은 `buildpali.brush`, 완드는 `buildpali.selection`, 나침반과 순간 이동은 `buildpali.navigate`, 에디터의 각 동작은 그 명령의 노드다. 모르는 동작은 아무 일도 하지 않는다 | `PacketActionNodesTest`, `permissions.every_way_in` | `EditorOpActionDispatcher`, `ServerWandActionHandler`, `ToolEventHandler`, `BrushEventHandler`, `LongRangeClickHandler` |
| CMD-PERM-08 | AI의 답과 MCP가 실행하는 줄은 건축 명령만 된다: `/bp`의 편집·조회 명령과 `setblock`·`fill`·`clone`·`execute`·`summon`·`particle`·`playsound`·`say`·`tellraw`. 플레이어가 OP여도 `/op` 같은 서버 명령, 서버 설정, 별칭·매크로, `/bp ai`는 `execute … run` 뒤에 있어도 거절하고 무엇을 거절했는지 알린다. 나중에 명령을 실행하는 블록·엔티티·클릭 글(`command_block`, `run_command`)도 거절한다 | `AiCommandPolicyTest` | `AiCommandPolicy`, `AiCommandRunner`, `AiContextSupport`, `FabricMcpCommandRunner` |
| CMD-PERM-09 | 명령을 실행하거나 아무 블록의 데이터를 담을 수 있는 엔티티(명령 블록 광산 수레, 스포너 광산 수레, 떨어지는 블록)는 `buildpali.blockentity.privileged`가 있어야 NBT 패널로 고치거나 클립보드·스키매틱에서 놓을 수 있다. 탄 엔티티도 본다. NBT 패널은 보호된 땅의 블록과 엔티티를 고치지 않는다 | 수동 | `BlockEntityWriteGate`, `EntityCopies`, `NbtEdit` |
| CMD-LIMIT-01 | 괄호·부호가 64겹보다 깊은 마스크·패턴, 128겹보다 깊은 NBT는 이유를 알리며 거절한다(서버 스레드의 스택이 넘쳐 서버가 꺼지지 않게) | `InputDepthTest` | `InputDepth`, `MaskParser`, `PatternParser` |
| CMD-LIMIT-02 | 클라이언트가 보내는 패킷마다 플레이어별 초당 횟수 제한이 있고, 넘은 것은 버리며 로그에 1분에 한 번 남긴다. 무거운 동작은 여러 번으로 센다. 길이 제한을 넘거나 잘린 패킷은 다른 동작으로 읽지 않고 거절한다. 월드 밖 좌표와 불러오지 않은 땅은 읽지 않는다 | `ClientPacketsTest`, `RateLimiterTest`, `PacketActionNodesTest`, `staticAudit` | `ClientPackets`, `RateLimiter`, `BuildPaliNetworking` |
| CMD-PERM-10 | 클립보드의 엔티티도 권한에 따라 걸러 놓는다. 명령 블록 수레는 어디서 왔든 `buildpali.blockentity.privileged`가 있어야 놓인다. 그 권한이 없으면 파일이나 공유 코드에서 온 엔티티는 디스플레이·갑옷 거치대·액자·그림·수레·보트 같은 장식과 평범한 몹만 놓이고, 몹은 모습·자세·장비·이름만 남는다(폭발 크기, 능력치, 효과 같은 값은 빠짐). `edit move -e`와 `clipboard cut -e`는 놓을 권한이 없는 엔티티를 집지 않고 제자리에 둔다. 빠진 엔티티 수는 채팅으로 알린다 | `BlockEntityPolicyTest`, `entities.refused_ones_stay` | `BlockEntityPolicy`, `BlockEntityWriteGate`, `EntityCopies` |

#### 도움말

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-HELP-01 | `/bp help`는 카테고리 목록, `/bp help <경로>`는 그 카테고리나 명령의 도움말을 보여 준다 | `help.bare_equals_help` | `HelpCommands`, `HelpTreeResolver`, `HelpPageFormatter` |
| CMD-HELP-02 | 하위 명령 없이 카테고리나 명령만 치면(`/bp system`, `/bp edit move`) 그 도움말이 나온다 | `help.bare_equals_help` | `HelpCommands`, `EditCommands` |
| CMD-HELP-03 | 등록된 모든 명령에 도움말 항목이 있다 | `help.covers_every_command` | `HelpRegistry`, `HelpDefaultCategories` |
| CMD-HELP-04 | 잘못된 경로에서 돌아가기를 누르면 마지막으로 맞은 도움말이 열린다. 첫 단어부터 틀리면 첫 화면으로 돌아간다 | `help.bare_equals_help` | `HelpPageFormatter`, `HelpTreeResolver` |
| CMD-HELP-05 | 노란색 항목 이름을 누르면 도움말이 열리고, 사용법과 예시의 `[입력]` 줄을 누르면 채팅창에 명령이 들어간다. 그룹에 명령 목록이 있으면 `명령어` 제목이 붙는다 | `help.bare_equals_help`, 수동(색상) | `HelpPageFormatter` |
| CMD-HELP-06 | BuildPali가 스스로 내놓는 명령(도움말 예시, 문법 도움말의 패턴·마스크, AI 프롬프트의 예시, 채팅 안내, GUI가 보내거나 보여 주는 줄)은 모두 지금의 명령 트리와 해석기에 맞는다. 안내에는 끌 수 있는 단축 이름(`sys`, `clip`) 대신 전체 이름을 쓴다 | `GivenCommandsTest` | `HelpDefaultCategories`, `AiService`, `GuiEditorPackets` |

#### 좌표와 영역 지정

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-COORD-01 | 선택 영역이 필요한 편집 명령은 선택 영역이 없으면 실행하지 않고 거절 메시지를 보낸다 | `cmd.refusals_and_sys_answers` | `SelectionCommandContext`, `ShapeCommandExecutor` |

### 선택과 편집

#### 영역 조작

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SELECTION-03 | `selection pos1`/`pos2`는 인자가 없으면 플레이어 위치, `<x> <y> <z>`가 있으면 그 좌표를 점으로 정한다 | `sel.trim_to_blocks` | `SelCommandExecutor`, `SelCommands` |
| CMD-SELECTION-04 | 점을 받는 명령(`selection pos1`·`pos2 [<point>]`, `navigate jumpto`·`thru [<point>]`, `selection lasso add`·`lasso3d add`, `generate path point`)의 점은 `PointArgumentType` 하나다: `me`(선 자리), `aim`(256블록 안의 바라보는 블록, 없으면 거절), `pos1`/`pos2`(선택 모서리, 없으면 거절), 마인크래프트 좌표(`x y z`, `~ ~1 ~`, `^ ^ ^2`). 다른 낱말은 받는 낱말 목록과 함께 거절한다. 옵션 `at=`도 `x,y,z`와 함께 `me`·`aim`·`pos1`·`pos2`를 같은 규칙으로 받는다 | 수동 | `PointArgumentType`, `OptionsArgument`, `SelCommandExecutor`, `SelCommands`, `NavCommands`, `GenPathCommandHandler` |
| CMD-SELECTION-05 | `selection info`(`size`)는 선택 영역 정보를 보여 준다 | 수동 | `SelCommandExecutor`, `SelCommands` |
| CMD-SELECTION-07 | `selection expand`/`contract`/`shift <양> [방향]`: 방향은 up/down/north/south/east/west/me, 생략하거나 me면 바라보는 수평 방향, 모르는 방향은 거절 | `selection.expand`, `SelectionExpandContractTest` | `SelectionOperations`, `SelTransformHandler`, `SelCommands` |
| CMD-SELECTION-COUNT-01 | `selection count <블록>`은 선택 영역의 그 블록 수, `selection distribution`는 종류별 분포를 많은 순으로 보여 준다(`-d` 상태 포함, `-c` 클립보드) | `SelectionAndEnvCommandsTest` | `UtilAnalysisHandler`, `CountSelectionCommand`, `DistrSelectionCommand` |
| CMD-SELECTION-CHECK-01 | `selection check walk`는 열마다 가장 윗면에 서서 옆 열로 가는 단차를 오르막 높이로 나눈다: 0.6 이하 걷기, 1.25 이하 점프, 그 위 막힘. 계단은 낮은 쪽 반을 먼저 밟는다. 세 비율과 점프·막힘의 y 범위, 예시 좌표를 보여 준다(꽉 찬 블록 돔: 꼭대기 걷기, 비탈 점프, 맨 아래 단 막힘) | `BuildPhysicsTest` | `WalkCheck`, `SelectionCheckHandler`, `UtilCommands` |
| CMD-SELECTION-CHECK-02 | `selection check water [at=<점>] [level=<y>]`는 시작점(기본 영역 중심)에서 물이 면으로만 퍼질 때 선택 상자 밖에 닿는지 본다. `level`이 없으면 여섯 면 모두(닫힘), 있으면 그 높이 아래에서 옆과 아래로만(그릇, 위가 뚫려도 담음). 새면 열린 곳 수와 좌표를 보여 준다. 모서리로만 맞닿은 블록 사이로는 물이 지나가지 않는다 | `BuildPhysicsTest` | `WaterCheck`, `SelectionCheckHandler`, `UtilCommands` |
| CMD-SELECTION-CHECK-03 | `selection check gravity`는 아래 칸이 공기·유체·불·덮어쓸 수 있는 블록인 중력 블록(바로 떨어짐)과 그 위에 이어 쌓인 중력 블록(따라 떨어짐)을 센다. 선택 영역 바로 아래 층은 월드에서 읽는다 | `BuildPhysicsTest` | `GravityCheck`, `SelectionCheckHandler`, `UtilCommands` |
| CMD-SELECTION-CHECK-04 | `selection check`(종류 없음)는 걷기·물(영역 중심에서 닫힘 검사)·중력을 한 번에 요약하고, 100만 블록이 넘는 상자는 거절한다. 블록 성질(충돌 윗면, 물이 들어가는가, 떨어지는가)은 바닐라 블록 상태에서 읽는다 | 수동 | `SelectionCheckHandler`, `UtilCommands` |

#### 선택

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SELECTION-09 | `selection connected [limit]`는 바라보는 블록과 이어진 같은 블록을 선택한다(기본 50,000, 최대 500,000). `connect=face/edge/corner`는 닿는 방식(기본 `face`), `match=block/state/solid/any`는 같은 블록으로 보는 기준(기본 `block`)이다 | `ConnectedSelectorOptionsTest`, `selection.connected_options` | `ConnectedSelector`, `SelConnectedHandler`, `SelCommands` |
| CMD-SELECTION-14 | 바라보는 블록에 하는 명령(`selection connected`, `selection face`, `tool apply`)은 설정한 거리 안에서 조준한 블록을 쓴다. 엔티티는 지나치고, 조준한 블록이 없으면 이유를 말하고 아무것도 바꾸지 않는다. `tool apply`는 손에 든 아이템의 브러시를 쓰고, 없을 때만 편집기에서 설정한 브러시를 쓴다 | `brush.commands_use_looked_at`, `selection.connected_options` | `RaycastHelper`, `SelLassoHandler`, `BrushCommandExecutor`, `SelConnectedHandler` |
| CMD-SELECTION-10 | `selection ellipsoid <rx ry rz> [at=x,y,z]`는 서버 작업량 한도 이내(기본 256, 최대 512)의 반지름으로 타원체를 선택한다 | `schem.nbt_keeps_copy_shape` | `SelGeometryHandler`, `SelCommands` |
| CMD-SELECTION-11 | `selection grow [1~64]`는 선택 영역을 이웃 블록으로 넓힌다 | 수동 | `SelTransformHandler`, `SelCommands` |
| CMD-SELECTION-12 | `selection union`/`intersect`/`subtract`는 지금 선택 영역과 저장된 영역(`selection region save`)을 합치고 겹치고 뺀다 | `selection.union_fills_only_boxes` | `SelStorageHandler`, `SelCommands` |
| CMD-SELECTION-13 | `selection expand max [up/down/vertical]`은 선택 영역을 월드 끝(위·아래 또는 전체 높이, 기본 `vertical`)으로 늘린다 | `OptionsSiblingOrderingTest` | `SelTransformHandler`, `SelectionOperations` |

#### 영역 채우기

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-01 | `edit set <패턴>`은 선택 영역 전체를 패턴으로 채우고, 같은 플레이어의 편집은 보낸 순서대로 적용된다 | `selection.set`, `edit.jobs_apply_in_order` | `SetSelectionCommand`, `EditCommandExecutors`, `EditCommands` |

#### 1. 기본 채우기 / 교체

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-02 | `/bp edit` 선택 편집 명령(`set`, `replace`, `walls`, `faces`, `center`, `line`, `hollow`, `smooth`, `naturalize`, `overlay`, `flora`, `green`, `snow`, `thaw`, `lay`, `fall`, `swap`, `move`, `stack`, `clone`, `rotate`, `flip`, `forest`, `snowsmooth`, `update`, `relight`, `regen`, `remap`, `deform`)은 `box=x1,y1,z1..x2,y2,z2` 옵션으로 현재 선택 영역을 건드리지 않고 대상 박스를 지정한다 | `edit.rotate_flip_and_box_override` | `EditCommandExecutors`, `EditCommands`, `BoxOption` |
| CMD-EDIT-03 | `edit replace <대상> <교체>`는 대상 마스크에 맞는 블록만 바꾸고, 인자가 하나면 공기가 아닌 블록 전부를 바꾼다 | `edit.replace_exact_and_type` | `ReplaceSelectionCommand`, `EditCommandExecutors` |
| CMD-EDIT-04 | `edit overlay <패턴>`은 각 기둥의 맨 위 블록 바로 위에 패턴을 한 겹 놓는다 | `SelectionAndEnvCommandsTest` | `OverlaySelectionCommand`, `EditCommandExecutors` |
| CMD-EDIT-05 | `edit naturalize`는 각 기둥의 맨 위를 잔디, 그 아래 2칸을 흙으로 바꾼다 | 수동 | `NaturalizeSelectionCommand`, `EditCommandExecutors` |
| CMD-EDIT-06 | `edit surface <패턴> [depth=<n>]`은 각 기둥에서 땅의 맨 위부터 n칸(기본 1, 1..32)을 패턴으로 바꾸고, 사이의 공기는 그대로 둔다. layer 브러시와 같은 연산이다 | `fawe.lay_and_recursive`, `TerrainOperationsTest`, `OptionsSiblingOrderingTest` | `TerrainLayer`, `TerrainSelectionCommand`, `EditCommands` |
| CMD-EDIT-RAISE-01 | `edit raise`·`lower <높이 1~32> [edge=<0~32>] [mask=] [box=]`는 선택 영역의 모든 기둥에서 맨 위 블록을 그 높이만큼 위로 복사하거나 위에서 그만큼 지운다. 맨 위는 선택 영역 높이 전체에서 찾고, `edge=n`이면 경계에서 안쪽 n칸 동안 높이를 줄인다. 올리고 내리는 브러시와 같은 연산이고 브러시 결과는 옮기기 전과 같다 | `TerrainRaiseTest`, `RaiseBrushTest`, `OptionsSiblingOrderingTest` | `TerrainRaise`, `TerrainArea`, `TerrainSelectionCommand`, `RaiseBrush`, `EditCommands` |
| CMD-EDIT-TERRAIN-01 | 지형 브러시의 연산은 한 곳에만 있고 브러시와 `edit` 명령이 같이 쓴다: `edit flatten`·`erode`·`scatter`·`surface`·`morph`·`fillgaps`는 선택 영역의 기둥을 높이 전체에서 찾고, `edge=`(flatten·erode·scatter)는 경계 쪽 세기를 줄인다. gravity 브러시는 `edit fall`과 같은 연산이다. 브러시 결과는 옮기기 전과 같다(고정 시드) | `TerrainBrushPinTest`, `TerrainOperationsTest`, `OptionsSiblingOrderingTest` | `TerrainArea`, `TerrainSelectionCommand`, `TerrainFlatten`, `TerrainErosion`, `TerrainScatter`, `TerrainLayer`, `TerrainMorph`, `TerrainGravity`, `TerrainFaces`, `EditCommands` |
| CMD-EDIT-SET-AT-01 | `edit set <패턴> at=x,y,z`는 선택 영역 대신 그 한 칸에만 놓는다(좌표 낱말은 도형의 `at=`과 같음). `box=`와 함께 쓰면 거절한다 | `command.repeat_for` | `OptionsArgument`, `EditCommandExecutors` |
| CMD-EDIT-07 | `edit set air`는 대상 영역을 공기로 비운다 | 수동 | `EditCommands` |
| CMD-SEED-01 | 무작위로 고르는 패턴(섞기 목록, `anystate`, `weight`, `scatter`, `spread` 무리, `hotbar()`)은 칸의 위치와 명령의 시드로 고른다. 같은 시드면 새로 읽은 패턴도 같은 칸에 같은 블록 상태를 내고, 여러 스레드로 나눠 처리하거나 처리 순서를 섞어도 결과가 같다. `cycle(...)`는 x+y+z 순서로 돌아간다 | `PatternDeterminismTest`, `FawePatternSyntaxTest`, `MaskPatternSyntaxTest`, `SectionHaloEditTest` | `PositionRandom`, `RandomPattern`, `WeightedPattern`, `ScatterPattern`, `SpreadPattern`, `HotbarPattern`, `CyclePattern`, `SessionPatternContext`, `SectionHaloExecutor` |
| CMD-SEED-02 | 편집·도형 명령은 `seed=<정수>`를 받아 무작위 패턴에 그 시드를 준다. 같은 시드로 다시 실행하면 같은 결과가 나온다. 주지 않으면 명령마다 새 시드를 뽑아 붙은 두 명령이 같은 무늬를 되풀이하지 않고, 쓴 시드는 `WorldEditCommands`의 `seed()`로 남는다. 정수가 아니면 거절한다 | `CommandSeedTest` | `WorldEditCommands`, `CommandExecutionHelper`, `OptionsArgument`, `ShapeCommandExecutor` |
| CMD-SEED-03 | 패턴·마스크 패키지는 공유되거나 시드 없는 난수(`ThreadLocalRandom`, `Math.random`, 인자 없는 `new Random()`)를 쓰지 않는다 | `staticAudit` | `gradle/conventions/static-audit.gradle.kts` |
| CMD-SEED-04 | 확률 마스크 `chance(...)`(`PercentMask`)는 칸의 위치와 편집의 시드로 칸을 고른다. 같은 `seed=`면 같은 칸을 고르고, 같은 편집 안의 무작위 패턴과 같은 시드를 쓴다 | `NeighbourReadOrderTest`, `pattern.seed_repeats` | `PercentMask`, `MaskBinding`, `WorldEditCommands`, `ReplaceSelectionCommand`, `MaskedPattern` |
| CMD-SEED-05 | `/bp tool seed <정수>`는 그 플레이어의 브러시 칠하기와 도구 클릭이 쓸 시드를 고정해, 같은 칸에 같은 무작위 블록이 나오게 한다. `off`는 고정을 풀어 칠할 때마다 새 시드를 뽑게 하고, 인자가 없으면 지금 상태를 알려 준다. 정수가 아니면 거절한다 | 수동 | `SessionEditRunner`, `ToolCommands`, `BrushApplyExecutor`, `ToolActionExecutors` |
| CMD-SEED-06 | `seed=` 없이 실행한 편집이 무작위 값을 썼으면 결과 메시지 끝에 쓴 시드를 `seed=수`로 알려, 그대로 붙여 다시 만들 수 있다. 무작위가 없거나 시드를 적었으면 알리지 않는다 | `CommandSeedTest`, `PositionChoicesTest` | `PositionRandom`, `WorldEditCommands`, `ShapeProgressCoordinator` |
| CMD-READ-01 | 이웃 칸을 읽는 마스크·패턴(`#surface`, `>stone` 같은 인접·오프셋 마스크, 경사·각도 마스크, `is(마스크,dx,dy,dz)` 식, `#mask` 패턴, 오프셋·`spread` 패턴)이 든 편집은 처리 순서와 상관없이 편집 전 상태를 읽는다. 5만 칸이 넘어도 같은 편집이 이미 쓴 칸을 다시 읽지 않는다. 마스크·패턴은 읽는 거리를 선언하고, `and`·`or`·`not` 조합과 감싸는 패턴은 부분의 최댓값을 가진다 | `NeighbourReadOrderTest` | `AsyncEditSession`, `ReadDistance`, `CompositeMask`, `MaskedPattern`, `WorldEditCommands`, `ReplaceSelectionCommand`, `BrushApplyExecutor` |
| CMD-READ-02 | 이웃을 읽는 편집은 200만 칸까지 영역 전체를 정한 뒤에 쓴다. 그보다 크면 쓰면서 나아가되, 이미 넘긴 칸은 넘기기 전에 기억한 옛 블록으로 읽어 결과가 같다. 명령, 바꾸기의 from 마스크, 브러시와 GUI 도구의 편집이 이 방식으로 읽는다 | `NeighbourReadOrderTest` | `AsyncEditSession`, `PreEditValues`, `PreEditWorldView`, `WorldEditCommands`, `ReplaceSelectionCommand`, `SessionEditRunner`, `BrushApplyExecutor`, `HeldWritesLimitException` |

#### 2. 구조 윤곽 및 중공

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-08 | `edit walls`는 안쪽을 유지하고 옆 4면, `edit faces`(`we_compat`의 `outline`)는 6면 모두를 패턴으로 채운다 | `selection.walls` | `WallsSelectionCommand`, `FacesSelectionCommand`, `EditCommands` |
| CMD-EDIT-09 | `edit center`는 선택 영역 가운데 블록(짝수 길이 축에서는 2칸)을 채운다 | `SelectionAndEnvCommandsTest` | `CenterSelectionCommand`, `EditCommandExecutors` |
| CMD-EDIT-10 | `edit line`은 pos1에서 pos2까지 직선을 긋는다 | 수동 | `LineSelectionCommand`, `EditCommandExecutors` |
| CMD-EDIT-11 | `edit hollow [두께 1~10, 기본 1]`은 겉 두께만 남기고 속을 비운다 | 수동 | `HollowSelectionCommand`, `EditCommands` |

#### 3. 이동, 복제, 돌출 (Move / Stack / Clone / Extrude)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-ENT-01 | `edit move`·`edit stack`·`edit clone`에 `entities=true`(`-e`)를 주면 선택 영역 안의 엔티티(플레이어 제외)도 블록과 함께 가고, 옮긴 엔티티는 같은 엔티티로 남는다. 새로 놓을 수가 4096개를 넘으면 아무것도 하지 않고 거절한다. 블록과 엔티티는 되돌리기 한 번이다. 옵션이 없으면 엔티티는 그대로 있다 | `entities.go_with_edits` | `EntitiesAlong`, `EntityCopies`, `EntityHistory`, `EditCommandExecutors` |
| CMD-EDIT-12 | `edit move <1~1000> [방향]`은 블록을 옮기고 원래 자리는 비운다. 방향 생략 시 me | `selection.move` | `MoveSelectionCommand`, `EditCommands` |
| CMD-EDIT-13 | `edit stack <1~100> [방향]`은 선택 영역을 그 방향으로 이어 붙여 반복한다 | `selection.stack` | `StackSelectionCommand`, `EditCommands` |
| CMD-EDIT-14 | `edit clone <1~1000> [방향]`은 원본을 남긴 채 그만큼 떨어진 곳에 복제본을 놓는다 | `selection.clone` | `CloneSelectionCommand`, `EditCommands` |
| CMD-EDIT-15 | move/stack/clone의 `-s`는 선택 영역도 함께 옮기고, move의 `-a`는 선택 영역의 공기를 옮기지 않는다 | 수동 | `EditCommands`, `MoveSelectionCommand` |
| CMD-EDIT-16 | `edit extrude <-64~64> [방향]`은 그 방향 면을 돌출(양수)하거나 함몰(음수)시킨다 | 수동 | `EditCommandExecutors`, `EditCommands` |

#### 4. 회전 및 반전 (In-place Transform)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-17 | `edit rotate <-360~360> [x/y/z]`(소수 각도 가능, 예: `22.5`)와 `edit flip [축/me]`은 `clipboard rotate/flip`과 같은 인자 규약으로 선택 영역을 제자리 회전·반전한다 | `gizmo.rotate_inplace`, `gizmo.flip_inplace`, `edit.rotate_flip_and_box_override` | `ClipboardTransformService`, `EditCommands`, `EditCommandExecutors`, `EditorOpActionDispatcher` |

#### 5. 자연 효과 및 생태계

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-18 | `edit green`은 노출된 흙을 잔디로, `edit snow`는 노출된 표면에 눈 한 겹, `edit thaw`는 눈과 얼음만 없앤다 | `SelectionAndEnvCommandsTest` | `GreenSelectionCommand`, `SnowSelectionCommand`, `ThawSelectionCommand` |
| CMD-EDIT-19 | `edit flora [밀도 0..1, 기본 0.1]`은 땅 위에 꽃·풀을, `edit forest [수종, 기본 tree] [밀도 0..1, 기본 0.05]`는 나무를 심는다 | `gen.flora_and_forest`, `FloraSelectionCommandTest` | `FloraSelectionCommand`, `EditCommands` |
| CMD-EDIT-20 | `edit smooth [1~10, 기본 1]`은 선택 영역의 표면을 많아야 그 횟수만큼 다듬고(규칙은 `BRG-SMOOTH-01`~`04`), 읽기에 너무 큰 영역은 거절한다 | 수동 | `SmoothSelectionCommand`, `EditCommands` |
| CMD-EDIT-21 | `edit snowsmooth [반복 1~10] [최대적재 0~8]`은 눈 층 높이를 고른다 | `edit.snowsmooth`, `SnowSmootherTest` | `SnowSmoother`, `EditCommands` |

#### 6. 월드 상태 및 물리 갱신

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-22 | `edit fall`은 선택 영역에서 떠 있는 블록을 기둥마다 아래로 떨어뜨린다 | 수동 | `FallSelectionCommand`, `EditCommands` |
| CMD-EDIT-23 | `edit update`(=`shapes`, `we_compat`의 `fixblocks`)는 블록 연결 모양을, `update physics`는 물리까지 갱신한다 | `edit.update_shapes` | `EditCommandExecutors`, `EditCommands` |
| CMD-EDIT-24 | `edit light relight/block/sky/clear [box=]`은 선택 영역이나 상자의 빛을 재계산하거나 블록·하늘 빛(0~15, clear는 0)을 설정하고 되돌릴 수 있다 | `clipboard.slots_rotate_axis_flip_paste_opts`, `util.setlight_undo`, `OptionsSiblingOrderingTest` | `EditCommands`, `UtilSubcommandExecutors`, `UtilCommandExecutor`, `LightEdits` |
| CMD-EDIT-LIGHT-PLACE-01 | `edit light place <광원> [side=] [target=] [mount=] [cells=] [box=]`은 선택 영역(또는 상자)에서 목표 블록 빛보다 어두운 칸을 실제 빛 퍼짐으로 덮는 가장 적은 광원을 골라 놓는다. 빛이 다 계산된 뒤 게임의 빛 값으로 목표 미만 칸 수를 보고한다 | `LightCoverTest`, `light.place_meets_target` | `LightCover`, `LightGrid`, `LightFlood`, `LightPlacement`, `EditCommandExecutors` |
| CMD-EDIT-LIGHT-PLACE-02 | 어떤 후보 자리로도 빛이 닿지 않는 칸은 빼놓지 않고 세어 알리고 표시한다 | `LightCoverTest` | `LightCover`, `LightPlacement` |
| CMD-EDIT-LIGHT-PLACE-03 | `preview=true`는 월드를 바꾸지 않고 광원 수·하한·밝힐 수 없는 칸만 보여 준다. 빛을 내지 않는 블록, `mount=on`에 빛을 막는 블록, `mount=flush`에 꽉 찬 불투명 블록이 아닌 블록은 거절한다 | 수동 | `LightPlacement`, `EditCommandExecutors` |
| CMD-EDIT-LIGHT-PLACE-04 | 광원 배치는 한 번의 편집으로 기록되어 되돌릴 수 있고, 빛은 다른 편집과 같은 경로로 갱신되어 바닐라로 같은 블록을 놓은 결과와 빛이 같다 | `light.place_meets_target` | `LightPlacement`, `SessionEditRunner` |
| CMD-EDIT-LIGHT-DARK-01 | `edit light dark [side=] [target=] [cells=] [box=]`은 지금 게임의 블록 빛으로 목표보다 어두운 칸을 세고 표시한다 | 수동 | `LightPlacement`, `EditCommandExecutors` |
| CMD-EDIT-25 | `edit regenerate`은 선택 영역을 월드 시드로 처음 지형으로 되돌린다. 작업 대기열에서 청크 하나씩 만들며(최대 64청크), 그동안 서버는 멈추지 않는다. 바꾼 칸 수는 끝났을 때 알린다 | `edit.regen_restores_terrain`, 수동 | `RegenEngine`, `EditCommandExecutors`, `EditCommands` |

#### 7. 변형 및 교환 (Deform / Swap / Remap)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-26 | `edit swap <블록1> <블록2>`는 선택 영역에서 두 블록 종류를 맞바꾼다 | 수동 | `SwapSelectionCommand`, `EditCommandExecutors` |
| CMD-EDIT-27 | `edit remap material <원재질> <대상재질>`은 원본 재질 계열의 블록을 대상 계열의 같은 역할로 바꾼다(참나무 원목·판자·계단, 조약돌·계단·담장 등). 대응 블록이 없는 칸은 유지한다. 기존 두 재질 입력과 `원>대상`도 지원한다 | `MaterialRemapperTest` | `RemapSelectionCommand`, `FabricBlockInfo`, `EditCommandExecutors` |
| CMD-EDIT-29 | `edit remap form <원형태> <대상형태>`는 각 재질 계열에서 원형태만 같은 계열의 대상형태로 바꾼다. `full`은 계열의 원본 블록이며 대응이 없는 칸은 유지한다 | 수동 | `FabricBlockInfo`, `RemapSelectionCommand`, `EditCommands` |
| CMD-EDIT-28 | `edit deform <식>`: 대입식(`y+=...`)이면 각 칸이 옮겨진 점의 블록을 가져오고, 참/거짓 식이면 거짓인 칸을 깎는다. 틀린 문장은 이름을 대며 거절 | `edit.deform_moves_blocks`, `DeformExpressionTest` | `DeformSelectionCommand`, `DeformExpression` |

#### 주변 편집 (`near`)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-NEAR-01 | `near drain`/`fix water`/`fix lava`/`fix liquid <반경> [at=x,y,z] [mask=]`는 작업량 반경 한도 안에서 물·용암을 없애거나 근원 블록으로 되돌린다 | `util.drain` | `UtilEditEngine`, `UtilCommandExecutor` |
| CMD-NEAR-02 | `near fill <패턴> <반경> [깊이] [recursive=true] [at=x,y,z] [mask=]`는 주변 구멍을 채운다 | 수동 | `UtilCommandExecutor`, `UtilCommands` |
| CMD-NEAR-03 | `near remove above`/`below <크기> [높이] [at=x,y,z] [mask=]`는 위·아래 블록을 없애고, `near remove block <마스크> <반경> [at=] [mask=]`는 마스크에 맞는 블록을 없앤다 | `util.removeabove` | `UtilEditEngine`, `UtilCommandExecutor` |
| CMD-NEAR-04 | `near extinguish` `[반경, 기본 40] [at=x,y,z] [mask=]`는 주변 불을 끈다 | `util.extinguish` | `UtilSubcommandExecutors`, `UtilCommands` |
| CMD-NEAR-05 | `near remove mobs [반경] [armorstands=true] [at=x,y,z]`는 적대적 몹(`armorstands=true`면 갑옷 거치대까지)을 없애고, `near remove entity <종류> [반경] [at=x,y,z]`는 지정 엔티티를 없앤다. 반경 생략 시 서버 `maxSearchRadius`를 쓴다. 전리품은 나오지 않고 `/bp history undo` 한 번으로 돌아온다 | `entities.remove_undo` | `UtilEntityCleanupHandler`, `UtilCommandExecutor`, `EntityHistory` |
| CMD-NEAR-07 | `near flora/forest/pumpkins`는 중심 위치(생략 시 플레이어, `at=x,y,z`·`mask=` 지원) 주변 작업량 반경 안에 식물·나무·호박을 밀도만큼 놓는다 | `gen.pumpkins` | `UtilCommands`, `FeatureScatter`, `ShapeCommandExecutor` |
| CMD-NEAR-08 | `near replace`에서 `notair()`와 `!air()`는 모든 공기 변종을 제외한다. 원본 필터 또는 대안 목록에 단독 `*`가 있으면 치환 전에 거절하고 `notair()`를 안내한다 | `UtilEditEngineTest` | `UtilEditEngine`, `UtilCommandExecutor` |
| CMD-NEAR-09 | 브러시로만 있던 지형 연산(`erode` `raise` `lower` `flatten` `fillgaps` `gravity` `pull` `morph` `scatter` `layer`)은 `near <연산> <반경> … [at=] [mask=]`으로도 부를 수 있고(`layer`는 `mid=`/`base=` 포함), 같은 브러시를 그 점(생략 시 선 자리)에서 한 번 실행한다. `near sculpt`·`near dress`·`near biome`도 브러시 반경 한도를 쓰며, 반경이 서버의 브러시 한도보다 크면 한도를 적어 거절한다 | `OptionsSiblingOrderingTest` | `NearBrushCommands`, `BrushApplyExecutor`, `NearSculptCommandHandler`, `Clentaminator`, `EditLimits` |

#### 월드 (`world`)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-WORLD-RELIGHT-01 | `world relight`는 선택 없이 현재 차원에서 실행 시점에 로드된 청크를 대상으로 조명을 갱신한다. 작업 중 언로드된 청크는 건너뛴다 | `world.relight_loaded_scope`, 수동(언로드) | `WorldRelight` |
| CMD-WORLD-CHUNKINFO-01 | `world chunk info`는 서 있는 청크의 좌표와 리전 파일을 알려 주고, `world chunk pregenerate`는 청크를 미리 생성·조회·중지한다 | `util.pregen`, `ChunkAndToolCommandsTest`, `OptionsSiblingOrderingTest` | `SelTransformHandler`, `UtilPregenHandler`, `UtilCommands` |

### 패턴과 마스크

#### 패턴 문법

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-PAT-01 | 패턴은 블록 ID(네임스페이스·모드 블록 포함)를 받는다. 쉼표 목록의 블록을 같은 확률로 고르고, `weight(수,패턴)`은 지정한 비율로 고른다 | `MaskPatternSyntaxTest`, `FawePatternSyntaxTest` | `PatternParser`, `PatternArgumentType`, `WeightedPattern`, `RandomPattern` |

#### 탭 자동완성

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-PAT-02 | 블록·패턴 자리에서 Tab을 누르면 입력한 글자로 거른 블록 목록이 나온다 | 수동 | `PatternSuggestionProvider`, `BlockSuggestionProvider` |

#### 패턴

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-PAT-03 | 패턴은 `clipboard()`(오프셋 인자 가능), `same()`(지금 블록 유지), `hand()`, `offhand()`, `pos1()`(명령을 내린 때의 첫 점의 블록, 상태와 데이터까지), `biomesurface()`, `surfacelayer(겹,패턴)`, `noise(종류,목록,size=,seed=)` 등 함수 문법을 받는다. `hand([facing=east])`처럼 상태를 덧씌울 수 있고, 들거나 정한 블록이 없으면 있던 블록을 그대로 둔다. `keep(#태그)`는 태그의 블록으로 바꾸되 있던 상태를 지킨다 | `MaskPatternSyntaxTest`, `pattern.fawe_shade_biome_radius`, `pattern.offhand_and_pos1` | `PatternParser`, `PatternFunctions`, `HandPattern`, `PatternBindings` |
| CMD-PAT-04 | 사용자 함수는 `mask`, `pattern`, `number`, `position`, `offset`을 인자와 반환 타입으로 사용하고 뒤쪽 선택 인자에는 기본값을 적용한다. 중복 이름, 내장 이름 재정의, 잘못된 인자 수·타입과 재귀 호출은 거절한다 | `UserFunctionsTest` | `UserFunctions`, `FunctionValues`, `PatternParser`, `MaskParser` |
| CMD-PAT-05 | 숫자 식은 사칙연산과 괄호, 오프셋은 합·차·부호 반전·정수 배율을 지원한다. x/y/z는 위치·오프셋의 성분을 숫자로 돌려준다. 숫자 자리에는 수식과 같은 상수·함수(`pi`, `sqrt(16)`, `max(2,3)`)를 쓸 수 있다(수식 엔진이 읽음). 정의되지 않은 타입 조합, 0 나누기, 유한 범위를 벗어난 결과, 위치·우연·월드를 읽는 이름(`x`, `rand`, 노이즈, `is`)과 산술에 없는 연산자(`^` 등)는 거절한다 | `UserFunctionsTest` | `ValueArithmetic`, `FunctionValues`, `ExpressionParser`, `MaskFunctions` |
| CMD-PAT-06 | WorldEdit/FAWE 패턴 표기(`50%stone`, `#simplex[...]`, `$desert` 등)는 `/bp`에서 바꿔 쓴 표기를 보여 주며 거절되고, `we_compat`의 `wepattern` 인자만 그 표기를 변환한다. 바꿀 때 뜻이 달라지는 표기는 바꾸지 않고 거절한다(목록과 이유: [WorldEdit에서 오신 분께](../guides/user-guides/FROM_WORLDEDIT.md) 1.3) | `WorldEditNotationTest`, `FawePatternSyntaxTest`, `AliasArgsTest` | `WorldEditPatterns`, `PatternParser`, `AliasArgs` |
| CMD-PAT-07 | 넣지 않은 패턴 함수 `fullcopy()`는 이유와 대신할 브러시(`scatterclipboard`)를 알려 주며 거절된다. 괄호 없이 쓴 함수 이름(`hand`)은 괄호를 붙인 형태(`hand()`)를 알려 주며 거절된다 | `FawePatternSyntaxTest` | `PatternParser`, `PatternFunctions` |
| CMD-PAT-08 | 블록을 맞춰 보는 자리(`mask` 인자, `edit replace`·`near replace`·`object replace`의 `<from>`)는 마스크 인자 타입이다. 패턴처럼 괄호 밖 공백까지가 한 인자라 뒤에 옵션을 붙일 수 있고(`#solid&!stone`, 괄호 안 공백은 그대로), Tab은 마스크 함수(`above(`, `solid()`)와 블록 id를 낸다 | `MaskCompletionTest` | `MaskArgumentType`, `MaskCompletion`, `PatternArgumentType`, `PatternSuggestionProvider` |
| CMD-PAT-09 | `height(min..max,패턴,...)`은 높이 구간마다 그 패턴을 놓는다: 양 끝 포함, 음수 Y 허용, 겹치면 먼저 적은 구간, 어느 구간에도 없는 높이는 그대로 둔다. 역순 범위와 짝이 안 맞는 인자는 거절한다 | `HeightPatternTest`, `SelectionAndEnvCommandsTest` | `HeightPattern`, `PatternFunctions` |
| CMD-PAT-10 | `surfacepaint(프리셋,seed=,depth=1~4,shade=)`(shade는 off 또는 compensate)은 덮은 범위의 겉 땅만 모양(경사·오목함·깊이·노이즈·빛)에 따라 프리셋의 블록 줄로 다시 칠한다. 프리셋은 `natural_hill`, `mossy_stone`, `sandstone_mesa`이고 이름을 쓸 때만 쓰인다. 차 있는 칸은 바뀌지 않고, 식물·나무·유체·블록 엔티티는 그대로 둔다. 없는 프리셋과 범위 밖 옵션은 거절한다. 경계는 블루 노이즈로 흩어져 계단 가장자리를 따르지 않는다 | `SurfacePaintTest` | `SurfacePaint`, `PaintPreset`, `BlueNoise`, `SurfacePaintPattern`, `PatternFunctions` |
| CMD-PAT-11 | `surfacepaint`의 결과는 칠하기 전 9칸 안의 점유(재료가 아님), 프리셋, 패턴의 `seed`(기본 0, 명령 시드가 아님)로만 정해져, 처리 순서·스레드·겹쳐 칠한 붓질이 모두 같은 블록을 낸다 | `SurfacePaintTest` | `SurfacePaint`, `SmoothingField`, `PositionRandom`, `SurfacePaintPattern` |
| CMD-PAT-12 | `surfacepaint`가 놓는 블록은 그 자리에서 살아남는다: 아래가 빈 모래·자갈·콘크리트 가루는 사암·조약돌·콘크리트로, 위가 막히거나 물인 잔디·균사체·회백토는 흙으로, 물에 닿은 콘크리트 가루는 콘크리트로 바뀌고, 잎은 `persistent=true`로 놓인다 | `SurfacePaintTest` | `PaintPhysics`, `SurfacePaint` |
| CMD-PAT-13 | `pick(패턴,...)`은 목록에서 하나를 비율(`weight`)에 따라 골라 편집 전체에 쓴다. 같은 시드면 같은 것을 고른다 | `PickPatternTest` | `PickPattern`, `PatternFunctions` |
| CMD-PAT-24 | 패턴으로 놓는 잎은 시들지 않는다(`persistent=true`). `[persistent=false]`를 직접 쓰면 그대로 놓는다. 상태를 유지하며 종류만 바꾸는 패턴과 복사·이동·되돌리기는 원래 잎의 값을 지키고, 나무 생성 도구는 자연 잎을 놓는다 | `PlacedLeavesTest` | `PatternParser`, `PaintPhysics`, `HandPattern`, `HotbarPattern` |
| CMD-PAT-25 | `surfacelayer(겹,패턴)`은 바닥(굴 바닥 포함)의 맨 위 블록부터 아래로 `겹`칸에만 패턴을 놓는다. 공기 칸과 더 깊은 블록은 그대로다 | `PatternCellsTest` | `SurfaceLayerPattern` |
| CMD-PAT-26 | `cycle(a,b,…)`은 목록을 `x+y+z` 순서로 번갈아 놓는다. `cycle2d(…,x=,z=)`와 `cycle3d(…,x=,y=,z=)`는 준 크기의 타일마다 번갈아 놓는다. 놓는 순서와 상관없이 좌표로 정한다. WorldEdit 표기 `#linear`, `#l2d`, `#l3d`는 같은 블록을 놓는다 | `FawePatternSyntaxTest`, `PatternCellsTest` | `CyclePattern`, `PatternFunctions`, `WorldEditPatterns` |
| CMD-PAT-14 | `exact(패턴,...)`은 목록의 각 항목에 비율(`weight`)대로 정확한 칸 수를 준다. 마스크와 선택 모양까지 거친, 실제로 쓰는 칸만 센다. 나누어떨어지지 않으면 최대 잔여법이다(1:1:1에 10칸이면 4, 3, 3). 어느 칸이 무엇을 받는지는 칸의 위치와 시드로만 정해져 처리 순서와 무관하다. 다른 패턴 안에 있으면 자기에게 온 칸만 센다 | `ExactPatternTest`, `pattern.exact_numbered_signs` | `ExactCells`, `ExactPattern`, `WholeAreaCells`, `AsyncEditSession` |
| CMD-PAT-15 | `exact(...)`의 개수를 지킬 수 없는 곳은 이유를 알리며 거절한다: 브러시처럼 칸마다 따로 정하는 도구, `spread` 무리·`once`·`ignore`와 다른 `exact` 안, `mask transform`이 켜진 편집, 200만 칸이 넘는 편집. 거절된 편집은 아무것도 쓰지 않는다 | `ExactPatternTest` | `PatternFunctions`, `PatternParser`, `WholeAreaException` |
| CMD-PAT-16 | `nbt(블록,'SNBT 틀',i=1..20)`은 데이터가 든 블록이다. 틀은 다른 틀과 같은 규칙으로 채우고(`$i`, `$(i)`, `$calc($i*3)`, `$$`, 따옴표는 두 번) 범위의 수마다 원소 하나가 되어(범위가 여럿이면 모든 조합, 뒤의 범위가 먼저 돈다. 뒤의 범위는 앞의 이름을 쓸 수 있다: `r=1..$f`). `where=식`을 두면 식이 0이 아닌 조합만 남는다(`where=$r!=3`, 식은 `$calc`와 같음), 놓는 방식은 둘러싼 패턴이 정한다(목록은 칸마다 무작위, `cycle`은 차례로, `exact`는 하나씩). 틀 밖의 변수도 틀 안에 들어가고, 틀이 선언한 이름이 먼저다. 쓰는 데이터는 블록 엔티티 정책(CMD-PERM-02)을 거친다 | `NbtFunctionsTest`, `ValueTemplateTest`, `CommandVariablesTest`, `pattern.exact_numbered_signs` | `NbtFunctions`, `ValueTemplate`, `QuotedLiteral`, `BlockEntityPolicy` |
| CMD-PAT-17 | `nbt`는 놓기 전에 거절한다: 따옴표 없는 데이터(고친 형태를 보여 줌), 모르는 이름, 모두 합쳐 4096개가 넘는 범위, 두 번 쓴 범위 이름, 남는 조합이 없는 `where`, 범위 없는 `where`, 데이터가 없는 블록, 그 블록에 없는 데이터 이름(가까운 이름을 제안). 종류를 모르는 모드 블록의 데이터 이름은 검사하지 않는다 | `NbtFunctionsTest`, `pattern.exact_numbered_signs` | `NbtFunctions`, `FabricBlockInfo`, `BlockEntityPolicy` |
| CMD-PAT-18 | `sign(표지판,'첫 줄',...,'넷째 줄',i=1..20)`은 앞면 글이 든 표지판이다. 줄은 그냥 글이고 `nbt`와 같은 틀이다. 따옴표 안의 공백과 대문자는 어느 편집·도형 명령에서도 그대로다 | `NbtFunctionsTest`, `CommandCaseTest`, `pattern.exact_numbered_signs` | `NbtFunctions`, `CommandWords` |
| CMD-PAT-19 | `spaced(거리,패턴)`은 고른 칸끼리 `거리`(블록, 1~1000, 소수 가능)보다 가깝지 않게 흩뿌리고 나머지 칸은 그대로 둔다. `spaced2d`는 가로(x·z) 거리만 재어 기둥째 고르므로 땅 위에 놓는 것에 쓴다. 어느 칸인지는 위치와 명령 시드로만 정해져 순서와 스레드에 상관없이 같다 | `SpacedPatternTest`, `PatternDeterminismTest` | `SpacedPattern`, `PatternFunctions`, `PositionRandom` |
| CMD-PAT-20 | `noise(...)`의 `seed=정수`(기본 0)는 다른 무늬를 고른다. 명령의 `seed=`와 따로이며, 종류·`size`·`seed`가 같으면 마스크와 패턴이 같은 무늬를 읽는다 | `MaskTest` | `NoiseField`, `NoiseMask`, `NoisePickPattern` |
| CMD-PAT-21 | `gradient`의 `dither=`는 섞는 방식이다: `none`(기본), `blue`(고르게 흩어짐), `bayer`(8칸마다 되풀이되는 규칙 무늬). `blend=`(0 초과 1 이하, 기본 1)은 띠에서 섞이는 폭이고, `blend=`만 쓰면 `blue`로 섞는다. 위치만으로 정해지며 바닥과 두 방향 벽에서 비율이 같다. `true`나 수를 쓰면 쓰는 법을 보여 주며 거절한다 | `DitherTest`, `GradientPatternTest`, `BlockPatternModelShareTest` | `Dither`, `GradientPattern`, `BlueNoise`, `BlockPatternModel` |
| CMD-PAT-22 | `anystate(oak_stairs[half=bottom])`은 적은 속성이 모두 같은 상태 중에서 고른다. 나머지 속성은 칸과 시드에 따라 달라진다 | `MaskPatternSyntaxTest` | `PatternFunctions`, `RandomPattern` |
| CMD-PAT-23 | `nbt(...)`·`sign(...)`의 값에 `이름=pick(1..9)`나 `이름=pick(a,b)`를 쓰면 칸마다 하나를 위치와 명령 시드로 고른다. 범위(`이름=1..9`)와 달리 목록 원소 수를 늘리지 않는다. 고를 것이 하나뿐이거나 비면 거절한다 | `NbtFunctionsTest` | `NbtFunctions`, `PositionChoices` |
| CMD-PAT-27 | `slot(n)`은 인벤토리 칸 0~35(0~8이 핫바)에 든 블록이고 비었으면 칸을 그대로 둔다. `expr(식)`은 식의 값을 1.12 숫자 ID로 읽은 블록이고, 블록이 아니던 번호면 칸을 그대로 둔다. `anglecolor(거리)`는 양옆 거리(1~64)칸에 걸친 경사를 쓴다 | `PatternCellsTest`, `FawePatternSyntaxTest` | `HandPattern`, `ExpressionPattern`, `SlopeMask`, `PatternFunctions` |
| CMD-PAT-28 | 숫자 블록 ID(`35:14`)는 별칭 묶음에서 지금 이름으로 바뀌고, `/bp`에 직접 쓰면 그 이름을 보여 주며 거절된다. 없는 번호나 데이터 값은 가중치로 해석하지 않고 입력한 숫자를 보여 주며 거절한다. 표의 블록 이름은 모두 게임에 있는 블록이다 | `AliasArgsTest`, `WorldEditNotationTest`, `NumberIdsInGameTest` | `NumberIds`, `WorldEditPatterns`, `WorldEditMasks`, `AliasArgs` |

#### 마스크 (Mask) — 편집 필터

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-MASK-01 | `mask set <마스크>`는 내 모든 선택 영역 편집에 적용되고 `mask set none`은 해제한다. 틀린 식은 저장 전에 거절 | `mask.gmask_limits_set`, `gen.maze_under_mask`, `MaskPatternSyntaxTest` | `UtilCommandExecutor`, `MaskParser`, `UtilCommands` |
| CMD-MASK-02 | 마스크는 마인크래프트 표기(블록 ID, `#태그`, `[상태]`)에 논리 연산(또는, 그리고 `&`, 배타적 또는 `^`, 아님 `!`, 묶기 `( )`)을 더한 식이다. `[a=b]`는 적힌 속성이 모두 맞아야 하고 `[a]`는 속성이 있기만 하면 된다. 쉼표와 공백은 이유를 대며 거절 | `MaskTest`, `MaskPatternSyntaxTest`, `SectionHaloEditTest`, `mask.we_biome_expr_state` | `MaskParser`, `BlockStateMask`, `CompositeMask` |
| CMD-MASK-03 | 높이 마스크는 `y(65..)`, `y(..127)`, `y(64..128)`, `y(64)`이고 양 끝을 포함한다. 식 마스크는 `expr(식)`이다. `y>64`, `y=64..128`, `=식`은 고친 형태를 보여 주며 거절 | `MaskTest`, `MaskPatternSyntaxTest`, `MaskRecipeTest` | `MaskParser`, `MaskFunctions`, `WorldEditMasks` |
| CMD-MASK-04 | 함수 마스크는 `이름(인자)`로 쓰고 인자가 없어도 `()`가 필요하며, 범위는 `a..b`, 이름 붙인 인자(`size=`)는 맨 끝. 수는 그 값의 기본 단위(비율 0..1, 각도는 도)이고 `percent()`, `deg()`, `rad()`, `slope()`가 다른 단위를 말한다. 괄호 없는 함수 이름이나 모르는 함수, 틀린 인자는 쓰는 법을 보여 주며 거절 | `MaskTest`, `mask.we_space_and_surface`, `mask.fawe_adjacent_angle_yaxis` | `MaskFunctions`, `MaskParser`, `AdjacentMask` |
| CMD-MASK-05 | WorldEdit/FAWE 마스크 표기는 `/bp`에서 바꿔 쓴 표기를 보여 주며 거절되고, `we_compat`의 `wemask` 인자만 그 표기를 변환한다 | `WorldEditNotationTest`, `MaskTest`, `FaweMaskSyntaxTest`, `AliasArgsTest` | `WorldEditMasks`, `MaskParser`, `AliasArgs` |
| CMD-MASK-06 | `regex('…')`는 네임스페이스를 포함한 블록 ID 전체를 Java 정규식으로 검사한다. 식 속 연산자는 정규식 뜻으로 읽고 잘못된 식은 거절한다. FAWE의 블록 ID 정규식 마스크는 호환 입력에서 표준 함수로 변환한다 | `MaskTest`, `AliasArgsTest` | `BlockIdRegexMask`, `MaskFunctions`, `WorldEditMasks` |
| CMD-MASK-07 | 이웃을 세는 마스크는 `beside`(옆 4칸), `touching`(면이 닿는 6칸), `around`(모서리와 꼭짓점까지 26칸)이고 뒤에 개수 범위를 붙인다(생략하면 하나 이상). `near(마스크,거리)`는 맞는 블록이 거리(1~10블록, 직선) 안에 있는 칸이며 맞는 칸 자신도 든다. 편집이 쓰기 전의 블록으로 판단한다 | `MaskTest`, `NeighbourReadOrderTest`, `command.list_file` | `AdjacentMask`, `NearMask`, `MaskFunctions` |
| CMD-MASK-08 | 화면과 기록에 보이는 마스크 글은 문법의 표준형이다: 그대로 다시 읽으면 같은 마스크가 된다(`above(stone)`, `y(60..70)`, `offset(1,-2,3,stone)`) | `MaskTest` | `Mask`, `CompositeMask`, `MaskParser` |
| CMD-MASK-09 | `brightness(범위[,sky])`는 편집하기 전의 블록 빛이나 하늘 빛(`sky`)으로 칸을 고른다: 편집이 놓는 빛은 자기 마스크를 바꾸지 않는다. 밝기를 알 수 없는 칸은 고르지 않는다. 옛 밝기는 기억하지 않으므로 200만 칸이 넘게 바꾸는 편집은 아무것도 쓰지 않고 거절한다 | `BrightnessEditTest`, `MaskCellsTest`, `mask.brightness_rooms` | `BrightnessMask`, `PreEditWorldView`, `AsyncEditSession`, `FabricWorldAccess` |
| CMD-MASK-10 | `region()`은 내 선택 영역 안의 칸이다. 선택이 없으면 `!region()`을 포함해 그 마스크를 쓰는 명령, 붓질, 도구 클릭이 쓰기 전에 거절되고 선택이 없다고 알린다. 플레이어 없이 실행되면 아무 칸도 고르지 않는다. 패턴 안의 마스크도 같은 선택을 읽는다 | `MaskCellsTest`, `PatternCellsTest` | `SelectionRegionMask`, `MaskBinding`, `MaskedPattern`, `SessionEditRunner`, `BrushApplyExecutor`, `ToolTrace` |
| CMD-MASK-11 | 이웃을 보는 마스크(`surface`, `wall`, `underground`, `beside`, `touching`, `around`, `near`, `above`, `below`, `angle`, `surfaceangle` 등)에게 월드 맨 아래층 밑은 공기가 아니고, 맨 위층 위는 공기다. 불러오지 않은 청크는 불러와서 읽는다 | `MaskCellsTest`, `MaskCombinationTest` | `MaskBinding`, `WorldAccess`, `SurfaceMask`, `AdjacentMask` |
| CMD-MASK-12 | `bend(범위)`는 경사가 꺾이는 정도로 칸을 고른다(오르막이 시작되면 0보다 크고, 꺾여 내려가면 0보다 작다). `peaks(범위)`는 양쪽이 모두 낮은 봉우리, `pits(범위)`는 양쪽이 모두 높은 구덩이이고, 둘 다 수는 0 이상이며 끝을 생략할 수 있다(`peaks(1..)`). 평평한 땅은 어느 쪽도 아니다. FAWE의 `#extrema[a][b]`는 부호와 끝 값의 뜻을 그대로 지킨다 | `FaweMaskSyntaxTest`, `MaskCellsTest` | `SlopeMask`, `MaskFunctions`, `WorldEditMasks` |
| CMD-MASK-13 | `clipboard()`는 선택 필터와 복사 마스크를 포함해 매번 현재 클립보드를 복사한 그 자리에서 견주어, 복사했을 때와 블록과 상태가 같은 칸에 맞는다. 복사한 상자 밖과 클립보드가 없을 때는 맞는 칸이 없다 | `MaskCellsTest`, `clipboard.paste_part_and_biomes` | `MaskBinding`, `ClipboardMask`, `PatternBindings`, `BuildPaliCoreFabricMod` |

### 도형과 지형 생성

#### 도형 생성

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SHAPE-01 | `generate sphere/cylinder(cyl)/cone/pyramid/torus/dome/circle/ellipsoid/cuboid`는 첫 인자로 패턴을 받고 배치 좌표마다 평가한다 | `SelectionAndEnvCommandsTest`, `OptionsSiblingOrderingTest`, `shape.sphere`, `shape.cylinder`, `shape.torus` | `ShapeCommands`, `ShapeCommandExecutor`, `SphereShapeCommand` |
| CMD-SHAPE-02 | 끝에 `-h`나 `hollow=true`를 붙이면 속이 빈 도형(원은 테두리)이 된다 | `shape.hollow_sphere` | `ShapeCommands`, `ShapeCommandExecutor` |
| CMD-SHAPE-03 | 모든 도형은 `at=x,y,z` 자리에 놓이고, 없으면 배치 위치(기본 플레이어 위치, `/bp system configuration placement`)에 놓인다 | `util.placement_pos1` | `ShapeCommandExecutor`, `SysConfig`, `Placement` |
| CMD-COORD-REF-01 | `at=`과 `box=`의 각 좌표는 실행자의 현재 `pos1` 또는 `pos2`를 참조할 수 있다. 참조한 점만 지정되어 있으면 되고, 미지정 점은 오류다. | `BoxOptionTest` | `PosOption`, `BoxOption`, `OptionsArgument` |
| CMD-SHAPE-04 | 블록 자리에는 패턴, `$변수`, 상태가 붙은 블록, 옛 숫자 ID를 쓸 수 있다 | `ShapeBlockResolverTest` | `ShapeBlockResolver`, `PatternArgumentType` |
| CMD-SHAPE-05 | 모든 도형은 `dir=up/down/north/south/east/west/me`로 윗면(원기둥·원뿔·피라미드·돔이 자라는 쪽, 원·원환의 법선)을 그쪽으로 돌린다. 기준점은 `at=` 자리이고, 거울상 없이 회전만 한다. `me`는 바라보는 방향이며, `shape circle`의 위치 인자 축(x, y, z)은 예전 표기로 남는다 | `ShapeTransformTest`, `OptionsSiblingOrderingTest`, `shape.dir_and_scale` | `ShapeTransform`, `WorldEditCommandsHelper`, `WorldEditCommands`, `ShapeCommands`, `ShapeCommandExecutor` |
| CMD-SHAPE-06 | 모든 도형은 `scale=<배율>` 또는 `scale=x,y,z`(각 0.1~8)로 도형 자신의 축을 따라 늘이거나 줄인 뒤 `dir=`로 돌린다. 늘인 껍질에도 빈틈이 없고, 늘린 경계 상자가 64Mi 칸을 넘으면 거절한다 | `ShapeTransformTest`, `shape.dir_and_scale` | `ShapeTransform`, `WorldEditCommandsHelper`, `ShapeCommands` |
| CMD-SHAPE-07 | `generate pyramid <패턴> <밑변> [height=1~500]`은 높이를 따로 받고, 없으면 밑변과 같다 | `CavesAndOreCommandTest`, `OptionsSiblingOrderingTest` | `PyramidShapeCommand`, `ShapeCommands` |
| CMD-SHAPE-08 | 둥근 도형(구·타원체·원기둥·원뿔·돔·원·토러스)과 둥근 브러시·선택 영역은 블록 중심이 도형 중심에서 반지름+0.5 안에 드는 블록을 채운다. 반지름 r은 폭 2r+1이고, 폭이 짝수(반지름 4.5 = 폭 10)면 중심이 블록 모서리(+X/+Y/+Z 쪽 반 블록)에 온다. 반지름 0은 한 블록이다 | `RoundShapeRuleTest` | `BlockSampling`, `Sdf`, `SdfShape`, `SphereShape`, `SphereRegion`, `SphereBrush` |
| CMD-SHAPE-09 | 속이 빈 둥근 도형은 여섯 이웃 중 하나라도 바깥인 블록만 남겨 면으로 닫히고, 돔은 바닥이 열리고 원은 테두리만 남는다 | `RoundShapeRuleTest` | `BlockSampling`, `SdfShape`, `DomeShape`, `CircleShape` |
| CMD-SHAPE-10 | 둥근 도형에 `diameter=true`를 붙이면 크기 인자가 반지름 대신 폭(블록 수)이 되어 짝수 폭도 만들 수 있다. 타원체는 축마다, 토러스는 관 두께에 적용된다 | 수동 | `ShapeCommands`, `BlockSampling`, `OptionsArgument` |

#### 노이즈 지형 (Noise) — 선택 영역 필요

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-NOISE-01 | `edit noise <타입> [0.01~100, 기본 1.0]`는 선택 영역 지표를 노이즈로 올리고 내린다. 타입은 perlin·simplex·value·ridged·billow·voronoi(기본 별칭 묶음 `short_names`의 낱말 별칭 cellular·worley도 voronoi)이고 모르는 타입은 거절된다. 노이즈 브러시(`tool brush noise`)도 같은 타입과 같은 노이즈를 쓴다. seed와 rng가 같으면 같은 좌표의 표본이 재현된다 | `NoiseKindTest`, `SelectionAndEnvCommandsTest`, `OptionsSiblingOrderingTest` | `NoiseKind`, `NoiseSelectionCommand`, `WorldEditCommandsHelper`, `EditCommands` |

#### 수식 기반 생성 (Generate) — 선택 영역 필요

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-GENERATE-01 | `edit generate <패턴> <식> [mask=] [box=]`은 선택 영역(또는 box) 중심 기준 x, y, z로 식(거듭제곱 `**`)이 참인 칸에 패턴을 놓고, `/bp system configuration timeout`을 넘으면 멈춘다. 틀린 식은 이유를 알리며 거절한다 | `util.timeout_stops_generate`, `ExpressionParserTest`, `SelectionAndEnvCommandsTest`, `OptionsSiblingOrderingTest` | `GenerateSelectionCommand`, `ExpressionParser`, `EditCommandExecutors`, `EditCommands` |

#### 식에서 쓰는 노이즈·월드 함수

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EXPR-01 | 식의 `simplex`·`perlin`·`ridged`·`voronoi(x,y,z)`는 0~1이고 같은 점에서 늘 같은 값이다. 인자가 셋이 아니면 거절 | `ExpressionWorldFunctionsTest` | `ExpressionParser`, `NoiseFunctions` |
| CMD-EXPR-02 | 식의 `is('마스크', dx, dy, dz)`는 지금 블록에서 그만큼 떨어진 블록이 마스크에 맞으면 1이다. 식 마스크(`expr(...)`)는 묶이기 전에는 모두 통과시키고, 따옴표 안의 틀린 마스크는 마스크를 만들 때 거절한다 | `ExpressionWorldFunctionsTest` | `ExpressionParser`, `MaskExpressionWorld`, `ExpressionMask` |
| CMD-EXPR-04 | 수식 `approx(a,b)`는 FAWE의 `double` 비트 순서 거리 판정(450359963단계 이하 포함)과 같은 결과를 1 또는 0으로 돌려준다. `we_compat`의 수식과 수식 마스크에서 `a ~= b`를 `approx(a,b)`로 변환한다 | `ExpressionParserTest`, `AliasArgsTest` | `ExpressionParser`, `WorldEditExpressions`, `WorldEditMasks`, `AliasArgs` |
| CMD-EXPR-05 | 수식은 한 번 컴파일해 칸마다 계산만 하고, 여러 스레드가 함께 써도 결과가 같다. 256단계보다 깊게 겹친 식은 거절한다 | `CompiledExpressionTest` | `ExpressionParser`, `CompiledExpression` |
| CMD-EXPR-06 | 수식의 논리 연산(그리고 `&&`, 또는)과 비교(`==`, `!=`)는 두 글자로만 쓴다. 한 글자만 쓴 것(`x<1 & y>2`, 뒤가 빈 `x =`)은 온전한 연산자를 보여 주며 거절한다. 앞에 붙는 아님 `!x`는 그대로다 | `CompiledExpressionTest` | `ExpressionParser` |
| CMD-EXPR-03 | 스크립트 브러시의 `is()`는 클릭한 자리 주변의 월드를 읽고, 같은 획에서 놓은 블록은 읽지 않는다 | `ScriptBrushWorldTest` | `ScriptBrush`, `MaskExpressionWorld` |
| CMD-EDIT-DEFORM-01 | `edit deform`은 `is()`를 거절한다(월드가 없고, 깎기 모드는 못 읽는 칸을 지우므로) | `ExpressionWorldFunctionsTest` | `DeformExpression`, `DeformSelectionCommand` |

#### 광석 (Ore, Ores) — 선택 영역 필요

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-ORE-01 | `edit ore <패턴> <1~64> [1~256, 기본 1] [mask=] [box=]`은 선택 영역의 고체 블록 속에 그 크기의 둥근 광맥을 개수만큼 흩어 놓는다. 패턴은 섞임·가중치를 받는다 | `CavesAndOreCommandTest`, `OptionsSiblingOrderingTest` | `OreSelectionCommand`, `EditCommandExecutors`, `EditCommands` |
| CMD-EDIT-ORES-01 | `edit ores [ground=<마스크>] [mask=] [box=]`는 오버월드 광석을 높이대별 분포대로 `ground=`(기본 돌·심층암·응회암·화강암·섬록암·안산암) 속에 넣는다. `ground=`는 광맥이 자라는 블록, `mask=`는 바꿔도 되는 곳이다 | `gen.ores_in_stone`, `OptionsSiblingOrderingTest` | `OresSelectionCommand`, `EditCommands` |

#### 동굴 (Caves) — 선택 영역 필요

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-CAVES-01 | `edit caves [밀도 0..1, 기본 0.5] [seed=<정수>] [mask=] [box=]`는 선택 영역의 고체 블록에 노이즈 동굴을 판다. 밀도가 높을수록 더 많이 판다 | `CavesAndOreCommandTest`, `OptionsSiblingOrderingTest` | `CavesSelectionCommand`, `EditCommandExecutors`, `EditCommands` |
| CMD-EDIT-CAVES-02 | 같은 `seed=`와 밀도면 같은 자리에 같은 동굴이 생긴다. 시드를 주지 않으면 무작위로 고르고 결과 메시지에 적는다 | `CavesAndOreCommandTest` | `CavesSelectionCommand`, `EditCommandExecutors` |

#### 미로 (Maze)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-GEN-MAZE-01 | `edit maze <벽 패턴> [방크기 1~50, 기본 5] [벽두께 1~10, 기본 1]`는 선택 영역 높이의 벽으로 미로를 만든다. 벽 패턴은 섞임·상태를 받는다 | `gen.maze_pattern_walls`, `MazeSelectionCommandTest` | `MazeSelectionCommand`, `GenMazeAndShapeCommandHandler`, `GenExecutionHelper` |
| CMD-GEN-MAZE-02 | 옵션은 순서가 자유롭고, 블록 자리 입구는 음수 좌표도 받으며, 조준점 `x y z`는 맨 끝에 온다 | `MazeSelectionCommandTest` | `MazeSelectionCommand` |
| CMD-GEN-MAZE-03 | `-a`(`algo=`)는 7가지 알고리즘 dfs·prim·kruskal·grow·division·eller·bsp(기본 별칭 묶음 `short_names`의 낱말 별칭 div·backtracker·growing·dungeon도 같은 것으로 읽음)이고, 모르는 이름은 쓸 수 있는 이름을 보여 주며 거절된다. 원형·잘린 선택 모양·여러 층에서 division/eller/bsp는 dfs로 만들고 결과 메시지에 적는다 | `MazeAlgorithmKindTest`, `MazeStyleTest`, `MazeCutAndPathTest` | `MazeAlgorithmKind`, `MazeBuilder`, `MazeSelectionCommand` |
| CMD-GEN-MAZE-04 | `-s`는 rect/circle/half/quarter. 원기둥·타원체·다각형 선택이면 미로가 그 모양을 따른다 | `gen.maze_in_cylinder_selection`, `gen.maze_quarters_round_pond`, `PolarMazeTest` | `MazeSelectionCommand`, `MazeGenerator` |
| CMD-GEN-MAZE-05 | `-e`는 입구 개수(0은 닫힘) 또는 방위·각도·블록 자리·in 목록, 여러 층이면 `층:위치`. 없으면 1층 무작위 1개 | `MazeEntrancesTest`, `gen.maze_seed_and_doors` | `MazeSelectionCommand` |
| CMD-GEN-MAZE-06 | `-l`은 선택 높이를 층으로 나누고(층마다 3 이상), `-v`는 위층 길 비율(기본 2), `-c`는 비계(기본) 또는 사다리(원형은 비계) | `gen.maze_three_levels`, `MazeLevelsTest`, `gen.maze_hard_ladders_goal` | `MazeSelectionCommand`, `MazeGenerator` |
| CMD-GEN-MAZE-07 | `-w`는 문 너비(기본 2), `-r`은 시드: 같은 시드면 같은 미로이고 결과 메시지에 시드가 나온다 | `gen.maze_seed_and_doors`, `MazeStyleTest` | `MazeSelectionCommand` |
| CMD-GEN-MAZE-08 | `-b`는 막다른 곳을 그 비율만큼 뚫어 순환 길을 만든다(기본 0) | `MazeExtrasTest` | `MazeSelectionCommand`, `MazeGenerator` |
| CMD-GEN-MAZE-09 | `-g`는 입구에서 가장 먼 방에 목표 블록, `-p`는 거기서 가장 가까운 출구(`,first`면 첫 입구)까지 정답 길. 입구가 없으면 길을 깔지 않고, 0.2칸보다 높은 블록이면 경고 | `gen.maze_solution_path`, `gen.maze_solution_path_levels`, `MazeCutAndPathTest` | `MazeSelectionCommand` |
| CMD-GEN-MAZE-10 | `-m`은 층마다 벽 재질(아래층부터, 모자라면 처음부터 다시) | `gen.maze_level_materials` | `MazeSelectionCommand` |
| CMD-GEN-MAZE-11 | `-d easy/normal/hard`는 나머지 옵션을 채우고, 직접 쓴 옵션이 우선한다. hard는 후보 중 가장 어려운 것을 재서 고른다 | `MazeExtrasTest`, `gen.maze_hard_ladders_goal` | `MazeSelectionCommand` |
| CMD-GEN-MAZE-12 | 마스크가 켜져 있으면 마스크가 허락한 곳에 맞춰 만들고, 남는 방이 둘보다 적거나 바깥 둘레에 방이 없으면 거절한다 | `gen.maze_under_mask`, `gen.maze_round_cut_by_mask` | `MazeSelectionCommand`, `MazeGenerator` |
| CMD-GEN-MAZE-13 | 순환 길(`-b`)이 없으면 모든 방이 정확히 한 길로 이어진다(여러 층 포함) | `PolarMazeTest`, `MazeLevelsTest` | `MazeGenerator`, `MazeSelectionCommand` |
| CMD-GEN-MAZE-14 | GUI 미로 도구의 미리보기는 서버와 같은 계산이고, 켜면 시드가 정해져 그대로 생성하면 같은 미로가 된다(선택 모양은 반영, 마스크는 미반영) | `gen.maze_preview_is_the_maze`, `gen.maze_preview_cut_shape` | `MazeGenerator`, `MazeSelectionCommand` |
| CMD-GEN-MAZE-15 | `generate maze <벽 패턴> <너비> <깊이> [방크기 1~50, 기본 5] [벽두께 1~10, 기본 1] [옵션]`은 선택 영역 없이 `at=`(생략 시 배치 기준점)을 중심으로 사각형·원형·반원·사분원 미로를 만든다(기본 층 높이 4, 반원·사분원 방향 `dir=`, `mask=` 지원) | `OptionsSiblingOrderingTest`, `GenerateMazeTest` | `GenMazeAndShapeCommandHandler`, `GenExecutionHelper`, `ShapeCommandExecutor`, `MazeSelectionCommand` |

#### 높이맵 적용 (Heightmap)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-GEN-03 | `generate heightmap <파일> <패턴> [최대높이]`는 픽셀 밝기만큼 높은 기둥을 세운다. 선택 영역이 있으면 그 바닥에 맞추고, 너무 크면 거절 | `gen.heightmap_image_and_brush` | `Heightmaps`, `GenTerrainCommandHandler` |

#### 나무 생성 (Tree)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-GEN-07 | `generate tree <나무> [at=x,y,z] [seed=<시드>]`는 그 나무의 통나무·잎으로 나무를 플레이어 위치나 좌표에 기른다. 나무는 통나무(`_log`)와 잎(`_leaves`) 블록이 둘 다 있는 이름(모드 나무 포함)이고, 제안도 레지스트리에서 그렇게 찾는다. 모양이 따로 없는 나무는 참나무 모양이고, `bamboo`는 대나무를 세운다 | `TreeWoodsTest`, `TreeShapeGeneratorTest` | `TreeShapeCommand`, `TreeWoods`, `GenMazeAndShapeCommandHandler` |

#### 바이옴 설정 (GenerateBiome)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-GEN-09 | `generate image <파일> [폭 1~256] [wall=true] [dither=] [palette=] [map=] [at=]`은 그림을 콘크리트·양털·테라코타(`//gtexture`로 좁힌 것만)로 보는 방향 앞에 눕히거나(기본) 세운다. 폭을 생략하면 픽셀마다 한 칸이고, 줄일 때는 칸에 드는 픽셀의 평균색을 쓴다. 절반 넘게 투명한 칸은 비운다. `at=`은 왼쪽 아래 칸이 놓일 자리다 | `BlockPictureTest`, `gen.image_in_blocks` | `ImageBlocks`, `BlockPicture`, `ImagePalette` |
| CMD-GEN-10 | 그림의 `dither=`는 블록에 없는 색을 만드는 방식이다: `none`(기본, 가장 가까운 블록 하나), `blue`(고르게 흩음), `bayer`(규칙 무늬), `diffuse`(모자란 색을 옆 칸으로 넘김). `tool brush image`도 같은 값을 받으며, 같은 그림·크기·설정이면 결과가 같다 | `BlockPictureTest`, `gen.image_dithered` | `BlockPicture`, `ImageBlocks`, `ImageBrush` |
| CMD-GEN-11 | 그림의 `palette=<마스크>`는 쓸 블록을 고른다: 꽉 찬 건축 블록 중 마스크에 맞는 것을 모두 쓰고(기본 세 블록군 밖도 된다), 하나도 없으면 아무것도 놓지 않고 알린다. 위치, 상태, 선택 영역, 플레이어를 보는 마스크는 다른 마스크와 묶거나 부정해도 놓기 전에 거절한다. `tool brush image`와 `mask texture`도 같다 | `ImageBrushTest`, `PaletteMaskTest`, `gen.image_for_a_map`, `mask.tags_in_edit_and_palette` | `ImagePalette`, `Mask`, `ImageBlocks`, `ImageBrush` |
| CMD-GEN-12 | `generate image … map=flat`은 지도에 보이는 색으로 고르고 그림 위쪽을 북쪽으로 눕힌다. `map=steps`는 북쪽 칸보다 높으면 밝고 낮으면 어두운 지도의 명암까지 높낮이로 만들며, 가장 낮은 높이로 쌓는다. 둘 다 첫 줄의 명암을 맞출 기준 줄을 북쪽에 하나 더 놓고, `at=`은 그 줄 바로 남쪽의 북서쪽 칸이다. `wall=true`와 함께 쓸 수 없고, 월드 높이를 넘으면 거절한다 | `MapArtTest`, `gen.image_for_a_map` | `MapArt`, `ImageBlocks`, `PlatformBlockInfo` |
| CMD-GEN-08 | `near biome <바이옴> <반경 0~64> [at=]`은 플레이어(또는 `at=`의 점) 둘레 원 안의 바이옴을 바꾼다. 선택 영역 전체는 `edit biome set`이다 | 수동 | `ShapeCommandExecutor`, `GenTerrainCommandHandler`, `GenExecutionHelper` |

#### Curve / Gen

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-GEN-CURVE-01 | `generate path point [점]`은 플레이어별 점을 더하고(`list`·`clear`), `generate path line <패턴> [장력 0~1] [두께]`는 점들을 잇는 곡선을, `generate path surface <smart·flat·bezier·catmull> <패턴> [두께]`는 점들을 지나는 면을 만든다. 둘 다 `points=x,y,z;...`(32개까지)로 저장된 점 대신 준 점을 쓰며, GUI 경로·면 도구는 자기 점을 이렇게 넘긴다. 한 번에 바꿀 수 있는 수를 넘는 면은 만들지 않고 그 수를 알린다 | `CurveLimitTest`, `GenPathPointsTest`, `row.path`, `tool.modelling_surfaces` | `CurveCommandHandler`, `GenPathCommandHandler`, `PathLineBuilder` |
| CMD-GEN-CURVE-02 | `generate path line`에 `width=5`(1~128)를 주면 납작한 길이 되고, `width=7..3`은 처음 7칸에서 끝 3칸으로 고르게 바뀐다. 이때 두께는 표면에서 아래로 내려가는 깊이다(0과 1은 한 겹). `ground=true`는 점에서 가장 가까운 땅에서 시작해 땅을 따라가며 맨 위 블록을 바꾸고 그 위의 식물을 치운다. 점에서 64칸 안에 땅이 없는 곳은 비워 둔다. `smooth=true`는 같은 재료의 반 블록과 계단이 있을 때 높이 차이를 그것으로 잇는다. 둘만 쓰고 너비가 없으면 3칸이다. `mask=`와 플레이어의 마스크를 지키고, 한 번에 바꿀 수 있는 수를 넘으면 아무것도 바꾸지 않는다. 점 사이 거리만으로 넘을 것이 분명하면 계산하지 않고 바로 거절한다 | `PathSurfaceTest`, `PathRibbonTest`, `CurveLimitTest`, `GenPathPointsTest`, `gen.path_flat_on_ground`, `row.path_flat` | `PathSurface`, `PathRibbon`, `PathLineBuilder`, `SmoothTop`, `GroundColumn`, `PlannedEdit` |
| CMD-GEN-CURVE-03 | `gradient(path,패턴,...)`은 길의 처음에서 끝으로 섞는다(`-path`는 반대로). `generate path line`에서만 쓸 수 있고 다른 곳에서는 그 이유를 알리며 거절한다 | `GradientPatternTest`, `PathSurfaceTest`, `gen.path_flat_on_ground` | `GradientPattern`, `PatternFunctions`, `PathLineBuilder` |
| CMD-GEN-PLAN-01 | `generate path line`·`generate path surface`·`generate slope`는 플레이어의 작업 대기열에 들어가고 서버 스레드 밖에서 계산한다. 계산하는 동안 다른 명령이 기다리지 않고, 진행 상황이 보이며, `system job cancel`로 멈춘다. 놓기 전에 멈추면 아무것도 바뀌지 않는다 | `gen.path_cancelled` | `PlannedEdit`, `EditJob`, `FabricChunkAccessHelper` |
| CMD-GEN-SLOPE-01 | `generate slope <너비> [패턴]`은 선택의 두 점(또는 `points=x,y,z;x,y,z`)의 땅을 잇는 비탈을 만든다. 표면보다 낮은 땅은 메우고 높은 땅은 깎으며, `fill=false`와 `cut=false`로 하나씩 끈다. 옆면은 높이 1칸마다 `sides=`칸(0~8, 기본 1, 0은 수직) 밖으로 나가다 원래 땅과 만나면 끝난다. 패턴이 없으면 그 땅의 층(잔디·흙·돌)을 그대로 쓰고, 패턴은 비탈의 표면에만 쓴다. `smooth=true`는 같은 재료의 반 블록과 계단이 있을 때 그것으로 표면을 다듬는다. 전체가 되돌리기 한 번이고, 한 번에 바꿀 수 있는 수를 넘으면 아무것도 바꾸지 않고 그 수를 알린다 | `TerrainSlopeTest`, `SmoothTopTest`, `gen.slope_fills_and_cuts` | `TerrainSlope`, `SlopePlane`, `SmoothTop`, `GenSlopeCommandHandler` |
| CMD-GEN-SLOPE-02 | 땅을 찾을 때 식물, 나무, 물, 공기는 땅이 아니다. 이 기준은 한곳에 있고 땅을 따라가는 명령이 함께 쓴다 | `GroundColumnTest`, `TerrainSlopeTest` | `GroundColumn`, `TerrainSlope` |

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SYS-MACRO-01 | `custom macro record <이름>` 뒤에 플레이어가 준 명령이 바닐라 명령까지 쓴 그대로 `stop`까지 기록되고, `play`가 켜진 단계를 순서대로 재생한다. 되돌리기 한 번에 모두 돌아온다. 보기만 하는 명령과 `help`·`system`·`history`는 기록하지 않는다 | `commands.macro_order` | `MacroRecorder`, `MacroCommands`, `NestedCommands`, `CommandLineMixin` |
| CMD-SYS-MACRO-03 | 매크로는 서버의 한 파일에 플레이어별로 저장되고, 바꿀 때마다 저장되어 재시작 후에도 순서와 꺼진 단계가 그대로다. 같은 이름이면 프리셋 팩보다 자기 것이 먼저다 | `MacroStorageTest` | `MacroService`, `MacroStorage` |
| CMD-SYS-MACRO-04 | `custom macro step add·insert·set·move·delete·on·off`가 단계를 번호(1부터)로 바꾼다. 옮기면 나머지 순서는 그대로고, 없는 번호는 거절한다 | `MacroStepTest`, `commands.macro_order` | `MacroStep`, `MacroCommands` |
| CMD-SYS-MACRO-05 | 자기 자신을 재생하는 단계는 건너뛰고 알린다 | `commands.macro_order` | `MacroCommands` |
| CMD-SYS-MACRO-02 | `custom macro root add <이름>`을 하면 `/<이름>`이 그 매크로를 재생하고, `root delete`로 없앤다 | `commands.macro_root_plays` | `MacroCommands`, `DynamicRootCommandManager` |

#### 바닐라 명령

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-RUN-01 | `run <명령>`은 플레이어의 앞선 편집이 끝난 뒤 게임이나 다른 모드의 명령을 그 플레이어의 권한으로 실행하고, 바뀐 블록과 블록 데이터(상자 속 아이템)를 되돌리기 한 단계로 기록한다 | `commands.run_vanilla_blocks` | `VanillaRun`, `VanillaChanges`, `ChunkWriteRecordMixin`, `BlockDataRecordMixin`, `ContainerClearRecordMixin` |
| CMD-RUN-02 | 같은 명령이 소환하고 바꾸고 없앤 엔티티(탄 것, 죽으며 떨어뜨린 것 포함)도 그 단계에서 돌아온다. 불러온 엔티티가 4096개를 넘으면 엔티티는 기록하지 않고 알린다 | `commands.run_vanilla_entities` | `VanillaChanges`, `EntityHistory`, `EntitySpawnRecordMixin` |
| CMD-RUN-03 | `run` 안의 `$pos1` `$pos2` `$pos` `$facing` `$hand` `$player`가 채워지고, 값이 없으면 실행하지 않는다. `run bp …`와 AI가 보낸 `run`은 거절한다 | `commands.run_vanilla_blocks` | `LineVariables`, `VanillaRun` |
| CMD-RUN-04 | 명령 블록, 함수(데이터팩), 콘솔에서 실행한 선택·편집·생성·클립보드·스키매틱·기록·주변·엔티티·`run`·매크로 명령은 플레이어 없이 실행된다. 셋은 서버에 하나뿐인 선택·클립보드·되돌리기를 함께 쓰고, 상대 좌표와 권한 단계는 명령을 실행한 쪽의 것이다. 플레이어가 아닌 엔티티로 실행한 `entity`와 `run`은 거절된다 | `commands.without_player` | `ServerBuilder`, `BuilderSourceMixin`, `PermissionService` |
| CMD-RUN-05 | `execute store`로 받는 편집의 결과는 바뀐 블록 수이고, 편집이 끝난 뒤(보통 몇 틱 뒤) 저장된다. 거절되거나 실패하면 실패(0)이다 | `commands.without_player` | `HeldResult`, `ShapeCommandExecutor`, `VanillaRun` |
| CMD-RUN-06 | 플레이어 없이 실행한 편집이 블록 한도를 넘으면 확인을 기다리지 않고 거절한다 | `수동` | `ServerPreflightManager`, `ServerBuilder` |

#### 지형 생성

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-TERRAIN-02 | `generate terrain <perlin/simplex/flat> [1~128, 기본 32] [시드] [at=x,y,z]`는 플레이어 둘레(또는 지정 좌표)에 지형을 만들고, 모르는 타입은 거절한다 | `TerrainCommandsTest`, `TerrainGenerationNoiseTest` | `TerrainCommands` |

### 클립보드·설계도·히스토리

#### 1. 복사 및 잘라내기 (Copy & Cut)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-CLIP-01 | `clipboard copy`는 선택 영역의 블록을 복사하고, 그때 플레이어가 서 있던 자리도 함께 기억한다. 붙여넣기가 이 자리를 기준으로 삼는다(CLG-PASTE-01). `-e`면 엔티티도, `entities=decor`면 액자·갑옷 거치대 같은 장식만 함께 복사한다. `biomes=true`(`-b`)면 상자의 바이옴도 담고, `lazy=true`와는 함께 쓸 수 없다 | `clipboard.copy_paste`, `entities.clipboard_follows_blocks` | `BasicClipboardActionHandler`, `ClipboardEngine`, `EntityCopies` |
| CMD-CLIP-02 | `clipboard copy lazy=true`는 붙여넣는 순간의 원본을 읽는다. 선택 영역이 없거나 너무 크면 거절 | `clip.lazycopy_reads_at_paste`, `OptionsSiblingOrderingTest` | `ClipboardEngine`, `ClipCommands` |
| CMD-CLIP-03 | `clipboard cut`은 복사한 뒤 원본을 공기로 바꾼다. 엔티티는 그대로 남고, `entities=true`(`-e`)를 주면 엔티티도 잘라내며 되돌리기 한 번으로 함께 돌아온다. `entities=decor`면 장식만 잘라낸다. 편집기의 잘라내기 버튼과 키는 좌측 도크의 '엔티티 포함'을 따른다 | `entities.go_with_edits` | `ClipboardEngine`, `BasicClipboardActionHandler`, `ClipboardCommandHelper` |

#### 2. 붙여넣기 (Paste) 및 고급 플래그

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-CLIP-05 | `clipboard paste`는 `-a`(공기 건너뜀), `-o`(복사한 원래 자리에 배치), `-s`(붙여넣은 범위로 선택 이동) 옵션을 적용한다 | `clipboard.slots_rotate_axis_flip_paste_opts`, `CommandOptionsTest` | `BasicClipboardActionHandler`, `ClipCommands` |
| CMD-CLIP-13 | `clipboard paste`와 `tool brush clipboard`에서 `ground=true`는 물·식물 등을 건너뛰고 복사한 블록의 밑면이 처음 지면에 닿을 때까지 전체를 내리거나 올린다. 지면이 없으면 놓지 않는다. 이때 `fillgap=true`는 각 열의 지면 재료로 밑면까지 채우며 본체와 함께 한 번에 실행 취소한다 | `PasteStampTest`, `clipboard.drop_ground` | `PasteStamp`, `GroundColumn`, `ClipboardEngine`, `BasicClipboardActionHandler`, `BrushApplyExecutor` |
| CMD-CLIP-14 | 같은 두 명령에서 `randomrotate=true`는 찍을 때마다 90도 단위로 회전하고 `randomflip=true`는 좌우나 앞뒤로 뒤집거나 그대로 둔다. 블록 상태와 엔티티도 함께 바뀌며 원본은 유지한다. 같은 `seed=`로 같은 배치와 브러시 순서를 재현한다. 에디터에서 배치 옵션을 켜면 `held=true`로 여러 설계도 중 미리 보던 것만 놓는다. 네 스위치는 기본으로 꺼져 있다 | `PasteStampTest`, `clipboard.random_stamp` | `PasteStamp`, `ClipboardEngine`, `ClipboardTransformService`, `ClipboardBrush`, `BrushCommandExecutor` |
| CMD-CLIP-12 | `clipboard paste mask=<마스크>`는 클립보드의 블록 중 맞는 것만 놓고, `biomes=true`(`-b`)는 함께 복사한 바이옴도 복사한 상자 전체에 칠한다(`mask=`로 뺀 칸도 포함하고, 회전·반전·크기 조절을 따르고, 되돌리기 한 번으로 블록과 함께 돌아온다). `selectonly=true`는 블록을 놓지 않고 붙여넣을 자리를 선택한다 | `clipboard.paste_part_and_biomes` | `ClipboardEngine`, `ClipboardBiomes`, `BasicClipboardActionHandler` |

#### 3. 클립보드 변형 및 관리 (Transform & Manage)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-CLIP-06 | `clipboard rotate <-360~360> [x/y/z]`는 클립보드를 지정 축(기본 Y축)으로 돌리고 블록 방향도 돌린다 | `clipboard.rotate`, `clipboard.slots_rotate_axis_flip_paste_opts`, `ClipboardTransformTest` | `ClipboardEngine`, `BasicClipboardActionHandler` |
| CMD-CLIP-08 | `clipboard info`는 블록 수를 알리고, `clipboard clear`는 클립보드를 비운다 | `clipboard.preview_follows_load` | `BasicClipboardActionHandler`, `ClipCommands` |

#### 4. flip 방향 옵션

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-CLIP-09 | `clipboard flip`은 축 인자를 받는다: z/north/south면 남북, y/up/down이면 상하, x/east/west면 동서, me나 생략이면 시선 방향의 축([CMD-DIR-01](#카테고리-구조))으로 뒤집는다 | `KeywordSetTest` | `Axis`, `AxisArgumentType`, `ClipboardTransformService` |

#### 5. 이름 기반 슬롯 관리

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-CLIP-10 | `schematic save/load/paste/info/list/delete <이름>`은 클립보드와 오브젝트 보관본(`.bpobj`)을 통합 관리하며(`from=object`, `hidden=true` 지원) 크기·블록 수를 보여 준다 | `clipboard.slots_rotate_axis_flip_paste_opts`, `OptionsSiblingOrderingTest` | `SchemIOCommandHandler`, `ObjectArchiveCommandHandler`, `SchemCommands` |
| CMD-CLIP-11 | 클립보드를 읽거나 바꾸는 명령(`paste`, `rotate`, `flip`, `scale`, `apply`, `clear`, `info`, `share`, `history undo clipboard`, `schematic save/load` 등)과 클립보드 브러시는 그 플레이어가 먼저 보낸 편집이 끝난 뒤에 실행된다. 앞의 편집이 느려도 바로 앞 명령이 남긴 클립보드를 쓴다 | `clipboard.waits_for_edits` | `ClipboardEngine`, `BasicClipboardActionHandler`, `PlayerWorkQueue` |

#### 설계도 (스키매틱)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SCHEM-01 | `schematic save <이름>`은 클립보드를 `config/buildpali/schematics/<이름>.nbt`(바닐라 구조물 파일)로 저장하고 `schematic load`로 다시 읽는다 | `schem.cli_roundtrip`, `schem.vanilla_places_our_nbt` | `SchemIOCommandHandler`, `SchematicManagerState` |
| CMD-SCHEM-02 | 3D I/O 모듈이 있으면 `schematic load`가 `.schem` `.schematic` `.litematic`도 읽는다 | `schem.reads_litematic`, `schem.worldedit_interop` | `SchemIOCommandHandler`, `SchematicCommands` |
| CMD-SCHEM-03 | `schematic list`는 WorldEdit 폴더의 파일도 읽기 전용으로 함께 보여 준다 | 수동 | `SchematicManagerState`, `SchemIOCommandHandler` |
| CMD-SCHEM-04 | `schematic export <이름> [overwrite=true]`는 WorldEdit 폴더에 `.schem`으로 내보낸다(3D I/O 모듈) | `schem.export_to_worldedit` | `SchemIOCommandHandler`, `SchematicManagerState` |
| CMD-SCHEM-05 | `schematic code [이름]`은 `bpstruct1:` 공유 코드를 만든다 | `schem.code_install` | `SchemIOCommandHandler` |
| CMD-SCHEM-06 | `schematic formats`는 읽고 쓰는 형식, `schematic materials`는 클립보드 재료 목록을 보여 준다 | 수동 | `SchemCommands`, `SchemMaterialsExecutor` |
| CMD-SCHEM-07 | `schematic verify start <파일> [at=x,y,z]`는 설계도대로 지었는지 표시한다(3D I/O 모듈) | 수동 | `SchematicCommands` |

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SCHEM-08 | 구·원기둥·올가미로 복사한 설계도는 그 모양 안의 칸만 저장되어, 붙여 넣을 때 모양 밖은 그대로 남는다 | `schem.nbt_keeps_copy_shape` | `SchemIOCommandHandler`, `SchematicManagerState` |
| CMD-SCHEM-09 | 설계도는 엔티티도 담는다: `clipboard copy -e` 뒤의 `schematic save`·`export`·`code`와 엔티티 포함을 켠 편집기의 선택 영역 저장은 엔티티를 함께 쓰고, `.nbt`·`.schem`·`.litematic`을 불러오면 엔티티 수를 알리며 붙여넣을 때 블록과 같은 상대 위치에 새 엔티티로 놓는다. 이 게임에 없는 종류는 뺀다 | `entities.files_keep_entities`, `SchematicEntitiesTest` | `FileEntities`, `StructureFileIO`, `SpongeSchemIO`, `LitematicIO`, `SchemIOCommandHandler` |

#### 실행 취소 / 다시 실행

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-HISTORY-01 | `history undo`/`redo`는 한 번에 한 단계씩, 블록 편집과 선택 영역 변경을 한 순서로 거슬러 간다. 편집 뒤에 선택 영역을 여러 번 바꿨어도 그 변경을 하나씩 되돌린 다음 그 편집을 되돌리고, `redo`는 같은 순서로 돌아온다. `undo 3`은 세 단계다. 편집이 아직 돌거나 대기 중이면 그 편집을 되돌린다. 통합 기록은 실제로 되돌리거나 다시 실행한 단계만큼만 이동한다 | `HistoryStepsTest`, `JobsAheadTest`, `history.undo_through_selection`, `history.undo_big_chunk_edit`, `HistoryServiceImplTest` | `UnifiedHistoryService`, `UnifiedHistoryHandler`, `HistorySteps`, `HistoryCommands`, `HistoryCommandHandler`, `CommandResult`, `ShapeCommandExecutor` |
| CMD-HISTORY-02 | `history undo [1~1000]` 또는 `history undo <auto/block/selection/clipboard/tool/all> [1~1000]`는 그 종류를 그 횟수만큼 되돌리고, 모르는 종류는 거절한다 | `edit.section_fill_undo`, `OptionsSiblingOrderingTest` | `UnifiedHistoryHandler`, `HistoryCommands` |
| CMD-HISTORY-03 | 여러 사람이 같은 칸을 고쳤을 때 `undo`는 자기 편집만 없던 일로 한다: 뒤에 다른 사람이 바꾼 칸은 그대로 두고, 그 사람이 나중에 되돌리면 두 편집 전 블록이 돌아온다. `redo`는 지금 하는 새 편집처럼 그 칸을 덮어쓰고, 다시 `undo`하면 덮어쓴 칸이 다른 사람의 블록으로 돌아온다. 남겨 두거나 덮어쓴 칸이 있으면 그 수를 알린다 | `CrossSourceUndoTest` | `HistoryServiceImpl`, `HistoryCommandHandler`, `ShapeCommandExecutor` |
| CMD-HISTORY-15 | 되돌릴 수 있는 편집 수(`historyMaxUndoCount`, 기본 20)를 넘으면 가장 오래된 편집 하나만 잊는다. 남은 편집은 디스크로 옮겨진 것도 모두 되돌릴 수 있고, 한도를 바꾸고 설정을 다시 읽으면 바로 적용된다 | `HistoryStorageModeTest` | `HistoryServiceImpl`, `BuildPaliCoreFabricMod` |
| CMD-HISTORY-21 | 이미 같은 블록이 있던 칸에 다시 놓은 것도 그 사람의 편집이다(다른 사람의 되돌리기나 다시 하기가 닿을 수 있는 곳에서): CMD-HISTORY-03처럼 먼저 사람의 `undo`에 남고, 둘 다 되돌리면 두 편집 전 블록이 돌아온다. 쓰는 방법(설정, 바꾸기, 벽, 도형, 브러시, 붙여넣기, 스케매틱)과 크기, 서버 재시작과 무관하다. 지형 브러시(부드럽게, 섞기, 당기기)가 모양을 바꾸지 않고 둔 칸은 편집한 것으로 치지 않는다. 그런 칸만 있는 편집도 되돌리기 한 단계이고, 알리는 수는 바뀐 칸만 센다 | `SameBlockUndoTest`, `history.same_block_routes` | `KeptCells`, `OthersReach`, `HistoryServiceImpl`, `HistoryAwareBatchQueue` |
| CMD-HISTORY-04 | `history rollback <플레이어>`는 그 플레이어의 편집만 없던 일로 한다: 그 뒤에 다른 사람이 바꾼 칸은 남기고 그 수를 알리며, 그 편집들 사이에 다른 사람이 바꾼 칸은 그 사람의 블록으로 돌린다. `rollback job`은 내 작업 하나만 그렇게 하고, 그 뒤에 나나 다른 사람이 바꾼 칸은 남긴다 | `CrossSourceUndoTest`, `RollbackPlanTest`, `history.rollback_radius` | `RollbackPlan`, `HistoryServiceImpl`, `HistoryRollback` |
| CMD-HISTORY-16 | 편집은 한 차원에 속한다: 다른 차원에서 `undo`·`redo`해도 편집한 차원의 블록이 돌아오고 지금 차원은 그대로다. 같은 좌표라도 다른 차원에서 한 남의 편집은 겹친 것으로 보지 않는다. `history rollback`·`find`·`rerun`은 지금 차원의 편집만 다룬다 | `HistoryDimensionTest`, `history.other_dimension` | `ChangeSetImpl`, `HistoryServiceImpl`, `FabricWorldAccess`, `HistoryRollback` |
| CMD-HISTORY-17 | 편집 중에 차원을 옮기면 편집은 시작한 차원에서 끝까지 간다. 편집 중에 나가면 편집은 끝까지 가고, 서버가 켜져 있는 동안 다시 들어오면 되돌릴 수 있다. 조형 붓질은 나가거나 차원을 옮기는 순간 거기까지가 한 번의 편집이 된다 | `history.other_dimension` | `ShapeCommandExecutor`, `HistoryAwareBatchQueue`, `ServerSculptHandler` |
| CMD-HISTORY-18 | 디스크의 되돌리기 기록이 깨졌으면(파일마다 검사합이 있음) 그 편집은 바꾸지 않은 채 건너뛰고 설명과 파일 이름을 알린다. 다음 `undo`·`redo`는 그 앞뒤 편집으로 이어지고, 그 앞 편집은 칸마다 지금 블록을 비교해 건너뛴 편집의 블록을 덮지 않는다. 다른 사람의 깨진 기록은 내 되돌리기를 막지 않는다 | `KeptHistoryTest`, `HistoryDimensionTest`, `수동` | `HistoryServiceImpl`, `SealedFile`, `DiskBackedChangeSet`, `HistoryCommandHandler` |
| CMD-HISTORY-19 | 서버를 다시 켜기 전에 만든 단계를 되돌리거나 다시 하거나 롤백하면 칸마다 지금 블록을 먼저 비교해, 그 편집이 남긴 블록이 그대로인 칸만 바꾸고 그 뒤에 바뀐 칸은 둔다. 알리는 블록 수는 실제로 바꾼 칸이고, 남겨 둔 칸 수도 따로 알린다. 게임이 스스로 바꾸는 상태(울타리 연결, 전원, 불빛)는 바뀐 것으로 치지 않고, 상자는 내용이 달라졌으면 바뀐 것으로 친다. 엔티티·생물 군계·빛 편집도 함께 남는다 | `KeptHistoryTest`, `수동` | `CheckedSteps`, `ShapeCommandExecutor`, `LiveBlocks`, `KeptSteps`, `HistoryServiceImpl`, `HistoryRollback`, `EntityHistory`, `BiomeEdits`, `LightEdits` |
| CMD-HISTORY-20 | 서버가 갑자기 꺼져 월드가 기록보다 오래됐거나 일부 구역만 저장됐어도, 끝까지 되돌리면 편집 전 상태가 되고 편집이 닿지 않은 칸은 바뀌지 않는다 | `KeptHistoryTest`, `수동` | `CheckedSteps`, `HistoryStore` |
| CMD-HISTORY-22 | 큰 되돌리기나 다시 하기가 도는 동안 그 사람의 기록을 읽거나(`history list`·`distribution`·`branch list`, `query history`) 새 편집을 기록해도 서버는 기다리지 않는다: 목록은 되돌리기 전 상태이고, 그사이의 편집은 되돌리기 뒤에 순서대로 들어간다. `rollback`과 `branch use`, 외부 프로그램의 되돌리기는 앞선 작업이 끝난 뒤 실행한다. 서버를 끄면 도는 되돌리기를 기다려 모두 저장한다 | `HistoryDuringUndoTest` | `HistoryServiceImpl`, `HistoryPersistence`, `HistoryCommands`, `FabricMcpWorldAccess` |
| CMD-HISTORY-23 | `history rollback`·`rerun`·`rollback job`은 되돌리기처럼 내 다음 작업으로 돈다: 계산하는 동안 서버는 멈추지 않고, 진행과 취소, 땅 보호가 되돌리기와 같다. 먼저 낸 편집이 모두 끝난 뒤 계산하고, 다 쓸 때까지 다른 편집은 기다리므로 그사이에 낸 편집은 그 위에 남는다. 서버 메모리에 비해 너무 많은 블록이면 아무것도 바꾸지 않고 반경이나 분을 줄이라고 알린다 | `RollbackPlanTest`, `history.rollback_radius`, `수동` | `ShapeCommandExecutor`, `RollbackPlan`, `HistoryRollback` |

#### 스냅샷

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-HISTORY-SNAPSHOT-01 | `history snapshot save [이름]`은 선택 영역을 블록 상태째 저장하고, `restore [이름]`은 되돌리며, `list`는 목록, `delete`는 삭제한다(`use`/`select`/`before`/`after` 지원) | `history.snapshot_keeps_state`, `history.snap_select_restore`, `SnapshotSelectionTest` | `HistorySnapshotHandler`, `SnapshotManager`, `HistoryCommands` |
| CMD-HISTORY-SNAPSHOT-02 | 스냅샷은 찍은 차원에만 복원된다: 다른 차원에서 `restore`하면 그 차원 이름을 알리고 아무것도 바꾸지 않으며, `list`는 다른 차원의 스냅샷에 차원 이름을 붙인다. 선택 영역이 스냅샷과 겹치면 그 안만 복원하는데, 다른 차원에서 고른 선택 영역은 겹친 것으로 보지 않는다 | `KeptHistoryTest`, `SelectionStorageTest`, `수동` | `HistorySnapshotHandler`, `SnapshotManager`, `SelectionService`, `ServerSelectionCoordinator` |

### 도구와 이동

#### 도구 지급 (`tool give`)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-TOOL-GIVE-01 | `/bp tool give selection`은 설정된 선택 완드(기본 나무 도끼)를 지급한다 | 수동 | `SelCommandExecutor`, `ToolCommands` |

#### 나침반 사용

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-NAV-01 | 나침반 왼쪽 클릭은 조준한 블록으로 `navigate jumpto`, 오른쪽 클릭은 `navigate through`를 실행한다(멀리 있는 블록도) | `tool.compass_far_jump` | `CompassEventHandler`, `LongRangeClickHandler`, `NavCommands` |

#### 플레이어 속도

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SYS-SPEED-01 | `system speed`는 현재 속도를 보여 주고, `<0.1~10>`은 걷기·비행 속도를 정하며, `reset`은 1.0으로 되돌린다. `buildpali.navigate` 권한이 있어야 한다 | `CommandPermissionTest`, `permissions.every_way_in` | `UtilPlayerConfigHandler`, `UtilCommands` |

### 별칭과 서버 작업

#### 별칭 (Alias)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SYS-ALIAS-01 | `custom alias add <이름> <명령>`으로 만든 별칭은 `/bp <이름>`으로 실행되고(없는 명령은 가까운 이름 추천), `info`·`list`·`delete`로 보고 지운다 | `commands.alias_info_transfer_palette`, `AliasStoreTest`, `OptionsSiblingOrderingTest` | `AliasMutationCommandHandler`, `AliasCommands`, `AliasQueryCommandHandler` |
| CMD-SYS-ALIAS-02 | 별칭의 인자 자리 `$이름`은 부를 때 준 값이나 기본값으로 채운다. 타입은 따옴표로 감싼 명령 뒤에 `이름=타입`으로 선언한다. 단어는 본문에 나온 순서로 가고, 선언한 자리끼리는 선언한 순서로 간다 | `AliasArgsTest`, `commands.alias_args_one_way` | `AliasTemplate`, `AliasArgs`, `AliasContext` |
| CMD-SYS-ALIAS-06 | 별칭에서 `$이름?`은 받은 값을 `이름=값`으로 쓰거나 아무것도 쓰지 않고, `$...`은 남은 단어 전부, `$pos` `$pos1` `$pos2` `$facing` `$hand` `$player`는 부른 사람의 상황 값이다. `$calc(식)`은 받은 수로 계산하며, 받은 값이 변수면 그 줄의 변수로 계산한다. `$$이름`은 부른 사람의 변수다 | `AliasArgsTest`, `commands.alias_args_one_way` | `ValueTemplate`, `AliasArgs`, `AliasContext` |
| CMD-SYS-ALIAS-07 | 틀린 별칭 정의(모르는 타입, 본문에 없는 이름의 선언, 두 번째 `$...`, 닫히지 않은 따옴표, 중괄호 자리)는 저장하거나 가져올 때 이유와 고친 형태를 보여 주며 거절한다 | `AliasArgsTest`, `commands.alias_info_transfer_palette` | `AliasTemplate`, `AliasMutationCommandHandler`, `AliasTransfer` |
| CMD-SYS-ALIAS-08 | 기본값이 있는 자리는 단어가 타입에 맞지 않고 뒤에 `$...`이 있으면 기본값을 쓰고 단어를 뒤로 넘긴다: `//stack up`은 개수 1에 방향 `up`이다 | `PresetPackManagerTest` | `AliasArgs` |
| CMD-SYS-ALIAS-09 | `custom alias explain <이름> [인자]`는 실행하지 않고 어느 단어가 어느 자리로 갔는지(순서·이름·기본값·상황 값)와 만들어진 명령을 보여 주며, 그 명령이 다시 별칭이면 이어서 푼다 | `AliasArgsTest`, `commands.alias_explain_nested` | `AliasQueryCommandHandler`, `AliasArgs` |
| CMD-SYS-ALIAS-10 | 별칭은 다른 별칭을 부를 수 있다(5단계까지). 자기 자신으로 돌아오는 별칭은 저장·이름 바꾸기·가져오기에서 도는 순서를 보여 주며 거절한다 | `AliasArgsTest`, `commands.alias_explain_nested` | `CommandAliasRegistry`, `AliasCommands`, `CommandRecursionGuard` |
| CMD-SYS-ALIAS-11 | 같은 종류의 값을 받는 자리가 둘 이상이면(`$w $h`가 모두 정수) 저장할 때 그 자리들과 이름으로 쓰는 형태를 알려 준다. 저장은 된다 | `AliasArgsTest`, `commands.alias_explain_nested` | `AliasTemplate`, `AliasMutationCommandHandler` |
| CMD-SYS-ALIAS-12 | `b=list(pattern)`으로 선언한 자리는 타입에 맞는 단어를 이어서 받아 쉼표로 묶는다(`stone dirt` → `stone,dirt`). 뒤의 필수 자리 몫은 남기고, 뒤의 생략 가능한 자리에 맞는 단어는 그 자리로 간다 | `AliasArgsTest`, `commands.alias_explain_nested` | `AliasArgs`, `TypeRegistry` |
| CMD-SYS-ALIAS-13 | 방향 자리와 `$facing`에서는 `$d.opposite`(반대 방향)와 `$d.axis`(축)를 쓸 수 있다. 다른 이름의 부분은 저장할 때 거절한다 | `AliasArgsTest`, `commands.alias_explain_nested` | `AliasArgs`, `Direction` |
| CMD-SYS-ALIAS-14 | 별칭 인자의 탭 완성은 다음 단어가 갈 수 있는 자리 모두의 후보를 보여 준다: 생략할 수 있는 자리면 그 뒤의 자리도, `$...`이면 그때까지 채운 명령의 완성도 함께 | `AliasArgsTest`, `commands.alias_explain_nested` | `AliasArgs`, `AliasSuggestions` |
| CMD-SYS-ALIAS-03 | `custom alias clear`는 확인 안내만 하고, `clear confirm`이어야 모두 지운다 | 수동 | `AliasCommands`, `AliasMutationCommandHandler` |
| CMD-SYS-ALIAS-04 | 기본 명령어 이름은 별칭 이름으로 거절된다 | 수동 | `CommandUtils`, `AliasMutationCommandHandler` |
| CMD-SYS-ALIAS-05 | 별칭은 재시작 후에도 남는다 | `AliasStoreTest` | `CommandAliasRegistry`, `AliasCommands` |
| CMD-SYS-PRESET-01 | `config/buildpali/presets/`의 팩 JSON은 별칭으로 읽히고 `custom preset list`에 나온다. 목록·정보는 권한 없이도 된다 | `CommandAliasRegistryTest`, `PresetCommandsTest` | `PresetPackCodec`, `PresetCommands`, `CommandAliasRegistry` |
| CMD-SYS-PRESET-02 | 묶음을 끄면 그 묶음의 루트 명령(`/set`, `//set`)이 바로 없어지고, 켜면 돌아온다. 가져오기와 지우기도 같다 | `commands.we_compat_built_in` | `RootAliasCommands`, `PresetCommands`, `DynamicRootCommandManager` |
| CMD-SYS-PRESET-03 | `we_compat`의 명령은 WorldEdit·FAWE에서 자주 쓰는 줄(`//set 50%stone,50%dirt`, `//stack 3 north -ae`, `//paste -a`)을 받아 정식 명령으로 실행하고, `/brush`의 브러시 이름이 다르면 우리 이름으로 바꾸고(`butcher`→`removemobs`, `dilate`→`fillgaps`, `populateschematic`→`scatterclipboard`, `splatter`→`scatter … cells=all edge=<반지름>`, 짧은 이름 `s` `cyl` `grav` 등), 낱말이 다른 명령(`/tool`, `//sel`, `//curve`, `//expand vert`, `//copy -m`, `//cut <패턴>`, `//paste -n`)은 나머지 줄을 우리 낱말로 바꾸고, 실행한 정식 명령을 `output.alias_expand`에 따라 한 줄로 보여 준다 | `PresetPackManagerTest`, `commands.we_compat_built_in` | `core/logic/src/main/resources/presets/we_compat.json`, `WorldEditLines`, `AliasArgs`, `PlayerOutput` |
| CMD-SYS-PRESET-04 | 묶음의 이름은 플레이어 별칭에는 막힌 이름(`set` `copy` `undo`)도 루트 명령이 된다. `/bp` 뒤의 탭 완성에는 루트 명령으로 쓰는 묶음 이름이 나오지 않아 분류가 묻히지 않는다(실행은 된다) | `commands.we_compat_built_in` | `DynamicRootCommandManager`, `AliasCommands` |

#### 사용자 정의 매개변수 (`$변수`)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SYS-ARGS-01 | 명령 속 `$이름`은 `custom arguments add`로 정한 값으로 바뀐다. `$이름[0]`은 목록의 첫 항목(가중치는 뗌), `$이름.length`는 항목 수다(값 하나면 1, 빈 값이면 0). 대괄호에는 0부터 센 번호나 변수 하나만 쓰고, `=`가 든 대괄호(`$이름[facing=north]`)는 블록 상태다. 없는 이름이나 부분, 마지막을 넘는 번호, 0 이상의 정수가 아닌 번호는 이유를 알리며 명령을 실행하지 않는다. `$plains`처럼 값은 없고 바이옴만 있는 이름은 `biome(plains)`를 보여 주며 거절한다. 치환 기호는 CMD-TEMPLATE-01 | `ArgsServiceTest` | `ArgsService`, `ArgsCommands`, `CommandExecutionHelper`, `ValueTemplate` |
| CMD-SYS-ARGS-03 | 변수 이름은 소문자·숫자·`_`만이다. 대문자가 있으면 소문자 이름을 보여 주며 거절하고, 상황 값 이름(`pos`, `facing` …)과 `calc`도 거절한다. 수식이 쓰는 이름(`x`, `pi` …)은 변수로 쓸 수 있다 | `ValueTemplateTest` | `ValueTemplate`, `ArgsCommands` |
| CMD-SYS-ARGS-04 | `$이름`은 명령을 읽기 전에 한 번만 풀리므로 `/bp`의 모든 인자(숫자, 방향, 패턴, 옵션)와 `execute … run bp …`에서 쓴다. 값은 한 단어 안에만 들어가고, 띄어쓰기로 여러 단어가 되거나 괄호를 깨는 값은 거절한다. 나중에 쓸 글을 저장하는 명령(`custom`, `tool bind command`, 명령 브러시의 명령 글)과 `ai`·`help`는 글을 그대로 두고, 별칭은 펼친 명령에서 푼다. 매크로는 `$이름`을 그대로 녹화한다. 플레이어가 없는 실행(콘솔, 명령 블록)은 서버 변수만 쓴다 | `CommandVariablesTest`, `LineVariablesTest`, `CommandMixinsApplyTest` | `CommandVariables`, `LineVariables`, `CommandLineMixin`, `CommandExecutionHelper` |
| CMD-SYS-ARGS-05 | 채팅창에서 `$`를 치면 쓸 수 있는 변수가 값과 함께 뜨고, 숫자 자리와 `$calc(` 안에서는 숫자인 변수만 뜬다. `$이름`이 든 인자는 빨갛게 표시되지 않고 그 뒤 인자의 탭 완성도 이어진다. 틀린 단어는 그대로 빨갛다 | `CommandVariablesTest`, `LineVariablesTest`, `chat.variables_shown_and_completed`, 수동 | `CommandVariables`, `LineVariables`, `ChatVariablesMixin`, `CommandCompletionMixin`, `VariableInput` |
| CMD-SYS-ARGS-06 | 명령 브러시의 명령 글에서 `$x` `$y` `$z`는 찍힌 자리, `$size`는 반경이고 `$calc(식)`도 쓴다. `$$이름`은 부른 사람의 변수다. 모르는 이름과 중괄호 자리(`{x}`)는 브러시를 묶을 때 거절하고, `$`를 치면 쓸 수 있는 이름이 뜬다 | `BrushCommandTextTest`, `brush.command_places` | `BrushCommandText`, `CommandBrush`, `BrushAdvancedCommands` |
| CMD-TEMPLATE-01 | 틀 치환은 명령 변수, 계획, 사용자 함수가 함께 쓴다: `$이름`과 `$(이름)`은 값, `$이름.부분`은 부분, `$$`는 글자 `$`, `$이름?`는 계획에서만 생략할 수 있는 자리. 넣은 값은 다시 읽지 않고, `regex('…')` 안은 건드리지 않는다. 모르는 이름은 위치와 가까운 이름을 알리며 거절하고, 이름이 뒤따르지 않는 `$`도 거절한다 | `ValueTemplateTest`, `CommandValidationTest`, `ArgsServiceTest`, `UserFunctionsTest` | `ValueTemplate`, `CommandValidation`, `ArgsService`, `UserFunctions` |
| CMD-TEMPLATE-02 | 글이 들어가는 틀은 `$calc(식)` 안에서만 계산한다(숫자 자리는 CMD-TEMPLATE-07). 식 안의 값에도 `$`를 붙이고(`$calc($i*3)`), 값은 부호까지 한 수로 들어간다(-3의 `$r**2`는 9). 칸 위치·우연·월드를 읽는 이름과 유한하지 않은 결과는 거절한다. 정수 결과는 소수점 없이, 나머지는 유효 숫자 10자리로 적는다 | `ValueTemplateTest`, `CompiledExpressionTest` | `ValueTemplate`, `ExpressionParser` |
| CMD-TEMPLATE-06 | 수식에 글로 들어간 음수도 거듭제곱에서는 한 수다: `$r`이 -3이면 `$r**2`는 `(-3)**2`로 풀린다. 다른 자리에서는 값을 그대로 적는다 | `CommandVariablesTest` | `ValueTemplate` |
| CMD-TEMPLATE-05 | 다르게 쓴 계산은 고친 형태를 보여 주며 거절한다: `$calc(r*2)`에는 `$calc($r*2)`, `$(r+1)`에는 `$calc($r+1)`, 계획 변수 `=oy - 60`에는 `$calc($oy - 60)`. 보여 주는 형태는 실제로 계산되는 것뿐이다 | `ValueTemplateTest`, `CommandValidationTest` | `ValueTemplate`, `CommandValidation` |
| CMD-TEMPLATE-07 | 숫자만 올 수 있는 자리는 `$calc` 없이 계산한다: 명령의 숫자 인자(`generate sphere stone $r*2`)와 좌표(`navigate jumpto 100+$r 64 0`), 숫자·좌표 옵션(`at=100+$r,64,0` `box=` `seed=` `scale=` `density=` …), `for=`·`nbt`·`sign`의 범위(`r=1..$f+2`), 숫자 타입인 별칭 인자, 패턴·마스크 함수의 숫자. 변수가 없어도 같고(`2*3`), 쉼표와 `..`로 나뉜 수는 따로 계산한다. 어느 자리가 숫자인지는 명령 트리의 인자 타입과 옵션 선언이 정한다. 글 자리(`$f-$r`은 `3-2`)와 `generate` 같은 식 인자는 그대로 둔다 | `CommandVariablesTest`, `LineVariablesTest`, `AliasArgsTest`, `HeightPatternTest`, `command.repeat_for` | `CommandVariables`, `ValueTemplate`, `CommandOptions`, `LineVariables`, `FormReader` |
| CMD-TEMPLATE-08 | 숫자 자리의 계산이 수가 되지 않거나 정수 자리에서 소수가 되면 그 글과 값을 보여 주며 거절한다. 치는 동안 숫자 자리의 계산은 빨갛게 표시되지 않는다 | `CommandVariablesTest`, `LineVariablesTest` | `CommandVariables`, `LineVariables` |
| CMD-TEMPLATE-03 | 범위 `a..b`는 두 끝을 포함해 작은 수부터 글을 펼친다. 4096개를 넘거나, 거꾸로 적거나, 한쪽이 빈 범위와 65536자를 넘는 결과는 거절한다 | `ValueTemplateTest` | `ValueTemplate` |
| CMD-TEMPLATE-04 | 틀과 수식은 언어가 아니다: 반복문, 재귀, 변수 바꾸기, 명령 실행과 명령 결과 읽기를 거절한다 | `ValueTemplateTest`, `CompiledExpressionTest` | `ValueTemplate`, `ExpressionParser` |
| CMD-SYS-ARGS-02 | 변수는 `config/buildpali_args.json`에 저장되어 재시작 후에도 남는다 | `ArgsServiceTest` | `ArgsService`, `CommandRegistryState` |

#### 아이템 검색 (`system searchitem`)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SYS-SEARCHITEM-01 | `system searchitem <검색어> [페이지]`는 정확히 맞는 것을 먼저 놓고 페이지로 나눠 보여 준다 | `ChunkAndToolCommandsTest` | `UtilSearchItemHandler`, `UtilCommands` |

#### 작업 관리

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SYS-JOB-01 | `system job status`/`list`는 내 작업 대기열과 활성 작업을 보여 준다 | `cmd.refusals_and_sys_answers` | `JobControlCommands`, `PlayerJobControlManager` |
| CMD-SYS-JOB-02 | `pause`/`resume`/`stop`/`cancel [id/all]`는 내 작업을 멈추거나 끝낸다. `stop`은 지금까지 놓은 블록을 남기고 그 수를 알리며, 남은 것은 되돌리기 한 단계다. 없는 id에는 그렇다고 답한다 | `EndedEditTest`, `jobs.monitor_live`, `cmd.refusals_and_sys_answers` | `PlayerJobControlManager`, `PlayerWorkQueue`, `JobControlCommands` |
| CMD-SYS-JOB-03 | 작업을 취소하면 막 시작했든, 계산 중이든, 놓는 중이든 더 쓰지 않고, 놓은 칸을 모두 되돌린 뒤 몇 칸이었는지 알린다. 되돌리기 단계는 남지 않는다. 명령, 붙여넣기, 도구, 롤백, 재생성, 편집기의 작업 모니터가 모두 같다. 되돌리는 동안 서버는 멈추지 않고, 같은 곳의 다음 편집은 그 뒤에 쓰므로 남는다 | `EndedEditTest`, `CancelBeforeItBeganTest`, `jobs.cancel_takes_back`, 수동 | `HistoryAwareBatchQueue`, `PlayerWorkQueue`, `SessionEditRunner`, `EditJob` |
| CMD-SYS-JOB-04 | 반복 줄이나 엔티티가 든 붙여넣기처럼 작업 여럿이 편집 하나인 것을 취소하면 앞서 끝난 작업이 바꾼 것도 되돌리고, 그사이 다른 사람이 바꾼 칸은 남긴다 | `EndedEditTest`, `jobs.cancel_takes_back` | `PlayerWorkQueue`, `HistoryServiceImpl` |
| CMD-SYS-JOB-05 | `cancel all`과 `stop all`은 대기 중인 되돌리기와 다시 실행을 제거한다. 이미 시작한 되돌리기와 다시 실행은 끝까지 진행한다고 알린다. 취소한 편집을 원상복구하는 작업은 대기 중에도 제거하지 않는다 | `CancelBeforeItBeganTest`, `jobs.cancel_takes_back` | `PlayerWorkQueue`, `ShapeCommandExecutor` |

#### 성능

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SYS-01 | `system info`는 버전, Java, 메모리, 실행 중인 편집 작업을 보여 준다 | `cmd.refusals_and_sys_answers` | `SysConfig`, `SysCommands` |
| CMD-SYS-02 | `system threads`는 스레드 수와 내 대기열을 보기만 하고, 스레드 수를 바꾸는 명령은 없다 | 수동 | `SysCommands` |
| CMD-SYS-03 | `system report`는 게임 폴더 `buildpali/reports/report-<날짜시각>.txt`에 진단 보고서를 쓴다. 서버에 파일을 쓰므로 `buildpali.config`가 있어야 한다 | `sel.toggleeditwand_report`, `CommandPermissionTest` | `SysReport`, `SysCommands` |

#### 고속 모드 및 부작용 설정

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SYS-FAST-01 | `system configuration fast`는 `on`/`off`/`toggle`로 고속 배치를 정한다 | `edit.section_fill`, `jobs.monitor_live`, `OptionsSiblingOrderingTest` | `SysConfig`, `UtilPlayerConfigHandler` |
| CMD-SYS-PERF-02 | `system configuration performance`는 상태를 보여 주고, `performance.<효과/all> <상태>`로 조명·이웃 갱신 같은 부작용을 정하며, `physics`/`limit`/`timeout`/`placement`도 `system configuration` 키로 설정한다 | `util.perf_side_effects`, `OptionsSiblingOrderingTest` | `SysConfig`, `SideEffects`, `Placement`, `PlacementPhysics` |
| CMD-SYS-OUTPUT-01 | `system configuration output[.<키>] [값]`은 플레이어별 출력 정책(`output.alias_expand` first/always/off, `output.result` summary/verbose/off, `output.coalesce` on/off/toggle, `output.progress` actionbar/chat/off, `output.error_hints` on/off/toggle, `output reset`)을 정하고 별칭 펼침·완료 요약·반복 줄 묶기·진행 표시·오류 예시 안내를 한 경로로 제어한다 | `OutputPolicyTest`, `OptionsSiblingOrderingTest` | `OutputPolicy`, `PlayerOutput`, `SysConfig`, `ShapeProgressCoordinator`, `CompassService` |

### 오브젝트

#### 1. 객체 탐지 및 선택

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-OBJECT-01 | `object scan`은 선택 영역이 있으면 그 안을, 없으면 주변 15칸을 스캔한다. `object scan <반경> [at=x,y,z]`는 플레이어나 좌표 주변을 스캔한다(`maxSearchRadius` 이내). 나무는 줄기가 범위 안에 선 것만, 나머지는 한 칸이라도 걸친 것을 찾는다. 범위 끝에 걸친 오브젝트는 더 읽어 온전히 찾고, 그래도 끝나지 않으면 몇 개인지 알린다. 가까운 것부터 `obj-1`이다 | `object.move_keeps_state_and_undoes`, `object.scan_splits_a_wood` | `ObjectScanService`, `ObjectScanCommandHandler`, `ObjectSceneReader`, `VoxelObjectSessionManager` |
| CMD-OBJECT-22 | 스캔은 땅(흙·돌·모래·물 등 옆이나 아래로 이어진 자연 지형)을 빼고, 잎이 맞닿은 나무도 줄기마다 한 그루로 나눈다. 원목 기둥·통나무 벽·잎 울타리는 나무에 넣지 않는다. 나무마다 자연인지 만든 것인지(놓은 잎인지) 표시하고, 확신이 낮으면 불확실로 적는다 | `ObjectClassifierScoreTest`, `RuleObjectClassifierTest`, `object.scan_splits_a_wood` | `RuleObjectClassifier`, `TreeSplitter`, `BlockRoles`, `ObjectScanService` |
| CMD-OBJECT-23 | 나무를 옮기거나 지우면 땅은 남고, 줄기 밑의 흙은 옆에 잔디가 있으면 잔디가 된다. 되돌리기 한 번에 함께 돌아온다 | `object.scan_splits_a_wood` | `TreeFooting`, `VoxelObjectSessionManager` |
| CMD-OBJECT-24 | 스캔은 청크를 불러오지 않고, 월드는 한 틱에 몇 ms씩만 읽으며, 분류는 서버 스레드 밖에서 한다. 스캔 뒤에 보낸 편집과 `object list/use/target/next/prev/clear/info`는 스캔이 끝난 뒤 실행된다. 한 번에 읽을 수 있는 칸을 넘으면 읽지 않고 알린다 | `object.move_keeps_state_and_undoes`, `object.scan_splits_a_wood` | `ObjectScanService`, `ObjectSceneReader`, `ObjectSelectionCommandHandler` |
| CMD-OBJECT-25 | 스캔은 지은 것을 건물, 길, 레드스톤, 장식으로 나눈다. 돌처럼 자연에도 있는 블록으로 지은 벽은 땅에서 되찾아 건물에 넣고, 땅에 박힌 길과 땅 위에 깐 길을 모두 길로 본다. 이끼 낀 바위와 동굴 덩굴은 지형이다. 이름은 재료와 종류와 번호이고(`spruce_building_1`, `cobblestone_path_1`), 결과는 종류별 개수로 알린다. 종류·재료·만든 이·확신도는 오브젝트에 남는다 | `ObjectClassifierScoreTest`, `VanillaVillageScoreTest`, `RuleObjectClassifierTest` | `RuleObjectClassifier`, `BuiltSplitter`, `GroundFinder`, `PathFinder`, `ObjectScanService` |
| CMD-OBJECT-26 | `object use <종류> [kind=재료] [made=natural 또는 built 또는 all] [unsure=true]`는 마지막 스캔에서 그 종류를 모두 고르고, `object delete <종류> [같은 옵션]`은 모두 지운다. 종류는 `tree`·`building`·`path`·`redstone`·`decoration`·`terrain`·`other`·`all`이다. `tree`는 자란 나무만 뜻하고, 사람이 만든 나무는 `made=`로 고를 때만, 종류가 불확실한 것은 `unsure=true`일 때만 넣으며 뺀 수를 알린다 | `ObjectFilterTest`, `object.acts_on_all_trees` | `ObjectFilter`, `ObjectGroupCommandHandler`, `VoxelObjectSessionManager` |
| CMD-OBJECT-27 | `object keep <종류> [같은 옵션]`은 스캔한 것 가운데 그 종류가 아닌 것을 지운다. 그 종류는 만든 것이든 불확실한 것이든 남고, 지형은 늘 남으며, 불확실하거나 분류하지 못한 것은 `unsure=true`가 아니면 남기고 수를 알린다. 남길 것이 하나도 없으면 아무것도 지우지 않는다 | `ObjectFilterTest`, `object.acts_on_all_trees` | `ObjectFilter`, `ObjectGroupCommandHandler` |
| CMD-OBJECT-28 | `object species <수종>`은 고른 나무의 원목과 잎만 그 수종으로 바꾼다. 원목 방향과 잎 상태, 덩굴 같은 나머지는 그대로이고, 이름과 수종 정보도 바뀐다. 이름이 같은 원목과 잎이 있으면 모드의 나무도 고를 수 있다(`모드:이름`) | `TreeSpeciesTest`, `object.acts_on_all_trees` | `TreeSpecies`, `ObjectModificationCommandHandler` |
| CMD-OBJECT-29 | 여러 오브젝트를 고르면 `move`·`clone`·`delete`·`replace`·`species`·`reset`·`bake`가 모두에 한 번에 걸리고 되돌리기도 한 번이다. 함께 옮기는 것끼리는 서로를 덮거나 땅으로 여기지 않는다. 하나라도 거절되면 아무것도 쓰지 않는다. `rotate`·`flip`·`scale`·`repeat`는 하나만 골랐을 때 된다 | `PlacementBatchTest`, `object.acts_on_all_trees` | `PlacementBatch`, `VoxelObjectSessionManager`, `ObjectModificationCommandHandler` |
| CMD-OBJECT-30 | 오브젝트는 스캔하거나 놓은 차원을 기억한다. 다른 차원에서는 편집과 삭제를 거절하고 그 차원의 이름을 알리며, `use <종류>`·`delete <종류>`·`keep`·`target`은 지금 차원의 오브젝트만 다룬다. `list`·`info`·`use <id>`는 다른 차원에 있는 것을 표시한다. 보관 파일에서 불러온 것은 처음 놓을 때 차원이 정해진다 | `PlacementBatchTest`, `object.other_dimension` | `VoxelObjectSessionManager`, `VoxelObjectPlacement`, `ObjectGroupCommandHandler`, `ObjectSelectionCommandHandler` |
| CMD-OBJECT-31 | `object delete`와 `object keep`은 스캔하거나 놓은 뒤 다른 블록으로 바뀐 칸을 지우지 않고 몇 칸인지 알린다. 같은 블록의 상태만 달라진 것(잎의 거리, 울타리 연결, 열린 문)과 상자에 든 것이 달라진 것은 여전히 오브젝트의 칸이다 | `PlacementBatchTest`, `object.delete_leaves_changed_cells` | `PlacementBatch`, `VoxelObjectSessionManager`, `ObjectModificationCommandHandler` |
| CMD-OBJECT-32 | `object list`는 번호가 마지막 스캔의 것이고 다시 스캔하면 바뀔 수 있음을 알린다 | 수동 | `ObjectSelectionCommandHandler` |
| CMD-OBJECT-02 | `object list/use/target/next/prev/clear/info`로 객체를 고르고 해제하며 정보를 본다 | `OptionsSiblingOrderingTest` | `ObjectSelectionCommandHandler`, `VoxelObjectSessionManager`, `ObjectCommands` |

#### 2. 객체 조작 및 변형

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-OBJECT-03 | `object move <dx dy dz>`(각 -256~256)는 객체의 변환 오프셋만 바꾸고 다시 구워 옮기며 되돌릴 수 있다. `-c`(`copy=true`)면 원본을 남기고 새 객체를 만든다 | `object.move_keeps_state_and_undoes`, `VoxelObjectModifierTest` | `VoxelObjectModifier`, `ObjectModificationCommandHandler`, `VoxelObjectSessionManager` |
| CMD-OBJECT-04 | `object rotate <-360~360> [x/y/z] [mode=shear 또는 smooth]`(소수 각도 가능)와 `object flip [축/me]`은 원본 블록을 바꾸지 않고 전체 변환만 바꾼다. 같은 축의 각도는 더해지고(10도씩 9번 = 90도), 반대로 돌리면 처음과 같다. 회전은 Z, X, Y 순서로 적용해 `rotate y`는 늘 월드 세로축이다 | `VoxelObjectModifierTest` | `Transform3d`, `VoxelObjectModifier`, `ObjectModificationCommandHandler`, `ObjectCommands` |
| CMD-OBJECT-05 | `object clone [dx dy dz]`는 오프셋만큼 떨어진 곳에 복제한다(생략하면 0 0 0) | 수동 | `ObjectModificationCommandHandler` |
| CMD-OBJECT-06 | `object delete`는 객체가 덮었던 칸을 밑그림으로 되돌리고(스캔한 객체는 공기), `object replace <from> <to>`는 객체 원본의 블록만 바꾼다 | `VoxelObjectPlacementTest`, `VoxelObjectModifierTest` | `VoxelObjectPlacement`, `VoxelObjectSessionManager`, `ObjectModificationCommandHandler`, `VoxelObjectModifier` |
| CMD-OBJECT-07 | `object repeat <1~100>`은 객체 배치 레시피를 반복한다 | `VoxelObjectModifierTest`, `OptionsSiblingOrderingTest` | `VoxelObjectModifier`, `ObjectModificationCommandHandler` |
| CMD-OBJECT-08 | `object analyze`는 객체의 구조와 연결성을 알려 준다 | 수동 | `ObjectModificationCommandHandler` |
| CMD-OBJECT-09 | 블록으로 된 객체의 90도 단위가 아닌 회전은 기본으로 전단 세 번(줄마다 정수 칸 이동, 0을 중심으로 대칭 반올림)이다: 어느 각도든 블록 수가 그대로이고 같은 블록이 두 번 놓이지 않으며, 45도 미만은 반대 각도로 다시 구우면 정확히 돌아온다. `mode=smooth`는 가장 가까운 원래 칸을 가져온다 | `VoxelObjectBakerTest` | `ShearTurn`, `VoxelObjectBaker`, `RotationMode` |
| CMD-OBJECT-10 | 스캔한 객체의 피벗은 정확한 가운데다: 폭이 짝수인 축은 블록 모서리(반 칸)에 놓여 반 바퀴 돌리면 제자리에 겹친다. 90도 회전 평면의 두 축이 정수·반 칸으로 섞이면 정수 쪽 피벗을 +0.5 옮긴다 | `VoxelObjectBakerTest`, `VoxelObjectTest` | `VoxelObjectExtractor`, `ObjectScanService`, `HalfBlockPos`, `VoxelObjectBaker` |
| CMD-OBJECT-11 | 구울 때마다 블록 방향은 원본 상태와 전체 각도에서 다시 정한다: `facing`·`axis` 등은 가장 가까운 90도(정확히 45도면 0에서 먼 쪽), 16방향 `rotation`(표지판·깃발·머리)은 22.5도 단위 | `VoxelObjectBakerTest` | `VoxelObjectBaker`, `MinecraftStateTransformer` |
| CMD-OBJECT-12 | `object scale <0.25~4> [y z]`는 원본 대비 배율(가장 가까운 칸)을, `object reset`은 처음 모습을, `object bake`는 지금 배치를 원본에 굳히는 유일한 파괴적 편집이다 | `VoxelObjectModifierTest`, `VoxelObjectBakerTest` | `VoxelObjectModifier`, `ObjectModificationCommandHandler`, `ObjectCommands` |
| CMD-OBJECT-13 | 굽기는 블록 엔티티(상자·표지판 데이터)가 늘거나 사라지면 아무것도 쓰지 않고 몇 개인지 알린다(배율·`mode=smooth`에서만 생길 수 있다) | `VoxelObjectBakerTest` | `VoxelObjectBaker`, `VoxelObjectSessionManager`, `ObjectModificationCommandHandler` |
| CMD-OBJECT-14 | 다시 구울 때 바뀐 칸만 쓰고, 객체가 떠난 칸은 처음 덮기 전 블록(밑그림)으로 되돌리며, 새로 덮는 칸은 먼저 밑그림을 떠 둔다 | `VoxelObjectPlacementTest` | `VoxelObjectPlacement`, `VoxelObjectSessionManager` |
| CMD-OBJECT-15 | 마지막 굽기 뒤 월드에서 객체 칸이 바뀌었으면(어긋남) 다시 굽기 전에 처리한다: 마지막 굽기가 일대일이면 바뀐 칸을 원본에 흡수하고, 배율·`mode=smooth`라 일대일이 아니면 아무것도 쓰지 않고 알린다 | `VoxelObjectPlacementTest` | `VoxelObjectPlacement`, `VoxelObjectSessionManager`, `ObjectModificationCommandHandler` |
| CMD-OBJECT-16 | `.bpobj`는 반 칸 피벗, 연속 변환(오프셋·축별 각도·배율·뒤집기), 회전 방식과 굽기 규칙 버전을 저장하고 불러온다(형식 2) | `VoxelObjectArchiveCodecTest` | `VoxelObjectArchiveCodec`, `VoxelObject` |
| CMD-OBJECT-17 | 전단 회전에서도 두 칸짜리 블록(침대 머리·발, 큰 상자 왼·오, 문·큰 풀 위·아래)은 기준 칸을 따라 상태가 말하는 자리에 함께 놓인다. 그 자리의 일반 블록은 짝이 비운 칸으로 자리를 바꾸고(블록 수 유지), 다른 짝과 겹치면 아무것도 쓰지 않고 알린다 | `VoxelObjectBakerTest` | `VoxelObjectBaker`, `VoxelObjectSessionManager`, `ObjectModificationCommandHandler` |
| CMD-OBJECT-18 | 90도 단위가 아닌 회전으로 다시 구운 뒤에는 바뀐 칸과 그 둘레 한 칸의 연결 상태(울타리·판유리·담장 연결, 계단 모서리)를 월드 이웃으로 다시 계산한다. 이 계산은 따로 되돌리기 한 번이다 | 수동 | `VoxelObjectSessionManager`, `BlockUpdates` |
| CMD-OBJECT-19 | 둥근 도형 명령(구·원기둥·원뿔·도넛·돔·타원체·원)에 `object=true`를 주면 결과를 도형 오브젝트로 남긴다. 처음 놓인 블록은 같은 명령을 `object=true` 없이 쓴 결과와 같고, 피벗은 도형의 중심(짝수 폭이면 블록 모서리)이며 새 오브젝트가 선택된다. 블록 하나만 받고 `mask=`·`dir=`·`scale=`와 함께 쓰면 거부하며, 상자·피라미드에는 쓸 수 없다 | `ShapeObjectRecipeTest`, `object.shape_keeps_field` | `ShapeObjectRecipe`, `ShapeCommands`, `VoxelObjectSessionManager` |
| CMD-OBJECT-20 | 도형 오브젝트는 블록이 아니라 도형 필드로 굽는다. 월드 블록 중심을 변환의 역(오프셋 → Y·X·Z 회전 → 배율 → 뒤집기)으로 되돌려 필드 안이면 채우고, 속 빈 도형은 월드 여섯 이웃으로 껍질을 고르며, 배율은 `f(p / s) · min(s)`로 표본한다. 그래서 돌리거나 키운 결과는 그 모양으로 새로 만든 도형과 같다(Y 원기둥을 X축으로 90도 돌리면 Z 원기둥, 반지름 1 구를 3배 하면 반지름 4 구, 구를 아무 각도로 돌려도 같은 구) | `ShapeObjectRecipeTest`, `object.shape_keeps_field` | `VoxelObjectBaker`, `ShapeObjectRecipe`, `SdfShape` |
| CMD-OBJECT-21 | 도형 오브젝트의 굽기는 일대일이 아니므로 그 사이 월드에서 바뀐 칸을 흡수하지 않고 편집을 거부한다. `object replace`가 도형의 블록을 바꾸면 도형으로 남고, `object bake`는 도형 레시피를 버리고 블록 오브젝트가 된다. 레시피(도형 종류, 수치, 속 빔, 축·방향, 블록 상태)는 `.bpobj`에 저장된다 | `ShapeObjectRecipeTest` | `VoxelObjectPlacement`, `VoxelObjectModifier`, `VoxelObjectArchiveCodec` |

### 엔티티

디스플레이·갑옷 거치대·마커를 명령으로 다룬다. 편집기의 엔티티 패널과 같은 코드(`DisplayEdits`)가 고친다.

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-ENTITY-01 | `entity place block <블록>`·`item <아이템>`·`text "<줄>"…`(최대 넷)·`armorstand`는 `at=`(생략하면 배치 기준점)에 놓는다. 블록은 상태까지(`oak_stairs[facing=east]`) 받고, `scale=`·`yaw=`와 아래 옵션을 함께 쓸 수 있다 | `entities.commands`, `OptionsSiblingOrderingTest` | `EntityCommands`, `DisplayEdits` |
| CMD-ENTITY-02 | `<targets>`는 바닐라 선택자·UUID다. 디스플레이·갑옷 거치대·마커가 아닌 것과 다른 차원의 것은 건너뛰고, 하나도 없으면 그렇다고 알린다. 한 번에 4096개까지이며, 명령 하나는 한 번에 되돌아간다 | `entities.commands` | `EntityCommands`, `EntityHistory` |
| CMD-ENTITY-03 | `entity move <targets> <dx dy dz>`, `rotate <targets> <각도> [축]`, `scale <targets> <배율> [y z]`, `reset`, `clone [dx dy dz]`(생략하면 x로 반 칸), `delete`. 여럿을 돌리거나 키우면 그 가운데를 중심으로 하고, 도는 방향은 `edit rotate`와 같다 | `entities.commands`, `DisplayPoseTest` | `DisplayEdits`, `DisplayPose`, `EntityCommands` |
| CMD-ENTITY-04 | `entity set block·item·text <targets>`는 그 종류의 디스플레이 내용만 바꾸고 회전과 크기는 둔다 | `entities.commands` | `DisplayEdits`, `EntityCommands` |
| CMD-ENTITY-05 | `entity edit <targets>`의 옵션 이름은 엔티티 데이터의 이름과 같다(`billboard`, `brightness`, `view_range`, 글자는 `alignment`·`background`·`line_width`·`shadow`·`see_through`). 거치대는 `arms`·`base_plate`·`small`·`invisible`·`gravity`와 자세(`head=x,y,z` 등)이고, 주지 않은 자세는 그대로다. 틀린 값은 쓸 수 있는 값을 알려 주고 거절한다 | `entities.commands` | `EntityCommands`, `DisplayEdits` |
| CMD-ENTITY-06 | `entity list [반경] [at=]`은 가까운 순서로 10개까지 보이고, 줄을 누르면 그 엔티티의 `entity edit` 명령이 채팅에 채워진다 | 수동 | `EntityCommands` |
| CMD-ENTITY-07 | 엔티티 편집은 그 플레이어가 먼저 보낸 편집과 되돌리기가 끝난 뒤에 실행된다(명령과 창 모두). 되돌리기 직후에 고쳐도 되돌리기는 그 앞의 편집을 되돌린다. 다른 플레이어의 작업은 기다리지 않는다 | `entities.commands`, `JobFootprintTest` | `PlayerWorkQueue`, `EntityCommands`, `EditorOpActionDispatcher` |
| CMD-ENTITY-08 | `entity place`의 옵션 값에 `pick(...)`을 쓰면 놓는 자리·시드·옵션 이름으로 하나를 고른다(`scale=pick(0.5,1,2) yaw=pick(0..359)`). 같은 자리와 `seed=`면 같은 결과이고, 시드를 적지 않으면 쓴 시드를 알려 준다 | `PositionChoicesTest`, `entities.commands` | `PositionChoices`, `EntityCommands` |
| CMD-ENTITY-09 | 엔티티를 편집한 자리가 언로드되어도 되돌리기·다시 하기는 기록된 출발지와 도착지의 엔티티 데이터를 불러온 뒤 같은 UUID에 적용한다 | `entities.unloaded_history` | `EntityHistory` |

### AI

#### 1. 대화 및 에이전트 인터랙션

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-AI-01 | `ai chat/agent/approve/reject/status/reload/reset`으로 AI와 대화하고 제안을 승인·거절한다 | 수동 | `AiCommands`, `AiAgentHandler` |

#### 2. 다단계 건축 플래너 (Multi-Step Plan)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-AI-02 | `ai plan start/large [force] <goal>`로 계획을 만들고 `refine/finalize/status/execute/next/auto/feedback`으로 진행한다 | 수동 | `AiPlanHandler`, `AiCommands` |

#### 3. 모듈 & 파이프라인 (Build Modules)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-AI-03 | `ai module list/info/run/rununtil`과 `ai pipeline list/run/rununtil/define`이 등록되어 있고, rununtil의 max(1~20, 기본 5)는 목표 앞에 온다 | `ModuleCommandsTreeTest` | `ModuleCommands`, `PipelineSubCommandHandler` |
| CMD-AI-04 | `ai prompts list/reload/show/reset`으로 모듈 프롬프트를 보고 다시 읽는다 | `ModuleCommandsTreeTest` | `PromptsSubCommandHandler`, `ModuleCommands` |

#### 4. AI 전용 히스토리

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-AI-05 | `ai history undo/redo [1~50]`은 AI가 한 작업만 되돌리거나 다시 하고, `list`·`clear`로 기록을 보고 비운다 | 수동 | `AiHistoryHandler`, `AiCommands` |

#### 5. 실시간 설정 관리

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-AI-06 | `ai configuration`은 설정 요약을, `ai configuration <키> <값>`은 그 설정을 바꾼다 | 수동 | `AiConfigHandler`, `AiCommands` |
| CMD-AI-08 | 모드에 적힌 모델 이름은 없다. `localmodel`은 설정한 로컬 서버(Ollama, LM Studio)가 가진 모델을 제안하고, 고르지 않았으면 하나뿐일 때 그 모델을 쓴다. 여럿이면 목록을, 없으면 받으라는 말을 보이고 멈춘다. 클라우드 모델은 고르기 전에는 쓰지 않는다 | `AiModelsTest`, `AiErrorTextTest` | `AiModels`, `LocalModelCache`, `AiErrorText` |

#### 6. 건축 분석 및 품질 평가

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-AI-07 | `ai evaluate/colorvariance/analyzetree`는 선택 영역 건축물을 분석해 알려 준다 | 수동 | `AiCommands` |

#### 7. 외부 프로그램 연결 (`/bp ai mcp`)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-AI-MCP-01 | `ai mcp start [포트]`는 이 컴퓨터(127.0.0.1)에서만 닿는 MCP 서버를 연다(기본 포트 25580, 꺼진 채로 시작). `status`·`stop`으로 보고 멈춘다. 열쇠 파일을 읽을 수 없으면 열지 않는다 | `FabricMcpServiceTest`, `mcp.propose_ghost_apply_and_reject` | `FabricMcpService`, `AiMcpHandler`, `McpServerConfig` |
| CMD-AI-MCP-02 | 외부 프로그램의 제안(블록 또는 명령)은 주인의 채팅에 적용·거절 단추와 함께 뜨고, 블록이면 주인에게만 고스트로 보인다. `proposals`·`approve`·`apply`·`reject`는 자기 프로그램의 제안만 다룬다. 한 프로그램은 32개까지 기다리게 둘 수 있고, 제안한 월드에 주인이 있을 때만 적용된다 | `FabricMcpServiceTest`, `McpToolServerTest`, `mcp.propose_ghost_apply_and_reject` | `McpProposalStore`, `FabricMcpService`, `FabricMcpGhostBridge`, `AiMcpHandler` |
| CMD-AI-MCP-03 | `ai mcp trace [on/off]`는 로컬 트레이스 기록을 보여 주거나 켜고 끈다 | `FabricMcpServiceTest` | `FabricMcpService`, `AiMcpHandler` |
| CMD-AI-MCP-04 | `ai mcp key add <이름> [단계]`는 외부 프로그램 하나를 그 플레이어의 것으로 허락하고 열쇠를 그 플레이어에게만 한 번 보여 준다(파일에는 해시만). 한 플레이어가 8개까지. `key list`·`level`·`remove`로 관리하고, 지우면 그 열쇠는 바로 쓸 수 없다 | `AccessKeysTest`, `FabricMcpServiceTest` | `AccessKeys`, `AiMcpHandler`, `FabricMcpService` |
| CMD-AI-MCP-05 | 단계는 넷이다. `look`은 읽기만, `propose`(기본)는 모든 편집이 주인의 승인을 기다림, `selection`은 주인이 지금 선택한 영역 안에서만 스스로 편집하고 밖은 제안, `owner`는 주인이 할 수 있는 곳 어디나 스스로 편집. 되돌리기도 편집이라 `selection`부터 스스로 하고, 선택 영역 밖의 편집은 주인만 되돌린다. 바꾼 단계는 다음 요청부터 적용된다 | `McpToolServerTest`, `mcp.levels` | `AccessLevel`, `McpToolServer`, `OwnedBuilder` |
| CMD-AI-MCP-06 | 외부 프로그램은 주인의 권한 노드·땅 보호·작업량 한도를 요청할 때마다 물어 그보다 많이 하지 못하고, 주인이 게임에 없으면 아무것도 하지 못한다. 주인이 OP여도 서버 명령은 [CMD-PERM-08](#명령어-동작-명세)대로 거절한다 | `McpToolServerTest`, `mcp.levels` | `OwnedBuilder`, `KnownBuilders`, `PermissionService`, `FabricLandProtectionService`, `AiCommandPolicy` |
| CMD-AI-MCP-07 | 외부 프로그램은 자기 이름(`주인.이름`)의 선택·클립보드·기록을 따로 가진다. 주인은 `ai mcp undo <이름> [횟수]`로 그 편집만 되돌리고, `history list`·`rollback`에도 그 이름을 쓸 수 있다 | `mcp.levels` | `OwnedBuilder`, `FabricMcpService`, `HistoryBrowse` |

## 선택 영역 동작 명세

[사용 가이드](../guides/user-guides/SELECTION_GUIDE.md)

### 완드·좌표·청크 선택

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| SELG-WAND-01 | 설정된 선택 완드로 블록을 왼쪽 클릭하면 pos1, 오른쪽 클릭하면 pos2가 그 블록으로 정해진다 | `sel.toggleeditwand_report` | `WandEventHandler`, `SelCommandExecutor` |
| SELG-WAND-02 | 완드를 들고 웅크린 채 허공을 클릭하면 바라보는 먼 블록(기본 256블록, `/bp tool range`로 최대 1024블록까지 변경)이 pos1/pos2가 된다 | `wand.far_pos1` | `LongRangeClickHandler`, `ToolTrace`, `WandEventHandler` |
| SELG-WAND-03 | `/bp selection wand off`로 끈 동안에는 완드 클릭이 선택을 바꾸지 않고, `/bp selection wand on`으로 켜면 선택한다 | `sel.toggleeditwand_report` | `WandEventHandler`, `SelCommands` |
| SELG-POS-01 | 인자 없는 `/bp selection pos1`/`pos2`는 플레이어가 서 있는 블록 위치를 그 점으로 정한다 | 수동 | `SelCommandExecutor`, `SelCommands` |
| SELG-POS-02 | `/bp selection pos1 <x> <y> <z>`/`pos2 …`는 입력한 정수 좌표를 그 점으로 정하고, 입력한 순서대로 알린다 | `chat.pos_feedback_order` | `SelCommandExecutor`, `SelCommands`, `CompassService` |
| SELG-POS-03 | `/bp selection pos1 aim`/`pos2 aim`은 256블록 안에서 바라보는 블록을 그 점으로 정한다([CMD-SELECTION-04](#영역-조작)) | 수동 | `PointArgumentType`, `SelCommandExecutor` |
| SELG-CHUNK-01 | `/bp selection chunk`는 서 있는 청크 한 칸을 월드 바닥부터 꼭대기까지 선택한다 | 수동 | `SelChunkOperationsHandler`, `SelCommands` |

### 선택 경계 조정과 이동

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| SELG-EXP-01 | `/bp selection expand <거리> <방향>`은 그 방향의 면만 바깥으로 옮기며, pos1과 pos2 중 어느 쪽이 그 면에 있든 같다 | `SelectionExpandContractTest` | `SelectionOperations`, `SelTransformHandler`, `SelCommands` |
| SELG-EXP-02 | 방향을 생략하거나 `me`를 쓰면 플레이어가 바라보는 수평 방향(동서남북)으로 적용된다 | 수동 | `SelectionOperations`, `SelTransformHandler` |
| SELG-EXP-03 | 알 수 없는 방향 단어는 선택을 바꾸지 않고 잘못된 방향이라고 알린다 | 수동 | `SelectionOperations`, `SelTransformHandler` |
| SELG-CON-01 | `/bp selection contract`는 그 방향의 면을 안쪽으로 당기되 반대편 면을 넘지 않아 선택이 뒤집히지 않는다 | `SelectionExpandContractTest` | `SelectionOperations`, `SelTransformHandler` |
| SELG-SHIFT-01 | `/bp selection shift`는 두 점을 같은 거리만큼 옮기고 블록은 건드리지 않는다 | 수동 | `SelectionOperations`, `SelTransformHandler` |
| SELG-INSET-01 | `/bp selection inset`/`outset <거리>`는 여섯 면을 모두 그 거리만큼 안/밖으로 옮긴다 | 수동 | `SelectionOperations`, `SelTransformHandler` |
| SELG-KEEP-01 | 구·원통·다각형 선택을 확장·축소·이동해도 모양이 유지된 채 새 상자에 맞춰진다 | `FittedRegionTest` | `SelTransformHandler`, `FittedRegion` |

### 선택 초기화

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| SELG-INFO-01 | `/bp selection info`와 `size`는 두 모서리, 축별 크기(양 끝 포함), 블록 수를 한 줄로 알리고, 선택이 없으면 그렇다고 알린다 | 수동 | `SelCommandExecutor` |
| SELG-CLEAR-01 | `/bp selection clear`는 현재 선택을 지우고, `/bp selection region clear`는 `selection region save`로 저장한 영역 목록만 비운다 | 수동 | `SelCommandExecutor`, `SelStorageHandler`, `SelectionService` |

### 다각형·타원체 선택

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| SELG-POLY-01 | `/bp selection lasso finish <minY> <maxY>`로 확정한 다각형(또는 편집기 올가미)이 선택이 되어 편집이 다각형 안에만 적용된다 | `selection.lasso_triangle` | `SelLassoHandler`, `PolygonRegion`, `ShapeCommandExecutor` |
| SELG-POLY-02 | `/bp selection lasso3d finish`는 꼭짓점들의 볼록 껍질 안 블록을 선택하고, 감싸는 상자가 400만 블록을 넘으면 거절한다 | 수동 | `SelLassoHandler`, `BlockSetRegion` |
| SELG-ELLI-01 | `/bp selection ellipsoid <rx> <ry> <rz> [at=x,y,z]`는 중심(생략 시 플레이어 위치)과 세 반지름의 타원체를 선택하고 편집은 그 안에만 적용된다 | 수동 | `SelGeometryHandler`, `EllipsoidRegion` |

### 주의사항

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| SELG-STORE-01 | 선택은 플레이어마다 따로 저장되고, 다시 접속하거나 서버를 재시작해도 복원된다 | `SelectionStorageTest` | `SelectionPersistenceService`, `SelectionService` |
| SELG-ORDER-01 | pos1과 pos2 중 어느 쪽이 작은 좌표여도 선택 상자와 그 조작 결과는 같다 | `SelectionExpandContractTest` | `SelectionOperations`, `SelCommandExecutor` |

### 원통형 선택 (Cylinder)

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| SELG-SHAPE-01 | `/bp selection sphere <반지름> [at=x,y,z]`는 그 중심(생략 시 플레이어 위치)과 반지름(1~512)의 구를 선택한다 | 수동 | `SelGeometryHandler`, `SphereRegion`, `SelectionOperations` |
| SELG-SHAPE-02 | `/bp selection cylinder <반지름> <높이> [at=x,y,z]`는 바닥 중심(생략 시 플레이어 위치)에서 위로 높이만큼의 원통을 선택한다. 반지름과 높이는 각각 1~512다 | `gen.maze_in_cylinder_selection` | `SelGeometryHandler`, `CylinderRegion`, `SelectionOperations` |
| SELG-SHAPE-03 | 도형 선택 뒤의 편집은 감싸는 상자가 아니라 도형 안의 블록에만 적용된다 | `gen.maze_in_cylinder_selection` | `ShapeCommandExecutor`, `SelectionService`, `SelGeometryHandler` |

## 클립보드 동작 명세

[사용 가이드](../guides/user-guides/CLIPBOARD_GUIDE.md)

### 붙여넣기 (Paste)

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| CLG-COPY-01 | `/bp clipboard copy`는 선택 영역의 블록(공기 포함)을 클립보드에 담고 원본은 그대로 둔다 | `clipboard.copy_paste` | `ClipboardEngine`, `BasicClipboardActionHandler`, `ClipCommands` |
| CLG-COPY-02 | 구·원통·다각형 선택을 복사하면 모양 밖의 칸은 클립보드에 들어가지 않는다 | 수동 | `ClipboardEngine`, `SelectionService` |
| CLG-COPY-03 | 선택이 없으면 복사를 거절하고, 선택 부피가 `maxSelectionVolume`을 넘으면 클립보드 한도를 넘는다고 알린다 | 수동 | `ClipboardEngine`, `BasicClipboardActionHandler`, `BuildPaliConfig` |
| CLG-COPY-04 | `/bp clipboard copy -e`는 선택 안에 선 엔티티(플레이어 제외)를 데이터와 탄 것까지 클립보드에 담고, 붙여넣으면(`at=`, `-o` 포함) 블록과 같은 상대 위치에 새 엔티티로 놓는다. `-e` 없이 새로 복사하면 엔티티는 없다 | `entities.clipboard_follows_blocks`, `ClipboardImplTest` | `EntityCopies`, `ClipboardEngine`, `ClipboardImpl` |
| CLG-COPY-05 | 클립보드를 돌리고 뒤집고 크기를 바꾸면 엔티티 위치도 블록을 따라간다. 디스플레이는 모양까지 모든 축으로 돌고, 그 밖의 엔티티는 세로축 회전과 좌우 뒤집기만 방향이 바뀐다 | `entities.clipboard_follows_blocks`, `DisplayPoseTest`, `ClipboardAxisRotationTest` | `EntityCopies`, `DisplayPose`, `ClipboardTransform` |
| CLG-COPY-06 | `mask=<마스크>`를 주면 `copy`(지연 복사 포함)와 `cut`은 마스크에 맞는 블록만 담는다. 담지 않은 칸은 클립보드에 없어서, 붙여넣을 때 그 자리의 블록이 남고 미리보기에도 나오지 않는다. 맞는 블록이 없으면 알리고 클립보드를 바꾸지 않는다. 틀린 마스크는 거절한다 | `clipboard.mask_and_fill` | `ClipboardEngine`, `BasicClipboardActionHandler`, `ClipCommands`, `ShapeBiomeGhostHelper` |
| CLG-CUT-02 | `cut`은 담은 칸만 비운다. `fill=<패턴>`을 주면 공기 대신 그 패턴을 남긴다. 되돌리기 한 번이면 블록과 함께 잘라낸 엔티티가 모두 돌아온다. 그룹 한도에 걸리거나 마스크에 맞는 블록이 없으면 블록도 엔티티도 그대로 둔다 | `clipboard.mask_and_fill` | `ClipboardEngine`, `BasicClipboardActionHandler` |
| CLG-CUT-01 | `/bp clipboard cut`은 복사한 뒤 선택 안(모양 선택이면 모양 안)의 블록을 공기로 바꾸고, 그 지우기는 되돌릴 수 있다 | 수동 | `ClipboardEngine`, `SessionEditRunner` |
| CLG-PASTE-01 | `/bp clipboard paste`는 복사할 때 플레이어가 서 있던 블록을 지금 서 있는 블록에 맞춰 붙여 넣고, 클립보드의 공기 칸은 그 자리를 비운다 | `clipboard.paste_where_i_stood`, 수동(공기 칸) | `BasicClipboardActionHandler`, `ClipboardEngine` |
| CLG-PASTE-06 | 복사할 때 서 있던 자리는 회전·뒤집기·크기 변경을 따라가고 클립보드 기록, 지연 복사, 공유한 클립보드, 저장한 `.nbt`와 `.schem`(`Offset`)에 남는다. 그 자리가 없는 파일은 가장 작은 모서리를 쓴다 | `clipboard.paste_where_i_stood`, `SchematicEntitiesTest`, `schem.worldedit_interop`, `schem.export_to_worldedit`, 수동(공유) | `ClipboardImpl`, `ClipboardTransformService`, `StructureFileIO`, `SpongeSchemIO`, `LegacySchematicIO`, `ShareClipboardHandler` |
| CLG-PASTE-07 | `corner=true`는 클립보드의 가장 작은 모서리를 지금 서 있는 블록에, `at=`은 그 좌표에 맞추고, `origin=true`(`-o`)는 복사한 원래 자리에 놓는다. `origin`은 `corner`나 `at`과 함께 쓰면 거절한다. 편집기에서 포인터로 놓는 자리는 미리보기 그대로다 | `clipboard.paste_where_i_stood`, `clipboard.slots_rotate_axis_flip_paste_opts`, `clipboard.paste_at_preview` | `BasicClipboardActionHandler`, `ClipCommands` |
| CLG-PASTE-08 | `/bp schematic paste <이름>`은 `/bp clipboard paste`와 같은 기준과 옵션(`at=`, `corner=`, `origin=`, `skipair=`, `moveselection=`)을 쓴다. 오브젝트 보관본에 이 옵션을 주면 거절한다 | `clipboard.paste_where_i_stood`, 수동(보관본 거절) | `BasicClipboardActionHandler`, `SchemIOCommandHandler` |
| CLG-PASTE-02 | `-a`를 붙이면 클립보드의 공기 칸은 건너뛰어 그 자리의 기존 블록이 남는다 | 수동 | `ClipboardEngine`, `BasicClipboardActionHandler` |
| CLG-PASTE-03 | 지원되는 옵션으로 실행한 붙여넣기는 편집 기록에 남아 `/bp history undo` 한 번으로 블록과 엔티티를 함께 되돌릴 수 있다 | `entities.clipboard_follows_blocks` | `ClipboardEngine`, `SessionEditRunner`, `BasicClipboardActionHandler` |
| CLG-PASTE-04 | 클립보드가 비어 있으면 붙여넣기는 아무것도 바꾸지 않고 비어 있다고 알린다 | 수동 | `ClipboardEngine`, `BasicClipboardActionHandler` |
| CLG-PASTE-05 | 클립보드 브러시와 `scatterclipboard` 브러시, `schematic paste`도 클립보드에 든 엔티티를 함께 놓고, 붙여넣기마다 되돌리기 한 번으로 돌아온다. 한 번에 놓는 엔티티가 4096개(탄 것 포함)를 넘으면 블록만 놓고 알린다 | `entities.brush_and_gizmo`, `entities.files_keep_entities`, 수동(4096개) | `ClipboardEngine`, `BrushApplyExecutor`, `ScatterClipboardBrush` |

### 크기 바꾸기 (Scale)

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| CLG-ROT-01 | `/bp clipboard rotate <각도> [x/y/z]`는 지정 축(기본 Y축)으로 클립보드를 돌리며, 90도 단위면 크기·위치와 블록 방향 상태가 정확히 돌아간다 | `clipboard.rotate`, `ClipboardTransformTest` | `ClipboardTransformService`, `ClipboardEngine`, `BasicClipboardActionHandler` |
| CLG-ROT-02 | 90도 단위가 아닌 각도는 객체와 같은 전단 세 번으로 돌린다: 블록 수가 그대로이고 블록 엔티티 내용이 두 번 찍히지 않으며, 45도 미만은 반대로 돌리면 처음과 같다. 제자리 회전과 미리보기도 같은 규칙이다 | `ClipboardFreeRotationTest` | `ShearTurn`, `ClipboardTransform`, `ClipboardTransformService`, `BuilderGhosts` |
| CLG-FLIP-01 | `/bp clipboard flip`은 north/south면 남북, up/down이면 위아래, east/west면 동서로, `me`·생략이면 플레이어 시선 방향으로 뒤집고 블록 방향 상태도 거울상으로 바꾼다 | `ClipboardTransformTest`, `KeywordSetTest` | `ClipboardTransformService`, `ClipboardTransform`, `AxisArgumentType` |
| CLG-SCALE-01 | `/bp clipboard scale <0.25~4>`는 클립보드를 가장 가까운 블록 방식으로 늘리거나 줄이고 계단 방향 같은 상태는 유지한다 | `clipboard.scale_up` | `ClipboardTransformService`, `ClipboardEngine`, `BasicClipboardActionHandler` |

### 클립보드 비우기

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| CLG-INFO-01 | `/bp clipboard info`는 클립보드의 칸 수를 알리고, 비어 있으면 비어 있다고 알린다 | 수동 | `BasicClipboardActionHandler`, `ClipboardEngine` |
| CLG-CLEAR-01 | `/bp clipboard clear`는 현재 클립보드와 붙여넣기 미리보기를 비우고, 클립보드 기록은 그대로 둔다 | 수동 | `BasicClipboardActionHandler`, `ServerClipboardHandler` |

### 히스토리 관리

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| CLG-HIST-01 | 복사와 클립보드 변환은 기록에 한 칸씩 남고, `/bp history undo clipboard`/`redo clipboard`는 이전/다음 칸을 현재 클립보드로 만든다 | `clipboard.history_undo` | `ClipboardHistory`, `BasicClipboardActionHandler`, `ClipboardTransformService`, `UnifiedHistoryHandler` |
| CLG-HIST-02 | 기록은 플레이어마다 최근 10개까지이고, `slot <0~9>`는 오래된 것부터 센 번호의 클립보드를 고른다 | 수동 | `ClipboardHistory`, `BasicClipboardActionHandler` |
| CLG-HIST-03 | 이전 칸으로 돌아간 뒤 새 클립보드가 생기면 그 뒤의 기록은 버려진다 | 수동 | `ClipboardHistory` |

### 클립보드 변형 (Apply)

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| CLG-APPLY-01 | `/bp clipboard apply hollow [두께]`는 클립보드에서 바깥 껍질(두께만큼)만 남기고 안쪽을 비운다 | `clipboard.apply_hollow` | `ClipboardTransformService`, `ClipboardEngine`, `BasicClipboardActionHandler` |
| CLG-APPLY-02 | `/bp clipboard apply center <패턴>`은 클립보드의 가운데 칸(짝수 축은 두 칸, 최대 8칸)만 패턴으로 바꾼다 | `clipboard.apply_center` | `ClipboardTransformService`, `ClipboardEngine`, `BasicClipboardActionHandler` |

### 스케매틱과의 연동

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| CLG-SCHEM-01 | `/bp schematic save <이름>`으로 저장한 클립보드는 클립보드를 비운 뒤에도 `/bp schematic load <이름>`으로 다시 클립보드에 불러올 수 있다 | `schem.cli_roundtrip` | `SchemIOCommandHandler`, `SchemCommands` |

### 주의사항

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| CLG-OWN-01 | 클립보드는 플레이어마다 따로 있고 메모리에만 있어 서버를 재시작하면 사라진다 | 수동 | `ServerClipboardHandler`, `ClipboardHistory` |
| CLG-XFORM-01 | 회전·뒤집기 같은 변환은 지금 클립보드에 이어서 적용되어 누적된다 | `ClipboardTransformTest` | `ClipboardTransformService`, `ClipboardTransform` |

## 브러시 동작 명세

[사용 가이드](../guides/user-guides/BRUSH_GUIDE.md)

### 브러시 사용과 해제

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| BRG-USE-01 | `/bp tool brush …`는 손에 든 아이템에 브러시를 걸고, 그 아이템으로 블록을 우클릭하면 그 자리에 브러시가 적용된다 | `brush.save_load` | `BrushEventHandler`, `BrushCommandExecutor`, `BrushApplyExecutor` |
| BRG-USE-02 | 브러시를 건 아이템으로 허공을 우클릭하면 바라보는 먼 블록에 적용된다 | 수동 | `LongRangeClickHandler`, `ToolTrace`, `BrushApplyExecutor` |
| BRG-USE-03 | 빈손으로 브러시 명령을 쓰면 브러시를 걸지 않고 아이템을 들라고 알린다 | 수동 | `BrushCommandExecutor` |
| BRG-USE-04 | `/bp tool unbind`는 손에 든 아이템의 브러시와 도구를 풀고, 그 아이템은 다시 평소대로 동작한다 | `BrushSystemTest` | `BrushManager`, `BrushLifecycleHandler` |

### 도형·클립보드·높이 조절 브러시

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| BRG-SPH-01 | 구 브러시는 클릭한 블록을 중심으로 반지름 안을 재료로 채우고, `h`를 붙이면 껍질만 놓는다 | `BrushSystemTest` | `SphereBrush`, `BrushCommandExecutor`, `BrushCommands` |
| BRG-CYL-01 | 원기둥 브러시는 반지름과 높이의 원기둥을 놓고, `h`를 붙이면 옆면 껍질만 놓는다 | `BrushSystemTest` | `CylinderBrush`, `BrushCommandExecutor`, `BrushCommands` |
| BRG-CLIP-01 | 클립보드 브러시는 클립보드를 그 가운데가 클릭한 블록에 오도록 붙여 넣는다 | `brush.gravity_clipboard_fall` | `BrushApplyExecutor`, `ClipboardBrush`, `ClipboardPool` |
| BRG-CLIP-02 | 클립보드가 없으면 `/bp tool brush clipboard`는 브러시를 걸지 않고 클립보드가 없다고 알린다 | 수동 | `BrushCommandExecutor` |
| BRG-RAISE-01 | 높이기/낮추기 브러시는 반지름 안 지형 표면을 올리거나 내린다 | `brush.raise` | `core/logic/src/main/java/dev/buildpali/core/logic/brush/RaiseBrush.java`, `ProceduralBrushHandler`, `BrushCommands` |
| BRG-SMOOTH-01 | smooth 브러시와 `edit smooth`는 혼자 솟은 블록과 혼자 빈 칸을 없애고(빈 칸은 둘레 땅의 재료로 채움), 평평한 땅, 높이 차 3 이상인 절벽, 상자의 모서리와 꼭짓점, 고른 구는 바꾸지 않는다 | `SurfaceSmoothingTest` | `SurfaceSmoothing`, `SmoothingField`, `SmoothBrush`, `SmoothSelectionCommand` |
| BRG-SMOOTH-02 | 다듬은 뒤 고체 블록 수는 원래와 2칸 또는 1% 중 큰 쪽 안이고, 같은 곳을 다시 다듬으면 첫 번째에 바뀐 블록의 5% 이하만 바뀌며, 같은 블록이면 결과도 같다 | `SurfaceSmoothingTest` | `SurfaceSmoothing`, `SmoothingField` |
| BRG-SMOOTH-03 | 다듬기는 블록 엔티티를 지우거나 복사하지 않고, 유체와 맞닿은 칸은 건드리지 않으며, 새 칸에 광석을 놓지 않고, 지형은 잔디·흙·돌 층을 깊이대로 다시 놓으며 꽃은 땅과 함께 옮긴다 | `SurfaceSmoothingTest` | `SurfaceSmoothing` |
| BRG-SMOOTH-04 | 범위 안에 땅 밑 빈 공간(돌출부, 아치, 굴)이 있으면 3D로 다듬어 그 공간과 한 칸 두께 벽, 기둥, 두 칸 폭 굴을 남기고, 없으면 기둥 높이로 다듬는다. 브러시는 반지름 바깥 절반에서 세기가 0으로 줄어 반지름 밖은 바꾸지 않는다 | `SurfaceSmoothingTest` | `SurfaceSmoothing`, `SmoothBrush` |

### 효과·편집 브러시

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| BRG-GRAD-01 | 그래디언트 브러시는 가운데에 블록1, 가장자리로 갈수록 블록2를 놓는다 | 수동 | `GradientBrush`, `ProceduralBrushHandler` |
| BRG-SCAT-01 | `scatter`(edit·near·브러시)는 땅 위 빈칸에 밀도(기본 0.3)의 확률로 놓고, `cells=all`이면 모든 칸에 놓는다. `edge=`는 바깥쪽 그 블록 수에서 옅어지고(반지름과 같으면 가운데부터), 밀도 1은 그 안쪽을 빠짐없이 칠한다 | `TerrainOperationsTest`, `OptionsSiblingOrderingTest`, `brush.scatter`, `brush.scatter_every_cell` | `TerrainScatter`, `TerrainArea`, `ScatterBrush`, `NearBrushCommands` |
| BRG-ERO-01 | 침식 브러시(기본 3, 서버 브러시 한도 이내)는 반지름 안 지형을 깎아 낮춘다 | 수동 | `ErosionBrush`, `ProceduralBrushHandler` |
| BRG-GRAV-01 | 중력 브러시는 반지름 안에서 떠 있는 블록을 순서를 지켜 아래 바닥까지 떨어뜨리고, 이미 바닥에 닿은 기둥은 그대로 둔다 | `GravityBrushTest` | `GravityBrush`, `ProceduralBrushHandler`, `BrushApplyExecutor` |
| BRG-BUTCH-01 | 몹 지우기 브러시(`tool brush removemobs`)는 클릭한 곳에서 반지름 안의 적대적 몹만 없애고 블록은 바꾸지 않는다 | 수동 | `BrushApplyExecutor`, `RemoveMobsBrush` |
| BRG-EXT-01 | 소화 브러시는 반지름 안의 불과 영혼 불만 없앤다 | 수동 | `ExtinguishBrush`, `ProceduralBrushHandler` |
| BRG-FILL-01 | 채우기 브러시는 반지름 안 각 열에서 표면 아래로 깊이만큼의 빈 칸을 재료로 채운다 | 수동 | `FillBrush`, `ProceduralBrushHandler` |
| BRG-LINE-01 | 직선 브러시는 첫 클릭에서 아무것도 놓지 않고 시작점을 기억하며, 다음 클릭에서 두 점 사이에 직선을 놓는다 | 수동 | `LineBrush`, `ProceduralBrushHandler` |
| BRG-SNOW-01 | 눈 브러시는 반지름 안 드러난 표면 위에 눈 레이어를 놓는다 | 수동 | `SnowBrush`, `ProceduralBrushHandler` |

### 브러시 재료 변경

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| BRG-HIST-01 | `/bp history undo tool`/`redo tool`은 도구·브러시 설정 변경(브러시·도구 바인딩, 크기·마스크·소스·변환·스크롤, 조준·범위·추적 마스크, 대칭, 시드; 마우스 휠 단계 제외)을 되돌리거나 다시 적용하고, 월드의 블록은 바꾸지 않는다 | `ToolHistoryServiceTest` | `ToolHistoryService`, `ToolHistoryHandler`, `HistoryCommands`, `ToolCommands`, `BrushCommandExecutor`, `BrushLifecycleHandler` |
| BRG-HIST-02 | 도구 설정 기록은 플레이어마다 최근 20개까지 남는다 | `ToolHistoryServiceTest` | `ToolHistoryService` |
| BRG-INFO-01 | `/bp tool info`는 손에 든 아이템의 브러시 종류, 크기, 재료를 알리고, 브러시가 없으면 그렇다고 알린다 | 수동 | `BrushLifecycleHandler` |
| BRG-SIZE-01 | `/bp tool size <반지름>`은 손에 든 브러시의 크기만 바꾸고(서버 브러시 한도 이내), 브러시가 없으면 아무것도 바꾸지 않는다 | 수동 | `BrushLifecycleHandler`, `ToolCommands` |

### 지형 브러시 (Terrain)

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| BRG-TER-02 | raise는 반지름 안 표면 위에 블록을 쌓고, lower는 위에서부터 깎으며, 땅이 없는 열은 건너뛴다 | `TerrainBrushesTest` | `terrain/logic/src/main/java/dev/buildpali/terrain/logic/brush/RaiseBrush.java`, `LowerBrush`, `TerrainCommands` |

### 브러시 바인딩 (아이템별 설정)

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| BRG-BIND-01 | 브러시는 플레이어와 아이템 종류마다 따로 걸리고, 아이템을 바꿔 들면 그 아이템의 브러시가 쓰인다 | `BrushSystemTest` | `BrushManager`, `BrushCommandExecutor` |
| BRG-BIND-02 | 한 플레이어가 브러시를 건 아이템이 10개면 새 아이템에는 걸지 않고 알리지만, 이미 건 아이템의 브러시는 바꿀 수 있다 | `BrushSystemTest` | `BrushManager`, `BrushCommandExecutor` |

### Undo/Redo

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| BRG-UNDO-01 | 브러시 한 번의 적용은 편집 기록 한 칸으로 남아 `/bp history undo`로 되돌리고 `redo`로 다시 적용할 수 있다 | 수동 | `BrushApplyExecutor`, `BrushEventHandler`, `UnifiedHistoryService` |

## 서버 관리 동작 명세

[사용 가이드](../guides/user-guides/SERVER_ADMIN_GUIDE.md)

### 권한

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| ADM-PERM-01 | 권한 모드가 노드에 허용이나 거부를 답하면 OP 레벨과 상관없이 그 답을 따른다(거부한 노드는 OP에게도 거부) | `permissions.mod_answers_decide` | `PermissionService`, `BuildPaliCoreFabricMod`, `PermissionUtil` |
| ADM-PERM-02 | 권한 모드가 없거나 노드에 값이 없으면 그 노드의 기본 OP 레벨 이상인 플레이어만 허용한다 | `permissions.mod_answers_decide` | `PermissionService` |
| ADM-PERM-03 | 위 표의 각 명령 영역은 표의 노드를 표의 기본 OP 레벨로 검사한다 | 수동 | `PermissionService`, `SelCommands`, `EditCommands`, `BrushCommands` |

### 노드 이름 바꾸기 (`config/buildpali/permissions.csv`)

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| ADM-PERM-04 | `permissions.csv`에서 바꾼 노드는 권한 모드에게 새 이름으로 묻고, 그 답이 허용/거부를 정한다 | `permissions.mod_answers_decide` | `PermissionService`, `PermissionMapper` |
| ADM-PERM-05 | `permissions.csv`는 서버 시작 때 읽으며, 주석과 잘못된 줄은 건너뛴다 | `PermissionMapperTest` | `PermissionMapper`, `CoreLifecycleBootstrap` |
| ADM-PERM-06 | 권한 판정은 `bp.perm.cache.ttl_ms`(기본 2000, 최소 100) 동안 캐시되어, 권한 모드에서 바꾼 값이 그 시간 안에 적용된다. 답은 물은 쪽의 OP 레벨마다 따로 두어, 함수나 명령 블록이 플레이어로 실행하며 받은 허용이 그 플레이어에게 남지 않는다. 나간 플레이어의 답은 지운다 | `PermissionServiceTest` | `PermissionService`, `PermissionUtil` |
| ADM-PERM-07 | 클라이언트 에디터는 서버가 보낸 권한 요약에 따라 허용되지 않은 기능을 잠그고, 서버는 접속 중 2초마다 요약을 다시 계산해 바뀌었을 때 보낸다 | `ui.permission_lock_gate` | `PermissionSyncService`, `ClientPermissionStore` |
| ADM-PERM-08 | 싱글플레이 월드 주인은 치트 설정과 상관없이 OP 레벨 4 이하 노드가 모두 허용되고, 권한 모드가 명시적으로 거부한 노드만 막힌다(서바이벌·모험 모드의 도구 노드는 ADM-PERM-09를 따른다) | 수동 | `PermissionService` |
| ADM-PERM-09 | 서바이벌·모험 모드에서는 `buildpali.survival` 권한이 있어야 도구 노드(편집·선택·브러시·에디터 등)가 허용된다. OP 레벨이나 월드 주인 여부로는 열리지 않고, 막힌 명령은 필요한 권한을 알려 준다. 별칭·변수·프리셋 같은 관리 노드와 크리에이티브·관전 모드·콘솔은 제한이 없다 | `permissions.survival_tools`, `PermissionServiceTest` | `PermissionService`, `ModeRefusal`, `ClientPermissionStore` |
| ADM-PERM-10 | 도구가 막힌 게임 모드에서는 선택 완드(나무 도끼)·나침반과 도구나 브러시를 묶은 아이템이 평범한 아이템으로 동작한다(나무 도끼로 블록을 캐고 선택 지점은 바뀌지 않음) | `permissions.survival_tools` | `PermissionService`, `WandEventHandler`, `ToolEventHandler`, `BrushEventHandler`, `BuildPaliCoreFabricModClient` |
| ADM-PERM-11 | 게임 모드가 바뀌면 탭 자동완성, 에디터 잠금, 플레이어 능력(먼 거리 닿기 등)이 바로 따라 바뀐다 | `permissions.survival_tools` | `PermissionSyncService`, `Capabilities` |
| ADM-PERM-12 | 서버 설정 값을 바꾸는 명령, `system reload`, `system report`, AI 설정(`ai configuration`·`reload`)과 MCP 서버 켜기·끄기·기록은 `buildpali.config`(권한 모드가 답하지 않으면 OP 레벨 4)가 있어야 한다. 설정 보기와 자기 편집 설정은 누구나 쓴다 | `permissions.server_settings`, `PermissionServiceTest`, `CommandPermissionTest` | `PermissionService`, `SysConfig`, `SysCommands`, `AiCommands`, `AiMcpHandler` |

### 저장 파일

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| ADM-FILE-01 | 설정·별칭·플래그·변수·프리셋·브러시·선택·스키매틱·오브젝트 파일은 임시 파일에 다 쓴 뒤 바꿔 넣는다. 쓰는 도중 서버가 꺼지거나 디스크가 꽉 차면 전에 저장한 파일이 그대로 남는다 | `SafeFilesTest`, `staticAudit` | `SafeFiles` |
| ADM-FILE-02 | 읽을 수 없는 설정·별칭·플래그·변수·프리셋 상태·선택 파일은 `<이름>.broken`으로 옮겨 두고 기본값이나 빈 목록으로 시작하며, 옮긴 이름을 로그에 남긴다. 다음 저장이 원래 내용을 지우지 않는다 | `BrokenFilesTest`, `SafeFilesTest` | `SafeFiles`, `BuildPaliConfigLoader`, `AliasStorage`, `FlagStorage`, `SelectionStorage` |

### 땅 보호 연동 (`landProtection`)

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| ADM-LAND-01 | `landProtection`은 기본 켜져 있어, 땅 보호 모드가 있으면 설정하지 않아도 남의 땅을 지키고 없으면 아무 일도 하지 않는다. `/bp system configuration landProtection false`로 끈다 | `FabricLandProtectionServiceTest`, `protection.on_by_itself` | `BuildPaliConfig`, `SysConfig`, `FabricLandProtectionService` |
| ADM-LAND-02 | 편집이 플레이어가 수정할 수 없는 블록을 건너뛰고 그 개수를 세며, 건너뛴 블록은 되돌리기 기록에 넣지 않는다 | `LandProtectionGuardTest`, `protection.on_by_itself` | `LandProtectionGuard`, `FabricLandProtectionService`, `FabricWorldAccess` |
| ADM-LAND-03 | `buildpali.bypass.protection`이 있는 플레이어의 편집은 땅 보호로 건너뛰지 않는다 | `protection.on_by_itself` | `FabricLandProtectionService`, `PermissionService` |
| ADM-LAND-04 | 땅 보호 모드가 있는데 남의 땅이 지켜지지 않으면(보호를 껐거나 Open Parties and Claims가 연결되지 않음) 서버 시작 로그와, 서버를 관리하는 플레이어가 들어올 때의 채팅으로 알린다 | `FabricLandProtectionServiceTest` | `FabricLandProtectionService`, `CoreLifecycleBootstrap` |
| ADM-LAND-05 | `navigate up`·`ceil`은 발밑 유리를 남의 땅에 놓지 않고, 놓을 수 없으면 옮기지 않고 이유를 알린다 | `protection.on_by_itself` | `FabricLandProtectionService`, `NavVerticalHandler` |
| ADM-LAND-06 | 엔티티는 서 있는 칸으로 판단해, 남의 땅에 있는 엔티티는 옮기거나 고치거나 지우지 않고 남의 땅으로 옮기거나 복사하거나 붙여 넣지도 않으며, 건너뛴 개수를 알린다 | `protection.on_by_itself` | `FabricLandProtectionService`, `DisplayEdits`, `EntityHistory`, `EntityCopies` |
| ADM-LAND-07 | Open Parties and Claims가 지키는 땅은 그 모드의 공개 API에 물어, 다른 땅 보호 모드와 똑같이 편집·붙여넣기·되돌리기·엔티티 편집이 건너뛴다. 그 API의 메서드가 없으면 경고 한 번과 함께 연결하지 않는다 | `수동` | `OpacClaims`, `FabricLandProtectionService` |
| ADM-LAND-08 | 바이옴은 4×4×4 칸이 통째로 바뀌므로, 플레이어가 수정할 수 없는 블록이 한 칸이라도 든 바이옴 칸은 그대로 두고 그 개수를 알린다(`edit biome set`, `near biome`, 편집기의 바이옴 칠하기, `biome()` 패턴). 되돌리기와 다시 하기도 블록과 같이 지금 남의 땅인 칸은 건너뛰고, 관리자의 롤백은 땅 보호를 보지 않는다 | `protection.biomes` | `BiomeEdits`, `FabricLandProtectionService`, `FabricWorldAccess` |
| ADM-LAND-09 | 대기 중인 편집은 명령을 낸 플레이어의 것으로 남는다. 플레이어가 나가거나 나갔다 들어온 뒤에 시작돼도 그 플레이어의 땅 보호, 우회 권한, 그룹 제한을 지키고, 나간 플레이어의 권한은 나갈 때의 답을 쓴다. 답을 알 수 없으면 막는다 | `수동` | `FabricWorldAccess`, `PermissionService`, `PermissionSyncService`, `EditLimits` |

### 함께 쓰는 모드

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| ADM-MOD-01 | WorldEdit과 함께 설치하면 WorldEdit이 이미 가진 명령 이름의 BuildPali 별칭은 루트 명령으로 등록하지 않고 `/bp <이름>`으로만 실행된다 | 수동 | `DynamicRootCommandManager` |
| ADM-MOD-02 | Litematica가 저장한 `.litematic`을 3D I/O 모듈이 블록 상태와 상자 내용까지 읽는다 | `schem.reads_real_litematic` | `LitematicIO` |
| ADM-MOD-03 | BuildPali가 저장한 `.nbt`는 게임의 구조물 코드가 블록 방향과 상자 내용을 유지해 놓는다 | `schem.vanilla_places_our_nbt` | `SchematicManagerState` |
| ADM-MOD-04 | 모드가 없는 클라이언트에는 BuildPali 메시지를 보내지 않는다. 모드가 있는지는 그 클라이언트가 받을 수 있다고 알린 것으로만 판단한다 | `staticAudit`, 수동 | `ModClients` |
| ADM-MOD-05 | 서버가 보내는 글은 모드가 없는 클라이언트에서 번역 키가 아니라 서버의 말로 보인다. AI 접속 안내는 `buildpali.ai` 권한이 있는 플레이어에게만 나온다 | `staticAudit`, 수동 | `LocalizationService`, `BuildPaliAiFabricMod` |
| ADM-MOD-06 | 결과를 에디터로만 볼 수 있는 명령(`/bp system gui`, `/bp schematic verify`)은 모드가 없는 플레이어에게 모드가 필요하다고 답하고 아무것도 하지 않는다 | 수동 | `ModClients`, `SysCommands`, `SchematicCommands` |

### 로그

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| ADM-LOG-01 | `-Dbuildpali.log=<영역>:<수준>,…`은 그 영역의 `buildpali-<영역>` 로거를 그 수준으로 올려 게임 로그와 콘솔에 남기고, `*`는 BuildPali 로거 전체에 적용된다 | 수동 | `LogLevels` |

### 저장 파일 (`config/`)

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| ADM-CFG-01 | `selections.json`은 최근 30일 안에 저장된 플레이어 선택만, 최신 1000명분까지 남기고 나머지는 버린다 | `SelectionPersistenceKeepTest` | `SelectionPersistenceService` |
| ADM-CFG-02 | 반경 한도는 `maxBrushRadius` 1~128(기본 64), `maxShapeRadius` 1~64(기본 64), `maxBiomeRadius` 1~256(기본 64)로 잘리고, 에디터가 보내는 편집은 이 한도에 맞춰진다 | 수동 | `BuildPaliConfig`, `EditLimits`, `EditorBrushActionDispatcher` |
| ADM-CFG-03 | `config/worldedit/schematics`의 설계도도 BuildPali 설계도 목록에 나오고 불러올 수 있으며, BuildPali에서 그 폴더의 파일을 지우지는 않는다 | `schem.worldedit_interop` | `SchematicManagerState` |
| ADM-CFG-04 | 편집 틱 예산은 `50ms` 틱 주기에서 이번 틱에 이미 쓴 시간, 안전 여유(전용 4ms·통합 6ms), 최근 부작용 평균(상한 15ms)을 뺀 남은 시간을 `tickTimeBudgetMs`(기본 40ms, 5~45ms로 잘림) 상한과 최소 2ms 보장 사이에서 쓰며, 바닐라 서버 작업 큐가 밀리면 자동으로 양보하고 비-벌크 칸 반복도 마감 시간에 맞춰 틱을 나눈다. 설정을 읽기 전 편집과 에디터 설정의 기본값·슬라이더 범위도 같은 상한 값을 쓴다 | `EditTickBudgetConsumersTest`, `EditorSettingsTickBudgetTest`, `TickBudgetTrackerTest`, `BoxFillFastPathTest`, `edit.busy_tick_budget` | `EditTickBudget`, `TickBudgetTracker`, `FabricScheduler`, `BatchQueuePumpController`, `BatchBlockWriter`, `BatchQueueImpl`, `FabricWorldAccess`, `BuildPaliConfig`, `ShapeCommandExecutor`, `EditorSettingsState`, `ImGuiOverlayPanels` |
| ADM-CFG-05 | 클라이언트 블록·섹션 갱신 패킷 전송은 틱마다 월드의 플레이어 중 가장 느린 클라이언트가 바닐라 청크 묶음 응답으로 알린 속도(올림)만큼 청크를 보내되, 16청크 아래로는 내리지 않고 `maxClientChunksPerTick`(기본 64, 1~256) 위로는 올리지 않는다. 청크 묶음 응답을 한 번도 보내지 않은 플레이어(바닐라 청크 묶음을 쓰지 않는 청크 로더)는 속도 계산에서 빼고, 응답한 플레이어가 없으면 `maxClientChunksPerTick`을 그대로 쓴다. 바이트 상한 `maxClientBytesPerTick`(기본 1,048,576, 16,384~16,777,216)은 같은 비율로 줄인다. 그 안에서 청크마다 자기 조명 계산이 끝나는 대로(최대 6틱 대기, 다른 청크의 조명은 기다리지 않는다) 감시 중인 플레이어와 가장 가까운 청크부터 틱마다 나눠 보낸다. 감시자가 없는 청크는 대기열에서 버리고, 상한보다 큰 단일 청크는 최소 1청크씩 진행한다 | `ClientUpdateBudgetTest`, `ChunkUpdatePacerTest`, `edit.client_update_pacing` | `ClientUpdateBudget`, `ChunkUpdatePacer`, `FabricChunkUpdatePacer`, `StarlightChunkRelighter`, `ChunkDataSenderAccessor`, `FabricBulkPlacementHelper`, `BuildPaliConfig`, `SysConfig` |
| ADM-CFG-06 | 편집 되돌리기 기록은 `historyPersistenceMode`(`MEMORY`·`HYBRID`·`DISK`, 기본 `HYBRID`)에 따라 `MEMORY`는 메모리에만 두고, 나머지는 만들자마자 백그라운드에서 단계마다 파일 하나(`.bph`, 섹션 압축 이진)로 쓴다(편집은 쓰기를 기다리지 않는다). `HYBRID`는 `historyMaxInMemory`(기본 4, 1~1000)개와 `historyMaxMemoryMb`(기본 32, 4~2048 MiB)까지 메모리에도 두고, `DISK`는 쓰기가 끝나면 메모리에서 내린다. 기록 지우기와 가지 정리는 파일도 지운다 | `BinaryChangeSetCodecTest`, `HistoryStorageModeTest`, `SectionHistoryTest` | `HistoryServiceImpl`, `BinaryChangeSetCodec`, `DiskBackedChangeSet`, `HistoryStorageMode`, `BuildPaliConfig`, `BuildPaliCoreFabricMod`, `SysConfig`, `HistoryRollback`, `HistoryBrowse` |
| ADM-CFG-07 | 되돌리기 기록은 월드 폴더의 `historyDiskPath`(기본 `buildpali/history`, 절대 경로면 그 아래 월드 이름 폴더) 안 `steps`에 남고, 서버가 시작할 때 플레이어마다 되돌릴 단계와 다시 할 단계를 불러온다. 파일이 없거나 잘린 단계는 그 단계만 빠지고 앞뒤가 이어지며, 크기는 맞지만 내용이 깨진 단계는 되돌릴 차례에 건너뛴다(CMD-HISTORY-18). 목록을 읽을 수 없으면 그 플레이어의 기록만 잊는다 | `KeptHistoryTest`, `수동` | `HistoryStore`, `HistoryServiceImpl`, `BuildPaliCoreFabricMod` |
| ADM-CFG-08 | 디스크의 되돌리기 기록은 `historyKeepDays`(기본 30, 1~3650)일이 지나거나 모두 합쳐 `historyMaxDiskMb`(기본 1024, 16~1048576 MiB)를 넘으면 가장 오래된 단계부터 잊는다. 편집할 때마다, 그리고 월드를 열 때 적용한다. 가장 새 단계 하나는 크기와 상관없이 남는다 | `KeptHistoryTest` | `HistoryServiceImpl`, `BuildPaliConfig`, `SysConfig` |
| ADM-CFG-09 | 이름 붙인 스냅샷은 기록 폴더의 `snapshots`에 남아 서버를 다시 켜도 쓸 수 있고, 저절로 지워지지 않는다. 모두 합쳐 `historyMaxDiskMb`에 닿으면 새 스냅샷을 이유와 함께 거절한다 | `KeptHistoryTest` | `SnapshotManager`, `SnapshotFiles`, `HistorySnapshotHandler` |
| ADM-CFG-10 | `buildpali.limits.<그룹>`이 있는 플레이어는 설정 `groupLimits`의 그 그룹 한도(편집 한 번의 블록 수, 반경 다섯 가지, 되돌리기 단계 수, 실행·대기 편집 수)를 따르고, 그룹이 여럿이면 한도마다 가장 큰 값을 쓴다. 한도를 넘는 편집은 실행하지 않고 어느 한도인지 알리며, `/bp system job confirm`으로도 넘지 못한다. 크기를 미리 알 수 없는 편집(숲, 마스크 쓰는 브러시)은 쓰다가 한도를 넘으면 통째로 그만두어 아무것도 바뀌지 않는다. 외부 AI는 주인의 한도를 따른다. 걸리지 않는 것: 실행 취소·다시 실행·자기 편집 되돌리기(rollback)는 언제나 되고, 도구와 브러시의 한 번 누르기는 편집 수에 세지 않는다(블록 수는 지킨다). `/bp run`이 실행한 명령, 조각 브러시의 획, 빛 값·바이옴·엔티티 편집은 블록 수를 세지 않는다 | `BlockLimitTest`, `GroupLimitsTest`, `tools.last_edit_one_at_a_time`, 수동 | `EditLimits`, `SessionEditRunner`, `AsyncEditSession`, `GroupLimits`, `ServerPreflightManager`, `NumberArguments` |
| ADM-CFG-11 | 서버에만 모드가 있어도 모드 없는 클라이언트가 접속해 있고, 권한을 받은 뒤 `/bp` 명령으로 편집하고 되돌린다. 그 클라이언트에는 명령 인자를 게임의 형식으로 보내고 자동 완성은 서버가 답한다 | `commands.client_with_the_mod_keeps_its_types`, 수동 | `ArgumentTypeRegistration`, `tools/checks/released_jar.py` |
