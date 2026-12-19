---
title: "Configuration"
order: 1
published: true
---

Hybox creates `mods/Xytronix_Hybox/hybox.json` with defaults on first start. Edit it and run `/hybox reload`, or save changes in `/hybox settings`. A reload replies like `Reloaded. Changed: Trigger, Discord. Restart required for: Jfr.SampleInterval`. During a capture or profile it replies `Reload failed: capture or profile session is busy.`

Only keys marked **restart** need a server restart. Others apply on reload, with the plugin exceptions under [Capture](#capture).

The settings page covers every key with a range below, detector switches, `Capture.Enabled`, `Metrics.Enabled`, `Metrics.Cpu`, `Metrics.Allocation` and `Jfr.OldObjectSampling`. Use the file for other settings and to enter zero where the page does not allow it. Check the zero rule for each key below.

Use ISO-8601 durations like `"PT10S"` or `"PT168H"` and sizes in bytes. A value that is not a valid duration or number makes the whole file unreadable. Leave `Version` at `1`.

Hybox checks positive durations and sizes before converting them to display units. It warns and clamps values outside the range without editing `hybox.json`. For example, `Jfr.MaxAge` of `"PT30S"` becomes five minutes. Follow each key’s zero and default rules.

- Check the [warning](/mod/hybox/troubleshooting#configuration) for the value used: `Config <key> (<setting>) is <value>, outside the allowed range <min> to <max>. Using <value>. hybox.json was not changed.`
- An unreadable file stops Hybox at startup or leaves settings unchanged on reload.
- Restart for changes labeled "Needs a restart" in settings. Check the reload reply for file-only keys.

## Jfr

| Key | Type | Default | Range | Applies | Meaning |
| --- | --- | --- | --- | --- | --- |
| `MaxAge` | duration ≥ 0 | 15 minutes | 5 minutes to 1 day | restart | Recording history, unlimited at `0` |
| `MaxSizeBytes` | integer ≥ 0 | `268435456` = 256 MiB | 16 MiB to 8 GiB | restart | Disk limit, unlimited at `0` |
| `RecordingName` | string | `"hybox"` | | restart | JFR recording name |
| `DisabledEvents` | list of strings | `[]` | | restart | JFR events to disable, with no warning for misspellings |
| `Configuration` | string | `"default"` | | restart | If a preset other than `profile` fails to load, Hybox tries its lag settings. If `profile` cannot load, it uses no preset. |
| `SampleInterval` | duration | 10 seconds | 5 seconds to 5 minutes | restart | Sample ticks, players, plugin gauges and health. `0` uses 5 seconds. |
| `SnapshotInterval` | duration ≥ 0 | 10 minutes | 0 to 1 day | restart | Write `live/rolling.jfr` for crash recovery unless `0`. |
| `OldObjectSampling` | boolean | `true` | | restart | Record allocation sites for long-lived objects. |
| `PostIncidentMaxWait` | duration ≥ 0 | 2 minutes | 0 to 10 minutes | reload | Maximum [wait](/mod/hybox/triggers#severity), immediate save at `0` |
| `ThreadDumpCount` | integer | `3` | 0 to 20 | reload | Dumps per incident, none at `0` |
| `ThreadDumpInterval` | duration ≥ 0 | 10 seconds | 1 second to 2 minutes | reload | Time between dumps during the wait. At `0` only the first dump can run. |

The `default` preset skips thread sleep, monitor waits, native method samples and the [JFR events](/mod/hybox/privacy#the-recording) for initial environment variables, initial security properties, Java and native agents, process starts, process lists, socket reads and writes and TLS handshakes. The report can read selected initial system properties before Hybox removes those events from the bundled recording.

`default` records thread parks and monitor entries from 500 ms. `profile` records them from 10 ms. Reports list lock waits from 500 ms with either preset.

## Trigger

See [Triggers](/mod/hybox/triggers) for detector rules. Durations must be ≥ 0.

| Key | Type | Default | Range | Meaning |
| --- | --- | --- | --- | --- |
| `Modules.<Name>` | boolean | `true` except `LogError` is `false` | | Switch individual detectors on or off. |
| `Cooldown` | duration | 30 seconds | 0 to 1 hour | Block other triggers after an accepted trigger. |
| `Debounce` | duration | 2 seconds | 0 to 1 hour | Block repeats of the same kind and scope. |
| `CooldownExemptKinds` | list of strings | `["DEADLOCK", "HEARTBEAT_STALL", "WORLD_FAILURE"]` | | Kinds that bypass cooldown |
| `StallDegradedMs`, `StallCriticalMs` | integer > 0 | `2000`, `10000` | 500 ms to 10 minutes | Degraded and critical heartbeat delays in ms |
| `TickAvgDegradedMs`, `TickAvgCriticalMs` | integer ≥ 0 | `0`, `0` | 0 for Auto, or 10 ms to 10 seconds | Degraded and critical 1-minute average tick times in ms |
| `HeapPressurePct`, `HeapPressureSustain` | percent, duration | `90`, 60 seconds | 50% to 100%, 0 to 1 hour | Percent `0` disables. |
| `GcPressurePct`, `GcPressureWindow` | percent, duration | `5`, 60 seconds | 1% to 90%, 10 seconds to 1 hour | Either `0` disables. |
| `CpuSaturationPct`, `CpuSaturationSustain` | percent, duration | `95`, 60 seconds | 10% to 100%, 0 to 1 hour | Percent `0` disables. |
| `NetInMbps`, `NetOutMbps`, `NetSustain` | integer ≥ 0, duration | `0`, `0`, 30 seconds | 0 to 100000 Mbit/s, 0 to 1 hour | `0` Mbit/s disables that direction. |
| `PlayerDropPct`, `PlayerDropWindow`, `PlayerDropMinPlayers` | percent, duration, integer ≥ 0 | `50`, 60 seconds, `8` | 10% to 100%, 10 seconds to 1 hour, 0 to 1000 | Percent or window `0` disables. |
| `LogErrorRequireThrowable`, `LogErrorSkipSentry` | boolean | `true` | | See [Log error filters](/mod/hybox/triggers#log-error-filters). |
| `LogErrorDedupeWindow` | duration | 15 minutes | 0 to 1 day | `0` turns deduplication off. |
| `LogErrorIgnore` | list of regular expressions | `[]` | | Match the exception class and message, or the first 200 characters of the first nonempty line without an exception. Matching is case-sensitive by default. |

**Module names:** `HeartbeatStall`, `TickDegraded`, `Deadlock`, `HeapPressure`, `GcPressure`, `CpuSaturation`, `NetSaturation`, `PlayerDrop`, `LogError`.

**Auto:** `0` uses 3 times each world's [tick budget](/mod/hybox/reading-a-report#tick-budget) for degraded and 7.5 times for critical. At 30 TPS that's 100 ms and 250 ms. `100` for degraded and `250` for critical also select Auto. Other positive values set fixed limits for all worlds. Critical never falls below degraded.

## Retention

Hybox deletes old bundles only after saving a new one and always keeps the newest. The reply to a manual capture names the deletions, like `Removed 2 bundles older than 7 days.` Each deletion is logged as `Retention removed <file> (<size>): <rule>.`

`MaxCount`, `MaxTotalBytes`, `StagingMaxTotalBytes` and `RepositoryMaxTotalBytes` are unlimited at `0`. At zero either `FailedRecordingMaxCount` or `StagingMaxAge` keeps only the newest failed recording in each staging folder.

`RepositoryMaxAge` at zero blocks captures while a retained repository has an older JFR chunk. Check `/hybox status --verbose` and preserve needed recordings before removing them.

| Key | Type | Default | Range | Meaning |
| --- | --- | --- | --- | --- |
| `MaxCount` | integer ≥ 0 | `25` | 1 to 1000 | Most bundles kept |
| `MaxTotalBytes` | integer ≥ 0 | `1073741824` = 1 GiB | 64 MiB to 1 TiB | Total bundle size limit |
| `MaxAge` | duration ≥ 0 | 7 days | 1 to 365 days | Delete older bundles. At `0` only the newest bundle survives each capture. Status excludes it from the expired count. |
| `FailedRecordingMaxCount` | integer ≥ 0 | `5` | | Recordings kept in `temp/failed/` |
| `StagingMaxTotalBytes`, `StagingMaxAge` | integer ≥ 0, duration ≥ 0 | `536870912` = 512 MiB, 7 days | | Limit `temp/` and `live/recover/`, deleting older failed recordings. |
| `RepositoryMaxTotalBytes`, `RepositoryMaxAge` | integer ≥ 0, duration ≥ 0 | `1073741824` = 1 GiB, 7 days | | Limit unrecovered JFR repositories from crashed runs. Hybox deletes none of them and blocks captures instead. |

## Capture

See [Privacy](/mod/hybox/privacy) for bundle contents. Enabling `AllowModConfigOptIn` or `AllowPluginExtras` takes effect for plugins only after restart.

| Key | Type | Default | Meaning |
| --- | --- | --- | --- |
| `Enabled` | boolean | `true` | `false` stops all bundles, including manual, profile and crash recovery bundles. |
| `Artifacts` | list of strings | all ten | Parts to write: `jfr`, `report`, `env`, `threads`, `serverLog`, `plugins`, `worlds`, `heartbeats`, `server`, `metrics`. A list of exactly the first nine also gets `metrics`. |
| `LogTailLines` | integer ≥ 0 | `500` | Server log lines, up to 256 KiB. |
| `IncludeServerLog` | boolean | `true` | Include the masked log tail. |
| `IncludeServerConfig`, `IncludeModConfigs` | boolean | `false` | Include server or mod configs, which [may reveal secrets](/mod/hybox/privacy#report-sections). |
| `AllowModConfigOptIn`, `AllowPluginExtras` | boolean | `true` | Let plugins add configs or bundle files. |
| `HeapHistogram` | boolean | `false` | Adding a heap histogram to each report pauses the server. |
| `RedactPatterns` | list of regular expressions | seven built-in patterns | A custom list replaces the [configurable rules](/mod/hybox/privacy#redaction). The four fixed address checks still run. |

## Discord

See [Privacy](/mod/hybox/privacy#discord) for message contents.

| Key | Type | Default | Meaning |
| --- | --- | --- | --- |
| `WebhookUrl` | string | `""` | Empty disables Discord. |
| `Cooldown` | duration ≥ 0 | 1 minute | The timer starts at admission, even on delivery failure. Critical messages bypass and restart it. Save and failure follow-ups bypass it without restarting it. |
| `RequestTimeout` | duration > 0 | 10 seconds | Set a positive timeout. Hybox warns and uses ten seconds for zero or a negative value. |
| `Username` | string | `"Hybox"` | Name shown on the message. |
| `ServerName` | string | `""` | Prefix messages with this name or, if empty, the server name from Hytale's `config.json`. |

## Metrics

Changing a `Prometheus` key restarts the endpoint.

| Key | Type | Default | Meaning |
| --- | --- | --- | --- |
| `Enabled` | boolean | `true` | Write `metrics/health-<yyyyMMdd>.csv` for `/hybox trend` and report history. Expect one row per `Jfr.SampleInterval`, about 8,640 rows per full day at the default 10 seconds. Check a complete file to estimate disk use. |
| `RetentionDays` | integer | `7` | Days to keep metrics, 1 to 365, `7` for values ≤ 0 |
| `Cpu` | boolean | `true` | Record process CPU use. |
| `Allocation` | boolean | `false` | Record the heap allocation rate. |
| `Prometheus.Enabled` | boolean | `false` | Serve `http://<Bind>:<Port>/metrics` [without authentication](/mod/hybox/privacy#prometheus). |
| `Prometheus.Port` | integer | `9099` | Values outside 1 to 65535 use `9099`. |
| `Prometheus.Bind` | string | `"127.0.0.1"` | Blank uses `127.0.0.1`. |

Prometheus includes metrics from mod [JFR events](/mod/hybox/plugin-api#jfr-events).

All names start with `hybox_`:

- `hybox_plugin_gauge` and `hybox_plugin_counter` have a `name` label.
- `hybox_mod_gauge` and `hybox_mod_counter` have `mod` and `name` labels. Mod counters reset to 0 at startup or when Prometheus is enabled.
