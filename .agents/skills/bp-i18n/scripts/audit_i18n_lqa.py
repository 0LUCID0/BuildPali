#!/usr/bin/env python3
"""BuildPali Korean LQA (Localization Quality Assurance) audit across all modules."""

import json
import pathlib
import re
from collections import defaultdict

ROOT = pathlib.Path(__file__).resolve().parents[4]
LANG_GLOB = "*/mod-fabric-1_21_1/src/main/resources/assets/*/lang/en_us.json"

FORBIDDEN_TERMS = [
    ("그레이디언트", "그라데이션"),
    ("스포이드", "스포이트"),
    ("미리 보기", "미리보기"),
    ("객체", "오브젝트"),
    ("모르는 ", "알 수 없는 "),
    ("지점 1", "Pos1"),
    ("지점 2", "Pos2"),
]

MECHANICAL_JOSA_RE = re.compile(r"(을\(를\)|이\(가\)|은\(는\)|\(으\)로|와\(과\))")
PASSIVE_TOAST_RE = re.compile(r"(되었습니다|했습니다|하세요)\.?$")

# English words that legitimately translate differently by UI/domain context
CONTEXT_DEPENDENT_EN = {
    "Clear", "Selection", "All", "Place", "Remove", "Settings", "Jungle",
    "Paint", "Cold", "Water", "Line", "Raise", "Lower", "Snow", "Depth",
    "Delete", "Global", "Command", "Shape",
}


def main():
    modules = {}
    for p in sorted(ROOT.glob(LANG_GLOB)):
        mod = p.parts[len(ROOT.parts)]
        ko_p = p.with_name("ko_kr.json")
        if ko_p.exists():
            en = json.loads(p.read_text(encoding="utf-8"))
            ko = json.loads(ko_p.read_text(encoding="utf-8"))
            modules[mod] = (en, ko)

    print("# BuildPali Korean LQA Audit\n")

    # 1. Forbidden / Drifted Terminology
    term_hits = []
    for mod, (_, ko) in modules.items():
        for k, v in ko.items():
            for bad, good in FORBIDDEN_TERMS:
                if bad in v:
                    term_hits.append((mod, k, bad, good, v))
    print(f"## 1. Terminology Violations: {len(term_hits)}")
    for mod, k, bad, good, v in term_hits[:20]:
        print(f"- `{mod}:{k}`: `{bad}` -> `{good}` (`{v}`)")

    # 2. Mechanical Postpositions
    josa_hits = []
    for mod, (_, ko) in modules.items():
        for k, v in ko.items():
            if MECHANICAL_JOSA_RE.search(v):
                josa_hits.append((mod, k, v))
    print(f"\n## 2. Mechanical Josa (`을(를)`, `(으)로` etc.): {len(josa_hits)}")
    for mod, k, v in josa_hits[:20]:
        print(f"- `{mod}:{k}`: `{v}`")

    # 3. Leading/Trailing Space Mismatches
    space_hits = []
    for mod, (en, ko) in modules.items():
        for k, ev in en.items():
            if k.startswith("_") or k not in ko:
                continue
            kv = ko[k]
            if (ev.startswith(" ") != kv.startswith(" ")) or (ev.endswith(" ") != kv.endswith(" ")):
                space_hits.append((mod, k, ev, kv))
    print(f"\n## 3. Leading/Trailing Space Mismatches: {len(space_hits)}")
    for mod, k, ev, kv in space_hits[:20]:
        print(f"- `{mod}:{k}`: EN={ev!r} vs KO={kv!r}")

    # 4. Strict Same-EN -> Different-KO Conflicts
    same_en = defaultdict(lambda: defaultdict(list))
    for mod, (en, ko) in modules.items():
        for k, ev in en.items():
            if k.startswith("_") or k not in ko:
                continue
            same_en[ev][ko[k]].append(f"{mod}:{k}")

    strict_conflicts = [
        (ev, dict(kvs))
        for ev, kvs in same_en.items()
        if len(kvs) > 1 and ev not in CONTEXT_DEPENDENT_EN
    ]
    print(f"\n## 4. Strict Same-EN -> Different-KO Conflicts: {len(strict_conflicts)}")
    for ev, kvs in sorted(strict_conflicts)[:25]:
        detail = " | ".join(f"`{kv}` ({len(ks)})" for kv, ks in sorted(kvs.items()))
        print(f"- {ev!r} -> {detail}")

    # 5. Verbose Toast Endings (advisory for minimalist tone)
    verbose_toasts = []
    if "gui" in modules:
        _, gko = modules["gui"]
        for k, v in gko.items():
            if k.startswith("gui.toast.") and PASSIVE_TOAST_RE.search(v):
                verbose_toasts.append((k, v))
    print(f"\n## 5. Advisory: Verbose `gui.toast.*` Endings (~했습니다/하세요): {len(verbose_toasts)}")
    for k, v in verbose_toasts[:15]:
        print(f"- `{k}`: `{v}`")


if __name__ == "__main__":
    main()
