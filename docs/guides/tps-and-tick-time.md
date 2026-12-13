---
title: "TPS and tick time"
order: 2
published: true
---

## One loop per world

Each world ticks independently on `WorldThread - <world>`, even without players. The default [target](/mod/hybox/reading-a-report#target-tps) is 30 ticks per second. Its [tick budget](/mod/hybox/reading-a-report#tick-budget) is 1000 / 30 = 33.3 ms.

Early ticks leave time to spare. After a late tick the next starts immediately, without extra ticks to catch up. Players see the world slow down.

Change a world's target with `/world tps <rate>`. At 20 TPS the chart's budget line moves to 50 ms.

## How TPS is calculated

Divide 1000 by the average tick time in ms over the last 10 seconds. [TPS](/mod/hybox/reading-a-report#tps) can't exceed the target.

| Average tick time | TPS at a 30 TPS target |
| --- | --- |
| 12 ms | 30 |
| 33.3 ms | 30 |
| 40 ms | 25 |
| 66.7 ms | 15 |
| 100 ms | 10 |

At full TPS, check tick time to see how much budget is left. Hytale keeps 5 minutes of tick times. `/world perf` shows the same data Hybox uses over 10 seconds, 1 minute and 5 minutes.

## Average, median, p95 and worst

The headline and chart show averages per interval. **Worlds** adds three figures per world for the 5 minutes before capture.

| Number | Check for |
| --- | --- |
| Average | Steady lag near or above budget |
| Median | A typical tick, with half the ticks faster |
| [p95](/mod/hybox/reading-a-report#p95) | Recurring hitches among the slowest ticks |
| [Worst](/mod/hybox/reading-a-report#worst-tick) | A single freeze or spike |

| Median | p95 | Worst | What it means |
| --- | --- | --- | --- |
| 9 ms | 14 ms | 2,400 ms | One freeze in an otherwise healthy world |
| 41 ms | 58 ms | 95 ms | Steady lag at about 24 TPS |

One 2.4 s freeze barely affects a 9,000-tick average. The [tick chart](/mod/hybox/reading-a-report#tick-time-and-tps) highlights each interval's worst tick. See [Triggers](/mod/hybox/triggers) for capture rules.

## Why one world can lag alone

With CPU to spare, a busy farm can slow its world without affecting others. Check that world's entities, chunks and players in **Worlds**, then **Engine systems**.

A large [Not tied to one world](/mod/hybox/reading-a-report#not-tied-to-one-world) share can mean chunk generation or plugin background work took CPU the world needed. Check **CPU by thread**.

## Quick checks

- TPS below target and average over budget: investigate [steady lag](/mod/hybox/freezes-and-lag-spikes#slow-ticks-and-low-tps).
- Full TPS but players report freezes: check the worst tick.
- All worlds slow together: check [GC pauses](/mod/hybox/memory-and-gc#gc-pauses), then machine CPU, [swap](/mod/hybox/reading-a-report#swap) and [load](/mod/hybox/reading-a-report#load-average) in **System & hardware**.
