#!/usr/bin/env python3
"""Stack 'label + combobox/wide-button' rows vertically on narrow settings panels.

On small screens an inline [label][combobox] row overflows/overlaps because owo's
expand does not lay a single control out beside a content label reliably. Stacking
the label above a full-width control removes overlap and right-overflow.

For each settings panel:
- Find rows that contain `<row>.child(w(createCombobox(...)))` and flip that row's
  declaration `FlowLayout <row> = Containers.horizontalFlow(` -> `verticalFlow(`.
- Set combobox buttons to fill(100) width.
- Building's inline gizmo/overlap buttons: flip their rows too and fill(100).
Files are read/written with newline='' to preserve CRLF.
"""
import re
import sys
import pathlib

PANELS = [
    "AiAgentSettingsPanel", "BuildingSettingsPanel", "CameraSettingsPanel",
    "Models3DioSettingsPanel", "PerformanceSettingsPanel", "TerrainSettingsPanel",
]


def read(p):
    with open(p, "r", encoding="utf-8", newline="") as fh:
        return fh.read()


def write(p, s):
    with open(p, "w", encoding="utf-8", newline="") as fh:
        fh.write(s)


def main():
    root = pathlib.Path(sys.argv[1])
    for name in PANELS:
        p = root / (name + ".java")
        t = read(p)
        # combobox width -> fill(100)
        t = t.replace("size(btn, Sizing.expand(), Sizing.fixed(20));",
                      "size(btn, Sizing.fill(100), Sizing.fixed(20));")
        # find row vars that host a combobox
        rows = set(re.findall(r"(\w+)\.child\(w\(createCombobox", t))
        for r in rows:
            t = t.replace(
                f"FlowLayout {r} = Containers.horizontalFlow(",
                f"FlowLayout {r} = Containers.verticalFlow(")
        write(p, t)
        print(f"{name}: rows stacked = {sorted(rows)}")

    # Building inline buttons
    p = root / "BuildingSettingsPanel.java"
    t = read(p)
    t = t.replace("size(gizmoStyleBtn, Sizing.expand(), Sizing.fixed(20));",
                  "size(gizmoStyleBtn, Sizing.fill(100), Sizing.fixed(20));")
    t = t.replace("size(overlapPolicyBtn, Sizing.expand(), Sizing.fixed(20));",
                  "size(overlapPolicyBtn, Sizing.fill(100), Sizing.fixed(20));")
    t = t.replace("FlowLayout gizmoStyleRow = Containers.horizontalFlow(",
                  "FlowLayout gizmoStyleRow = Containers.verticalFlow(")
    t = t.replace("FlowLayout overlapRow = Containers.horizontalFlow(",
                  "FlowLayout overlapRow = Containers.verticalFlow(")
    write(p, t)
    print("BuildingSettingsPanel: gizmoStyleRow, overlapRow stacked")


if __name__ == "__main__":
    main()
