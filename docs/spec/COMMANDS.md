# 명령 참조

<!-- ./gradlew commandRef가 docs/spec/command-tree.txt와 게임 안 도움말(help.cmd.*)로 만든 파일입니다. 손으로 고치지 마세요. -->

모든 `/bp` 명령과 인자, 게임 안 도움말의 설명입니다. 사용법과 예시는 [명령 안내](../guides/user-guides/COMMAND_GUIDE.md)에 있습니다. 선택 모듈인 `ai`와 `terrain`의 명령은 [AI 가이드](../guides/ai/AI_AGENT_GUIDE.md)와 [생성 가이드](../guides/user-guides/GENERATE_GUIDE.md)에 있습니다.

## clipboard

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp clipboard apply center` | `<pattern>` | 클립보드 가운데를 패턴으로 채우기 |
| `/bp clipboard apply hollow` | `<thickness>` | 클립보드 속 비우기 (껍데기만 남김) |
| `/bp clipboard clear` |  | 클립보드 비우기 |
| `/bp clipboard copy` | `<opts>` | 선택 영역 복사 (mask=: 이 블록만, entities=decor\|all: 엔티티도, biomes=true: 바이옴도, lazy=true면 붙여넣을 때 기준으로 복사) |
| `/bp clipboard cut` | `<opts>` | 선택 영역 잘라내기 (mask=: 이 블록만, fill=: 그 자리에 남길 블록, entities=decor\|all: 엔티티도, biomes=true: 바이옴도 복사하고 원래 자리에는 그대로 둠) |
| `/bp clipboard flip` | `<axis>` | 클립보드 뒤집기 |
| `/bp clipboard info` |  | 클립보드 정보 |
| `/bp clipboard paste` | `<opts>` | 복사할 때 서 있던 자리를 기준으로 붙여넣기 (corner=true: 가장 작은 모서리를 내 블록에, origin=true: 복사한 원래 자리에, mask=: 이 블록만, biomes=true: 바이옴도(mask=와 상관없이 복사한 상자 전체), selectonly=true: 놓지 않고 자리만 선택, held=true로 현재 클립보드만 사용, ground=true로 지면에 맞추기, fillgap=true로 아래 틈 채우기, randomrotate=true로 무작위 회전, randomflip=true로 무작위 반전, seed=로 재현) |
| `/bp clipboard received` | `<index>` | 다른 플레이어가 보낸 클립보드 목록 보기 또는 불러오기 |
| `/bp clipboard rotate` | `<angle> <axis>` | 클립보드 회전 |
| `/bp clipboard scale` | `<factor>` | 클립보드 크기 바꾸기 (0.25~4배) |
| `/bp clipboard share` | `<target>` | 클립보드를 다른 플레이어에게 보내기 |

## custom

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp custom alias add` | `<name> <command>` | 별칭 생성 |
| `/bp custom alias clear confirm` |  | 내 별칭 모두 지우기 (확정) |
| `/bp custom alias delete` | `<name>` | 별칭 삭제 |
| `/bp custom alias explain` | `<name> <args>` | 별칭이 인자를 어떻게 채우는지 실행하지 않고 보기 |
| `/bp custom alias export` | `<names>` | 별칭을 복사하거나 파일로 내보내기 |
| `/bp custom alias global add` | `<name>` | 별칭을 전역으로 지정 |
| `/bp custom alias global delete` | `<name>` | 전역 별칭 해제 |
| `/bp custom alias global list` |  | 전역 별칭 목록 |
| `/bp custom alias import` | `<data>` | 내보낸 한 줄이나 파일에서 별칭 가져오기 |
| `/bp custom alias info` | `<name>` | 별칭 정보 보기 |
| `/bp custom alias list all` |  | 내 별칭과 전역 별칭 모두 보기 |
| `/bp custom alias rename` | `<from> <to>` | 별칭 이름 바꾸기 |
| `/bp custom alias root add` | `<name>` | 별칭을 /이름·//이름 명령어로 등록 |
| `/bp custom alias root delete` | `<name>` | 별칭의 /이름 명령어 등록 해제 |
| `/bp custom alias root list` |  | 루트(/이름)에 등록한 명령어 목록 |
| `/bp custom alias share` | `<name> <player>` | 다른 플레이어에게 별칭 공유 |
| `/bp custom alias unshare` | `<name> <player>` | 별칭 공유 해제 |
| `/bp custom arguments add` | `<name> <value>` | 단축어 추가 |
| `/bp custom arguments clear` |  | 개인 단축어 모두 삭제 |
| `/bp custom arguments delete` | `<name>` | 단축어 삭제 |
| `/bp custom arguments global add` | `<name> <value>` | 전역 단축어 추가 |
| `/bp custom arguments global delete` | `<name>` | 전역 단축어 삭제 |
| `/bp custom arguments global list` |  | 전역 단축어 목록 |
| `/bp custom arguments info` | `<name>` | 단축어 정보 |
| `/bp custom arguments list` |  | 단축어 목록 |
| `/bp custom brush list` |  | 저장된 브러시 목록 (클릭하면 불러오기) |
| `/bp custom brush load` | `<name>` | 저장한 브러시를 손에 든 아이템에 지정 |
| `/bp custom brush save` | `<name>` | 든 브러시 저장 (명령, 크기, 마스크, 변형, 휠 설정) |
| `/bp custom flag delete` | `<letter>` | 내 플래그 하나 지우기 |
| `/bp custom flag list` |  | 기본 플래그와 내 플래그 |
| `/bp custom flag set` | `<letter> <expansion>` | 빈 글자에 내 뜻을 정함(이름=값 낱말) |
| `/bp custom macro cancel` |  | 녹화 취소 |
| `/bp custom macro delete` | `<name>` | 매크로 삭제 |
| `/bp custom macro info` | `<name>` | 매크로 정보 |
| `/bp custom macro list` |  | 매크로 목록 |
| `/bp custom macro play` | `<name> <number>` | 매크로 재생 |
| `/bp custom macro record` | `<name>` | 녹화 시작 |
| `/bp custom macro rename` | `<name> <to>` | 매크로 이름 바꾸기 |
| `/bp custom macro root add` | `<name>` | 매크로를 /이름·//이름 명령어로 등록 |
| `/bp custom macro root delete` | `<name>` | 매크로의 /이름 명령어 등록 해제 |
| `/bp custom macro step add` | `<name> <command>` | 맨 뒤에 단계 추가(없는 매크로면 새로 만듦) |
| `/bp custom macro step delete` | `<name> <number>` | 단계 삭제 |
| `/bp custom macro step insert` | `<name> <number> <command>` | 그 번호 앞에 단계 넣기 |
| `/bp custom macro step move` | `<name> <from> <to>` | 단계를 다른 자리로 옮기기 |
| `/bp custom macro step off` | `<name> <number>` | 재생할 때 이 단계 건너뛰기 |
| `/bp custom macro step on` | `<name> <number>` | 단계 켜기 |
| `/bp custom macro step set` | `<name> <number> <command>` | 단계의 명령 바꾸기 |
| `/bp custom macro stop` |  | 녹화 중지 |
| `/bp custom preset delete` | `<pack>` | 설치된 프리셋 팩을 삭제합니다 |
| `/bp custom preset export` | `<name> <types>` | 프리셋 팩을 파일로 내보냅니다 |
| `/bp custom preset import` | `<data>` | 파일에서 프리셋 팩을 가져옵니다 |
| `/bp custom preset import overwrite` | `<data>` | 같은 ID의 기존 프리셋 팩을 덮어쓰며 가져옵니다 |
| `/bp custom preset info` | `<pack>` | 프리셋 팩의 상세 정보와 구성을 봅니다 |
| `/bp custom preset list` |  | 설치된 프리셋 팩과 활성화 상태를 목록으로 봅니다 |
| `/bp custom preset off` | `<pack>` | 설치된 프리셋 팩을 비활성화합니다 |
| `/bp custom preset on` | `<pack>` | 설치된 프리셋 팩을 활성화합니다 |

## edit

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp edit autoshade` | `<palette> <light>` | 빛에 따라 블록에 음영 주기 (팔레트는 어두운 것부터) |
| `/bp edit biome set` | `<biome>` | 선택 영역의 바이옴 설정 |
| `/bp edit caves` | `<density> <opts>`<br>`<opts>` | 선택 영역에 노이즈 동굴 파기. 밀도가 높을수록 많이 파고, seed=로 같은 동굴을 다시 만듦 |
| `/bp edit center` | `<pattern> <opts>` | 중앙에 블록 놓기 |
| `/bp edit clone` | `<amount> <dir> <opts>`<br>`<amount> <opts>` | 블록 복제 (원본 유지) |
| `/bp edit deform` | `<expression> <opts>` | 선택 영역 변형 (수식, raw=true, origin=true, mask=, box=) |
| `/bp edit distort` | `<size> <amount>` | 선택 영역을 부드러운 노이즈로 일그러뜨리기 |
| `/bp edit erode` | `<iterations> <opts>`<br>`<opts>` | 선택 영역에서 드러난 땅을 깎기(1~5회). edge=로 경계를 부드럽게 |
| `/bp edit extrude` | `<amount> <dir> <opts>`<br>`<amount> <opts>` | 선택 영역 면 밀어내기 (음수면 안쪽으로 깎기) |
| `/bp edit faces` | `<pattern> <opts>` | 면 생성 |
| `/bp edit fall` | `<opts>` | 선택 영역의 떠 있는 블록 떨어뜨리기 |
| `/bp edit fillgaps` | `<opts>` | 선택 영역의 패인 곳과 빈 곳을 이웃 블록으로 채우기 |
| `/bp edit flatten` | `<y> <opts>` | 선택 영역 모든 기둥의 땅을 높이 y에 맞추기. edge=로 경계를 부드럽게 |
| `/bp edit flip` | `<axis> <opts>`<br>`<opts>` | 선택 영역 제자리 뒤집기 |
| `/bp edit flora` | `<density> <opts>`<br>`<opts>` | 식물 생성 |
| `/bp edit forest` | `<opts>`<br>`<type> <density> <opts>`<br>`<type> <opts>` | 땅 위에 나무 심기 |
| `/bp edit generate` | `<pattern> <expression> <opts>` | 선택 영역에서 식이 참인 칸을 채움 |
| `/bp edit green` | `<opts>` | 잔디로 바꾸기 |
| `/bp edit hollow` | `<opts>`<br>`<thickness> <opts>` | 속 비우기 |
| `/bp edit light block` | `<level> <opts>` | 선택 영역이나 상자의 블록 빛 설정 (실행 취소 가능) |
| `/bp edit light clear` | `<opts>` | 선택 영역이나 상자의 빛을 0으로 (한 번에 실행 취소) |
| `/bp edit light dark` | `<opts>` | 목표 블록 빛보다 어두운 칸 세고 표시하기 |
| `/bp edit light place` | `<pattern> <opts>` | 선택 영역을 목표 블록 빛까지 밝히는 가장 적은 광원 놓기 (되돌리기 가능) |
| `/bp edit light relight` | `<opts>` | 선택 영역 조명 다시 계산 |
| `/bp edit light sky` | `<level> <opts>` | 선택 영역이나 상자의 하늘 빛 설정 (실행 취소 가능) |
| `/bp edit line` | `<pattern> <opts>` | 선 그리기 |
| `/bp edit lower` | `<amount> <opts>` | 선택 영역의 모든 기둥에서 땅을 내리기. edge=로 경계를 부드럽게 |
| `/bp edit maze` | `<pattern> <room> <thickness> <opts>` | 선택 영역에 미로 생성: 상자 모양(원기둥·타원체·다각형 선택이면 그 모양), 또는 원형·반원·사분원(shape=. 반원과 사분원은 조준한 지점 쪽을 향함). levels=로 층을 쌓음(층마다 높이 3, 비계로 연결), up=로 위층으로 가는 방 비율(0.1). width=로 문 너비(2), seed=로 같은 미로를 다시 만드는 시드. loops=로 막다른 곳을 뚫어 순환 길, goal=로 입구에서 가장 먼 방에 블록, climb= ladder로 사다리, difficulty= easy\|normal\|hard로 나머지 기본값, path=로 그 방에서 가장 가까운 출구까지 정답 길에 블록(카펫 등, path= 블록,first면 첫 입구까지). materials= a/b/c로 층마다 벽 재질. 원형 미로는 선택 모양이나 마스크가 자른 방을 빼고 만듦. entrances=로 입구 지정: 개수(3, 0은 닫힘) 또는 위치 n, ne, ..., 45d, 블록 X/Z, in(반원·사분원의 평평한 변이나 모서리) |
| `/bp edit morph` | `<erode_faces> <erode_iterations> <grow_faces> <grow_iterations> <opts>` | 열린 면과 막힌 면 수로 선택 영역의 블록을 깎은 뒤 채우기 |
| `/bp edit move` | `<amount> <dir> <opts>`<br>`<amount> <opts>` | 블록 이동 |
| `/bp edit naturalize` | `<opts>` | 지형 자연화 |
| `/bp edit noise` | `<type> <opts>`<br>`<type> <scale> <opts>` | 노이즈로 선택 영역의 지표 높이 변경 |
| `/bp edit ore` | `<pattern> <size> <count> <opts>`<br>`<pattern> <size> <opts>` | 고체 블록 속에 패턴으로 광맥 흩기 (패턴·크기·개수) |
| `/bp edit ores` | `<opts>` | 선택 영역에 오버월드 광석을 자연 분포대로 배치 (ground=, 기본 돌 종류) |
| `/bp edit overlay` | `<pattern> <opts>` | 표면 덮기 |
| `/bp edit raise` | `<amount> <opts>` | 선택 영역의 모든 기둥에서 땅을 올리기. edge=로 경계를 부드럽게 |
| `/bp edit regenerate` | `<opts>` | 지형 재생성 |
| `/bp edit remap` | `<from> <opts>`<br>`<from> <to> <opts>` | 원래 블록에 대응하는 재질이나 형태로 변환 |
| `/bp edit remap form` | `<from> <to> <opts>` | 한 블록 형태를 다른 형태로 바꾸고(반 블록을 계단으로) 재질은 유지 |
| `/bp edit remap material` | `<from> <opts>`<br>`<from> <to> <opts>` | 한 재질 계열을 다른 재질로 바꾸고 각 블록의 형태는 유지 |
| `/bp edit replace` | `<from> <to> <opts>` | 블록 교체 |
| `/bp edit replace pairs` | `<pairs>` | 여러 바꾸기를 한 번에: 원래 바꿀것 원래 바꿀것 ... |
| `/bp edit revolve` | `<count>` | 선택 영역을 Y축 둘레로 균등 간격 회전 복제 |
| `/bp edit rotate` | `<angle> <axis> <opts>`<br>`<angle> <opts>` | 선택 영역 제자리 회전 (displays: 아무 각도로, 표시 엔티티로) |
| `/bp edit scatter` | `<pattern> <density> <opts>`<br>`<pattern> <opts>` | 선택 영역의 땅 위에 패턴을 흩뿌리기. cells=all이면 모든 칸에, edge=로 경계를 옅게 |
| `/bp edit set` | `<pattern> <opts>` | 블록 채우기 |
| `/bp edit shatter` | `<pieces> <crack>` | 선택 영역을 금이 간 조각으로 깨뜨리기 |
| `/bp edit smooth` | `<iterations> <opts>`<br>`<opts>` | 지형 다듬기 |
| `/bp edit snow` | `<opts>` | 눈 덮기 |
| `/bp edit snowsmooth` | `<iterations> <opts>`<br>`<iterations> <stack> <opts>`<br>`<opts>` | 쌓인 눈 층 고르게 다듬기 |
| `/bp edit stack` | `<count> <dir> <opts>`<br>`<count> <opts>` | 반복해서 쌓기 |
| `/bp edit surface` | `<pattern> <opts>` | 기둥마다 땅의 맨 위부터 depth칸(기본 1)을 패턴으로 다시 칠하기 |
| `/bp edit swap` | `<first> <second> <opts>` | 두 블록 종류 교환 |
| `/bp edit thaw` | `<opts>` | 눈/얼음 제거 |
| `/bp edit update` | `<opts>` | 선택 영역 블록 갱신 (모양 또는 물리) |
| `/bp edit update physics` | `<opts>` | 물리 갱신: 모래 낙하·물 흐름 등 |
| `/bp edit update shapes` | `<opts>` | 모양 갱신: 연결되는 블록 다시 맞추기 |
| `/bp edit walls` | `<pattern> <opts>` | 벽 생성 |

## entity

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp entity clone` | `<targets> <dx> <dy> <dz>` | 엔티티 복제 (거리를 생략하면 x로 반 칸) |
| `/bp entity delete` | `<targets>` | 엔티티 지우기 |
| `/bp entity edit` | `<targets> <opts>` | 디스플레이와 갑옷 거치대의 옵션 바꾸기 |
| `/bp entity list` | `<opts>`<br>`<radius> <opts>` | 가까운 디스플레이·갑옷 거치대·마커 목록 |
| `/bp entity move` | `<targets> <dx> <dy> <dz>` | 엔티티 옮기기 (소수 칸 가능) |
| `/bp entity place armorstand` | `<opts>` | 갑옷 거치대 놓기 (arms=true, head=x,y,z ...) |
| `/bp entity place block` | `<block> <opts>` | 블록 디스플레이 놓기 (scale=, yaw=, billboard=, brightness=) |
| `/bp entity place item` | `<item> <opts>` | 아이템 디스플레이 놓기 |
| `/bp entity place text` | `<line1> <line2> <line3> <line4> <opts>`<br>`<line1> <line2> <line3> <opts>`<br>`<line1> <line2> <opts>`<br>`<line1> <opts>` | 글자 디스플레이 놓기 (따옴표로 묶은 줄 최대 넷) |
| `/bp entity reset` | `<targets>` | 디스플레이를 원래 크기와 방향으로 |
| `/bp entity rotate` | `<targets> <angle> <axis>` | 엔티티 돌리기 (여럿이면 가운데를 중심으로) |
| `/bp entity scale` | `<targets> <x> <y> <z>` | 디스플레이 크기를 배로 바꾸기 (축별 y z 생략 가능) |
| `/bp entity set block` | `<targets> <block>` | 블록 디스플레이의 블록 바꾸기 |
| `/bp entity set item` | `<targets> <item>` | 아이템 디스플레이의 아이템 바꾸기 |
| `/bp entity set text` | `<targets> <line1> <line2> <line3> <line4>` | 글자 디스플레이의 글 바꾸기 (따옴표로 묶은 줄 최대 넷) |

## generate

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp generate blob` | `<pattern> <radius> <frequency> <amplitude> <opts>`<br>`<pattern> <radius> <opts>` | 울퉁불퉁한 덩어리 |
| `/bp generate circle` | `<pattern> <radius> <axis> <opts>`<br>`<pattern> <radius> <opts>` | 원 (축 선택 가능, 속 빈 원도) |
| `/bp generate cone` | `<pattern> <radius> <height> <opts>` | 원뿔 만들기 |
| `/bp generate cuboid` | `<pattern> <width> <height> <depth> <opts>` | 직육면체 (속 빈 것도 가능) |
| `/bp generate cylinder` | `<pattern> <radius> <height> <opts>` | 원기둥 (속 빈 것도 가능) |
| `/bp generate dome` | `<pattern> <radius> <opts>` | 돔 만들기 |
| `/bp generate ellipsoid` | `<pattern> <rx> <ry> <rz> <opts>` | 타원체 만들기 |
| `/bp generate feature` | `<id> <opts>` | 바닐라 지형지물(나무·바위 등) 놓기 |
| `/bp generate heightmap` | `<file> <pattern> <height> <opts>`<br>`<file> <pattern> <opts>` | 높이맵에서 생성 |
| `/bp generate image` | `<file> <opts>`<br>`<file> <width> <opts>` | 블록으로 그린 그림 |
| `/bp generate maze` | `<pattern> <width> <depth> <opts>`<br>`<pattern> <width> <depth> <room> <opts>`<br>`<pattern> <width> <depth> <room> <thickness> <opts>` | 선택 영역 없이 기준점에 사각형·원형·반원·사분원 미로 생성 (at=, dir=, mask=, height=) |
| `/bp generate path clear` |  | 점 지우기 |
| `/bp generate path line` | `<pattern> <opts>`<br>`<pattern> <tension> <opts>`<br>`<pattern> <tension> <thickness> <opts>` | 점들을 잇는 길 (또는 points=x,y,z;...): width=5나 7..3은 납작하게, ground=true는 땅을 따라, smooth=true는 반 블록·계단으로 |
| `/bp generate path list` |  | 점 목록 |
| `/bp generate path point` | `<point>` | 점 추가 (서 있는 곳 또는 준 점) |
| `/bp generate path surface` | `<type> <pattern> <opts>`<br>`<type> <pattern> <thickness> <opts>` | 점들을 지나는 곡면 (또는 points=x,y,z;...) |
| `/bp generate pyramid` | `<pattern> <size> <opts>` | 피라미드 만들기 |
| `/bp generate slope` | `<width> <opts>`<br>`<width> <pattern> <opts>` | 선택의 두 점(또는 points=x,y,z;x,y,z)을 잇는 비탈: 아래는 메우고 위는 깎습니다 |
| `/bp generate sphere` | `<pattern> <radius> <opts>` | 구 만들기 |
| `/bp generate structure` | `<id> <opts>` | 바닐라 구조물 놓기 |
| `/bp generate text` | `<pattern> <text> <opts>` | 블록 글자 |
| `/bp generate torus` | `<pattern> <major_radius> <minor_radius> <opts>` | 토러스 만들기 |
| `/bp generate tree` | `<type> <opts>` | 나무 한 그루 |

## help

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp help` | `<path>` | 도움말: 분류와 명령, 쓰는 법 보기 |

## history

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp history branch list` |  | 실행 취소 분기 목록 |
| `/bp history branch use` | `<index>` | 다른 실행 취소 분기로 옮기기 |
| `/bp history clear all` |  | 모든 기록 비우기 |
| `/bp history clear block` |  | 블록 편집 기록 비우기 |
| `/bp history clear clipboard` |  | 클립보드 기록 비우기 |
| `/bp history clear selection` |  | 선택 기록 비우기 |
| `/bp history clear tool` |  | 도구·브러시 기록 비우기 |
| `/bp history clipboard list` |  | 클립보드 기록 목록 |
| `/bp history clipboard use` | `<index>` | 클립보드 슬롯 선택 |
| `/bp history compound end` |  | 진행 중인 묶음 편집을 종료하고 하나의 되돌리기 단위로 확정 |
| `/bp history compound start` | `<name>` | 이후 편집을 하나의 되돌리기 단위로 묶기 시작 |
| `/bp history distribution` |  | 마지막 편집이 놓고 치운 블록 분포 |
| `/bp history find` | `<minutes> <opts>`<br>`<minutes> <radius> <opts>`<br>`<opts>` | 최근 몇 분 동안 내 주변(또는 at=x,y,z) 블록을 바꾼 편집과 각각의 롤백 |
| `/bp history info` |  | 기록 정보 |
| `/bp history list` | `<page>`<br>`<player> <page>` | 내 기록 목록, 최신순 (다른 플레이어 것은 권한 레벨 3 필요) |
| `/bp history redo` | `<count>` | 다시 실행 |
| `/bp history redo all` | `<count>` | 종류와 무관하게 다시 실행 |
| `/bp history redo auto` | `<count>` | 가장 최근 작업 다시 실행 |
| `/bp history redo block` | `<count>` | 블록 편집 다시 실행 |
| `/bp history redo clipboard` | `<count>` | 클립보드 변경 다시 실행 |
| `/bp history redo selection` | `<count>` | 선택 영역 변경 다시 실행 |
| `/bp history redo tool` | `<count>` | 도구·브러시 변경 다시 실행 |
| `/bp history rerun` | `<player> <minutes> <opts>`<br>`<player> <minutes> <radius> <opts>`<br>`<player> <opts>` | 플레이어의 최근 편집을 편집한 대로 다시 적용합니다. 롤백이 되돌린 것을 다시 놓습니다 (나 또는 at=x,y,z 둘레 반경, 또는 inselection=true). 실행 취소할 수 있습니다 |
| `/bp history rollback` | `<player> <minutes> <opts>`<br>`<player> <minutes> <radius> <opts>`<br>`<player> <opts>` | 플레이어의 최근 편집을 원래대로 되돌립니다 (나 또는 at=x,y,z 둘레 반경, 또는 inselection=true면 선택 영역). 롤백도 실행 취소할 수 있습니다 |
| `/bp history rollback job` | `<tag>` | 특정 작업 ID의 편집을 되돌리기 |
| `/bp history selection` |  | 선택 기록 정보 |
| `/bp history snapshot after` | `<time>` | 그 시각 이후의 첫 스냅샷 고르기 |
| `/bp history snapshot before` | `<time>` | 그 시각 이전의 마지막 스냅샷 고르기 |
| `/bp history snapshot delete` | `<name>` | 스냅샷 삭제 |
| `/bp history snapshot list` |  | 스냅샷 목록 |
| `/bp history snapshot restore` | `<name>` | 스냅샷에서 선택 영역 복원 |
| `/bp history snapshot save` | `<name>` | 선택 영역 스냅샷 찍기 |
| `/bp history snapshot use` | `<name>` | 이름이나 목록 번호로 스냅샷 고르기 |
| `/bp history timezone` | `<zone>` | 스냅샷 시각에 쓸 시간대 |
| `/bp history tool` |  | 도구·브러시 기록 정보 |
| `/bp history undo` | `<count>` | 실행 취소 |
| `/bp history undo all` | `<count>` | 종류와 무관하게 실행 취소 |
| `/bp history undo auto` | `<count>` | 가장 최근 작업 실행 취소 |
| `/bp history undo block` | `<count>` | 블록 편집 실행 취소 |
| `/bp history undo clipboard` | `<count>` | 클립보드 변경 실행 취소 |
| `/bp history undo selection` | `<count>` | 선택 영역 변경 실행 취소 |
| `/bp history undo tool` | `<count>` | 도구·브러시 변경 실행 취소 |

## mask

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp mask set` | `<mask>` | 내 모든 편집에 걸리는 마스크를 정합니다. none은 해제 |
| `/bp mask source` | `<mask>` | 모든 브러시에 적용되는 소스 마스크 |
| `/bp mask texture` | `<blocks>` | #color 등 색 패턴이 고를 수 있는 블록 |
| `/bp mask transform` | `<transform>` | 모든 편집과 브러시에 적용되는 변형 |

## navigate

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp navigate ascend` | `<levels>` | 한 층 올라가기 |
| `/bp navigate ceil` | `<clearance>` | 천장으로 이동 |
| `/bp navigate descend` | `<levels>` | 한 층 내려가기 |
| `/bp navigate jumpto` | `<point>` | 바라보는 블록으로 이동 |
| `/bp navigate through` | `<point>` | 벽 통과 |
| `/bp navigate unstuck` |  | 끼인 곳에서 빠져나오기 |
| `/bp navigate up` | `<distance>` | 발판을 놓고 위로 올라가기 |

## near

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp near biome` | `<biome> <radius> <opts>` | 내 둘레(또는 at=)의 원 안을 바이옴으로 칠하기 |
| `/bp near drain` | `<radius> <opts>` | 물·용암 제거 |
| `/bp near dress clear` | `<radius> <opts>` | 식물, 꽃, 작물 걷어내기 |
| `/bp near dress crops` | `<crop> <radius> <opts>` | 젖은 농지에 작물 (grown: 다 자란 것) |
| `/bp near dress decorations` | `<radius> <opts>` | 잔디와 흙 위에 풀과 꽃 (tall: 큰 풀도) |
| `/bp near dress terrain` | `<radius> <opts>` | 땅 윗면을 잔디, 흙, 돌 같은 땅으로 바꾸기 |
| `/bp near erode` | `<radius> <opts>` | 내 둘레 지형을 깎아 닳게 하기(침식 브러시와 같음) |
| `/bp near extinguish` | `<opts>`<br>`<radius> <opts>` | 주변 불 끄기 |
| `/bp near fill` | `<pattern> <radius> <depth> <opts>`<br>`<pattern> <radius> <opts>` | 구멍 채우기 (recursive=true: 바닥까지) |
| `/bp near fillgaps` | `<radius> <opts>` | 내 둘레의 패인 곳과 안쪽 모서리 메우기(평평한 땅은 그대로) |
| `/bp near fix lava` | `<radius> <opts>` | 흐르는 용암 고정 |
| `/bp near fix liquid` | `<radius> <opts>` | 흐르는 물과 용암 고정 |
| `/bp near fix water` | `<radius> <opts>` | 흐르는 물 고정 |
| `/bp near flatten` | `<radius> <depth> <opts>`<br>`<radius> <opts>` | 내 둘레 땅을 평평하게 |
| `/bp near flora` | `<opts>`<br>`<radius> <density> <opts>`<br>`<radius> <opts>` | 주변에 풀과 꽃 심기 |
| `/bp near forest` | `<type> <radius> <density> <opts>`<br>`<type> <radius> <opts>` | 주변에 숲 생성 |
| `/bp near gravity` | `<radius> <opts>` | 내 둘레 떠 있는 블록을 떨어뜨리기 |
| `/bp near layer` | `<pattern> <radius> <opts>` | 내 둘레 표면에 층 깔기 |
| `/bp near lower` | `<radius> <amount> <opts>`<br>`<radius> <opts>` | 내 둘레 땅을 내리기 |
| `/bp near morph` | `<radius> <erode_faces> <erode_iterations> <grow_faces> <grow_iterations> <opts>` | 내 둘레 모양을 깎은 뒤 키우기 |
| `/bp near pull` | `<radius> <opts>` | 내 둘레 지형을 가운데로 당기기 |
| `/bp near pumpkins` | `<opts>`<br>`<radius> <density> <opts>`<br>`<radius> <opts>` | 주변에 호박 밭 생성 |
| `/bp near raise` | `<radius> <amount> <opts>`<br>`<radius> <opts>` | 내 둘레 땅을 올리기 |
| `/bp near remove above` | `<radius> <height> <opts>`<br>`<radius> <opts>` | 위쪽 블록 제거 |
| `/bp near remove below` | `<radius> <height> <opts>`<br>`<radius> <opts>` | 아래쪽 블록 제거 |
| `/bp near remove block` | `<mask> <radius> <opts>` | 주변 블록 제거 |
| `/bp near remove entity` | `<type> <opts>`<br>`<type> <radius> <opts>` | 종류별 엔티티 제거 |
| `/bp near remove mobs` | `<opts>`<br>`<radius> <opts>` | 적대적 몹 제거 |
| `/bp near replace` | `<from> <to> <radius> <opts>` | 주변 블록 교체 |
| `/bp near scatter` | `<pattern> <radius> <density> <opts>`<br>`<pattern> <radius> <opts>` | 내 둘레 땅 위에 블록 흩뿌리기. cells=all이면 모든 칸에, edge=로 가장자리를 옅게 |
| `/bp near sculpt carve` | `<opts>`<br>`<radius> <opts>`<br>`<radius> <strength> <falloff> <opts>`<br>`<radius> <strength> <falloff> <pattern> <opts>`<br>`<radius> <strength> <opts>` | 파내기 |
| `/bp near sculpt flatten` | `<opts>`<br>`<radius> <opts>`<br>`<radius> <strength> <falloff> <opts>`<br>`<radius> <strength> <falloff> <pattern> <opts>`<br>`<radius> <strength> <opts>` | 평탄화 |
| `/bp near sculpt inflate` | `<opts>`<br>`<radius> <opts>`<br>`<radius> <strength> <falloff> <opts>`<br>`<radius> <strength> <falloff> <pattern> <opts>`<br>`<radius> <strength> <opts>` | 부풀리기 |
| `/bp near sculpt lower` | `<opts>`<br>`<radius> <opts>`<br>`<radius> <strength> <falloff> <opts>`<br>`<radius> <strength> <falloff> <pattern> <opts>`<br>`<radius> <strength> <opts>` | 내리기 |
| `/bp near sculpt pinch` | `<opts>`<br>`<radius> <opts>`<br>`<radius> <strength> <falloff> <opts>`<br>`<radius> <strength> <falloff> <pattern> <opts>`<br>`<radius> <strength> <opts>` | 가운데로 모으기 |
| `/bp near sculpt raise` | `<opts>`<br>`<radius> <opts>`<br>`<radius> <strength> <falloff> <opts>`<br>`<radius> <strength> <falloff> <pattern> <opts>`<br>`<radius> <strength> <opts>` | 올리기 |
| `/bp near sculpt rock` | `<opts>`<br>`<radius> <opts>`<br>`<radius> <strength> <falloff> <opts>`<br>`<radius> <strength> <falloff> <pattern> <opts>`<br>`<radius> <strength> <opts>` | 바위처럼 거칠게 |
| `/bp near sculpt slopepaint` | `<opts>`<br>`<radius> <opts>`<br>`<radius> <strength> <falloff> <opts>`<br>`<radius> <strength> <falloff> <pattern> <opts>`<br>`<radius> <strength> <opts>` | 경사에 따라 칠하기 |
| `/bp near sculpt smooth` | `<opts>`<br>`<radius> <opts>`<br>`<radius> <strength> <falloff> <opts>`<br>`<radius> <strength> <falloff> <pattern> <opts>`<br>`<radius> <strength> <opts>` | 다듬기 |
| `/bp near sculpt spike` | `<opts>`<br>`<radius> <opts>`<br>`<radius> <strength> <falloff> <opts>`<br>`<radius> <strength> <falloff> <pattern> <opts>`<br>`<radius> <strength> <opts>` | 뾰족하게 솟기 |
| `/bp near sign` | `<line1> <line2> <line3> <line4> <opts>`<br>`<line1> <line2> <line3> <opts>`<br>`<line1> <line2> <opts>`<br>`<line1> <opts>` | 바라보는 표지판 글 쓰기 (따옴표로 묶은 줄 최대 넷) |
| `/bp near state` | `<property> <opts>` | 바라보는 블록의 상태 하나 바꾸기 (facing, half, open...) |

## object

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp object analyze` |  | 선택 영역 크기와 복셀 수 |
| `/bp object bake` |  | 선택한 오브젝트의 지금 배치를 원본 블록에 굳히기 (reset으로 되돌릴 수 없음) |
| `/bp object clear` |  | 선택한 오브젝트 해제 |
| `/bp object clone` | `<dx> <dy> <dz>` | 선택한 오브젝트 복제 |
| `/bp object delete` | `<type> <opts>` | 고른 오브젝트 지우기. 종류를 쓰면(tree, building 등) 스캔한 것 가운데 그 종류를 모두 지움 |
| `/bp object flip` | `<axis>` | 선택한 오브젝트 뒤집기 (축 또는 me, 생략 가능) |
| `/bp object info` |  | 선택한 오브젝트 정보 |
| `/bp object keep` | `<type> <opts>` | 스캔한 것 가운데 이 종류만 남기고 나머지 지우기 (지형과 불확실한 것은 남김) |
| `/bp object list` |  | 스캔한 오브젝트 목록 |
| `/bp object move` | `<dx> <dy> <dz> <opts>` | 선택한 오브젝트 옮기기 (copy=true / -c: 복사해서) |
| `/bp object next` |  | 다음 오브젝트 선택 |
| `/bp object prev` |  | 이전 오브젝트 선택 |
| `/bp object repeat` | `<count>` | 오브젝트의 반복 무늬를 N번 더 이어 붙이기 |
| `/bp object replace` | `<from> <to>` | 선택한 오브젝트 안의 블록 바꾸기 |
| `/bp object reset` |  | 선택한 오브젝트를 스캔하거나 불러온 처음 모습으로 되돌리기 |
| `/bp object rotate` | `<angle> <axis> <opts>`<br>`<angle> <opts>` | 선택한 오브젝트를 아무 각도로 회전 (축 x, y, z와 mode=shear\|smooth 생략 가능) |
| `/bp object scale` | `<x> <y> <z>` | 선택한 오브젝트 크기 바꾸기 (0.25~4, 축별 y z 생략 가능) |
| `/bp object scan` | `<opts>`<br>`<radius> <opts>` | 선택(반경을 주거나 선택이 없으면 주변)을 나무 한 그루씩과 나머지 오브젝트로 나누기 |
| `/bp object species` | `<species>` | 고른 나무의 수종 바꾸기 (모양은 그대로) |
| `/bp object target` |  | 바라보는 오브젝트 선택 |
| `/bp object use` | `<id> <opts>` | ID나 번호로 고르기. 종류를 쓰면(tree kind=oak) 그 종류를 모두 고름 |

## query

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp query biomes` |  | 선택 영역 안 바이옴 분포 조회 |
| `/bp query blocks where` | `<mask>` | 선택 영역에서 마스크에 맞는 블록 집계·조회 |
| `/bp query history` |  | 편집 기록 항목 조회 |
| `/bp query objects` |  | 현재 세션의 스캔된 오브젝트 조회 |

## run

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp run` | `<command>` | 바닐라나 다른 모드의 명령 실행. 바뀐 블록과 엔티티는 /bp history undo로 되돌림 |

## schematic

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp schematic clear` |  | 클립보드와 loadall 묶음 비우기 |
| `/bp schematic code` | `<name>` | 클립보드를 공유 코드로 (클릭해 복사) |
| `/bp schematic delete` | `<name>` | 스키매틱 삭제 |
| `/bp schematic export` | `<name> <opts>` | 클립보드를 WorldEdit 폴더에 .schem으로 저장 |
| `/bp schematic formats` |  | 형식 보기 |
| `/bp schematic info` | `<name>` | 저장된 스키매틱 또는 .bpobj 크기와 블록 수 보기 |
| `/bp schematic list` |  | 스키매틱 목록 |
| `/bp schematic load` | `<name>` | 스키매틱 불러오기 |
| `/bp schematic loadall` | `<folder>` | 폴더의 블루프린트를 모두 불러와 붙여넣을 때마다 무작위로 하나씩 |
| `/bp schematic materials` | `<name>` | 클립보드(또는 파일)의 블록 개수 |
| `/bp schematic move` | `<name> <folder>` | 블루프린트를 다른 폴더로 옮기기 |
| `/bp schematic paste` | `<name> <opts>` | 스키매틱 붙여넣기 |
| `/bp schematic save` | `<name> <opts>` | 스키매틱 저장 |
| `/bp schematic unload` | `<name>` | loadall 묶음에서 블루프린트 하나 또는 전부 빼기 |
| `/bp schematic verify start` | `<file> <opts>` | 스키매틱 배치 검증 시작 |
| `/bp schematic verify status` |  | 스키매틱 배치 검증 상태 표시 |
| `/bp schematic verify stop` |  | 스키매틱 배치 검증 중지 |

## selection

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp selection check gravity` |  | 떨어질 모래·자갈·콘크리트 가루 찾기 |
| `/bp selection check walk` |  | 선택 영역 윗면의 걷기·점프·막힘 단차 비율 |
| `/bp selection check water` | `<opts>` | 껍질이 물을 담는지 검사 (level=y: 그릇처럼 y까지 채움) |
| `/bp selection chunk` | `<opts>` | 현재 청크 선택 |
| `/bp selection chunks` |  | 선택 영역이 걸친 청크 목록 |
| `/bp selection clear` |  | 선택 영역 해제 |
| `/bp selection connected` | `<limit> <opts>`<br>`<opts>` | 바라보는 블록과 이어진 같은 블록만 선택 (매직 선택) |
| `/bp selection contract` | `<amount> <dir>`<br>`<opts>` | 선택 영역 축소 |
| `/bp selection count` | `<pattern>` | 블록 세기 |
| `/bp selection cylinder` | `<radius> <height> <opts>` | 내 위치(또는 at=x,y,z) 기준 원기둥 선택 |
| `/bp selection distribution` | `<opts>` | 블록 분포 |
| `/bp selection ellipsoid` | `<rx> <ry> <rz> <opts>` | 내 위치(또는 at=x,y,z) 기준 타원체 선택 |
| `/bp selection expand` | `<amount> <dir>`<br>`<opts>` | 선택 영역 확장 |
| `/bp selection expand max down` |  | 월드 바닥 끝까지 확장 |
| `/bp selection expand max up` |  | 월드 꼭대기 끝까지 확장 |
| `/bp selection expand max vertical` |  | 위아래 끝까지 확장 (월드 높이 전체) |
| `/bp selection face` | `<limit>` | 바라보는 면에서 이어진 같은 블록 선택 |
| `/bp selection grow` | `<amount>` | 선택 상자를 맞닿은 블록까지 넓히기 |
| `/bp selection info` |  | 선택 영역 정보 |
| `/bp selection inset` | `<amount> <sides>` | 모든 면 안쪽으로 줄이기 |
| `/bp selection intersect` |  | 선택 영역과 저장한 영역이 겹치는 곳만 남기기 |
| `/bp selection lasso add` | `<point>` | 올가미에 점 추가 (서 있는 곳 또는 x z) |
| `/bp selection lasso clear` |  | 올가미 점 지우기 |
| `/bp selection lasso finish` | `<min_y> <max_y>` | 올가미를 높이 범위로 닫아 선택 |
| `/bp selection lasso3d add` | `<point>` | 3D 올가미에 점 추가 |
| `/bp selection lasso3d clear` |  | 3D 올가미 점 지우기 |
| `/bp selection lasso3d finish` |  | 3D 올가미를 닫아 선택 |
| `/bp selection outset` | `<amount> <sides>` | 전체 방향 밖으로 넓히기 |
| `/bp selection pos1` | `<point>` | 첫 번째 모서리 설정: 선 자리, 또는 me, aim(바라보는 블록), pos2, x y z |
| `/bp selection pos2` | `<point>` | 두 번째 모서리 설정: 선 자리, 또는 me, aim(바라보는 블록), pos1, x y z |
| `/bp selection refine box` |  | 선택을 감싸는 상자로 바꾸기 |
| `/bp selection refine convex` |  | 선택의 오목한 곳 채우기 (볼록 껍질) |
| `/bp selection refine distort` | `<size> <amount>` | 노이즈로 선택 일그러뜨리기 (굴곡 크기, 그다음 세기) |
| `/bp selection refine grow` | `<amount>` | 선택을 1~8블록 바깥으로 키우기 |
| `/bp selection refine shrink` | `<amount>` | 선택을 1~8블록 안쪽으로 줄이기 |
| `/bp selection refine smooth` | `<radius> <threshold>` | 선택 다듬기 (반경, 그다음 안으로 칠 비율 0..1) |
| `/bp selection region clear` |  | 저장한 영역 모두 지우기 |
| `/bp selection region delete` | `<name>` | 저장한 영역 하나 지우기 |
| `/bp selection region list` |  | 저장한 영역 목록 |
| `/bp selection region save` | `<name>` | 지금 선택 영역에 이름을 붙여 저장 |
| `/bp selection shift` | `<amount> <dir>` | 선택 영역 이동 |
| `/bp selection sphere` | `<radius> <opts>` | 내 위치(또는 at=x,y,z) 기준 구 선택 |
| `/bp selection subtract` |  | 선택 영역에서 저장한 영역 빼기 |
| `/bp selection trim` | `<mask>` | 마스크에 맞는 블록을 감싸는 가장 작은 상자로 줄이기 |
| `/bp selection union` |  | 선택 영역에 저장한 영역 더하기 |
| `/bp selection wand mode` | `<type>` | 클릭으로 만들 선택 모양 (구·원기둥·타원체·상자) |
| `/bp selection wand off` |  | 선택 완드 끄기 |
| `/bp selection wand on` |  | 선택 완드 켜기 |

## system

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp system calculate` | `<expression>` | 수식 계산 |
| `/bp system configuration` | `<key> <value>` | 서버 및 개인 편집 설정 보기/변경 |
| `/bp system gui open` | `<screen>` | BuildPali 에디터 화면을 엽니다 |
| `/bp system gui tutorial` | `<part>` | 에디터 튜토리얼을 열거나 지정 단계로 이동합니다 |
| `/bp system info` |  | 시스템 정보 |
| `/bp system job cancel` | `<id>` | 작업 취소 |
| `/bp system job cancel all` |  | 내 작업 모두 취소 |
| `/bp system job confirm` |  | 한도를 넘어 대기 중인 편집을 실행 |
| `/bp system job list` |  | 작업 목록 |
| `/bp system job pause` | `<id>` | 작업 일시 정지 |
| `/bp system job pause all` |  | 내 작업 모두 일시 정지 |
| `/bp system job resume` | `<id>` | 작업 재개 |
| `/bp system job resume all` |  | 일시 정지한 작업 모두 재개 |
| `/bp system job status` |  | 작업 상태 |
| `/bp system job stop` | `<id>` | 작업 중지 |
| `/bp system job stop all` |  | 내 작업 모두 중지 |
| `/bp system reload` |  | 설정 다시 불러오기 |
| `/bp system report` |  | 버전·모드·편집 상태를 파일로 저장 |
| `/bp system searchitem` | `<query> <page>` | ID 또는 이름으로 블록과 아이템 검색 |
| `/bp system speed` | `<multiplier>` | 이동 속도 배율 (reset: 원래대로) |
| `/bp system speed reset` |  | 이동 속도를 원래대로 |
| `/bp system threads` |  | JVM 스레드와 BuildPali 작업 대기열 |
| `/bp system tips` |  | BuildPali 팁 |
| `/bp system trace off` |  | 클릭 핸들러 보기 끄기 |
| `/bp system trace on` |  | 클릭마다 처리한 핸들러 보기 켜기 |

## tool

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp tool apply` |  | 바라보는 블록에 현재 브러시를 한 번 적용 |
| `/bp tool bind blockinfo` |  | 블록 정보 도구: 클릭한 블록의 상태 |
| `/bp tool bind command` | `<command>` | 우클릭으로 명령 실행 |
| `/bp tool bind cycler` |  | 블록 상태 순환 도구 |
| `/bp tool bind deletetree` |  | 나무 제거 도구 |
| `/bp tool bind feature` | `<id>` | 우클릭한 면 앞에 바닐라 지형지물을 놓는 도구 |
| `/bp tool bind flood` | `<pattern> <radius>` | 채우기 도구 (플러드 필) |
| `/bp tool bind longrangebuild` | `<left> <right>` | 건축 도구 (좌클릭 제거, 우클릭 설치) |
| `/bp tool bind navwand` |  | 이동 도구 |
| `/bp tool bind replace` | `<pattern>` | 블록 교체 도구 |
| `/bp tool bind selection` |  | 손에 든 아이템에 선택 완드 기능 연결 |
| `/bp tool bind stacker` | `<count> <mask>` | 쌓기 도구: 클릭한 블록을 면 방향으로 반복 |
| `/bp tool bind structure` | `<id>` | 우클릭한 청크에 바닐라 구조물을 놓는 도구 |
| `/bp tool bind superpickaxe area` | `<radius>` | 클릭 주변 정육면체 안의 같은 블록(0~16, 기본 2) |
| `/bp tool bind superpickaxe recursive` | `<radius>` | 범위 안에서 이어진 같은 블록(0~64, 기본 5) |
| `/bp tool bind superpickaxe single` |  | 클릭한 블록 하나 |
| `/bp tool bind tree` | `<type>` | 나무 생성 도구 |
| `/bp tool brush catenary` | `<pattern> <slack> <radius> <opts>` | 두 클릭 사이에 늘어진 줄 |
| `/bp tool brush circle` | `<pattern> <radius> <opts>` | 바라보는 방향을 향한 고리 (-f: 원판) |
| `/bp tool brush cliff` | `<radius> <depth>` | 클릭 높이로 평탄화, 가장자리는 절벽 |
| `/bp tool brush clipboard` | `<opts>` | 클립보드 브러시 (ground=true로 지면에 맞추기, fillgap=true로 아래 틈 채우기, randomrotate=true로 무작위 회전, randomflip=true로 무작위 반전, seed=로 재현) |
| `/bp tool brush command` | `<radius> <commands>` | 클릭한 곳에서 명령을 실행하는 브러시 |
| `/bp tool brush cylinder` | `<pattern> <radius> <height> <opts>` | 원기둥 브러시 |
| `/bp tool brush deform` | `<expression> <radius>` | 식으로 땅을 변형하는 브러시 |
| `/bp tool brush erode` | `<radius>` | 침식 브러시 |
| `/bp tool brush extinguish` | `<radius>` | 불 끄기 브러시 |
| `/bp tool brush feature` | `<id> <radius> <density>` | 바닐라 지형지물을 흩뿌리는 브러시 (나무라면 숲) |
| `/bp tool brush fill` | `<pattern> <radius> <depth>` | 표면 아래 빈 곳을 메우는 브러시 |
| `/bp tool brush fillgaps` | `<radius>` | 패인 곳과 안쪽 모서리를 메우는 브러시(평평한 면은 그대로) |
| `/bp tool brush flatten` | `<radius> <depth>` | 평탄화 브러시 (클릭한 Y로 지형 평탄화) |
| `/bp tool brush gradient` | `<inner> <outer> <radius>` | 안에서 밖으로 두 블록이 섞이는 브러시 |
| `/bp tool brush gravity` | `<radius>` | 중력 브러시 |
| `/bp tool brush heightmap` | `<image> <radius> <strength> <opts>` | 이미지대로 땅을 올리고 내리는 브러시 |
| `/bp tool brush image` | `<file> <opts>`<br>`<file> <radius> <opts>` | 땅에 그림 그리기 |
| `/bp tool brush item` | `<item> <radius> <density> <opts>` | 브러시 아래 블록에 아이템 사용 (뼛가루, 괭이 등) |
| `/bp tool brush layer` | `<pattern> <opts>`<br>`<pattern> <radius> <opts>` | 위·가운데(mid=)·아래(base=) 층을 까는 브러시 |
| `/bp tool brush line` | `<pattern>` | 두 번 클릭한 지점 사이에 선을 긋는 브러시 |
| `/bp tool brush lower` | `<radius>` | 지형 낮추기 브러시 |
| `/bp tool brush morph` | `<radius> <erode_faces> <erode_iterations> <grow_faces> <grow_iterations>` | 깎은 뒤 키우기를 정한 횟수만큼 하는 브러시 |
| `/bp tool brush noise` | `<type> <radius> <scale>` | 노이즈로 울퉁불퉁하게 하는 브러시 |
| `/bp tool brush paint` | `<pattern> <radius>` | 페인트 브러시 (드러난 표면만 재질 변경) |
| `/bp tool brush pull` | `<radius>` | 브러시 아래를 한 칸씩 끌어오는 브러시 |
| `/bp tool brush raise` | `<radius>` | 지형 높이기 브러시 |
| `/bp tool brush recursive` | `<pattern> <radius>` | 이어진 같은 블록을 모두 칠하는 브러시 |
| `/bp tool brush removemobs` | `<radius>` | 몹 제거 브러시 |
| `/bp tool brush scatter` | `<pattern> <radius> <density> <opts>`<br>`<pattern> <radius> <opts>` | 땅 위에 블록을 흩뿌리는 브러시. cells=all이면 벽·바닥 속까지 모든 칸에, edge=로 가장자리를 옅게 |
| `/bp tool brush scatterclipboard` | `<radius> <points> <spacing>` | 클립보드를 땅 위 여러 곳에 붙여넣는 브러시 |
| `/bp tool brush scattercommand` | `<radius> <points> <spacing> <commands>` | 땅 위 여러 곳에서 명령을 실행하는 브러시 |
| `/bp tool brush set` | `<pattern> <radius>` | 채우기 브러시 |
| `/bp tool brush shatter` | `<pattern> <radius> <pieces>` | 땅을 조각으로 쪼개기 |
| `/bp tool brush smooth` | `<radius>` | 다듬기 브러시 |
| `/bp tool brush snow` | `<radius>` | 눈 브러시 |
| `/bp tool brush snowsmooth` | `<radius> <iterations>` | 눈 층을 매끄럽게 하는 브러시 |
| `/bp tool brush sphere` | `<pattern> <radius> <opts>` | 구 브러시 |
| `/bp tool brush spline` | `<pattern> <size>` | 모양을 클릭하고 마지막 지점을 한 번 더 클릭해 곡선으로 잇기 |
| `/bp tool brush stencil` | `<pattern> <image> <radius> <opts>` | 회색조 이미지대로 땅을 칠하는 브러시 |
| `/bp tool brush structure` | `<id>` | 바닐라 구조물을 놓는 브러시 |
| `/bp tool brush surface` | `<pattern> <radius>` | 드러난 표면 블록만 칠하는 브러시 |
| `/bp tool brush surfacespline` | `<pattern> <radius> <tension>` | 클릭한 점들을 잇는 지면 위의 길 |
| `/bp tool brush sweep` | `<count>` | 곡선을 따라 놓이는 클립보드 |
| `/bp tool brush texture` | `<flat> <steep> <radius> <slope>` | 평지와 비탈을 다른 블록으로 칠하는 브러시 |
| `/bp tool give selection` |  | 선택 완드 받기 |
| `/bp tool info` |  | 손에 든 아이템의 왼쪽·오른쪽 클릭 동작(도구나 브러시) |
| `/bp tool list` |  | 도구나 브러시가 묶인 아이템 전부 |
| `/bp tool mask` | `<mask>` | 브러시 마스크 설정 |
| `/bp tool primary` | `<brush>` | 브러시 명령을 우클릭에 지정 (일반 브러시 명령과 같음) |
| `/bp tool range` | `<range>` | 원거리 클릭이 닿는 거리 |
| `/bp tool scroll` | `<action>` | 이 브러시를 들었을 때의 마우스 휠 동작 |
| `/bp tool secondary` | `<brush>` | 브러시 명령을 좌클릭에 지정 (우클릭 브러시는 유지) |
| `/bp tool seed` | `<seed>` | 브러시와 도구가 쓰는 시드 (정수, off면 쓸 때마다 새로 뽑음) |
| `/bp tool size` | `<radius>` | 브러시 크기 설정 |
| `/bp tool source` | `<mask>` | 든 브러시의 소스 마스크 (마스크에 맞지 않는 블록을 공기로 봄) |
| `/bp tool symmetry` | `<axes> <opts>` | 브러시와 배치를 축으로 대칭 반복 (off로 끄기) |
| `/bp tool target` | `<mode> <offset>` | 브러시가 닿는 곳 (블록·면 앞·지점) |
| `/bp tool target offset` | `<offset>` | 브러시 닿는 곳을 시선 방향으로 옮기기 |
| `/bp tool tracemask` | `<mask>` | 원거리 클릭이 멈출 블록 (마스크) |
| `/bp tool transform` | `<transform>` | 든 브러시가 블록을 놓는 위치 변형 (offset, spread, scale, rotate) |
| `/bp tool unbind` |  | 손에 든 아이템의 도구와 브러시를 풂 |

## world

| 명령 | 형태 | 설명 |
| --- | --- | --- |
| `/bp world biome info` |  | 현재 바이옴 정보 |
| `/bp world biome list` | `<page>` | 바이옴 목록 |
| `/bp world chunk info` |  | 서 있는 청크의 좌표와 리전 파일 |
| `/bp world chunk pregenerate` | `<radius>` | 선택 영역(또는 반경)의 청크를 미리 생성 |
| `/bp world chunk pregenerate status` |  | 청크 생성 진행 상황 |
| `/bp world chunk pregenerate stop` |  | 청크 생성 중지 |
| `/bp world relight` |  | 현재 차원에 로드된 청크 전체의 조명 갱신 |
