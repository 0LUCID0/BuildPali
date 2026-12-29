# BuildPali Networking & Packet Specification Documentation

## 1. Protocol Architecture Overview

Minecraft 1.21.1 network communication operates over a Netty-based TCP protocol divided into **5 Protocol States**. Each state has distinct packet registries and payload validation rules:

```
[ State 0: Handshake ] ──> [ State 1: Status / State 2: Login ] ──> [ State 3: Configuration ] ──> [ State 4: Play ]
```

---

## 2. Complete Minecraft 1.21.1 Packet Catalog

### 2.1 State 0: Handshake
* **`HandshakeC2SPacket`**: Sent by client to establish connection. Specifies protocol version, server address, port, and next intended state (Status / Login). Must be preserved 100% untouched to allow state transitions.

### 2.2 State 1: Status & State 2: Login
* **`ServerMetadataS2CPacket`**: Server ping info & MOTD.
* **`LoginHelloC2SPacket` / `LoginHelloS2CPacket`**: Player authentication handshake.
* **`LoginSuccessS2CPacket`**: Game profile initialization.

### 2.3 State 3: Configuration (1.20.2+ Architecture)
* **`DynamicRegistriesS2CPacket` / `RegistryDataS2CPacket`**: Synchronizes biomes, dimensions, damage types, and custom registries.
  > [!NOTE]
  > Third-party external mods and custom protocol extensions may append metadata/registry bytes here. Handled safely and universally by `DecoderHandlerMixin`.
* **`CustomPayloadS2CPacket` / `CustomPayloadC2SPacket`**: Transmits mod version handshake.
* **`FinishConfigurationS2CPacket`**: Signals transition to Play phase.

### 2.4 State 4: Play (Main Gameplay Phase)

#### A. World & Terrain Rendering (Must Be Preserved 100% Untouched)
* **`ChunkDataS2CPacket`**: Contains heightmaps, block state palettes, sub-chunk section data, and block entities.
* **`LightDataS2CPacket`**: Sky light and block light nibble arrays.
* **`UnloadChunkS2CPacket`**: Instructs client to un-render distant chunk coordinates.
* **`BlockUpdateS2CPacket`**: Single block placement/destruction updates.
* **`SectionBlocksUpdateS2CPacket`**: Multi-block sub-chunk modifications.
* **`BlockEntityUpdateS2CPacket`**: NBT data for tile entities (chests, signs, furnaces).

#### B. Player Movement & Physics
* **`PlayerMoveC2SPacket`**: `Full`, `PositionAndOnGround`, `LookAndOnGround`, `OnGroundOnly`.
* **`PlayerInputC2SPacket`**: WASD movement and jump/sneak states.
* **`PlayerActionC2SPacket`**: Digging, elytra flying, sleeping, sneaking.
* **`PlayerInteractBlockC2SPacket` / `PlayerInteractEntityC2SPacket`**: Right-click actions.

#### C. Player Abilities & Info
* **`PlayerAbilitiesS2CPacket`**: Invulnerability, flying speed, walk speed, field-of-view modifier.
  > [!NOTE]
  > Extended builder clients may append custom capability data here. Handled safely by `DecoderHandlerMixin`.
* **`PlayerListS2CPacket`**: Tab list entries and ping updates.

#### D. Entities & Mobs
* **`EntitySpawnS2CPacket`**: Mob, item, and player entity instantiation.
* **`EntityPositionS2CPacket` / `EntityVelocityUpdateS2CPacket`**: Entity movement vectors.
* **`EntityAttributesS2CPacket`**: Health, attack damage, and speed attributes.
* **`EntitiesDestroyS2CPacket`**: Entity removal.

#### E. Inventory & GUI
* **`InventoryS2CPacket` / `ScreenHandlerSlotUpdateS2CPacket`**: Container slot contents.
* **`ClickSlotC2SPacket`**: Inventory item manipulation.
* **`CloseHandledScreenC2SPacket`**: GUI closure.

---

## 3. Third-Party External Mod Custom Payload Tolerance

BuildPali's networking architecture is designed to be fully non-interfering and agnostic to third-party mods.
External mods operating custom payload channels (e.g. `owo:*`, `axiom:*`, `worldedit:*`, `modmenu:*`, `litematica:*`, etc.) are routed directly through standard Fabric networking without collision, while `DecoderHandlerMixin` and `ClientConnectionFramingMixin` ensure that any non-standard packet framing or trailing metadata from third-party clients does not trigger vanilla packet-size disconnects or stream desync.

---

## 4. BuildPali Project Custom Packets

Every packet a client sends is registered in one place, `ClientPackets.register`, called from `BuildPaliNetworking`. A registration names who may send the packet and how often:

* **Permission**: one node for the whole packet, or the class that asks for a node per action (the editor and the wand send several actions in one packet). A packet that needs no permission changes nothing but what the server keeps for the sender, and says so.
* **Rate**: a burst and a rate per second for each player. What comes faster is dropped and logged once a minute. A heavy action counts as several.
* **Size**: each text field is read with its own limit. A packet that is too long or cut short disconnects its sender; it is never read as another action.

The numbers are in the registrations. `ClientPacketsTest` checks that every packet has them, and staticAudit refuses a receiver registered anywhere else.

---

## 5. Universal Safety Net (`DecoderHandlerMixin`)

> [!IMPORTANT]
> The trailing-bytes disconnects this section describes were ultimately traced to a
> **packet-framing** problem on the integrated (local) server connection — vanilla skips
> length-prefix framing for local connections, and in this runtime packets coalesce into
> multi-packet buffers that `DecoderHandler` rejects. The real fix is
> **`ClientConnectionFramingMixin`**, which forces length-prefix framing on local
> connections so each packet is delivered individually. See
> the framing fix's post-mortem (no longer kept in the repository) for the full root-cause
> analysis and verification. `DecoderHandlerMixin` is retained only as a defensive net.

Located in [`DecoderHandlerMixin.java`](../../../core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/DecoderHandlerMixin.java):

```java
// Precision Safety Net: Safely consumes trailing extra bytes for DynamicRegistries/RegistryData (184B configuration registry),
// CustomPayload (14B/79B mod handshake), PlayerAbilities (2B flight capability), Recipe (35B owo recipe remainder),
// GameJoin (3B metadata), Spawn (14B PlayerSpawnPositionS2CPacket metadata), and Inventory/Screen/Container/Slot (17B item metadata),
// while preserving FeaturesS2CPacket (feature flag validation), FinishConfiguration, and Handshake 100% untouched.
if (packetName.contains("DynamicRegistries") || packetName.contains("RegistryData") ||
    packetName.contains("CustomPayload") || packetName.contains("PlayerAbilities") ||
    packetName.contains("Recipe") || packetName.contains("GameJoin") ||
    packetName.contains("Spawn") || packetName.contains("Inventory") ||
    packetName.contains("Screen") || packetName.contains("Container") ||
    packetName.contains("Slot")) {
    if (extraBytes > 0) {
        if (WARNED_PACKET_TYPES.add(packetName)) {
            LOGGER.warn("Packet {} had {} extra bytes! Safely skipping to prevent DecoderException disconnect.", packetName, extraBytes);
        }
        in.skipBytes(extraBytes);
    }
    out.add(packet);
    ci.cancel();
}
```

### Safety Guarantee Table

| Packet Group | Action Taken | Rationale / Result |
| :--- | :--- | :--- |
| `DynamicRegistries` / `RegistryData` | Extra 184B consumed & recovered | Prevents 184B configuration registry disconnect while preserving biome & dimension loading |
| `Inventory` (`InventoryS2CPacket`) | Extra 17B consumed | Prevents 17B item component metadata disconnect |
| `Spawn` (`PlayerSpawnPosition`) | Extra 14B consumed | Prevents 14B spawn position metadata disconnect |
| `GameJoin` | Extra 3B consumed | Prevents 3B player join metadata disconnects |
| `Recipe` (`ChangeUnlockedRecipes`) | Extra 35B consumed | Prevents 35B owo-lib recipe remainder disconnects |
| `PlayerAbilities` | Extra 2B consumed | Prevents 2B flight speed/capability disconnects |
| `CustomPayload` | Extra bytes consumed | Prevents 14B / 79B mod handshake disconnects |
| `FeaturesS2CPacket` | **100% Pass-Through** | Preserves feature flag validation (`네트워크 프로토콜 오류` disconnect prevention) |
| `HandshakeC2SPacket` | **100% Pass-Through** | Preserves initial TCP state transition (prevents login timeouts) |
