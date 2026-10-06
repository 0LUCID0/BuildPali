# 도형 생성 가이드

> 최종 업데이트: 2026-10-06 (실제 명령 트리 기준)

## 도형

- 모든 도형은 플레이어 위치에 생깁니다.
- 끝에 `h` 또는 `hollow`를 붙이면 속이 빈 도형이 됩니다.
- `<x> <y> <z>` 좌표를 받는 도형(구, 반구, 피라미드, 원)은 그 위치에 놓을 수 있습니다.

| 도형 | 명령 | 빈 도형 | 좌표 |
|---|---|---|---|
| 구 | `/bp shape sphere <블록> [반지름]` | ✅ | `<x> <y> <z>` |
| 원기둥 | `/bp shape cylinder <블록> <반지름> <높이>` (`cyl`) | ✅ | - |
| 원뿔 | `/bp shape cone <블록> <반지름> <높이>` | ✅ | - |
| 피라미드 | `/bp shape pyramid <블록> <크기>` | ✅ | `<x> <y> <z>` |
| 토러스 | `/bp shape torus <블록> <주반경> <부반경>` | ✅ | - |
| 반구 | `/bp shape dome <블록> <반지름>` | ✅ | `<x> <y> <z>` |
| 원 | `/bp shape circle <블록> <반지름> [축]` | ✅ (테두리) | `<x> <y> <z>` |
| 타원체 | `/bp shape ellipsoid <블록> <rx> <ry> <rz>` | ✅ | - |
| 직육면체 | `/bp shape cuboid <블록> <너비> <높이> <깊이>` | ✅ | - |

```bash
/bp shape sphere stone 10
/bp shape sphere glass 15 hollow          # 속이 빈 유리 구
/bp shape sphere stone 10 100 64 200      # 좌표 지정
/bp shape cylinder oak_log 5 20
/bp shape cone dirt 10 20 h
/bp shape torus stone 20 5
/bp shape circle stone 10 z               # 원만 축을 받음: x, y(기본), z
/bp shape cuboid stone 10 20 15 hollow
```

- 원기둥과 원뿔은 늘 세로(Y축)입니다.
- 반구는 늘 위쪽입니다.
- 블록 자리에는 패턴(`50%stone,50%glass`, `$변수`)을 쓸 수 있습니다.

자연물:
```bash
/bp shape flora <반지름> [밀도]
/bp shape forest <종류> <반지름> [밀도]
/bp shape pumpkins <반지름> [밀도]
```

---

## 팁

1. **큰 도형:** 반지름 50 이상의 도형은 서버에 부하를 줍니다. `/bp util speed <배율>`로 속도를 낮출 수 있습니다.
2. **진행 확인:** 진행률은 액션바에 나옵니다.
3. **취소:** `/bp util cancel` 또는 `/bp sys job cancel`로 취소합니다.
4. **되돌리기:** `/bp history undo`로 되돌립니다.
