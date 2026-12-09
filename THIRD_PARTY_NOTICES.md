# Third-party libraries bundled in the BuildPali jars and their licenses

BuildPali is licensed under the GNU Lesser General Public License v3.0 (`LICENSE`, which builds on the GNU GPL v3.0 in `COPYING`), except the `api` module, which is MIT (`api/LICENSE`). Copyright (c) 2026 0LUCID0.

The release jars nest these libraries unmodified. Each is MIT licensed and keeps its own copyright notice (inside its nested jar); versions are in `gradle.properties` and the module build files.

| Library | Nested in | License | Source |
|---|---|---|---|
| Java-WebSocket (`org.java-websocket:Java-WebSocket`) | core | MIT | https://github.com/TooTallNate/Java-WebSocket |
| fabric-permissions-api (`me.lucko:fabric-permissions-api`) | core | MIT | https://github.com/lucko/fabric-permissions-api |
| Common Protection API (`eu.pb4:common-protection-api`) | core | MIT | https://github.com/Patbox/common-protection-api |
| imgui-java (`io.github.spair:imgui-java-*`, with Dear ImGui) | gui | MIT (imgui-java and Dear ImGui) | https://github.com/SpaiR/imgui-java |

Minecraft, Fabric Loader and Fabric API are not bundled; they are installed separately under their own terms.
