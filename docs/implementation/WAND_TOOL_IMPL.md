# Wand Tool 구현

> 최종 업데이트: 2025-12-31

Wand(나무 도끼)로 선택 지점을 지정하고, Shift+클릭으로 원거리(hpos) 지점을 찍는 기능의 클라이언트/서버 흐름을 정리합니다.

---

## 요약
- 좌클릭: pos1, 우클릭: pos2 (근거리)
- Shift+좌클릭: hpos1, Shift+우클릭: hpos2 (원거리 최대 512블록)
- 클라이언트에서 패킷 전송 → 서버에서 SelectionService 업데이트 → 메시지 피드백

---

## 주요 클래스/위치
- `core/mod-fabric-1_21_1/.../BuildPaliCoreFabricMod.java` – 서버 등록, 핸들러
- `core/mod-fabric-1_21_1/.../client/BuildPaliCoreFabricModClient.java` – 클라이언트 입력 감지/패킷 송신
- `core/mod-fabric-1_21_1/.../network/WandActionPayload.java` – C2S 페이로드
- `SelectionService` – pos/hpos 저장

---

## 클라이언트 흐름
1. `ClientTickEvents.END_CLIENT_TICK`에서 마우스 입력 감지
2. Shift+좌/우 클릭 시 `WandActionPayload("hpos1"|"hpos2")` 전송
3. 일반 클릭은 바닐라 Attack/Use 콜백으로 서버에 도달(pos1/pos2)

```java
boolean leftJustPressed = leftNow && !wasLeft;
boolean rightJustPressed = rightNow && !wasRight;
if (leftJustPressed && isSneaking) sendWandPacket("hpos1");
if (rightJustPressed && isSneaking) sendWandPacket("hpos2");
```

---

## 서버 흐름
### 패킷 등록
```java
PayloadTypeRegistry.playC2S().register(WandActionPayload.ID, WandActionPayload.CODEC);
ServerPlayNetworking.registerGlobalReceiver(WandActionPayload.ID, (payload, ctx) -> {
    ctx.server().execute(() -> handleWandAction(payload, ctx.player()));
});
```

### 마우스 콜백
- `AttackBlockCallback` → pos1
- `UseBlockCallback` → pos2
- 패킷(`hpos1|hpos2`) → 원거리 레이캐스트 후 pos/hpos 설정

```java
BlockPos3i target = getLookTarget(player, useHposRange);
if (target == null) {
    player.sendMessage(msg("message.buildpali.wand.no_block"));
    return;
}
selectionService.setHPos1(playerId, target);
player.sendMessage(msg("message.buildpali.wand.hpos1_set", "pos", target.toString()));
```

---

## 설정값
`BuildPaliConfig` / `PlayerConfig`
- `wandRayDistance` 기본 128.0 (근거리)
- `hposRayDistance` 기본 512.0 (원거리, 최대 1024 제안)

---

## 패킷 구조
```java
public record WandActionPayload(String action) implements CustomPayload {
    public static final Id<WandActionPayload> ID =
        new Id<>(Identifier.of("buildpali", "wand_action"));
}
```
- `action`: "hpos1" 또는 "hpos2"

---

## 사용 시나리오
```
/bp wand            # 도끼 지급
[좌클릭]            # pos1
[우클릭]            # pos2
[Shift+좌클릭]      # hpos1 (원거리)
[Shift+우클릭]      # hpos2 (원거리)
/bp edit set stone  # 선택 영역 채우기
```

---

## 주의사항
- 블록이 시야에 없으면 `null` 반환 → "No block in sight" 메시지
- 클라이언트 코드(`src/client/java`), 서버 코드(`src/main/java`) 분리 유지
- 패킷 등록/수신 ID가 일치해야 함

---

추가 개선 여지: 원거리 거리 설정을 플레이어/서버 config에 노출, 액션바/타이틀 메시지로 피드백 강화.***
