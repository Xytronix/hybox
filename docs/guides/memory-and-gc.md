---
title: "Memory and GC"
order: 3
published: true
---

## Heap goes up and down

Check the [post-GC floor](/mod/hybox/reading-a-report#post-gc-floor), not just the peak.

| Peak | Floor | Max | What it means |
| --- | --- | --- | --- |
| 5.6 GiB | 2.1 GiB | 6 GiB | Plenty of room |
| 5.9 GiB | 5.3 GiB | 6 GiB | Little room, frequent GC and longer pauses |

## GC pauses

A 50 ms [GC pause](/mod/hybox/reading-a-report#gc-pause) costs every world more than one tick at 30 TPS.

- With long pauses and a high floor, check GC causes and available heap. Check for a leak if the floor keeps rising.
- With many short pauses and a low floor, check the allocation rate and top allocator in **Memory & GC**.

## When more RAM helps

If the heap repeatedly approaches its limit, check free RAM and the post-GC floor. Investigate a rising floor for a [leak](#leaks). If the live set stays high and the machine has room, consider raising `-Xmx`.

Hybox suggests about 75% of the container limit. Leave room for native memory and other processes. Near the limit, the container can kill the server.

## When more RAM does not help

| Symptom | Risk of raising `-Xmx` |
| --- | --- |
| Floor keeps rising | A bigger heap only delays a [leak](/mod/hybox/reading-a-report#leak) crash. |
| High [allocation rate](/mod/hybox/reading-a-report#allocation-rate), low floor | More heap may make young collections less frequent. It does not reduce allocation churn. Check the top allocator first. |
| [Swap](/mod/hybox/reading-a-report#swap) traffic and [RSS](/mod/hybox/reading-a-report#rss) at 80% of RAM or more | More swapping can stall the entire server on disk reads. |

## Leaks

1. Run `/hybox trend --days=7`. Check the low edge of the Heap band in game. In `trend-report.html`, check Heap in the Memory chart.
2. Run [`/hybox profile memory --minutes=30`](/mod/hybox/using-hybox#profiling) while usage climbs.
3. In `report.html`, open **Memory & GC**, then **Long-lived allocations**. Expand **Path to GC root** where available. Check the field and mod if shown.
4. [Share the bundle](/mod/hybox/using-hybox#sharing-a-bundle) with the mod author.
