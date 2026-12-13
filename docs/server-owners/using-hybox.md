---
title: "Using Hybox"
order: 2
published: true
---

Hybox records from startup and saves bundles on [triggers](/mod/hybox/triggers). No setup needed.

## Commands

[Permission nodes](/mod/hybox/installing-hybox#permissions) start with `xytronix.hybox.command.hybox`. In game, `/hybox list`, `triggers` and `histogram` also need `.ui` to open their dashboard tabs.

| Command | Node | Action |
| --- | --- | --- |
| `/hybox`, `/hybox ui` | `.ui` | Open the dashboard, or use bare `/hybox` in console to list commands. |
| `/hybox dump` | `.dump` | Save a bundle now. |
| `/hybox incident [id]` | `.incident` | Open the latest incident or specify its full ID or last part, like `000001`. |
| `/hybox profile [lag\|memory] [--minutes=5] [--keep-buffer=true]` | `.profile` | Start a [profile](#profiling). |
| `/hybox profile stop` | `.profile` and `.profile.stop` | Save the profile now. |
| `/hybox profile cancel` | `.profile` and `.profile.cancel` | [Discard a profile](#canceling) without saving. |
| `/hybox status [--verbose]` | `.status` | Check recorder health, adding paths and settings with `--verbose`. |
| `/hybox list [--count=5] [--details]` | `.list` | Open Incidents or list 1 to 50 incidents in console, with paths for `--details`. |
| `/hybox triggers [--details]` | `.triggers` | Open Triggers or list detector states in console, with thresholds for `--details`. |
| `/hybox histogram` | `.histogram` | Open Heap or list the 10 largest heap classes in console. |
| `/hybox trend [--days=7]` | `.trend` | Chart 1 to 30 days in game or write `trend-report.html` from console. |
| `/hybox settings` | `.settings` | Edit settings in game only. |
| `/hybox reload` | `.reload` | Reload `hybox.json`. |

**`/hybox histogram` pauses the server**, often for seconds. `/hybox trend` needs `Metrics.Enabled`.

Status includes a line like `TPS 30.0, tick 3.9 ms, CPU 9%, heap 0.9 of 4.0 GiB`, the last capture result, storage against retention limits, free disk space and plugin callback problems.

## Dashboard

**Incidents** groups repeats by trigger and world, such as "Freeze, 4 times". Open a row for the newest one. Select "Show manual captures" to include manual bundles and profiles. Don't share bundles marked ["Not cleaned"](/mod/hybox/privacy#bundles-from-older-versions).

**Storage** shows "Near limit" at 90% of `Retention.MaxTotalBytes` and "Low disk space" below 2 GiB or 5% free. It lists bundles older than `Retention.MaxAge` for deletion after the next capture.

## Incidents

The player starting a capture gets the bundle size and folder when it finishes. Find `incidents/incident-<id>.zip` by time and a counter that resets at startup, like `20261117-142530.123+0000-000001`.

Use `/hybox incident` for a summary. Unzip and open [report.html](/mod/hybox/reading-a-report) for the server log, asset packs, config files and mod settings.

After a crash, startup rebuilds an `UNCLEAN_SHUTDOWN` bundle from the previous JFR repository or `live/rolling.jfr`.

### Staff alerts

Online players with `.incident` get a toast and chat line before the post-incident wait:

> Degraded incident: World default stopped responding for 2.1 s. Hybox is saving the bundle now.

They get the final headline on save:

> Critical incident saved: World default stopped responding for 4 min 20 s. Open it with /hybox incident.

On failure or cancellation they get `"<Severity> incident: <headline>. Hybox could not save the bundle. See the server log."`

Alerts pause for 5 minutes unless severity rises. The next alert counts intervening incidents. Manual captures and profiles skip staff alerts. [Discord](/mod/hybox/privacy#discord) has separate rules.

## Profiling

Record extra detail for 1 to 30 minutes. Hybox saves one bundle, then resumes normal recording.

| Mode | Records | Opens on |
| --- | --- | --- |
| `lag`, the default | JFR `profile` preset, CPU samples every 10 ms and lock waits from 10 ms | Diagnosis |
| `memory` | All `lag` data, up to 1000 allocation samples per second instead of 300 and what keeps long-lived objects alive | Memory & GC |

Neither mode has a measurable running cost. Recordings grow about three times as fast.

**A memory profile pauses the server for up to 1 second when it ends.** Each bundle saved during it, including incidents and crash backups, causes the same pause.

`--keep-buffer=true` includes pre-profile history by default. With `false`, Hybox saves that history separately and starts a fresh recording.

### Incidents during a profile

An incident saves immediately with profile detail and a label like "During profile (lag)". Alerts and cooldown apply. The profile continues and marks the incident on its charts.

If an incident is saving, the command and dashboard say "Profile queued, starts once the incident is saved."

### Canceling

Use `/hybox profile cancel` or **Cancel** for a running or queued profile or a profile bundle waiting behind an incident. This never delays or drops the incident. Expect "Profile canceled. Nothing was saved." or "Queued profile canceled. It never started."

## Trends

With `Metrics.Enabled`, Hybox records health every `Jfr.SampleInterval`, including target TPS, `MaxViewRadius`, median player view and hot radii and loaded sections. Process RSS is Linux only.

`/hybox trend` spans the first to last sample. Each fixed slice shows the average as a line and the minimum to maximum as a band. Gaps over three sample intervals appear as shaded downtime. Below 20% coverage, dashed dividers replace downtime.

Both views use the same [chart scales](/mod/hybox/reading-a-report#charts). Constant values appear as text, like "Players online: 1 the whole time." In `trend-report.html`, red dashed incident lines link to bundles.

## Placeholders

Optional [PlaceholderAPI](https://github.com/PlaceholderAPI/PlaceholderAPI/tree/hytale) adds these values to scoreboards, chat and plugins, even if it loads after Hybox.

| Placeholder | Shows |
| --- | --- |
| `%hybox_tps%` | Slowest world's TPS, as on the dashboard |
| `%hybox_tps_<world>%` | One world's TPS, like `%hybox_tps_default%` |
| `%hybox_mspt%` | Slowest world's tick time in ms |
| `%hybox_mspt_<world>%` | One world's tick time in ms |
| `%hybox_status%` | `OK`, `Degraded` below 90% of target TPS, `Critical` below 50% |
| `%hybox_heap%` | Heap used as a percentage of maximum |
| `%hybox_last_incident%` | Age of newest saved incident, like `12 min ago`, or `none` |
| `%hybox_incidents_today%` | Incidents saved since midnight in the server's time zone |

Values update every `Jfr.SampleInterval` and show `Waiting` before the first sample. Unknown placeholders and worlds stay unchanged. Test with `/papi parse me %hybox_status%`.

## Sharing a bundle

1. Read [Privacy](/mod/hybox/privacy). Unzip and inspect text files, especially `extras/server-log.txt`, configs in `report.html` and plugin files.
2. Check [what the cleaned recording reveals](/mod/hybox/privacy#the-recording).
3. Send the reviewed zip, not a screenshot. Paste **Copy summary** from the report header.
