# Large Edit Benchmark on a Dedicated Server

Comparisons for single changes and older records are in the [archive](../BENCHMARK_ARCHIVE.md) (in Korean).

## How it is measured

- **Environment**: Java 21, the version Minecraft 1.21.1 is made for. The same machine can vary by more than 30% within an hour, so decisions are based only on runs that alternated in the same period.
- **World**: a copy of a prepared world. Before it is saved, we wait until flowing water has stopped. On both servers `randomTickSpeed` is 0, lava within 11 chunks of the player is turned solid, and autosave is off while measuring.
- **Sets of tasks**: box edits in the air above the terrain (`all`, `small`, `large`), edits inside the terrain (`work`) and mixed everyday edits (`real`).
- **Order**: every task runs once without being recorded to warm up (`--discard-first`, on by default; not for `unloaded` pairs, which need their chunks to stay unloaded). The order of tasks, and which engine goes first, changes each round (`--rotate`).

## When an edit is finished, and who wins

**A connected client decides when an edit is finished.** The time runs from sending the command until the last packet arrives that changes a block in the edited box or the light around it. For FAWE and Paper we use only public commands and APIs and do not ask about internal state.

- Packets that repeat what the client already knows, and natural changes outside the box (water, plants), are not counted.
- A box out of view sends no packets, so we take the later of the engine's completion message and the last sample block. FAWE's message sometimes comes before the blocks, so it is not used alone.
- For BuildPali we also count the time when light, history and sending are all done, and use the later one. FAWE's own clean-up cannot be seen from outside, so only its visible changes count.

**Winning and losing** (`tools/bench/score_vs_fawe.py`)

- **A task meets the goal with a win or a draw.** Wins and draws are listed separately.
- Only a clear difference in a rank test (95%) is a win or a loss. If it is not clear and the median is at most 10% slower than FAWE, it is a draw.
- If it is not clear but the median is more than 10% slower, or there are fewer than four runs, the task does not count and is measured again.
- A task that is slower than FAWE for the blocks alone, and faster only with light included, is a draw, not a win.
- One wrong block is a loss.

**Tasks left out of the goal** (only with Moonrise and ScalableLux): a loss that cannot be shortened through public calls is left out. Which calls count as public is set by the mod coupling rules in [AGENTS](../../AGENTS.md). All of these must be shown:

1. The time lost to FAWE is spent in that mod's light calculation (measured by stage).
2. It still loses when we change when we ask, how much we group and how many chunks we hand over.
3. Counting only when blocks appear, it beats or draws with FAWE. Placing and sending blocks is our part and is never left out.

Tasks left out are recorded with the reason and listed separately, as in "40/44 met, 2 left out". They are checked again when the mod's version changes.

## Latest record (2026-12-29, `open1`, 38 tasks against Paper+FAWE)

- **Runs**: history written to disk, six servers per engine (`60001~60006`), six runs per task (30 for `set 32k` and its undo). The second round used the opposite engine order. Tasks that came out as draws were run eight more times on FAWE, vanilla and Moonrise (`61001~61003`) and judged on all 14. `set 4M aligned` on vanilla is a rematch with `edge4`, which fixed its light (`63101·63102·67011·67012`).
- **Correctness**: no wrong blocks in 828 BuildPali runs. FAWE got all six runs of `overlay 96x81x51` wrong (410 blocks).

| Platform | Met | Win / draw / loss | Time | Allocation | Allocates no more than FAWE |
|---|---:|---:|---:|---:|---:|
| **Vanilla** | **38/38** | 37 / 1 / 0 | `0.41×` | `0.48×` | 32/38 |
| **Moonrise** | **37/37, 1 left out** | 37 / 0 / 0 | `0.48×` | `0.40×` | 38/38 |
| **ScalableLux** | **38/38** | 38 / 0 / 0 | `0.43×` | `0.76×` | 27/38 |

Time and allocation are from the first two rounds. Time is the geometric mean of each task's median divided by FAWE's. The task left out is one on Moonrise.

- **Draw**: `set 4M aligned` on vanilla. 156 ms with `edge4` (32 runs) against 169 ms for FAWE (42 runs), all runs together. FAWE depends on the conditions here: 131 ms when only this task is repeated (`72001·72002`), 251 ms when mixed with other fills (`63101·63102`). Against the repeated value alone, vanilla loses.
- **Left out**: `set 4M aligned` on Moonrise (Moonrise 0.1.0-beta.15). Run in the same period it loses, 192 ms against 131 ms for FAWE (16 runs each); with all runs together, 219 ms against 169 ms. The box is out of view, so we cannot know when FAWE's light finishes; light is measured only on our side. The three conditions:
  1. All blocks are written and light is asked for 5 to 16 ms after the command. The 137 to 149 ms after that are all Moonrise's calculation (`7301`, 8 runs).
  2. Splitting the request by area makes it slower, from 243 ms to 312 ms. Light really changes in 138 to 141 of the 144 chunks, so handing over fewer does not help. The request could come at most 16 ms earlier, and the calculation alone is already slower than FAWE.
  3. For blocks alone it wins, 45 ms against 131 ms.
- **Server ticks**: the median of each task's P99 MSPT is 7.1 to 7.4 ms for BuildPali and 16.5 ms for FAWE. The highest values are 45.7 to 50.2 ms against 78.4 ms.

**Reading this record**

- **Much of the lead comes from sending.** After FAWE has changed the blocks on the server, it keeps sending chunks for longer, and sends the same content several times.
- Leaving sending out and comparing only when the server's blocks changed (the later of the sample blocks and the completion message), the goal is met in 36 tasks on vanilla, 35 on Moonrise and 37 on ScalableLux. `smooth x4` loses on all three (59 to 88 ms against 24 ms). The others that miss need to be measured again.
- Arrival is noted after unpacking, which is slightly unfair to whoever sends more. FAWE sends at most about 12 MB more per task, which takes less than 0.1 seconds to unpack.
- Not measured yet: history modes other than disk, and edits of 16 million blocks or more.
