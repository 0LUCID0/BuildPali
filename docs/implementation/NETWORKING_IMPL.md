# 네트워킹 구현 (Fabric 1.21 CustomPayload)

> 최종 업데이트: 2025-12-31

Fabric 1.21의 `CustomPayload` API를 사용한 C2S 패킷 처리 정리입니다. 예시는 Wand 액션(hpos1/hpos2) 전송에 기반합니다.

---

## 기본 구조
- 공용 패킷 정의: `src/main/java/.../network/WandActionPayload.java`
- 서버 등록: `PayloadTypeRegistry.playC2S().register(...)` + `ServerPlayNetworking.registerGlobalReceiver(...)`
- 클라이언트 전송: `ClientPlayNetworking.send(new WandActionPayload(...))`
- 클라이언트/서버 소스셋 분리(`src/main/java`, `src/client/java`)

---

## 페이로드 정의 예시
```java
public record WandActionPayload(String action) implements CustomPayload {
    public static final CustomPayload.Id<WandActionPayload> ID =
        new CustomPayload.Id<>(Identifier.of("buildpali", "wand_action"));
    public static final PacketCodec<PacketByteBuf, WandActionPayload> CODEC =
        PacketCodec.of(
            (payload, buf) -> buf.writeString(payload.action),
            buf -> new WandActionPayload(buf.readString())
        );
    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}
```

`action`: `"hpos1"` 또는 `"hpos2"` 등 구분용 문자열.

---

## 서버 등록
```java
PayloadTypeRegistry.playC2S().register(WandActionPayload.ID, WandActionPayload.CODEC);
ServerPlayNetworking.registerGlobalReceiver(WandActionPayload.ID, (payload, ctx) -> {
    ctx.server().execute(() -> {
        var player = ctx.player();
        handleWandAction(payload.action(), player);
    });
});
```
- C2S 등록은 서버 측에서 한 번만 수행(중복 등록 주의).
- `ctx.server().execute`로 메인 스레드에서 처리.

---

## 클라이언트 전송
```java
if (MinecraftClient.getInstance().getNetworkHandler() != null) {
    ClientPlayNetworking.send(new WandActionPayload("hpos1"));
}
```
- 클라이언트 전용 코드(`src/client/java`)에 위치시켜 서버 빌드 시 누락 문제 방지.

---

## 마이그레이션(1.20 → 1.21) 메모
- 1.20 이하: `registerGlobalReceiver(Identifier, PacketByteBuf)` + `PacketByteBufs.empty()`
- 1.21: `CustomPayload` 레코드 + `PayloadTypeRegistry` + `PacketCodec`
- `ClassCastException` 방지: 클라이언트/서버가 동일한 페이로드 클래스를 참조하도록 `network/`에 공용 정의.

---

## 새 패킷 추가 시 템플릿
```java
public record MyPayload(int value, String msg) implements CustomPayload {
    public static final Id<MyPayload> ID = new Id<>(Identifier.of("buildpali", "my_packet"));
    public static final PacketCodec<PacketByteBuf, MyPayload> CODEC = PacketCodec.of(
        (payload, buf) -> { buf.writeInt(payload.value); buf.writeString(payload.msg); },
        buf -> new MyPayload(buf.readInt(), buf.readString())
    );
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}

// 서버 등록
PayloadTypeRegistry.playC2S().register(MyPayload.ID, MyPayload.CODEC);
ServerPlayNetworking.registerGlobalReceiver(MyPayload.ID, (payload, ctx) ->
    ctx.server().execute(() -> handle(payload, ctx.player())));

// 클라이언트 전송
ClientPlayNetworking.send(new MyPayload(42, "hello"));
```

---

## 주의사항
- 중복 등록 시 `Packet type Id[...] is already registered!` 오류 → 서버 한 곳에서만 등록.
- `CustomPayload`는 공용 경로(`src/main/java`)에 두고, 클라이언트/서버가 동일 클래스를 사용.
- 환경 분리(`splitEnvironmentSourceSets`)를 준수해 클라이언트 전용 코드가 서버 빌드에 섞이지 않도록 관리.
