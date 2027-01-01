"""CLI runner, incremental reverse-dependency discovery, baseline diffing, and reporting for BuildPali static audit."""

from __future__ import annotations

import argparse
import collections
import dataclasses
import json
import os
import subprocess
import sys
import time
import tracemalloc
from pathlib import Path
from typing import Any

import tree_sitter

from bp_audit_rules import (
    Finding,
    JAVA_LANGUAGE,
    ParsedFile,
    RULE_META,
    SEVERITY_ORDER,
    check_deep_rules,
    check_fast_rules,
    parse_java_file,
)


def discover_java_files(root: Path, roots: list[str]) -> list[Path]:
    out: list[Path] = []
    for r in roots:
        p = root / r
        if not p.exists():
            continue
        for dirpath, dirnames, filenames in os.walk(p):
            dirnames[:] = [d for d in dirnames if d not in ("build", ".gradle", "out", "bin", "graphify-out")]
            for fn in filenames:
                if fn.endswith(".java"):
                    out.append(Path(dirpath) / fn)
    out.sort()
    return out


def changed_files_with_reverse_deps(root: Path, base_ref: str, all_files: list[Path]) -> list[Path]:
    proc = subprocess.run(
        ["git", "diff", "--name-only", base_ref],
        cwd=root, capture_output=True, text=True, check=False,
    )
    changed_rel = {line.strip().replace("\\", "/") for line in proc.stdout.splitlines() if line.strip().endswith(".java")}
    # Also include untracked / staged changes
    proc2 = subprocess.run(
        ["git", "status", "--porcelain"],
        cwd=root, capture_output=True, text=True, check=False,
    )
    for line in proc2.stdout.splitlines():
        p = line[3:].strip().replace("\\", "/")
        if p.endswith(".java"):
            changed_rel.add(p)
    if not changed_rel:
        return []

    # Build lightweight reverse dependency map using graphify-out/graph.json if present, else simple class-name import scan
    rev_deps: dict[str, set[str]] = collections.defaultdict(set)
    graph_path = root / "graphify-out" / "graph.json"
    if graph_path.exists():
        try:
            g = json.loads(graph_path.read_text(encoding="utf-8"))
            id_to_file: dict[str, str] = {}
            for node in g.get("nodes", []):
                sf = node.get("source_file", "")
                if sf:
                    id_to_file[node["id"]] = sf.replace("\\", "/")
            for edge in g.get("links", g.get("edges", [])):
                s = id_to_file.get(edge.get("source", ""))
                t = id_to_file.get(edge.get("target", ""))
                if s and t and s != t:
                    rev_deps[t].add(s)
        except Exception as exc:
            print(f"bp_audit: warning: could not read {graph_path}: {exc}", file=sys.stderr)

    selected_rel = set(changed_rel)
    for rel in list(changed_rel):
        selected_rel.update(rev_deps.get(rel, ()))
    by_rel = {p.relative_to(root).as_posix(): p for p in all_files}
    return sorted([by_rel[r] for r in selected_rel if r in by_rel])


def group_findings(findings: list[Finding]) -> list[dict[str, Any]]:
    buckets: dict[str, list[Finding]] = collections.defaultdict(list)
    for f in findings:
        buckets[f.group_key].append(f)
    groups = []
    for gk, items in buckets.items():
        items.sort(key=lambda x: (SEVERITY_ORDER.get(x.severity, 9), x.file, x.line))
        top = items[0]
        groups.append({
            "group_key": gk,
            "rule_id": top.rule_id,
            "severity": top.severity,
            "confidence": top.confidence,
            "count": len(items),
            "new_count": sum(1 for i in items if i.status == "new"),
            "sample": dataclasses.asdict(top),
            "locations": [{"file": i.file, "line": i.line, "symbol": i.symbol, "status": i.status, "message": i.message} for i in items],
        })
    groups.sort(key=lambda g: (SEVERITY_ORDER.get(g["severity"], 9), g["rule_id"], -g["count"], g["group_key"]))
    return groups


def render_markdown(report: dict[str, Any]) -> str:
    m = report["metrics"]
    counts = report["summary"]["by_severity"]
    lines = [
        "# BuildPali Static Audit Report",
        "",
        f"- **Mode**: `{m['mode']}` · **Tier**: `{m['tier']}` · **Files scanned**: `{m['files_scanned']}` (`{m['prod_files']}` prod, `{m['test_files']}` test)",
        f"- **Elapsed**: `{m['total_ms']:.1f} ms` (parse `{m['parse_ms']:.1f} ms`, fast `{m['fast_ms']:.1f} ms`, deep `{m['deep_ms']:.1f} ms`) · **Peak memory**: `{m['peak_memory_mb']:.2f} MiB`",
        f"- **Findings**: total `{report['summary']['total_findings']}` (new `{report['summary']['new_findings']}`, baseline `{report['summary']['baseline_findings']}`), grouped `{report['summary']['grouped_count']}`",
        f"- **By severity**: P0=`{counts.get('P0', 0)}` · P1=`{counts.get('P1', 0)}` · P2=`{counts.get('P2', 0)}` · P3=`{counts.get('P3', 0)}`",
        "",
        "## Findings by Rule",
        "",
        "| Rule | Severity | Findings | Groups | Description |",
        "|---|---|---:|---:|---|",
    ]
    by_rule = report["summary"]["by_rule"]
    for rid, rinfo in sorted(by_rule.items(), key=lambda kv: (SEVERITY_ORDER.get(RULE_META[kv[0]]["severity"], 9), kv[0])):
        lines.append(f"| `{rid}` | {RULE_META[rid]['severity']} | {rinfo['findings']} | {rinfo['groups']} | {RULE_META[rid]['title']} |")
    lines.append("")
    lines.append("## Grouped Findings")
    lines.append("")
    for g in report["groups"]:
        s = g["sample"]
        lines.append(f"### [{g['severity']} / {g['confidence']}] `{g['rule_id']}` — `{s['symbol']}` ({g['count']}x, new={g['new_count']})")
        lines.append(f"- {s['message']}")
        for loc in g["locations"][:10]:
            lines.append(f"  - `{loc['file']}:{loc['line']}` (`{loc['symbol']}`) [{loc['status']}]")
        if len(g["locations"]) > 10:
            lines.append(f"  - ... and {len(g['locations']) - 10} more")
        lines.append("")
    return "\n".join(lines)


def run_audit(
    root: Path,
    roots: list[str] | None = None,
    mode: str = "full",
    base_ref: str = "HEAD",
    tier: str = "all",
    enable: set[str] | None = None,
    disable: set[str] | None = None,
    baseline_path: Path | None = None,
) -> dict[str, Any]:
    tracemalloc.start()
    t0 = time.perf_counter()

    enabled = set(enable) if enable else set(RULE_META.keys())
    if disable:
        enabled -= disable
    if tier == "fast":
        enabled = {r for r in enabled if RULE_META[r]["tier"] == "fast"}
    elif tier == "deep":
        enabled = {r for r in enabled if RULE_META[r]["tier"] == "deep"}

    scan_roots = roots or ["api", "core", "gui", "terrain", "3dio", "ai"]
    all_files = discover_java_files(root, scan_roots)
    target_files = changed_files_with_reverse_deps(root, base_ref, all_files) if mode == "incremental" else all_files

    parser = tree_sitter.Parser(JAVA_LANGUAGE)
    t_parse0 = time.perf_counter()
    parsed = [parse_java_file(root, p, parser) for p in target_files]
    t_parse1 = time.perf_counter()

    fast_enabled = {r for r in enabled if RULE_META[r]["tier"] == "fast"}
    deep_enabled = {r for r in enabled if RULE_META[r]["tier"] == "deep"}

    t_fast0 = time.perf_counter()
    findings: list[Finding] = []
    if fast_enabled:
        for pf in parsed:
            findings.extend(check_fast_rules(pf, fast_enabled))
    t_fast1 = time.perf_counter()

    t_deep0 = time.perf_counter()
    if deep_enabled:
        findings.extend(check_deep_rules(parsed, deep_enabled))
    t_deep1 = time.perf_counter()

    baseline_fps: set[str] = set()
    if baseline_path and baseline_path.exists():
        bdata = json.loads(baseline_path.read_text(encoding="utf-8"))
        baseline_fps = set(bdata.get("fingerprints", []))

    tagged: list[Finding] = []
    for f in findings:
        st = "existing" if f.fingerprint() in baseline_fps else "new"
        tagged.append(dataclasses.replace(f, status=st))

    tagged.sort(key=lambda x: (SEVERITY_ORDER.get(x.severity, 9), x.rule_id, x.file, x.line))
    groups = group_findings(tagged)

    current_mem, peak_mem = tracemalloc.get_traced_memory()
    tracemalloc.stop()
    t1 = time.perf_counter()

    by_sev: dict[str, int] = collections.Counter(f.severity for f in tagged)
    by_rule: dict[str, dict[str, int]] = {}
    for f in tagged:
        by_rule.setdefault(f.rule_id, {"findings": 0, "groups": 0})["findings"] += 1
    for g in groups:
        by_rule.setdefault(g["rule_id"], {"findings": 0, "groups": 0})["groups"] += 1

    return {
        "metrics": {
            "mode": mode,
            "tier": tier,
            "files_scanned": len(parsed),
            "prod_files": sum(1 for p in parsed if not p.is_test),
            "test_files": sum(1 for p in parsed if p.is_test),
            "parse_ms": (t_parse1 - t_parse0) * 1000.0,
            "fast_ms": (t_fast1 - t_fast0) * 1000.0,
            "deep_ms": (t_deep1 - t_deep0) * 1000.0,
            "total_ms": (t1 - t0) * 1000.0,
            "peak_memory_mb": peak_mem / (1024 * 1024),
        },
        "summary": {
            "total_findings": len(tagged),
            "new_findings": sum(1 for f in tagged if f.status == "new"),
            "baseline_findings": sum(1 for f in tagged if f.status == "existing"),
            "grouped_count": len(groups),
            "by_severity": dict(by_sev),
            "by_rule": by_rule,
        },
        "groups": groups,
        "findings": [dataclasses.asdict(f) | {"fingerprint": f.fingerprint()} for f in tagged],
    }


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description="BuildPali AST & dependency-graph static analyzer")
    ap.add_argument("--root", default=".", help="Repository root path")
    ap.add_argument("--roots", nargs="+", default=["api", "core", "gui", "terrain", "3dio", "ai"])
    ap.add_argument("--mode", choices=["full", "incremental"], default="full")
    ap.add_argument("--base", default="HEAD", help="Git base ref for incremental mode")
    ap.add_argument("--tier", choices=["fast", "deep", "all"], default="all")
    ap.add_argument("--enable", help="Comma-separated rule IDs to enable")
    ap.add_argument("--disable", help="Comma-separated rule IDs to disable")
    ap.add_argument("--baseline", help="Baseline JSON path for separating existing vs new findings")
    ap.add_argument("--write-baseline", help="Write current finding fingerprints to baseline JSON")
    ap.add_argument("--json", dest="json_out", help="Write full JSON report to path")
    ap.add_argument("--md", dest="md_out", help="Write Markdown summary report to path")
    ap.add_argument("--list-rules", action="store_true", help="List available rules and exit")
    ap.add_argument("--fail-on-new", choices=["P0", "P1", "P2", "P3"], help="Exit non-zero if new findings at or above severity")
    args = ap.parse_args(argv)

    if args.list_rules:
        for rid, meta in sorted(RULE_META.items()):
            print(f"{rid:14s} [{meta['tier']:4s}] {meta['severity']} ({meta['confidence']:9s}) - {meta['title']}")
        return 0

    enable = {r.strip() for r in args.enable.split(",") if r.strip()} if args.enable else None
    disable = {r.strip() for r in args.disable.split(",") if r.strip()} if args.disable else None
    report = run_audit(
        root=Path(args.root).resolve(),
        roots=args.roots,
        mode=args.mode,
        base_ref=args.base,
        tier=args.tier,
        enable=enable,
        disable=disable,
        baseline_path=Path(args.baseline) if args.baseline else None,
    )

    if args.write_baseline:
        fps = sorted({f["fingerprint"] for f in report["findings"]})
        Path(args.write_baseline).write_text(json.dumps({"fingerprints": fps}, indent=2), encoding="utf-8")
    if args.json_out:
        Path(args.json_out).parent.mkdir(parents=True, exist_ok=True)
        Path(args.json_out).write_text(json.dumps(report, indent=2), encoding="utf-8")
    if args.md_out:
        Path(args.md_out).parent.mkdir(parents=True, exist_ok=True)
        Path(args.md_out).write_text(render_markdown(report), encoding="utf-8")

    m = report["metrics"]
    s = report["summary"]
    print(
        f"bp_audit ({m['mode']}/{m['tier']}): scanned {m['files_scanned']} files ({m['prod_files']} prod) "
        f"in {m['total_ms']:.1f} ms (peak {m['peak_memory_mb']:.2f} MiB) -> "
        f"{s['total_findings']} findings ({s['new_findings']} new, {s['grouped_count']} groups) "
        f"P0={s['by_severity'].get('P0', 0)} P1={s['by_severity'].get('P1', 0)} "
        f"P2={s['by_severity'].get('P2', 0)} P3={s['by_severity'].get('P3', 0)}"
    )

    if args.fail_on_new:
        thresh = SEVERITY_ORDER[args.fail_on_new]
        bad = [f for f in report["findings"] if f["status"] == "new" and SEVERITY_ORDER[f["severity"]] <= thresh]
        if bad:
            return 2
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
