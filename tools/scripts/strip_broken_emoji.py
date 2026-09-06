#!/usr/bin/env python3
"""Remove Minecraft-unrenderable glyphs from GUI Java source.

Rules:
- Drop astral-plane codepoints (> U+FFFF): color emoji Minecraft cannot render
  (shown as tofu). After an astral char, also drop a following VS16 (U+FE0F)
  and a single following space, so labels don't keep an awkward leading gap
  (e.g. astral + VS16 + " Blender" -> "Blender").
- Drop standalone U+FE0F (VS16) presentation selectors — leaves the preceding
  BMP symbol (e.g. U+2328 keyboard), which Minecraft renders as a glyph.

Only characters are removed; newlines are preserved exactly (files read/written
with newline='' so CRLF/LF style is untouched). BOM-free UTF-8 output.
"""
import sys
import pathlib

VS16 = 0xFE0F


def transform(text: str) -> str:
    out = []
    i = 0
    n = len(text)
    while i < n:
        cp = ord(text[i])
        if cp > 0xFFFF:  # astral emoji -> drop it (+ trailing VS16 + one space)
            i += 1
            if i < n and ord(text[i]) == VS16:
                i += 1
            if i < n and text[i] == ' ':
                i += 1
            continue
        if cp == VS16:  # standalone VS16 after a BMP symbol -> drop selector only
            i += 1
            continue
        out.append(text[i])
        i += 1
    return ''.join(out)


def main():
    root = pathlib.Path(sys.argv[1])
    changed = 0
    for path in root.rglob('*.java'):
        with open(path, 'r', encoding='utf-8', newline='') as fh:
            raw = fh.read()
        new = transform(raw)
        if new != raw:
            with open(path, 'w', encoding='utf-8', newline='') as fh:
                fh.write(new)
            changed += 1
            print(f"updated: {path}")
    print(f"total changed: {changed}")


if __name__ == '__main__':
    main()
