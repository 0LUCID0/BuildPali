# 브러시와 도구

## 시작하기

막대기를 들고 `/bp tool brush sphere stone 3`을 입력하세요. 블록을 우클릭하면 그 자리에 돌 구가 생깁니다. 허공을 우클릭하면 멀리 보이는 블록에 적용됩니다. 빈손으로는 설정할 수 없습니다.

| 예시 | 동작 |
|---|---|
| `/bp tool apply` | 바라보는 곳에 한 번 적용 |
| `/bp tool info` | 손에 든 도구 확인 |
| `/bp tool list` | 설정한 아이템 목록 |
| `/bp tool unbind` | 도구를 풀고 평소대로 사용 |

## 모양과 재료

반지름은 서버 한도 안에서 정하세요. 기본 상한은 64입니다. 원기둥은 반지름 다음에 높이(1부터 월드 높이까지)를 씁니다. 구와 원기둥에 `-h`를 붙이면 껍질만 남습니다.

| 예시 | 동작 |
|---|---|
| `/bp tool brush sphere glass 5 -h` | 속이 빈 유리 구 |
| `/bp tool brush cylinder stone_bricks 2 20` | 높이 20인 기둥 |
| `/bp tool brush circle quartz_block 4` | 시선 방향으로 고리 그리기 |
| `/bp tool brush set stone 3` | 범위에 돌 놓기 |
| `/bp tool brush paint moss_block 4` | 겉면을 이끼로 덮기 |
| `/bp tool brush surface grass_block 4` | 드러난 블록만 칠하기 |
| `/bp tool brush recursive bricks 4` | 같은 종류로 이어진 블록 칠하기 |
| `/bp tool brush gradient stone dirt 6` | 가운데는 돌, 가장자리는 흙 |
| `/bp tool brush texture grass_block stone 6 0.5` | 평지는 잔디, 급경사는 돌 |
| `/bp tool brush layer grass_block 5 mid=dirt base=stone` | 잔디 아래에 흙과 돌 깔기 |
| `/bp tool brush scatter poppy 5 0.3` | 땅 위 빈칸에 꽃 심기 |
| `/bp tool brush scatter stone 5 0.5 cells=all edge=5` | 벽이나 바닥 안쪽까지 섞고 가장자리는 옅게 |

`scatter`의 밀도는 0~1이며 기본은 0.3입니다. 기본 `cells=ground`는 기둥마다 맨 위 블록 바로 위를 고릅니다. `cells=all`은 공기 칸도 칠하므로, 있는 블록만 바꾸려면 `/bp tool mask notair()`를 함께 거세요. `edge=5`는 바깥쪽 5블록에서 점점 옅어진다는 뜻입니다.

## 지형과 정리

| 예시 | 동작 |
|---|---|
| `/bp tool brush raise 5` | 언덕 높이기 |
| `/bp tool brush lower 5` | 골짜기 파기 |
| `/bp tool brush pull 4` | 한 칸씩 내 쪽으로 당기기 |
| `/bp tool brush smooth 5` | 튀어나오거나 빈 곳 다듬기 |
| `/bp tool brush flatten 5 3` | 클릭한 높이에 맞추기 |
| `/bp tool brush cliff 5 3` | 가장자리를 절벽으로 남기기 |
| `/bp tool brush erode 3` | 튀어나온 곳 깎기 |
| `/bp tool brush fillgaps 4` | 구멍과 안쪽 모서리 메우기 |
| `/bp tool brush morph 5 3 1 4 1` | 깎고 다시 키우기, 각각 면 수와 횟수 지정 |
| `/bp tool brush fill water 5 1` | 표면 아래 빈칸을 깊이 한 칸까지 채우기 |
| `/bp tool brush noise perlin 5 2` | 불규칙한 표면 만들기 |
| `/bp tool brush deform "y-=0.2" 5` | 수식으로 지형 변형 |
| `/bp tool brush shatter stone 5 6` | 땅을 여러 조각으로 나누기 |
| `/bp tool brush gravity 5` | 떠 있는 블록 떨어뜨리기 |
| `/bp tool brush snow 5` | 눈 덮기 |
| `/bp tool brush snowsmooth 5 2` | 눈 높이 두 번 다듬기 |
| `/bp tool brush removemobs 5` | 적대적 몹만 제거 |
| `/bp tool brush extinguish 5` | 불과 영혼 불 끄기 |

반지름 생략 시 `erode`는 3, `gravity`·`snow`·`removemobs`·`extinguish`는 5입니다. 몹 제거에는 서버 탐색 한도(기본 128)가 적용됩니다. `fill` 깊이는 1~256이며 기본 1입니다.

## 그림, 곡선과 도장

그림 이름은 서버에 준비한 파일로 바꾸세요. 도장을 쓰려면 먼저 구조물을 선택하고 `/bp clipboard copy`로 복사하세요.

| 예시 | 동작 |
|---|---|
| `/bp tool brush heightmap hills 8 4` | 밝기로 땅 높이 조절 |
| `/bp tool brush image logo 8` | 땅에 그림 그리기 |
| `/bp tool brush stencil sand logo 8` | 밝기에 따라 모래 칠하기 |
| `/bp tool brush line oak_log` | 두 클릭 사이에 직선 긋기 |
| `/bp tool brush catenary chain 1.2 0` | 두 점 사이에 늘어진 사슬 걸기 |
| `/bp tool brush spline stone 1` | 마지막 점을 다시 눌러 곡선 잇기 |
| `/bp tool brush surfacespline gravel 2 0.5` | 땅을 따라 굽은 길 내기 |
| `/bp tool brush clipboard` | 클릭한 블록에 복사본 가운데 맞추기 |
| `/bp tool brush clipboard ground=true fillgap=true` | 도장을 땅에 맞추고 아래 틈 채우기 |
| `/bp tool brush clipboard randomrotate=true randomflip=true` | 찍을 때마다 무작위로 돌리고 뒤집기 |
| `/bp tool brush sweep 6` | 곡선을 따라 복사본 여섯 개 놓기 |
| `/bp tool brush scatterclipboard 12 4 3` | 반경 12 안에 간격 3으로 네 곳에 도장 찍기 |
| `/bp tool brush feature minecraft:oak 8 0.1` | 참나무 흩어 심기 |
| `/bp tool brush structure minecraft:igloo` | 이글루 놓기 |
| `/bp tool brush item bone_meal 4 0.5` | 뼛가루 사용 |
| `/bp tool brush command 3 setblock ~ ~ ~ stone` | 클릭한 자리에서 내 권한으로 명령 실행 |
| `/bp tool brush scattercommand 8 3 2 setblock ~ ~ ~ stone` | 무작위 지점에서 명령 실행 |

`/bp schematic loadall`로 설계도를 여러 개 불러 두면 클립보드 브러시가 찍을 때마다 그중 하나를 고릅니다.

## 마우스 버튼과 설정

| 예시 | 동작 |
|---|---|
| `/bp tool primary sphere stone 5` | 우클릭에 돌 구 설정 |
| `/bp tool secondary smooth 6` | 좌클릭에 다듬기 설정 |
| `/bp tool size 8` | 재료를 유지하고 크기만 변경 |
| `/bp tool mask !air` | 공기 이외의 칸만 변경 |
| `/bp tool source solid()` | 조건에 맞지 않는 원본을 공기로 취급 |
| `/bp tool range 128` | 원거리 클릭 거리 설정 |
| `/bp tool tracemask !water` | 물을 통과해 조준 |
| `/bp tool target face 0` | 면을 기준으로 조준, 다른 기준은 block과 point |
| `/bp tool scroll size` | 휠로 크기 조절 |
| `/bp tool seed 42` | 무작위 결과를 반복할 시드 지정 |
| `/bp tool transform offset(0,2,0)` | 결과를 두 칸 올리기 |

`/bp custom brush save cliff_sculpt`로 저장하고 `/bp custom brush load cliff_sculpt`로 불러오세요.

## 대칭

| 예시 | 동작 |
|---|---|
| `/bp tool symmetry x` | 지금 서 있는 곳을 지나는 면으로 좌우 대칭 |
| `/bp tool symmetry r6` | 지금 서 있는 곳 둘레에 6조각으로 반복(2~64조각) |
| `/bp tool symmetry xr6` | 조각마다 좌우 대칭도 함께 |
| `/bp tool symmetry off` | 대칭 끄기 |

브러시와 도형에 지정한 블록은 `/bp clipboard flip`과 같은 규칙으로 뒤집힙니다. X 대칭에서는 동쪽을 보는 계단이 서쪽을 보고, Z 대칭에서는 북쪽을 보는 계단이 남쪽을 봅니다. Y 대칭에서는 아래쪽 계단과 반 블록이 위쪽으로 뒤집힙니다. 여러 축을 켜면 각 축으로 뒤집은 뒤 조각 각도만큼 돌립니다. 패턴이 월드에서 읽은 블록은 그대로 둡니다.

계단, 통나무, 문처럼 방향이 있는 블록은 90도의 배수만큼 떨어진 조각에서 자리와 함께 방향이 돕니다. 둥근 탑을 4조각으로 지으면 계단이 모두 바깥을 봅니다. 8조각의 사이 조각(45도)에서는 곧은 계단이 대각선을 보는 모서리 계단이 되고, 모서리 계단은 곧은 계단이 됩니다. 안쪽 모서리인지 바깥쪽 모서리인지는 옆에 있는 계단에 맞춰집니다. 옆에 맞는 계단이 없는 모서리 계단은, 나중에 바로 옆 블록이 바뀌면 게임이 곧은 계단으로 되돌립니다. 서 있는 표지판, 현수막, 머리는 방향이 16가지라서 조각 수와 상관없이 가장 가까운 방향으로 돕니다. 그 밖의 블록과, 5조각(72도)처럼 45도의 배수가 아닌 각도의 계단은 조각에 따라 더 돌지 않습니다. 놓는 모양 자체는 돌지 않습니다. 이미 지은 것을 돌려 붙이려면 `/bp edit revolve`를 쓰세요.

## 도구 묶기

`/bp tool give selection`으로 완드를 받거나 손에 든 아이템에 아래 기능을 묶으세요.

| 예시 | 동작 |
|---|---|
| `/bp tool bind selection` | 선택 모서리 지정 |
| `/bp tool bind navwand` | 점프 또는 통과 |
| `/bp tool bind replace glass` | 한 블록 교체 |
| `/bp tool bind flood stone 4` | 이어진 블록 채우기 |
| `/bp tool bind stacker 4 stone` | 면 바깥으로 돌 반복 |
| `/bp tool bind longrangebuild air stone` | 멀리서 좌클릭으로 제거하고 우클릭으로 놓기 |
| `/bp tool bind superpickaxe single` | 클릭한 블록만 깨기 |
| `/bp tool bind superpickaxe area 2` | 주변 같은 종류 깨기 |
| `/bp tool bind superpickaxe recursive 5` | 이어진 같은 종류 깨기 |
| `/bp tool bind blockinfo` | 블록 상태 확인 |
| `/bp tool bind cycler` | 블록 상태 전환 |
| `/bp tool bind tree oak` | 나무 심기 |
| `/bp tool bind deletetree` | 나무 제거 |
| `/bp tool bind feature minecraft:oak` | 누른 면 옆에 참나무 생성 |
| `/bp tool bind structure minecraft:igloo` | 해당 청크에 이글루 생성 |
| `/bp tool bind command say Ready` | 우클릭으로 명령 실행 |

## 설정 기록과 실행 취소

`/bp history tool`로 설정 기록 수를 봅니다. `/bp history undo tool`과 `/bp history redo tool`은 설정을 되돌리고 다시 적용합니다. 휠 조작은 기록하지 않습니다. `/bp history clear tool`은 설정 기록을 지웁니다. 플레이어마다 최근 20개까지 기억합니다.

블록 편집에는 `/bp history undo`와 `/bp history redo`를 쓰세요.

## 건축 예시

- 언덕은 `/bp tool brush sphere stone 5`로 쌓고 `/bp tool brush paint dirt 5`로 덮으세요. `/bp tool brush smooth 5`로 다듬고 `/bp tool brush scatter short_grass 5 0.5`로 풀을 심으세요.
- 가로등 하나를 복사하고 `/bp tool brush clipboard`로 길을 따라 찍으세요. 기둥은 `/bp tool brush cylinder stone_bricks 2 20`으로 네 모서리를 누르세요.
- `/bp tool brush sphere air 8`로 동굴을 파고 입구만 다듬으세요. 두꺼운 돔은 돌 구를 만든 뒤 같은 중심에 더 작은 공기 구를 찍으세요.

## 팁과 주의사항

아이템 종류별로 다른 브러시를 쓰세요. 한 사람당 10개까지이며 같은 아이템에는 다시 설정할 수 있습니다. 재료만 바꿀 때도 새 재료로 브러시를 다시 지정하세요.

## 사용 전 확인

- [ ] 손에 든 아이템과 목표 지점을 확인했나요?
- [ ] 작은 반지름으로 먼저 시험했나요? 큰 브러시는 서버에 부담을 줍니다.
- [ ] 도장이 안 되면 먼저 복사했는지 확인했나요?

## 관련 가이드

[편집과 마스크](EDIT_GUIDE.md) · [주변 편집](NEAR_GUIDE.md) · [편집기](EDITOR_GUI_GUIDE.md) · [클립보드](CLIPBOARD_GUIDE.md)
