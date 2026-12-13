---
title: "Configuration"
order: 1
published: true
---

Hybox creates `mods/Xytronix_Hybox/hybox.json` with defaults on first start. Edit it and run `/hybox reload`, or save changes in `/hybox settings` to reload automatically. Reloads list changes and restart requirements. You can't reload during a capture or profile.

Only keys marked **restart** need a server restart. Others apply on reload, with the plugin exceptions under [Capture](#capture).

The settings page covers [Allowed ranges](#allowed-ranges), detector switches and `Capture.Enabled`. Use the file for other settings and to enter `0` for `Retention` limits, `Jfr.MaxAge`, `Jfr.MaxSizeBytes` or percentages.

Use ISO-8601 durations like `"PT10S"`, `"PT15M"` or `"PT168H"` and sizes in bytes. Leave `Version` at `1`.

At startup and reload, positive values outside a range use the nearest limit. Hybox warns once per value with both numbers, without editing the file. Other invalid values trigger a [warning](/mod/hybox/troubleshooting#configuration) and use defaults. An unreadable file stops Hybox at startup or leaves settings unchanged on reload.

## Allowed ranges

| Settings page name | Key | Range |
| --- | --- | --- |
| Heartbeat stall: Degraded, Critical | `Trigger.StallDegradedMs`, `Trigger.StallCriticalMs` | 500 ms to 10 minutes |
| Slow ticks: Degraded, Critical | `Trigger.TickAvgDegradedMs`, `Trigger.TickAvgCriticalMs` | 0 for Auto, or 10 ms to 10 seconds |
| Heap pressure: Heap used | `Trigger.HeapPressurePct` | 50% to 100% |
| Heap pressure: Sustain | `Trigger.HeapPressureSustain` | 0 seconds to 1 hour |
| GC pressure: GC time | `Trigger.GcPressurePct` | 1% to 90% |
| GC pressure: Window | `Trigger.GcPressureWindow` | 10 seconds to 1 hour |
| CPU saturation: CPU used | `Trigger.CpuSaturationPct` | 10% to 100% |
| CPU saturation: Sustain | `Trigger.CpuSaturationSustain` | 0 seconds to 1 hour |
| Network saturation: In, Out | `Trigger.NetInMbps`, `Trigger.NetOutMbps` | 0 to 100000 Mbit/s |
| Network saturation: Sustain | `Trigger.NetSustain` | 0 seconds to 1 hour |
| Player drop: Player loss | `Trigger.PlayerDropPct` | 10% to 100% |
| Player drop: Window | `Trigger.PlayerDropWindow` | 10 seconds to 1 hour |
| Player drop: Min players | `Trigger.PlayerDropMinPlayers` | 0 to 1000 |
| Log errors: Repeat window | `Trigger.LogErrorDedupeWindow` | 0 seconds to 1 day |
| Cooldown | `Trigger.Cooldown` | 0 seconds to 1 hour |
| Debounce | `Trigger.Debounce` | 0 seconds to 1 hour |
| Capture and storage: Max bundles | `Retention.MaxCount` | 1 to 1000 |
| Capture and storage: Total | `Retention.MaxTotalBytes` | 64 MiB to 1 TiB |
| Capture and storage: Age | `Retention.MaxAge` | 1 to 365 days |
| Metrics history: Keep | `Metrics.RetentionDays` | 1 to 365 days |
| Incident evidence: Max wait | `Jfr.PostIncidentMaxWait` | 0 seconds to 10 minutes |
| Incident evidence: Dump count | `Jfr.ThreadDumpCount` | 0 to 20 |
| Incident evidence: Dump every | `Jfr.ThreadDumpInterval` | 1 second to 2 minutes |
| Recording: History | `Jfr.MaxAge` | 5 minutes to 1 day |
| Recording: Size | `Jfr.MaxSizeBytes` | 16 MiB to 8 GiB |
| Recording: Sample every | `Jfr.SampleInterval` | 5 seconds to 5 minutes |
| Recording: Snapshot | `Jfr.SnapshotInterval` | 0 minutes to 1 day |

Changed recording settings appear under "Needs a restart" until you restart.

## Jfr

| Key | Type | Default | Applies | Meaning |
| --- | --- | --- | --- | --- |
| `MaxAge` | duration ≥ 0 | 15 minutes | restart | Recording history, unlimited at `0` |
| `MaxSizeBytes` | integer ≥ 0 | `268435456` = 256 MiB | restart | Disk limit, unlimited at `0` |
| `RecordingName` | string | `"hybox"` | restart | JFR recording name |
| `DisabledEvents` | list of strings | `[]` | restart | JFR events to disable, with no warning for misspellings |
| `Configuration` | string | `"default"` | restart | JFR preset, falling back to `profile`, then no preset |
| `SampleInterval` | duration | 10 seconds | restart | Sample ticks, players, plugin gauges and health. |
| `SnapshotInterval` | duration ≥ 0 | 10 minutes | restart | Write `live/rolling.jfr` for crash recovery unless `0`. |
| `OldObjectSampling` | boolean | `true` | restart | Record allocation sites for long-lived objects. |
| `PostIncidentMaxWait` | duration ≥ 0 | 2 minutes | reload | Maximum [wait](/mod/hybox/triggers#severity), immediate save at `0` |
| `ThreadDumpCount` | integer | `3` | reload | Dumps per incident, none at `0` |
| `ThreadDumpInterval` | duration ≥ 0 | 10 seconds | reload | Time between thread dumps during the wait. |

`default` skips thread sleep, monitor wait, native method samples and [events removed for privacy](/mod/hybox/privacy#the-recording). It records thread parks and monitor entries from 500 ms. `profile` keeps all these event types and records lock waits from 10 ms.

## Trigger

See [Triggers](/mod/hybox/triggers) for detector rules. Durations must be ≥ 0.

| Key | Type | Default | Meaning |
| --- | --- | --- | --- |
| `Modules.<Name>` | boolean | `true` except `LogError` is `false` | Switch individual detectors on or off. |
| `Cooldown` | duration | 30 seconds | Block other triggers after an accepted trigger. |
| `Debounce` | duration | 2 seconds | Block repeats of the same kind and scope. |
| `CooldownExemptKinds` | list of strings | `["DEADLOCK", "HEARTBEAT_STALL", "WORLD_FAILURE"]` | Kinds that bypass cooldown |
| `StallDegradedMs`, `StallCriticalMs` | integer > 0 | `2000`, `10000` | Degraded and critical heartbeat delays in ms |
| `TickAvgDegradedMs`, `TickAvgCriticalMs` | integer ≥ 0 | `0`, `0` | Degraded and critical average tick times in ms, or Auto below |
| `HeapPressurePct`, `HeapPressureSustain` | percent, duration | `90`, 60 seconds | Percent `0` disables. |
| `GcPressurePct`, `GcPressureWindow` | percent, duration | `5`, 60 seconds | Either `0` disables. |
| `CpuSaturationPct`, `CpuSaturationSustain` | percent, duration | `95`, 60 seconds | Percent `0` disables. |
| `NetInMbps`, `NetOutMbps`, `NetSustain` | integer ≥ 0, duration | `0`, `0`, 30 seconds | `0` Mbit/s disables that direction. |
| `PlayerDropPct`, `PlayerDropWindow`, `PlayerDropMinPlayers` | percent, duration, integer ≥ 0 | `50`, 60 seconds, `8` | Percent or window `0` disables. |
| `LogErrorRequireThrowable`, `LogErrorSkipSentry` | boolean | `true` | See [Log error filters](/mod/hybox/triggers#log-error-filters). |
| `LogErrorDedupeWindow` | duration | 15 minutes | `0` turns deduplication off. |
| `LogErrorIgnore` | list of regular expressions | `[]` | Ignore matching errors. |

**Module names:** `HeartbeatStall`, `TickDegraded`, `Deadlock`, `HeapPressure`, `GcPressure`, `CpuSaturation`, `NetSaturation`, `PlayerDrop`, `LogError`.

**Auto:** `0` uses 3 times each world's [tick budget](/mod/hybox/reading-a-report#tick-budget) for degraded and 7.5 times for critical. At 30 TPS that's 100 ms and 250 ms. `100` for degraded and `250` for critical also select Auto. Other positive values set fixed limits for all worlds. Critical never falls below degraded.

## Retention

Hybox deletes old bundles only after saving a new one, never at startup. It keeps the newest bundle. The capture message reports deletions, for example "Removed 15 bundles older than 7 days".

Byte and count limits are unlimited at `0`. Reaching a staging or repository limit blocks new captures.

| Key | Type | Default | Meaning |
| --- | --- | --- | --- |
| `MaxCount` | integer ≥ 0 | `25` | Most bundles kept. |
| `MaxTotalBytes` | integer ≥ 0 | `1073741824` = 1 GiB | Total bundle size limit |
| `MaxAge` | duration ≥ 0 | 7 days | Delete older bundles, all but the newest at `0`. |
| `FailedRecordingMaxCount` | integer ≥ 0 | `5` | Recordings kept in `temp/failed/` |
| `StagingMaxTotalBytes`, `StagingMaxAge` | integer ≥ 0, duration ≥ 0 | `536870912` = 512 MiB, 7 days | Limit `temp/` and `live/recover/`, deleting older failed recordings. |
| `RepositoryMaxTotalBytes`, `RepositoryMaxAge` | integer ≥ 0, duration ≥ 0 | `1073741824` = 1 GiB, 7 days | Limit unrecovered JFR repositories from crashed runs. |

## Capture

See [Privacy](/mod/hybox/privacy) for bundle contents. Enabling `AllowModConfigOptIn` or `AllowPluginExtras` takes effect for plugins only after restart.

| Key | Type | Default | Meaning |
| --- | --- | --- | --- |
| `Enabled` | boolean | `true` | `false` stops all bundles, including manual, profile and crash recovery bundles. |
| `Artifacts` | list of strings | all ten | Parts to write: `jfr`, `report`, `env`, `threads`, `serverLog`, `plugins`, `worlds`, `heartbeats`, `server`, `metrics`. |
| `LogTailLines` | integer ≥ 0 | `500` | Server log lines, up to 256 KiB. |
| `IncludeServerLog` | boolean | `true` | Include the log tail with player names, IP addresses and paths masked. |
| `IncludeServerConfig`, `IncludeModConfigs` | boolean | `false` | Include server or mod configs, which [may reveal secrets](/mod/hybox/privacy#report-sections). |
| `AllowModConfigOptIn`, `AllowPluginExtras` | boolean | `true` | Let plugins add configs or bundle files. |
| `HeapHistogram` | boolean | `false` | Adding a heap histogram to each report pauses the server. |
| `RedactPatterns` | list of regular expressions | seven built-in patterns | A custom list replaces the [built-ins](/mod/hybox/privacy#redaction) and masks matches as `[REDACTED]`. |

## Discord

See [Privacy](/mod/hybox/privacy#discord) for message contents.

| Key | Type | Default | Meaning |
| --- | --- | --- | --- |
| `WebhookUrl` | string | `""` | Empty disables Discord. |
| `Cooldown` | duration ≥ 0 | 1 minute | Drop extra messages except critical incidents and save notices for announced incidents. |
| `RequestTimeout` | duration ≥ 0 | 10 seconds | HTTP timeout. |
| `Username` | string | `"Hybox"` | Name shown on the message. |
| `ServerName` | string | `""` | Prefix messages with this name or, if empty, the server name from Hytale's `config.json`. |

## Metrics

Changing a `Prometheus` key restarts the endpoint.

| Key | Type | Default | Meaning |
| --- | --- | --- | --- |
| `Enabled` | boolean | `true` | Write `metrics/health-<yyyyMMdd>.csv` for `/hybox trend` and report history, about 0.7 MiB per day. |
| `RetentionDays` | integer | `7` | Days to keep metrics, `7` for values ≤ 0 |
| `Cpu` | boolean | `true` | Record process CPU use. |
| `Allocation` | boolean | `false` | Record the heap allocation rate. |
| `Prometheus.Enabled` | boolean | `false` | Serve `GET http://<Bind>:<Port>/metrics` **without authentication**. |
| `Prometheus.Port` | integer | `9099` | Values outside 1 to 65535 use `9099`. |
| `Prometheus.Bind` | string | `"127.0.0.1"` | Blank uses `127.0.0.1`. |

Prometheus includes mod [JFR events](/mod/hybox/plugin-api#jfr-events). Refixes writes them by default. To disable them, set `Runtime.Diagnostics.JfrEvents` to `false` in its `config.json`.

All names start with `hybox_`:

- `hybox_plugin_gauge` and `hybox_plugin_counter` have a `name` label.
- `hybox_mod_gauge` and `hybox_mod_counter` have `mod` and `name` labels. `mod` uses the matching loaded plugin ID, such as `IroriPowered:Refixes`. Mod counters sum events and reset to 0 at startup or when Prometheus is enabled.
