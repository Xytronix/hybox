---
title: "TPS and tick time"
order: 2
published: true
---

## One loop per world

Each world ticks on its own thread, `WorldThread - <world>`, even without players. The default [target](/mod/hybox/reading-a-report#target-tps) is 30 ticks per second, a [tick budget](/mod/hybox/reading-a-report#tick-budget) of 33.3 ms.

After a late tick the next starts immediately, without extra ticks to catch up. Players see the world slow down.

Change a world's target with `/world tps <rate>`. At 20 TPS the chart's budget line moves to 50 ms.

## How TPS is calculated

Divide 1000 by the average tick time in ms over the last 10 seconds. [TPS](/mod/hybox/reading-a-report#tps) can't exceed the target.

| Average tick time | TPS at a 30 TPS target |
| --- | --- |
| 33.3 ms or less | 30 |
| 40 ms | 25 |
| 100 ms | 10 |

At full TPS, check tick time to see how much budget is left. `/world perf` shows Hytale's averages over 10 seconds, 1 minute and 5 minutes. The dashboard, charts and placeholders use the 10-second average. The [slow tick trigger](/mod/hybox/triggers#detectors) uses the 1-minute average.

## Average, median, p95 and worst

The headline and chart show averages per interval. Open the world table at the top of **Key metrics** in `report.html`. When available, "Tick time med", "p95" and "max" cover five minutes before capture. In game, **Worlds** shows the average, p95 and worst for selected worlds.

| Median | p95 | Worst | What it means |
| --- | --- | --- | --- |
| 9 ms | 14 ms | 2,400 ms | One freeze in an otherwise healthy world |
| 41 ms | 58 ms | 95 ms | Steady lag at about 24 TPS |

At 30 TPS, 5 minutes hold 9,000 ticks, so one 2.4 s freeze raises the 5-minute average by less than 1 ms. The [tick chart](/mod/hybox/reading-a-report#tick-time-and-tps) highlights each interval's worst tick.

## Why one world can lag alone

A busy farm can slow its world without affecting others. Check that world in **Worlds**, then **Engine systems**.

In game, check CPU share by world under **CPU & load**. In `report.html`, if Not tied to one world appears under World scope, select it to compare CPU by subsystem and mod for those threads.

## Quick checks

- TPS below target and average over budget: investigate [steady lag](/mod/hybox/freezes-and-lag-spikes#slow-ticks-and-low-tps).
- Full TPS but players report freezes: check the worst tick.
- All worlds slow together: Check [GC pauses](/mod/hybox/memory-and-gc#gc-pauses), then machine CPU in the CPU tile and Key metrics chart in report.html or in CPU & load in game. Check [swap](/mod/hybox/reading-a-report#swap) in System & hardware. [Load average](/mod/hybox/reading-a-report#load-average) is in that section’s Advanced details in report.html only.
