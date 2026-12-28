"""Counts the tasks BuildPali wins or ties against FAWE from result files; a tie has to be measured, not assumed.

Usage: score_vs_fawe.py FAWE.json[,FAWE2.json] NAME=BP.json[,BP2.json] ...
"""
import json
import math
import re
import statistics
import sys

# How sure a difference has to be: one-in-twenty odds that the same speed would look this different.
SURE = 1.96
# Too few runs to tell anything apart.
MIN_RUNS = 4
# A tie with a median this much slower is a loss the runs were too few or too uneven to show: measure it again.
TIE_LIMIT = 1.10


def rank_z(a: list, b: list) -> float:
    """Mann-Whitney z: below 0 when a tends to be smaller. Uses order only, so one slow outlier cannot decide it."""
    ordered = sorted((v, side) for side, values in enumerate((a, b)) for v in values)
    ranks, i = [0.0, 0.0], 0
    ties = 0
    while i < len(ordered):
        j = i
        while j < len(ordered) and ordered[j][0] == ordered[i][0]:
            j += 1
        for k in range(i, j):
            ranks[ordered[k][1]] += (i + j + 1) / 2
        ties += (j - i) ** 3 - (j - i)
        i = j
    n, m = len(a), len(b)
    total = n + m
    spread = n * m / 12 * ((total + 1) - ties / (total * (total - 1)))
    return 0.0 if spread <= 0 else (ranks[0] - n * (total + 1) / 2) / math.sqrt(spread)


def verdict(bp: list, fawe: list) -> str:
    """win, tie, loss, or unsure (more runs needed) for lower-is-better values."""
    if min(len(bp), len(fawe)) < MIN_RUNS:
        return "unsure"
    z = rank_z(bp, fawe)
    if abs(z) >= SURE:
        return "win" if z < 0 else "loss"
    return "tie" if statistics.median(bp) <= statistics.median(fawe) * TIE_LIMIT else "unsure"


def task_verdict(bp_rows: list, fawe_rows: list):
    """(overall, all changes, blocks alone). A win needs correct blocks and must not come from light alone."""
    total = verdict([r["settledMs"] for r in bp_rows], [r["settledMs"] for r in fawe_rows])
    both = bp_rows + fawe_rows
    blocks = total
    if all(r["seenBlocksMs"] >= 0 for r in both):
        blocks = verdict([r["seenBlocksMs"] for r in bp_rows], [r["seenBlocksMs"] for r in fawe_rows])
    if any(r["wrong"] for r in bp_rows):
        return "loss", total, blocks
    if total == "win" and blocks == "loss":
        return "tie", total, blocks
    return total, total, blocks


def load(paths: str) -> dict:
    tasks = {}
    for path in paths.split(","):
        with open(path, encoding="utf8") as f:
            for row in json.load(f)["rows"]:
                if "clock" not in row:
                    sys.exit(f"{path}: measured with the old clock; results of the two clocks cannot be compared")
                # repeated positions of one task (#1..#n) are one task
                tasks.setdefault(re.sub(r" #\d+$", "", row["step"]), []).append(row)
    return tasks


def main(argv: list):
    fawe = load(argv[0])
    for arg in argv[1:]:
        name, paths = arg.split("=", 1)
        counts = {"win": 0, "tie": 0, "unsure": 0, "loss": 0}
        print(f"\n{name}")
        for task, rows in load(paths).items():
            if task not in fawe:
                continue
            result, total, blocks = task_verdict(rows, fawe[task])
            counts[result] += 1
            med = lambda group, key: statistics.median(r[key] for r in group)
            print(f"  {task:<30} {result:<6} all {med(rows, 'settledMs'):6.0f} / {med(fawe[task], 'settledMs'):6.0f} ms ({total})"
                  f"  blocks {med(rows, 'seenBlocksMs'):6.0f} / {med(fawe[task], 'seenBlocksMs'):6.0f} ms ({blocks})"
                  f"  n={len(rows)}/{len(fawe[task])}")
        met = counts["win"] + counts["tie"]
        print(f"  met {met}/{sum(counts.values())} ({counts['win']} wins, {counts['tie']} ties), "
              f"{counts['unsure']} to measure again, {counts['loss']} losses")


def _self_test():
    row = lambda ms, blocks=None, wrong=0: {"settledMs": ms, "seenBlocksMs": ms if blocks is None else blocks, "wrong": wrong}
    slow, fast = [100, 104, 98, 110, 102, 107], [60, 63, 58, 70, 61, 66]
    assert verdict(fast, slow) == "win" and verdict(slow, fast) == "loss"
    assert verdict(slow, [101, 103, 99, 109, 105, 100]) == "tie", "same speed"
    assert verdict(fast[:3], slow[:3]) == "unsure", "too few runs"
    assert verdict([60, 90, 130, 160, 170, 180], [70, 80, 100, 110, 120, 190]) == "unsure", "slower, but too uneven to say"
    assert verdict([50] * 6, [50] * 6) == "tie"
    assert task_verdict([row(v) for v in fast], [row(v) for v in slow])[0] == "win"
    assert task_verdict([row(v, wrong=1) for v in fast], [row(v) for v in slow])[0] == "loss", "wrong blocks never win"
    assert task_verdict([row(v, v) for v in fast], [row(v, 30) for v in slow])[0] == "tie", "faster only through light"
    print("score_vs_fawe self-test OK")


if __name__ == "__main__":
    if "--self-test" in sys.argv:
        _self_test()
    else:
        main(sys.argv[1:])
