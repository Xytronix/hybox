---
title: "Reading a report"
order: 3
published: true
---

Check the four numbers below the headline. Orange or red means:

| Number | Warning |
| --- | --- |
| Tick time | At least the tick budget, 33.3 ms at 30 TPS |
| TPS | Below 90% of target |
| Machine CPU | At least 90% |
| Heap | At least 90% of maximum |

Tick time and TPS describe the incident world, or a clearly slower world named in the label, like "TPS in default".

## Sharing a report

**Copy summary** fits the headline, four numbers, diagnosis and top three mods by own CPU into one Discord message. For GitHub issues, use **Copy full report as text** at the bottom of the sidebar.

## Diagnosis

For freeze, deadlock, slow tick, CPU, GC and heap incidents, the report and in-game Diagnosis tab show one cause, up to two lines of evidence and three next steps. Expand **Other findings** for the rest. Other triggers, manual captures and profiles list up to three notable findings instead, or say none crossed a threshold.

Confidence is clear, likely or no clear cause. If unclear, record the next freeze with `/hybox profile lag`. Hybox takes the first match in each list below.

**Freeze**

1. GC pauses cover at least half the freeze.
2. A deadlock was detected.
3. One method, not the run loop, has at least 20 and at least half of the world thread's CPU samples during the freeze.
4. The world thread waited on a lock for at least half the freeze.
5. The process got no CPU. No thread had a CPU sample during the freeze.
6. The machine was overloaded. One-minute load reached 2 per core. This is likely if CPU samples per second fell by more than half against the 30 s before, otherwise unclear.

**Slow ticks**

1. GC pauses cover at least half the worst tick.
2. One engine system averaged at least 30% of the tick budget over the last minute, or a mod's own world thread code took that much of the average tick across the recording.
3. Chunk generation or loading reached 5 times its average at the worst tick.
4. Machine CPU reached 90%, swap traffic reached 256 MiB or load reached 2 per core.

**GC or heap pressure**: a mod's own code allocated at least 10% of sampled memory. Otherwise Diagnosis names the engine subsystem that allocated most.

Select the "i" for measurements and thresholds. Hover dotted words for definitions. Sample-based findings need 300 CPU or allocation samples. Mod findings count only [own code](#cpu-and-memory-by-mod).

| Other finding | When it appears |
| --- | --- |
| TPS dip | Lowest TPS below 90% of target |
| GC pause during the freeze | A pause overlaps the stall or the worst tick's interval |
| Lock wait during the freeze | World thread lock waits cover at least half the stall or worst tick interval |
| Swap | At least 256 MiB of swap traffic, or that much swap growth outside Linux |
| Load average | One-minute load of at least 2 per core at capture |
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
| Exceptions | More than 5 times the average in one interval near the end |
| Heap limit | Over 90% of container memory |

Only lock waits of at least 500 ms count. Deadlocks, blocked threads, mods built for another Hytale version and Mixin errors need no threshold.

### Compared with history

- **Usual for this server** needs `Metrics.Enabled` and samples at this time on 3 of the last 7 days. Until then you'll see "Not enough history yet". A value at least 25% above the 95th percentile of those samples is marked unusual. For TPS, it's below 75% of the 5th percentile.
- **Similar incidents** counts automatic bundles over 7 and 30 days with the same trigger, or the same world for freezes, slow ticks and world failures.

## Tick time and TPS

See [TPS and tick time](/mod/hybox/tps-and-tick-time). The lighter line shows each interval's worst tick and the dashed line marks the budget. When the headline names another world, "Tick time by world" compares both.

## Charts

- Hover for values. Click or press Enter to pin them. **Busiest code here** shows the top three methods within a 5-second window.
- Drag to zoom in, double-click to zoom out or use **Zoom to ±30 s**. Keys `+`, `-`, `0` and arrows also zoom and move.
- Constant values appear as text in reports, trends and in game. Expand `"1 chart without change"` or `"<n> charts without change"` for entries like "GC pause: 0 ms the whole time."
- The event row counts events by kind. Turn off a kind to hide it across all charts.

Charts start at zero. A rare peak far above the rest caps the chart, and a triangle marks it with a label such as "117.2 ms off scale". Hover for the actual value. Tick time, GC pause, allocation rate, network, heap, loaded chunks and sections and queued packets switch to "log scale" when the peak reaches 100 times the median positive value. Use **Linear** or **Log** in `report.html` and `trend-report.html` to override this. In game it's automatic.

**Worlds** lists view radius, hot radius, loaded sections and the five players with the most sections per world. View radius is the lower of client view distance and `MaxViewRadius`. Blocks, fluids and farming tick within the hot radius, 8 chunks unless a mod lowers it. A section is a 32-block cube.

## System

Java version, processor and OS describe the recording machine. Crash recovery bundles lack load average, open files, CPU affinity, stall times and container memory.

## Captured diagnostics

**Heartbeats** lists worlds at least 1 s late. **Thread progress** lists threads that should have advanced but didn't.

## Baseline and incident

Baseline covers the first 90% of the recording. Incident runs from just before the marker to the end. Changes of at least 5% count as worse when TPS or free disk space falls or other values rise. Players, chunks and network traffic get no rating.

## CPU samples

**CPU & load** groups [samples](#cpu-sample) by engine subsystem, mod and thread. Each world counts its world, chunk lighting and world map threads. The rest are [Not tied to one world](#not-tied-to-one-world).

Click a [flame graph](https://www.brendangregg.com/flamegraphs.html) box to zoom. **Engine systems** shows exact time per tick and budget share, including lock and disk waits.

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
- **Long-lived objects** are samples, not exact counts. A growing class can signal a leak. `Jfr.OldObjectSampling` adds the allocating method and mod.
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

Each world's goal, 30 by default. Mods or `/world tps` can change it. **Worlds** lists targets when they differ.

### p95

95% of samples were at or below this value.

### Worst tick

The slowest tick in the recording.

### World thread

Runs one world's ticks. Other worlds keep running if it stalls.

### Freeze

A world stops ticking past the heartbeat stall threshold.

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

Garbage collection stops all worlds at once.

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

Average number of programs competing for CPU over one minute.

### Mixin

A mod's startup patch to Hytale. Mods patching the same method can conflict.
