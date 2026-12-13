---
title: "Freezes and lag spikes"
order: 1
published: true
---

Run `/hybox incident` and read **Diagnosis**. If the cause is unclear or the capture missed the spike, run [`/hybox profile lag`](/mod/hybox/using-hybox#profiling).

## Freezes

### GC pause covering the stall

A [GC pause](/mod/hybox/reading-a-report#gc-pause) stops every world. Check [heap size and the top allocator](/mod/hybox/memory-and-gc), not the code interrupted by the pause. If the allocator is unclear, run `/hybox profile memory`.

### Deadlock

[Deadlocked threads](/mod/hybox/reading-a-report#deadlock) never recover. Restart the server. Send the [reviewed bundle](/mod/hybox/using-hybox#sharing-a-bundle) to the mod author holding the locks, or both authors if two mods are involved.

### World thread busy in one frame

Find the busy method in **Top methods as a table** or the flame graph. For a mod, check its settings and send the bundle to its author. For Hytale code, check **Worlds** and **Key metrics** for player activity and report it to Hytale with the bundle.

### World thread waiting for a lock

Find the lock holder in **CPU by thread** and **Thread states**. Send the bundle to the author of the mod holding or waiting for the lock. `/hybox profile lag` records [lock waits](/mod/hybox/reading-a-report#lock-wait) from 10 ms.

### Process got no CPU

Few world thread samples and simultaneous freezes point to the host. Check **System & hardware** for [CPU steal](/mod/hybox/reading-a-report#cpu-steal), throttling, [swap](/mod/hybox/reading-a-report#swap) or [load](/mod/hybox/reading-a-report#load-average) of at least 2 per core.

Send that section to your host and ask about CPU limits. Stop other heavy programs or add RAM to avoid swapping.

## Slow ticks and low TPS

Check [tick times](/mod/hybox/tps-and-tick-time), [GC pauses](/mod/hybox/memory-and-gc#gc-pauses) and [host load](#process-got-no-cpu).

### One engine system or mod over 30% of the budget

At 30 TPS, 30% of the [tick budget](/mod/hybox/reading-a-report#tick-budget) is 10 ms.

- **Engine systems:** Compare the busiest system with counts in **Worlds**. More mobs increase NPC work, more entities increase entity work.
- **CPU & load:** Check the mod's [own share](/mod/hybox/reading-a-report#own-share). Adjust settings or compare without it on a test server. Report costs above 30% at default settings to its author.

### Chunk generation or loading spike

Check **Key metrics** for a jump in generated or loaded chunks. **World generation** may lead CPU by engine subsystem with a large [Not tied to one world](/mod/hybox/reading-a-report#not-tied-to-one-world) share.

Lower `MaxViewRadius` in the server's `config.json` from its default of 32. Spread out teleports and trips to new areas.

## GC pressure

Check the top allocator in **Memory & GC**. If it's a mod, contact its author. A rising [post-GC floor](/mod/hybox/reading-a-report#post-gc-floor) calls for a [leak check](/mod/hybox/memory-and-gc#leaks).
