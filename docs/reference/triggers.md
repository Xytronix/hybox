---
title: "Triggers"
order: 2
published: true
---

Each trigger requests a bundle. Keys below are under `Trigger` unless prefixed with `Jfr`. See [defaults and ranges](/mod/hybox/configuration#trigger).

## Detectors

| Trigger | Fires when | Severity |
| --- | --- | --- |
| `HEARTBEAT_STALL` | A world's oldest unanswered heartbeat reaches `StallDegradedMs`. | Degraded, critical at `StallCriticalMs` |
| `TICK_DEGRADED` | A world's average tick time reaches `TickAvgDegradedMs`. | Degraded, critical at `TickAvgCriticalMs` |
| `WORLD_FAILURE` | Hytale removes a world after an exception outside shutdown. | Critical, always enabled |
| `DEADLOCK` | The set of deadlocked threads changes and isn't empty. | Critical |
| `HEAP_PRESSURE` | Post-GC usage stays at or above `HeapPressurePct` for `HeapPressureSustain`. | Degraded, critical at 97% |
| `GC_PRESSURE` | Pauses take at least `GcPressurePct` of `GcPressureWindow` with at least 80% sample coverage. | Degraded |
| `CPU_SATURATION` | Server process CPU stays at or above `CpuSaturationPct` for `CpuSaturationSustain`. | Degraded |
| `NET_SATURATION` | Inbound reaches `NetInMbps` or outbound reaches `NetOutMbps` for `NetSustain`. | Degraded |
| `PLAYER_DROP` | Players fall at least `PlayerDropPct` percent from a peak of at least `PlayerDropMinPlayers` within `PlayerDropWindow`. | Degraded |
| `LOG_ERROR` | A non-Hybox `SEVERE` log record passes the [filters](#log-error-filters). | Degraded |
| `MANUAL` | `/hybox dump`, dashboard capture or profile | Info |
| `UNCLEAN_SHUTDOWN` | Startup recovers a crashed run. | Degraded |

**Heartbeats:** Every 250 ms, or a quarter of `StallDegradedMs` below 1 second. The bundle and saved alert use the final stall duration and severity. An unanswered heartbeat shows "still frozen when the bundle was saved".

**Slow ticks:** [Auto limits](/mod/hybox/configuration#trigger) follow each world's tick budget. Fixed limits use milliseconds.

**Every 5 seconds:** Hybox checks deadlocks, heap, GC, CPU and network.

- Heap uses the old or tenured pool's maximum, falling back to the first heap pool.
- GC counts pauses, excluding collectors named with `cycles` or `concurrent`.
- Network uses each direction's highest rate across interfaces, ignoring JFR samples over 15 seconds old.

**Player drop:** Every `Jfr.SampleInterval`, including connected players loading or changing worlds.

Detectors fire once per problem. Tick, heap, GC, CPU and network re-arm below 90% of threshold. Heartbeat re-arms when the world responds, player drop when the drop condition clears.

| Debounce scope | Triggers |
| --- | --- |
| World name | `HEARTBEAT_STALL`, `TICK_DEGRADED`, `WORLD_FAILURE` |
| `jvm` | `DEADLOCK`, `HEAP_PRESSURE`, `GC_PRESSURE`, `CPU_SATURATION` |
| `net` | `NET_SATURATION` |
| `server` | All others |

### Log error filters

All four checks must pass:

1. `LogErrorRequireThrowable` requires an exception when enabled.
2. `LogErrorSkipSentry` excludes exceptions Hytale marks to skip Sentry when enabled.
3. No `LogErrorIgnore` pattern matches the first 200 characters of `<exception class>: <message>` or the first log line.
4. The error hasn't fired within `LogErrorDedupeWindow`. Hybox matches exception class, message and top stack frame, or logger and first line.

## Before a capture

Hybox checks in order. A profile's `--keep-buffer=false` lead-up and final bundle skip the first two checks.

1. **Cooldown:** Reject triggers within `Cooldown` of any accepted trigger, including manual captures, except kinds in `CooldownExemptKinds`.
2. **Debounce:** Reject the same kind and scope within `Debounce`.
3. **One at a time:** During a capture or post-incident wait, Hybox drops automatic triggers and queues profile starts until saving finishes. Manual captures reply `A capture is already running. Try again when it ends.`

## Severity

**Degraded:** Hybox records for up to `Jfr.PostIncidentMaxWait` and takes up to `Jfr.ThreadDumpCount` dumps, `Jfr.ThreadDumpInterval` apart. Heartbeat, tick and GC recovery end the wait early. Other triggers wait the full time. Players with `.dump` can skip the wait from the dashboard.

**Critical or info:** Save immediately with one thread dump if `Jfr.ThreadDumpCount` is above 0.
