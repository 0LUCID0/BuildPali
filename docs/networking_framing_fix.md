# Integrated-Server Packet Framing Fix (`runAllModsClient` / `runClient` crash)

> Status: **Resolved** — 2026-08-02
> Primary fix: `ClientConnectionFramingMixin`
> Defensive net: `DecoderHandlerMixin`

---

## 1. Symptom

Running the dev client tasks crashed:

```
Execution failed for task ':core:mod-fabric-1_21_1:runAllModsClient'.
> Process 'command '...\java.exe'' finished with non-zero exit value 1
```

Observed behaviour, in order:

1. On joining a single-player world the connection dropped with
   `Internal Exception: io.netty.handler.codec.DecoderException: ... custom_payload
   (CustomPayloadC2SPacket) was larger than I expected, found N bytes extra`.
2. The integrated server then failed to release the world session lock
   (`OverlappingFileLockException`), so a second world load errored — the reported
   "first world disconnects, second world throws an error" behaviour.
3. The JVM hard-crashed with `EXCEPTION_ACCESS_VIOLATION` / a
   `NullPointerException` in `glfwGetTime` on the **server thread**
   (`MinecraftServer.waitForTasks` → `Util.getMeasuringTimeNano` → `GLX` →
   `glfwGetTime`) — the shutdown racing the render thread's GLFW teardown.

The exit-value-1 is that native JVM crash, which is why it produced no Java stack
trace in Gradle's output.

---

## 2. Root cause (verified by decompilation + live instrumentation)

The connection between the client and its **integrated (single-player) server** is a
Netty `LocalChannel`. Vanilla optimises this local path by **skipping packet framing**:

```java
// net.minecraft.network.ClientConnection
private static ChannelOutboundHandler getPrepender(boolean local) {
    return local ? new NoopOutboundHandler()   // NO length prefix
                 : new SizePrepender();          // real length prefix
}
private static ChannelInboundHandler getSplitter(PacketSizeLogger logger, boolean local) {
    return local ? /* no-op */ : new SplitterHandler(logger);
}
```

For local connections vanilla relies purely on `LocalChannel` message boundaries to
separate packets (one write == one read). Instrumenting `SizePrepender.encode`
confirmed it is **never called** on this connection — i.e. outgoing packets are not
length-prefixed.

In this dev/mod runtime those `LocalChannel` message boundaries get **coalesced**:
multiple packets arrive in a single `ByteBuf`. With no splitter to re-frame them,
`DecoderHandler` receives **multi-packet buffers**. Its `decode` fully reads the first
packet and then, finding unread bytes, throws
`"... was larger than I expected, found N bytes extra"` and drops the connection.

Evidence that the "extra" bytes are *following packets* (not mod tails):

| Packet (decoded) | Buffer held | Bytes read | Left over |
|---|---|---|---|
| `GameStateChangeS2CPacket` | 14 | 6 (correct) | 8 |
| `PlayerAbilitiesS2CPacket` | 12 | 10 (correct) | 2 |
| `HandshakeC2SPacket` | 49 | 23 (correct) | 26 |
| `BundleDelimiterS2CPacket` (**0-byte payload**) | 78 | 1 | **77** |

A zero-payload `BundleDelimiter` reporting 77 "extra" bytes can only mean the buffer
carries subsequent packets. Each packet decodes to exactly its correct size; the
remainder is always the *next* packet.

### Ruled out

The following were investigated and are **not** the cause:

- **Axiom** — reproduces with Axiom removed.
- **Multi-module `runAllModsClient` classpath** — reproduces in single-module `runClient`.
- **Divergent remapped Minecraft jars** — `DecoderHandler` is byte-identical across them.
- **owo-lib** — `PacketByteBufMixin` only adds endec helper methods; `ClientConnectionMixin`
  only adds a channel-tracking field. Neither touches framing/encoding.
- **Pipeline handlers `hackfix` / `outbound_config`** — these are *vanilla* handler names
  (`net.minecraft.network.ClientConnection` / `HandlerNames`), not mod-added.

---

## 3. Fix

`core/.../mixin/ClientConnectionFramingMixin.java` injects into
`ClientConnection.getPrepender` / `ClientConnection.getSplitter` and, for the local
case, returns the **real** `SizePrepender` / `SplitterHandler` instead of the no-op
handlers:

```java
@Inject(method = "getPrepender", at = @At("HEAD"), cancellable = true, require = 0)
private static void buildpali$forcePrepender(boolean local, CallbackInfoReturnable<ChannelOutboundHandler> cir) {
    if (local) cir.setReturnValue(new SizePrepender());
}

@Inject(method = "getSplitter", at = @At("HEAD"), cancellable = true, require = 0)
private static void buildpali$forceSplitter(PacketSizeLogger logger, boolean local,
                                            CallbackInfoReturnable<ChannelInboundHandler> cir) {
    if (local) cir.setReturnValue(new SplitterHandler(logger));
}
```

With length-prefix framing forced on local connections, every packet is prefixed on
send and re-framed one-by-one on receive, so `DecoderHandler` always sees exactly one
packet. Real network connections already use these handlers, so only the local path
changes.

### Defensive net: `DecoderHandlerMixin`

`DecoderHandlerMixin` is retained as a secondary safety net. If any residual
per-packet overflow ever reaches the decoder it forwards the decoded packet and
suppresses the disconnect instead of dropping the connection. With the framing fix in
place it should rarely, if ever, fire. (This mixin was previously regressed by commit
`3576c5e`, which reduced it to logging only; it has been restored to actually forward
the packet, cleaned of a UTF-8 BOM, and given `@Unique` fields.)

---

## 4. Verification

| Task | Result |
|---|---|
| `:core:mod-fabric-1_21_1:runClient` | **BUILD SUCCESSFUL** |
| `:core:mod-fabric-1_21_1:runAllModsClient` | **BUILD SUCCESSFUL** |
| `... larger than I expected` overflow warnings | **0** |
| `DecoderException` / error disconnects | **0** |
| GLFW `hs_err` crash files | **0** |
| Player join + in-world play (chat, Axiom, autosave) | ✅ works |
| Shutdown | graceful (all chunks saved, clean exit) |

---

## 5. Files

- `core/mod-fabric-1_21_1/src/main/java/.../mixin/ClientConnectionFramingMixin.java` — **new**, primary fix.
- `core/mod-fabric-1_21_1/src/main/java/.../mixin/DecoderHandlerMixin.java` — restored/hardened defensive net.
- `core/mod-fabric-1_21_1/src/main/resources/buildpali-core.mixins.json` — registers `ClientConnectionFramingMixin`.
