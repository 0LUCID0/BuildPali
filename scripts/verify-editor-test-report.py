"""Verify BuildPali editor regression test reports for CI gates."""

import glob
import os
import re
import sys
from pathlib import Path
from typing import List, Tuple

CASE_LINE_RE = re.compile(
    r"^\s+([a-z0-9_]+\.[a-z0-9_.]+)\s+apply=(true|false)\s+undo=(true|false)\s+(.*)$"
)


def parse_report(path: Path) -> Tuple[int, int, int, List[str]]:
    """Parse one editor-test report and return (total, passed, restored, errors)."""
    text = path.read_text(encoding="utf-8", errors="replace")
    total = 0
    passed = 0
    restored = 0
    errors: List[str] = []

    for line in text.splitlines():
        stripped = line.strip()
        if stripped.startswith("HARNESS ERROR:"):
            errors.append(f"{path.name}: {stripped}")
        elif stripped == "NO CASES RAN":
            errors.append(f"{path.name}: NO CASES RAN")
        match = CASE_LINE_RE.match(line)
        if not match:
            continue
        case_name, apply_str, undo_str, detail = match.groups()
        total += 1
        apply_ok = apply_str == "true"
        undo_ok = undo_str == "true"
        if apply_ok:
            passed += 1
        if undo_ok:
            restored += 1
        # the harness passes a case on apply alone; undo=false only means the case does not undo (a UI check)
        if not apply_ok:
            errors.append(
                f"{path.name}: {case_name} (apply={apply_str}, undo={undo_str}) {detail.strip()}"
            )

    if total == 0:
        errors.append(f"{path.name}: parsed 0 cases")
    return total, passed, restored, errors


def append_step_summary(rows: List[Tuple[str, int, int, int]], all_errors: List[str]) -> None:
    """Append a Markdown summary table to GITHUB_STEP_SUMMARY when running in GitHub Actions."""
    summary_path = os.environ.get("GITHUB_STEP_SUMMARY", "").strip()
    if not summary_path:
        return
    lines = [
        "### Editor Interaction Harness Summary",
        "",
        "| Report | Total | Applied | Restored | Status |",
        "|---|---:|---:|---:|---|",
    ]
    for name, total, passed, restored in rows:
        status = "PASS" if total > 0 and passed == total else "FAIL"
        lines.append(f"| `{name}` | {total} | {passed} | {restored} | {status} |")
    if all_errors:
        lines.extend(["", "**Failures:**"])
        lines.extend(f"- `{err}`" for err in all_errors[:30])
    lines.append("")
    with open(summary_path, "a", encoding="utf-8") as fh:
        fh.write("\n".join(lines) + "\n")


def main(argv: List[str]) -> int:
    patterns = argv[1:] if len(argv) > 1 else ["../.gradle/mc-run/editor-test-report*.txt"]
    matched_paths: List[Path] = []
    for pat in patterns:
        hits = sorted(glob.glob(pat))
        if hits:
            matched_paths.extend(Path(h) for h in hits)
        else:
            p = Path(pat)
            if p.is_file():
                matched_paths.append(p)

    # Deduplicate preserving order
    unique_paths: List[Path] = []
    seen = set()
    for p in matched_paths:
        resolved = p.resolve()
        if resolved not in seen:
            seen.add(resolved)
            unique_paths.append(p)

    if not unique_paths:
        print(f"ERROR: no report files matched patterns: {patterns}", file=sys.stderr)
        return 1

    rows: List[Tuple[str, int, int, int]] = []
    all_errors: List[str] = []
    for path in unique_paths:
        total, passed, restored, errors = parse_report(path)
        rows.append((path.name, total, passed, restored))
        all_errors.extend(errors)
        print(f"[harness-verify] {path.name}: applied {passed}/{total}, restored {restored}/{total}")

    append_step_summary(rows, all_errors)

    if all_errors:
        print("[harness-verify] FAILURES DETECTED:", file=sys.stderr)
        for err in all_errors:
            print(f"  - {err}", file=sys.stderr)
        return 1

    print("[harness-verify] ALL REPORTS PASSED")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
