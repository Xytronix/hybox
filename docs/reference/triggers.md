---
title: "Triggers"
order: 2
published: true
---

Keys below are under `Trigger` unless prefixed with `Jfr`. See [defaults and ranges](/mod/hybox/configuration#trigger).

## Detectors

| Trigger | Fires when | Severity | Debounce scope |
| --- | --- | --- | --- |
| `HEARTBEAT_STALL` | A world's oldest unanswered heartbeat reaches `StallDegradedMs`. | Critical if the first check already reaches `StallCriticalMs`. Otherwise degraded. The saved severity can rise to critical during the wait. | World |
| `TICK_DEGRADED` | A world's 1-minute average tick time reaches `TickAvgDegradedMs`, or 3 times its tick budget on Auto. | Degraded, critical at `TickAvgCriticalMs` | World |
| `WORLD_FAILURE` | Hytale removes a world after an exception outside shutdown. | Critical, always enabled | World |
| `DEADLOCK` | The set of deadlocked threads changes and isn't empty. | Critical | `jvm` |
| `HEAP_PRESSURE` | Post-GC usage stays at or above `HeapPressurePct` for `HeapPressureSustain`. | Degraded, critical at 97% | `jvm` |
| `GC_PRESSURE` | Pauses take at least `GcPressurePct` of `GcPressureWindow` with at least 80% sample coverage. | Degraded | `jvm` |
| `CPU_SATURATION` | Server process CPU stays at or above `CpuSaturationPct` for `CpuSaturationSustain`. | Degraded | `jvm` |
| `NET_SATURATION` | Inbound reaches `NetInMbps` or outbound reaches `NetOutMbps` for `NetSustain`. | Degraded | `net` |
| `PLAYER_DROP` | Players fall at least `PlayerDropPct` percent from a peak of at least `PlayerDropMinPlayers` within `PlayerDropWindow`. | Degraded | `server` |
| `LOG_ERROR` | A non-Hybox `SEVERE` log record passes the [filters](#log-error-filters). | Degraded | `server` |
| `MANUAL` | `/hybox dump`, dashboard capture or profile | Info | `server` |
| `UNCLEAN_SHUTDOWN` | Startup recovers a crashed run. | Degraded | None. It skips cooldown, debounce and the post-incident wait. |

**What you see:** [Staff alerts](/mod/hybox/using-hybox#staff-alerts) and [Discord](/mod/hybox/privacy#discord) use the incident headline. Look for these prefixes in the server log:

- Accepted automatic incident: `<Severity> incident: <headline>. Saving the bundle now.`
- Saved: `<Severity> incident saved: <headline>. Bundle <path>, <size>.` Size appears when known. Recovery logs only the saved incident line.
- Both lines end with the staff result, for example `Alerted 2 staff members in game.` A failed save says `The bundle was not saved.`

| Trigger | Headline |
| --- | --- |
| `HEARTBEAT_STALL` | `World <world> stopped responding for <time>`. Only a saved stall that did not recover during the wait adds ` and was still frozen when the bundle was saved`. |
| `TICK_DEGRADED` | `World <world> is slow: <n> ms per tick` |
| `WORLD_FAILURE` | `World <world> failed` adds the exception class and message when available. |
| `DEADLOCK` | `<n> threads are deadlocked` |
| `HEAP_PRESSURE` | `Heap <n>% full after GC` |
| `GC_PRESSURE` | `<n>% of the time spent in GC pauses` |
| `CPU_SATURATION` | `Server CPU at <n>%` |
| `NET_SATURATION` | `Inbound traffic at <n> Mbit/s` or `Outbound traffic at <n> Mbit/s` |
| `PLAYER_DROP` | `Players dropped from <peak> to <now>` |
| `LOG_ERROR` | `Server error: <exception class>: <message>` or `Server error: <first log line>` without an exception. With no text it reads `Server error logged`. |
| `MANUAL` | `Manual capture`, `Manual capture: profile lead-up` or `Manual capture: profile session`. No incident log or staff alert. Discord only attempts a saved post. |
| `UNCLEAN_SHUTDOWN` | `Recovered after an unclean shutdown`, logged at the next startup |

**Heartbeats and slow ticks:** Checked every 250 ms, or a quarter of `StallDegradedMs` below 1 second. The saved bundle uses the final stall duration and severity. [Auto tick limits](/mod/hybox/configuration#trigger) follow each world's tick budget.

**Every 5 seconds:** Hybox checks deadlocks, heap, GC, CPU and network.

- Heap uses the old generation pool's maximum, or the first heap pool without one.
- GC counts pauses, excluding concurrent collectors.
- Network uses each direction's highest rate across interfaces.

**Player drop:** Every `Jfr.SampleInterval`, counting players loading or changing worlds.

A detector can fire even if the capture is skipped. Tick, heap, GC, CPU and network re-arm below 90% of threshold. Heartbeat re-arms when the world responds, player drop when the drop condition clears.

`/hybox status --verbose` shows `Triggers skipped: 0` or a breakdown such as `Triggers skipped: 3 (1 busy, 2 dropped)`. Busy counts manual captures refused because another capture is in progress and profile captures that cannot be queued. A refused profile start does not increase Busy. If the executor rejects the start, it increases Rejected. Dropped counts automatic triggers during a capture. Rejected counts refused work. Disabled capture, storage, cooldown and debounce skips do not count.

### Log error filters

All four checks must pass:

1. `LogErrorRequireThrowable` requires an exception when enabled.
2. `LogErrorSkipSentry` excludes exceptions Hytale marks to skip Sentry when enabled.
3. No `LogErrorIgnore` pattern matches the exception class and message or, without an exception, the first 200 characters of the first nonempty log line. Matching is case-sensitive by default.
4. The error hasn't fired within `LogErrorDedupeWindow`. Hybox matches exception class, message and top stack frame, or logger and first line.

## Before a capture

Hybox checks in order. Every profile’s final bundle skips cooldown and debounce. The lead-up saved with `--keep-buffer=false` skips them too.

1. **One at a time:** During a capture or post-incident wait, Hybox drops automatic triggers and queues profile starts until saving finishes. Manual captures reply `A capture is already running. Try again when it ends.`
2. **Capture on:** With `Capture.Enabled` off, no trigger saves a bundle. Manual captures reply `Capture disabled by configuration.`
3. **Storage:** Reaching a staging or repository byte [limit](/mod/hybox/configuration#retention) blocks new captures. Manual captures reply `Capture skipped. Recording storage is full. Run /hybox status --verbose.`
4. **Cooldown:** Reject triggers within `Cooldown` of any accepted trigger, including manual captures, except kinds in `CooldownExemptKinds`. A manual capture replies `Capture skipped. Another capture ran too recently. See the cooldown in /hybox settings.`
5. **Debounce:** Reject the same kind and scope within `Debounce`.

## Severity

**Degraded:** Hybox records for up to `Jfr.PostIncidentMaxWait` and takes up to `Jfr.ThreadDumpCount` dumps, `Jfr.ThreadDumpInterval` apart. Heartbeat, tick and GC recovery end the wait early. Other triggers wait the full time. Players with `.dump` can skip the wait from the dashboard.

**Critical or info:** Save immediately with one thread dump if `Jfr.ThreadDumpCount` is above 0.
