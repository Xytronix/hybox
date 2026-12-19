---
title: "Freezes and lag spikes"
order: 1
published: true
---

Run `/hybox incident` and read **Diagnosis**. If the cause is unclear or the capture missed the spike, run [`/hybox profile lag`](/mod/hybox/using-hybox#profiling). It records [lock waits](/mod/hybox/reading-a-report#lock-wait) from 10 ms.

## Freezes

| Diagnosis cause | What to do |
| --- | --- |
| [GC pause](/mod/hybox/reading-a-report#gc-pause) covering the stall | Check [heap size and the top allocator](/mod/hybox/memory-and-gc), not the interrupted code. |
| [Deadlock](/mod/hybox/reading-a-report#deadlock) | Restart the server. Send the bundle to the authors of the mods holding the locks. |
| World thread busy in one method | Diagnosis names the method and, when known, its mod or Hytale. Use Top methods as a table under Flame graph in report.html or Hot methods in game. |
| World thread waiting for a lock | If available, Diagnosis names the lock holder and its sampled method. Otherwise check the lock and waiting frame in Lock waits under CPU & load in report.html. |
| Process got no CPU or machine overloaded | See [Host problems](#host-problems). |

## Host problems

Check **System & hardware** for [CPU steal](/mod/hybox/reading-a-report#cpu-steal), throttling, [swap](/mod/hybox/reading-a-report#swap) and [load](/mod/hybox/reading-a-report#load-average). Send that section to your host and ask about CPU limits. Stop other heavy programs or add RAM to avoid swapping.

## Slow ticks and low TPS

Check [tick times](/mod/hybox/tps-and-tick-time), [GC pauses](/mod/hybox/memory-and-gc#gc-pauses) and [host problems](#host-problems).

### One engine system or mod over 30% of the budget

At 30 TPS, 30% of the [tick budget](/mod/hybox/reading-a-report#tick-budget) is 10 ms.

- **Engine systems:** Compare the busiest system with entity counts in the world table at the top of **Key metrics** in report.html, or **Worlds** in game.
- **Mods:** Check the mod’s [own share](/mod/hybox/reading-a-report#own-share). If a mod takes 30% of the tick budget or more, send a checked bundle to its author.

### Chunk generation or loading spike

Check the **Chunk churn** chart in **Key metrics** of `report.html` for a jump in generated or loaded chunks. Pre-generate the area players explore or lower `MaxViewRadius` in the server’s `config.json` from its default of 32 so fewer chunks load at once.

## GC pressure

Check the top allocator in **Memory & GC**. If it's a mod, contact its author. A rising [post-GC floor](/mod/hybox/reading-a-report#post-gc-floor) calls for a [leak check](/mod/hybox/memory-and-gc#leaks).
