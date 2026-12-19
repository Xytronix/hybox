---
title: "Reading a report"
order: 3
published: true
---

The tiles below the headline are named Tick time, TPS, CPU and Heap. In report.html tick and CPU warnings are red, TPS and heap orange. In game warnings are orange and tick warnings use the average.

| Number | Warning |
| --- | --- |
| Tick time | At least the tick budget, 33.3 ms at 30 TPS |
| TPS | Below 90% of target |
| CPU | Machine value averaged at least 90% over the recording |
| Heap | At least 90% of maximum |

Check the tile label to see which world it describes. Without incident-world ticks Hybox starts with the busiest sampled world. It can switch to one whose TPS fell below 90% of target while the first world stayed above or at 90%. It compares average TPS relative to each target. Both substitutions name the world.

## Sharing a report

**Copy summary** copies the headline, the four tiles, the diagnosis, the next steps and the top three mods by own CPU, cut to under 2,000 characters for one Discord message. The own-CPU list needs 300 samples. Check the incident ID, time, similar incidents and up to three Mixin rows before pasting the summary. For GitHub issues, use **Copy full report as text** at the bottom of the sidebar.

## Diagnosis

For freeze, deadlock, slow tick, CPU, GC and heap incidents, the report and in-game Diagnosis tab show one cause, up to two lines of evidence and three next steps. Expand **Other findings** for the rest. Other triggers, manual captures and profiles list up to three notable findings instead, or say none crossed a threshold.

A clear match says Cause and a likely one says Likely cause. An uncertain match has no label. Without a match you see `No clear cause. Strongest signals: ...` or `No clear cause, and nothing else crossed a threshold.` Run `/hybox profile lag` for a freeze or slowdown and `/hybox profile memory` while memory climbs.

**Freeze**

1. GC pauses cover at least half the freeze.
2. A deadlock was detected.
3. One method, not the run loop, has at least 20 and at least half of the world thread's CPU samples during the freeze.
4. The world thread waited on a lock for at least half the freeze.
5. The process got no CPU. No thread had a CPU sample during the freeze.
6. The machine was overloaded. One-minute load reached 2 per CPU thread, or per core if the thread count is unavailable. This is likely if CPU samples per second fell by more than half against the 30 s before, otherwise unclear.

**Slow ticks**

1. GC pauses cover at least half the worst tick.
2. One engine system averaged at least 30% of the tick budget over the last minute, or a mod's own world thread code took that much of the average tick across the recording.
3. Chunk generation or loading reached 5 times its average at the worst tick.
4. Machine CPU averaged at least 90%, swap traffic reached 256 MiB or load reached 2 per CPU thread. Hybox uses cores if the thread count is unavailable.

**GC or heap pressure**: a mod's own code allocated at least 10% of sampled memory. Otherwise Diagnosis names the engine subsystem that allocated most.

Select the "i" for measurements and thresholds. Hover dotted words for definitions. Sample-based findings need 300 CPU or allocation samples. Mod findings count only [own code](#cpu-and-memory-by-mod).

| Other finding | When it appears |
| --- | --- |
| TPS dip | Lowest TPS below 90% of target |
| GC pause during the freeze | A pause overlaps the stall or the worst tick's interval |
| Lock wait during the freeze | World thread lock waits cover at least half the stall or worst tick interval |
| Swap | At least 256 MiB of swap traffic, or that much swap growth outside Linux |
| Load average | One-minute load of at least 2 per CPU thread, or per core if unknown, at capture |
| Slow file operation | Read or write of at least 250 ms |
| Disk nearly full | Under 5% or 2 GiB free on the server disk |
| World CPU share | Over half the CPU samples across one world's threads unless only that world has players |
| Most sampled method | At least 10% of CPU samples unless the top method is a thread's run loop |
| Mod CPU | At least 10% of CPU samples |
| Mod allocation | At least 10% of sampled memory |
| GC pauses | A pause of at least 50 ms or at least 5% of time in pauses |
| Machine CPU | Average of at least 90% |
| Server memory | RSS of at least 80% of machine RAM or the container limit |
| Heap | Peak of at least 90% of maximum |
| Post-GC floor | Across at least 6 GCs, a rise of at least 10% of the heap limit from first to last third, ending at 50% or more |
| Incident world CPU | The incident or stalled world's share and rank of CPU samples, unless World CPU share already names it |
| Hot radius lowered | A mod set a player's hot radius below 8 chunks |
| Unusual for this server | A [history](#compared-with-history) value at least twice its usual 95th percentile, or TPS under half its usual 5th percentile |
| Exceptions | More than 5 times the average in one interval within the last tenth of the window |
| Heap limit | Over 90% of container memory |

Only lock waits of at least 500 ms count. Deadlocks, blocked threads, mods built for another Hytale version and Mixin errors need no threshold.

### Compared with history

- **Usual for this server.** Usual values need ten rows within 30 minutes of the capture’s UTC time on each of at least three of the last seven days and 30 values per metric. Existing history counts. Missing metrics can be blank. Check the history notice if present. TPS is unusual at or below 75% of its fifth percentile. Other rated metrics use 125% of the higher of their 95th percentile and Hybox’s minimum reference value.
- **Similar incidents** counts automatic bundles over 7 and 30 days with the same trigger, or the same world for freezes, slow ticks and world failures.

## Tick time and TPS

See [TPS and tick time](/mod/hybox/tps-and-tick-time). The lighter line shows each interval's worst tick and the dashed line marks the budget. When the headline names another world, "Tick time by world" compares both.

## Charts

- Hover for values. Click or press Enter to pin them. **Busiest code here** shows the top three methods within a 5-second window.
- Pin a point to see **Zoom to ±30 s** on recordings longer than 60 s. Double-click resets the zoom. With focus, Left, Right, Home and End move the selection. Use `+`, `-` and `0` while the chart has focus or the pointer.
- Constant values appear as text in reports, trends and in game. Expand `"1 chart without change"` or `"<n> charts without change"` for entries like "GC pause: 0 ms the whole time."
- The event row counts events by kind. Turn off a kind to hide it across all charts.

Charts start at zero. A rare peak far above the rest caps the chart, and a triangle marks it with a label such as "117.2 ms off scale". Hover for the actual value. Tick time, GC pause, allocation rate, network, heap, loaded chunks and sections and queued packets switch to "log scale" when the peak reaches 100 times the median positive value. Use **Linear** or **Log** in `report.html` and `trend-report.html` to override this. In game the switch is automatic and the incident page applies it only to tick time, heap and network.

In game open **Worlds**. In report.html use View, Hot and Sections at the top of **Key metrics**. The hot radius defaults to 8 chunks. Mods can change it. Hybox shows at most the player’s view radius. View radius is the lower of client view distance and `MaxViewRadius`. A section is a 32-block cube.

## System

Java version, processor and OS describe the recording machine. Recovery lacks live load average, open file counts, CPU affinity, container memory use, container swap, OOM kills and the row Stalled on CPU, memory or disk, last 10 s. Machine swap and free disk space can come from recorded samples. Recovery bundles show "The server did not shut down cleanly. Hybox rebuilt this bundle at the next start. Values are the last ones recorded before the stop."

## Captured diagnostics

**Heartbeats** lists worlds at least 1 s late. **Thread progress** lists threads that should have advanced but didn't.

## Baseline and incident

The comparison needs a marker at least 20% into the recording and three metrics with ten samples each. Baseline ends one tenth of the recording length before the marker. The table states this as "Baseline is the first N% of the recording." Incident runs from just before the marker to the end. Changes of at least 5% count as worse when TPS or free disk space falls or other values rise. Players, chunks generated, chunks loaded and network traffic get no rating.

## CPU samples

**CPU & load** groups [samples](#cpu-sample) by engine subsystem, mod and thread. Each world counts its world, chunk lighting and world map threads. The rest are [Not tied to one world](#not-tied-to-one-world).

Click a [flame graph](https://www.brendangregg.com/flamegraphs.html) box to zoom. In report.html **Engine systems** lists one-minute and five-minute averages and maxima. In game look for avg 1m, max 1m and sometimes max 5m. Budget share uses the one-minute average. Times include lock and disk waits.

## Lock waits

**CPU & load** lists lock waits of at least 500 ms with thread, lock, total time, count, waiting code and its mod.

## CPU and memory by mod

Rank mods by **own share**. It includes library and JDK calls but excludes engine work. Rows below 0.05% are hidden. Unmatched code appears by package.

Open **Advanced** for [call-chain share](#call-chain-share).

## Mixin code by mod

With Hyinit, each early plugin JAR gets a share of world thread CPU samples. Below 300 samples, read counts instead of percentages.

| Column | Meaning |
| --- | --- |
| Own Mixin code | Cost of added code, its own helpers and their JDK and library calls |
| Started by it, at most | Upper bound including engine work it called, even work that would run anyway |
| On the stack | Any added or changed method in the call chain, not a cost |

**Advanced** lists the five busiest Mixin methods. Normal plugin work goes in **CPU by mod**.

Separate tables cover common pool samples, such as entity ticking and chunk saving, and server work pool samples, such as world generation. Neither adds to world thread time. Empty tables are hidden.

**Mixins** lists versions, hashes and counts of changed methods, not CPU use.

## Memory

- **Allocated memory** totals allocations during the recording, not current usage.
- **Long-lived allocations** are samples, not exact counts. A growing class can signal a leak. For normal recording leave `Jfr.OldObjectSampling` on to request allocation stacks. Restart after changing it. Memory profiles request stacks independently. A preset may also enable them.
- **Server memory** can fall below heap usage with compression or swap.

## Plugin metrics and mod events

Charts from plugins and mod JFR events. See [Plugin API](/mod/hybox/plugin-api#methods).

## Terms

For examples, see [TPS and tick time](/mod/hybox/tps-and-tick-time), [Freezes and lag spikes](/mod/hybox/freezes-and-lag-spikes) and [Memory and GC](/mod/hybox/memory-and-gc).

### Tick

One update of a world, its entities and players.

### Tick time

How long one update took in milliseconds.

### Tick budget

Time available per tick to meet target TPS, 33.3 ms at 30 TPS.

### TPS

Ticks completed per second. Below target, players see delayed movement.

### Target TPS

Each world's goal, 30 by default. Mods or `/world tps` can change it. In report.html the world table at the top of **Key metrics** lists targets when they differ.

### p95

95% of samples were at or below this value.

### Worst tick

The slowest tick in the recording.

### World thread

Runs one world's ticks. Other worlds keep running if it stalls.

### Freeze

A world stops ticking for at least `Trigger.StallDegradedMs`, 2,000 ms by default.

### Not tied to one world

Threads whose names don't identify a world, such as chunk, network and plugin workers.

### CPU sample

A snapshot of running code every few milliseconds. Sample share estimates CPU time.

### Own share

A mod's CPU or memory [cost](#cpu-and-memory-by-mod). Diagnosis uses this share.

### Call-chain share

Samples that passed through a mod, including engine work. Diagnosis doesn't blame mods for it.

### Lock wait

Time waiting for another thread to release shared data.

### Deadlock

Threads waiting for one another's locks. Restart the server to recover.

### Heap

Memory used for server objects. A high peak alone is normal.

### Xmx

Maximum heap size. See [when more RAM helps](/mod/hybox/memory-and-gc#when-more-ram-helps).

### GC pause

A GC pause stops application work across all worlds. Concurrent GC work runs alongside the server.

### Post-GC floor

Heap use right after collection. A rising floor can signal a leak.

### Allocation rate

New memory requested per second. High rates mean more GC work.

### Allocation churn

Short-lived allocations that cause frequent GC.

### Leak

Unused memory the server keeps, risking long pauses or a crash.

### RSS

Total server process memory in RAM. Near the limit, the system may swap or kill the server.

### Swap

Disk used when RAM runs short. It can stall the server.

### CPU steal

CPU time a virtual machine's host gave other guests.

### Load average

Runnable tasks and Linux tasks in uninterruptible wait, averaged over one minute.

### Mixin

A mod's startup patch to Hytale. Mods patching the same method can conflict.
