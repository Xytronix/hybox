---
title: "Reading a report"
order: 3
published: true
---

`report.html` opens with the trigger, time and world. Check the four numbers below the headline. Orange or red means:

| Number | Warning |
| --- | --- |
| Tick time | At least the tick budget, 33.3 ms at 30 TPS |
| TPS | Below 90% of target, meaning under 27 at 30 TPS |
| Machine CPU | At least 90% |
| Heap | At least 90% of maximum |

Tick time and TPS normally describe the incident world. If it held at least 90% of target, check the label. Hybox names a slower world instead if it fell below 90% and averaged at least 1 TPS less, for example "TPS in default".

## Sharing a report

The header shows the zip size. **Copy summary** fits the headline, four numbers, diagnosis and three mods with the highest own CPU cost into one Discord message. For GitHub issues, use **Copy full report as text** at the bottom of the sidebar.

## Diagnosis

The report and in-game Diagnosis tab show one cause for an automatic incident, up to two lines of evidence and three next steps. Expand **Other findings** for the rest. Manual captures and profiles list up to three findings instead, or say none crossed a threshold.

Confidence is clear, likely or no clear cause. If unclear, check the two strongest signals and record the next freeze with `/hybox profile lag`.

Hybox takes the first match in each list. If none fits a freeze or slow ticks, there's no clear cause.

**Freeze**

1. GC pauses cover at least half the freeze.
2. A deadlock was detected.
3. One method accounts for at least 20 world thread CPU samples and at least half that thread's samples during the freeze. The thread's run loop doesn't qualify.
4. The world thread waited on a lock for at least half the freeze.
5. The process got no CPU. No thread had a CPU sample during the freeze, or load reached 2 per core.

**Slow ticks**

1. GC pauses cover at least half the worst tick.
2. One engine system or a mod's own world thread code used at least 30% of the tick budget over the last minute. Diagnosis can single out a spike, such as "One WorldConfigSaveSystem tick took 4 s".
3. Chunk generation or loading reached 5 times its average at the worst tick.
4. Machine CPU reached 90%, swap traffic reached 256 MiB or load reached 2 per core.

**GC or heap pressure**: a mod's own code allocated at least 10% of sampled memory. Otherwise Diagnosis names the engine subsystem that allocated most.

Select the "i" for measurements and thresholds, such as "Pauses shown from 50 ms, total GC time from 5%." Hover or focus dotted words for definitions and links to [Terms](#terms).

Sample-based findings need 300 CPU or allocation samples. Mod findings count only [own code](#cpu-and-memory-by-mod). They exclude Hytale, the JDK and work after the trigger marked "Hybox, this capture".

| Other finding | When it appears |
| --- | --- |
| TPS dip | Lowest TPS below 90% of target |
| GC pause during the freeze | A pause overlaps the stall, counting from 1 s before it, or the worst tick's interval. |
| Lock wait during the freeze | World thread lock waits cover at least half its stall or worst tick interval. |
| Swap | At least 256 MiB moved between RAM and swap on Linux, or that much growth in swap use elsewhere |
| Load average | One-minute load of at least 2 per core at capture |
| Slow file operation | Read or write of at least 250 ms, with file name and kind but no folder |
| Disk nearly full | Under 5% or 2 GiB free on the server disk |
| World CPU share | Over half the CPU samples across one world's threads unless only that world has players |
| Most sampled method | At least 10% of CPU samples unless the top method is a thread's run loop |
| Mod CPU | At least 10% of CPU samples |
| Mod allocation | At least 10% of sampled memory |
| GC pauses | A pause of at least 50 ms or at least 5% of time in pauses |
| Machine CPU | Average of at least 90% |
| Server memory (RSS) | At least 80% of machine RAM or the container limit |
| Heap | Peak of at least 90% of maximum |
| Post-GC floor | Rise of at least 10% of the heap limit from first to last third, ending at 50% or more |
| Exceptions | More than 5 times the average in one interval near the end |
| Heap limit | Over 90% of container memory |

Only lock waits of at least 500 ms count. Time in GC pauses doesn't count. Deadlocks, blocked threads, mods built for another Hytale version and Mixin errors need no threshold. The top allocator appears only beside a GC or heap finding.

### Compared with history

- **Usual for this server** needs `Metrics.Enabled` and samples at this time on 3 of the last 7 days. Until then you'll see "Not enough history yet". A value at least 25% past normal is unusual.
- **Similar incidents** counts bundles in `incidents/` over 7 and 30 days, excluding manual captures. It matches the trigger, or the world for freezes, slow ticks and world failures.

## Tick time and TPS

Check [average tick time for steady lag and the worst tick for freezes](/mod/hybox/tps-and-tick-time). The lighter line shows each interval's worst tick. The dashed line marks the budget. The TPS chart marks the target. When the headline switches worlds, "Tick time by world" compares both.

## Charts

- Hover for values. Click or press Enter to pin them, event details and the four headline numbers. **Busiest code here** shows the top three methods by CPU share and mod within a 5-second window. The report flags fewer than 20 samples.
- Drag to zoom in, double-click to zoom out or use **Zoom to ±30 s**. Under the pointer, `+` and `-` zoom, `0` resets and arrow keys move through time.
- The event row counts events by kind. Turn off a kind to hide it across all charts.
- Constant values appear as text in reports, trends and in game. Expand "charts without change" for entries like "GC pause: 0 ms the whole time."

Charts start at zero. TPS tops out 15% above target. Other linear charts fit the peak unless it exceeds twice the scale limit. The limit is the higher of 1.5 times the 98th percentile and 15% above budget or target. Off-scale peaks cap the chart at that limit. A triangle marks each peak with one label such as "117.2 ms off scale". Hover for the actual value.

Tick time, GC pause, allocation rate, network, heap, loaded chunks and sections and queued packets switch to "log scale" when the peak reaches 100 times the median positive value. Nothing is clipped. Grid lines follow 1, 2 and 5 in each decade. Zero stays at the bottom and the budget keeps its value. Use **Linear** or **Log** in `report.html` and `trend-report.html` to override the automatic choice. In game it's automatic. TPS, CPU, shares, player and entity counts stay linear.

**Worlds** lists view radius, hot radius, loaded sections and up to five masked players with the most loaded sections per world.

## System

Java version, architecture, processor and OS describe the recording machine. Crash recovery omits restart data: load average, open files, CPU affinity, stall times and container memory.

## Captured diagnostics

Check the stalled thread and **Thread states** at capture. **Heartbeats** lists worlds at least 1 s late. **Thread progress** lists threads that should have advanced but didn't.

## Baseline and incident

Baseline covers the first 90% of the recording. Incident starts just before the marker and runs to the end. Changes of at least 5% count as worse when TPS or free disk space falls or other values rise. Players, chunks generated or loaded and network traffic get no rating. Nothing is marked better.

## CPU samples

**CPU & load** groups [samples](#cpu-sample) by engine subsystem, mod and thread. Check **Thread states** for blocked or waiting threads. Each world counts its world, chunk lighting and world map threads. The rest are [Not tied to one world](#not-tied-to-one-world).

Click a [flame graph](https://www.brendangregg.com/flamegraphs.html) box to zoom. **Top methods as a table** ranks methods by samples. **Engine systems** shows exact time per tick and budget share, including lock and disk waits.

## Lock waits

**CPU & load** lists lock waits of at least 500 ms across the recording. For world threads it includes waits for other work too. Rows show thread, lock, total time, count, waiting code and its mod.

## CPU and memory by mod

Rank mods by **own share**. It includes library and JDK calls but excludes engine work. Rows below 0.05% are hidden. Each row names the method and threads. Unmatched code appears by package. A matching plugin package gets credit, and Hyinit appears as the loader.

Hover or open **Advanced** for call-chain share. It excludes wrappers around a thread's whole run loop. For example: "Refixes code was in the call chain of 29.7% of samples, mostly Hytale's indexed storage chunk saver that runs through its code. This is not its cost."

## Mixin code by mod

With Hyinit, each early plugin JAR gets a share of world thread CPU samples. Below 300 samples, read counts instead of percentages.

| Column | Meaning |
| --- | --- |
| Own Mixin code | Cost of added code, its own helpers and their JDK and library calls |
| Started by it, at most | Upper bound including engine work it called, even work that would run anyway |
| On the stack | Any added or changed method in the call chain, not a cost |

Only the changed overload counts. **Advanced** lists the five busiest Mixin methods and affected Hytale methods. Normal plugin work goes in **CPU by mod**.

Separate tables use common pool samples for work like entity ticking and chunk saving, and server work pool samples for work like world generation. Neither adds to world thread time. Other threads don't count. Empty tables are hidden.

The copied summary and in-game CPU page show own share. The game adds the other columns and a line per mod for each pool.

**Mixins** lists versions, SHA-256 hashes, counts of added or changed methods and configs, not CPU use.

## Memory

- **Allocated memory** totals allocations during the recording, not current usage.
- **Long-lived objects** are samples, not exact counts. A growing class can signal a leak. Enable `Jfr.OldObjectSampling` for the allocating method and mod, skipping library and JDK code.
- **Heap histogram** lists all objects by class at capture with `Capture.HeapHistogram` on.
- **Server memory (RSS)** can fall below heap usage with compression or swap.

## Plugin metrics and mod events

See [Plugin API](/mod/hybox/plugin-api#methods) for counter and gauge charts from plugins and JFR events. This section starts folded if only Hybox reported data.

## Terms

Hover over dotted words in Diagnosis for tooltips. For examples, see [TPS and tick time](/mod/hybox/tps-and-tick-time), [Freezes and lag spikes](/mod/hybox/freezes-and-lag-spikes) and [Memory and GC](/mod/hybox/memory-and-gc).

### Tick

One update of a world, its entities and players.

### Tick time

How long one update took in milliseconds.

### Tick budget

Time available per tick to meet target TPS, 33.3 ms at 30 TPS.

### TPS

Ticks completed per second. Below target, players see delayed movement and block updates.

### Target TPS

Each world's goal, 30 by default. Mods or `/world tps` can change it. Hybox uses each world's target and budget. **Worlds** lists targets when they differ.

### p95

95% of samples were at or below this value. One outlier rarely affects it.

### Worst tick

The slowest tick in the recording. It can reveal a freeze the average hides.

### World thread

Runs one world's ticks. If it stalls, other worlds can keep running.

### Freeze

A world stops ticking. Hybox flags a heartbeat delay beyond the stall threshold.

### Not tied to one world

Threads whose names don't identify a world, including chunk, network and plugin workers. Their CPU counts toward no world, even for work serving just one.

### CPU sample

A snapshot of running code every few milliseconds. Sample share estimates CPU time. Waiting threads rarely appear.

### Own share

A mod's CPU or memory [cost](#cpu-and-memory-by-mod). Diagnosis uses this share.

### Call-chain share

Samples that passed through a mod, including engine work. Diagnosis doesn't blame mods on this basis.

### Lock wait

Time waiting for another thread to release shared data. A waiting world thread freezes its world.

### Deadlock

Threads waiting for one another's locks. Restart the server to recover.

### Heap

Memory used for server objects. A high peak alone is normal.

### Xmx

Maximum heap size. Check [when more RAM helps](/mod/hybox/memory-and-gc#when-more-ram-helps) before raising it.

### GC pause

Garbage collection stops all worlds at once. Short pauses are normal.

### Post-GC floor

Heap use right after collection. A rising floor can signal a leak.

### Allocation rate

New memory requested per second. High rates mean more GC work, not necessarily higher usage.

### Allocation churn

Short-lived allocations that cause frequent GC. Check the allocation tables in **Memory & GC**.

### Leak

Unused memory the server keeps, risking long pauses or an out-of-memory crash.

### RSS

Total server process memory in RAM. Near the machine or container limit, the system may swap or kill the server.

### Swap

Disk used when RAM runs short. Reading swapped memory back can stall the server.

### CPU steal

CPU time a virtual machine's host gave other guests. Ask your provider to fix high steal.

### Load average

Average number of programs competing for CPU over one minute. At 2 or more per core, expect delays.

### Mixin

A mod's startup patch to Hytale. Mods patching the same method can conflict.

### View radius

Chunks visible around a player, limited by the lower of client view distance and `MaxViewRadius` in `config.json`. Larger views load and generate more chunks.

### Hot radius

Distance in chunks where blocks, fluids and farming tick. Hytale uses 8 unless a mod lowers it. Larger values cost world thread time.

### Loaded sections

Each player's loaded 32-block cubes. The total indicates how much world data players keep in memory.
