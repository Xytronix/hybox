---
title: "Memory and GC"
order: 3
published: true
---

## Heap goes up and down

Check the [post-GC floor](/mod/hybox/reading-a-report#post-gc-floor), not just the peak. Hybox shows the lowest heap use in the recording.

| Peak | Floor | Max | What it means |
| --- | --- | --- | --- |
| 5.6 GiB | 2.1 GiB | 6 GiB | Plenty of room |
| 5.9 GiB | 5.3 GiB | 6 GiB | Little room, frequent GC and longer pauses |

## GC pauses

A 50 ms [GC pause](/mod/hybox/reading-a-report#gc-pause) costs every world more than one tick at 30 TPS.

- **Few long pauses, high floor:** the heap is too full.
- **Many short pauses, low floor:** check for [allocation churn](/mod/hybox/reading-a-report#allocation-churn).

## When more RAM helps

Raise `-Xmx` only if all three apply:

- The floor stays high and flat for days.
- Load grew, for example with more players or chunks.
- The machine has enough free RAM to keep `-Xmx` well below it.

In containers, aim for about 75% of the memory limit. Diagnosis warns above 90%. The container can kill the server.

## When more RAM does not help

| Symptom | Risk of raising `-Xmx` |
| --- | --- |
| Floor keeps rising | A bigger heap only delays a [leak](/mod/hybox/reading-a-report#leak) crash. |
| High [allocation rate](/mod/hybox/reading-a-report#allocation-rate), low floor | Frequent pauses continue. |
| [Swap](/mod/hybox/reading-a-report#swap) traffic and [RSS](/mod/hybox/reading-a-report#rss) at 80% of RAM or more | More swapping can stall the entire server on disk reads. |

## Leaks

1. Run `/hybox trend --days=7` with `Metrics.Enabled` on, the default. Look for daily rises in the heap chart's low points.
2. Run `/hybox profile memory --minutes=30` while usage climbs. **Saving during a memory profile or ending it pauses the server for up to 1 second.** `/hybox histogram` can pause it for several seconds.
3. Open **Long-lived allocations** in the bundle. Follow the path to the GC root to find the field and mod keeping each object alive.
4. [Share the bundle](/mod/hybox/using-hybox#sharing-a-bundle) with the mod author.

See [Memory](/mod/hybox/reading-a-report#memory) and [CPU and memory by mod](/mod/hybox/reading-a-report#cpu-and-memory-by-mod) for report fields.
