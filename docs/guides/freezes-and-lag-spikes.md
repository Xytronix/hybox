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
| World thread busy in one method | Find it in **Top methods as a table**. Send the bundle to the mod's author, or to Hytale for engine code. |
| World thread waiting for a lock | Find the holder in **Thread states**. Send the bundle to the author of the mod holding or waiting for it. |
| Process got no CPU or machine overloaded | See [Host problems](#host-problems). |

## Host problems

Check **System & hardware** for [CPU steal](/mod/hybox/reading-a-report#cpu-steal), throttling, [swap](/mod/hybox/reading-a-report#swap) and [load](/mod/hybox/reading-a-report#load-average). Send that section to your host and ask about CPU limits. Stop other heavy programs or add RAM to avoid swapping.

## Slow ticks and low TPS

Check [tick times](/mod/hybox/tps-and-tick-time), [GC pauses](/mod/hybox/memory-and-gc#gc-pauses) and [host problems](#host-problems).

### One engine system or mod over 30% of the budget

At 30 TPS, 30% of the [tick budget](/mod/hybox/reading-a-report#tick-budget) is 10 ms.

- **Engine systems:** Compare the busiest system with mob and entity counts in **Worlds**.
- **Mods:** Check the mod's [own share](/mod/hybox/reading-a-report#own-share). Adjust its settings or test without it. Report costs above 30% at default settings to its author.

### Chunk generation or loading spike

Check **Key metrics** for a jump in generated or loaded chunks. Lower `MaxViewRadius` in the server's `config.json` from its default of 32. Spread out teleports and trips to new areas.

## GC pressure

Check the top allocator in **Memory & GC**. If it's a mod, contact its author. A rising [post-GC floor](/mod/hybox/reading-a-report#post-gc-floor) calls for a [leak check](/mod/hybox/memory-and-gc#leaks).
