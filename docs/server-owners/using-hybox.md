---
title: "Using Hybox"
order: 2
published: true
---

Hybox records from startup and saves bundles on [triggers](/mod/hybox/triggers).

## Commands

[Permission nodes](/mod/hybox/installing-hybox#permissions) start with `xytronix.hybox.command.hybox`. In game, `/hybox list`, `triggers` and `histogram` also need `.ui` to open their dashboard tabs.

| Command | Node | Action |
| --- | --- | --- |
| `/hybox`, `/hybox ui` | `.ui` | Open the dashboard, or use bare `/hybox` in console to list commands. |
| `/hybox dump` | `.dump` | Unless MANUAL is exempt, a dump within Trigger.Cooldown of the last accepted trigger replies `Capture skipped. Another capture ran too recently. See the cooldown in /hybox settings.` |
| `/hybox incident [id]` | `.incident` | Open an incident in game or print its summary and bundle path in console. Pass `latest`, the default, a full ID, the file name or the last part, like `000001`. |
| `/hybox profile [lag\|memory] [--minutes=5] [--keep-buffer=true]` | `.profile` | Start a [profile](#profiling). |
| `/hybox profile stop` | `.profile` and `.profile.stop` | End the profile and save it. |
| `/hybox profile cancel` | `.profile` and `.profile.cancel` | [Discard a profile](#canceling) without saving. |
| `/hybox status [--verbose]` | `.status` | Check recorder health, adding paths and settings with `--verbose`. In game, paths are shortened. |
| `/hybox list [--count=5] [--details]` | `.list` | Open Incidents or list 1 to 50 incidents in console, with paths for `--details`. |
| `/hybox triggers [--details]` | `.triggers` | Open Triggers or list detector states in console, with thresholds for `--details`. |
| `/hybox histogram` | `.histogram` | Open Heap or list the 10 largest heap classes in console. |
| `/hybox trend [--days=7]` | `.trend` | Chart 1 to 30 days in game, or write `trend-report.html` from console or with **Save trend as HTML**. |
| `/hybox settings` | `.settings` | Edit settings in game only. |
| `/hybox reload` | `.reload` | Reload `hybox.json`. |

**`/hybox histogram` pauses the server**, often for seconds. `/hybox trend` needs `Metrics.Enabled`.

## Dashboard

**Incidents** groups repeats by trigger and world, such as "Freeze, 4 times". Select "Show manual captures" to include manual bundles and profiles. Don't share bundles marked ["Not cleaned"](/mod/hybox/privacy#uncleaned-bundles).

**Storage** shows "Near limit" at 90% of `Retention.MaxTotalBytes`, "Low disk space" below 2 GiB or 5% free and "Under pressure" when a staging or repository limit blocks captures. Check the log for `Failed to list incident directory <path>` if the bundle count looks wrong.

## Incidents

The player starting a capture gets the bundle size and folder when it finishes. Bundle IDs combine the time and a counter that resets at startup, like `20261117-142530.123+0000-000001`. Unzip a bundle and open [report.html](/mod/hybox/reading-a-report) for the full report.

After a crash, startup rebuilds an `UNCLEAN_SHUTDOWN` bundle from the previous JFR repository or `live/rolling.jfr`.

### Staff alerts

Online players with `.incident` get a toast and chat line at each step:

- Accepted: "Degraded incident: World default stopped responding for 2.1 s. Hybox is saving the bundle now."
- Saved: "Critical incident saved: World default stopped responding for 4 min 20 s. Open it with /hybox incident."
- Failed or canceled: `"<Severity> incident: <headline>. Hybox could not save the bundle. See the server log."`

Alerts pause for 5 minutes unless severity rises. The next alert adds how many incidents it skipped. Manual captures and profiles skip staff alerts. [Discord](/mod/hybox/privacy#discord) has separate rules.

## Profiling

Record extra detail for 1 to 30 minutes. Hybox saves the profile at the end. With `--keep-buffer=false` it also saves the earlier recording before starting.

| Mode | Records | Opens on |
| --- | --- | --- |
| `lag`, the default | JFR `profile` preset, CPU samples every 10 ms and lock waits from 10 ms | Diagnosis |
| `memory` | All `lag` data, up to 1000 allocation samples per second instead of 300 and what keeps long-lived objects alive | Memory & GC |
Check available recording space before starting a long profile. Memory mode samples up to 1,000 allocations a second instead of 300.
**Memory profiles request GC root paths. The search has a one-second cutoff and can pause the server during a dump.**

`--keep-buffer=true` includes pre-profile history by default. With `false`, Hybox saves that history separately and starts a fresh recording.

### Incidents during a profile

An incident saves immediately with profile detail and a "During profile" label naming the mode. The profile continues and marks the incident on its charts.

If an incident is saving, the command and dashboard say "Profile queued, starts once the incident is saved."

### Canceling

Use `/hybox profile cancel` or **Cancel** for a running or queued profile, or one waiting behind an incident. That incident is never delayed or dropped. Expect `"Profile canceled. Nothing was saved. Started by <name>."` or `"Queued profile canceled. It never started. Started by <name>."` Console starts show "the console" as the name.

## Trends

With `Metrics.Enabled`, Hybox records health every `Jfr.SampleInterval`, including target TPS, view and hot radii and loaded sections. Process RSS is Linux only.

Each slice of `/hybox trend` shows the average as a line and the minimum to maximum as a band. Gaps over three sample intervals appear as shaded downtime.

Both views follow the report [chart rules](/mod/hybox/reading-a-report#charts). In `trend-report.html`, red dashed incident lines link to bundles.

## Placeholders

Optional [PlaceholderAPI](https://github.com/PlaceholderAPI/PlaceholderAPI/tree/hytale) adds these values to scoreboards, chat and plugins.

| Placeholder | Shows |
| --- | --- |
| `%hybox_tps%` | Slowest world's TPS, as on the dashboard |
| `%hybox_tps_<world>%` | One world's TPS, like `%hybox_tps_default%` |
| `%hybox_mspt%` | Slowest world's tick time in ms |
| `%hybox_mspt_<world>%` | One world's tick time in ms |
| `%hybox_status%` | `OK`, `Degraded` below 90% of target TPS, `Critical` below 50% |
| `%hybox_heap%` | Heap used as a percentage of maximum |
| `%hybox_last_incident%` | Age of newest bundle on disk at the last refresh, including manual and profile bundles, like `12 min ago`, or `none` |
| `%hybox_incidents_today%` | Bundles from today on disk at the last refresh, including manual and profile bundles. The file list refreshes at startup and after each save. |

TPS, tick time, status and heap update every `Jfr.SampleInterval` and show `Waiting` before the first sample. Unknown placeholders and worlds stay unchanged. Test with `/papi parse me %hybox_status%`.

## Sharing a bundle

Check the bundle using [Privacy](/mod/hybox/privacy), then share only that checked zip. Do not send the whole Hybox folder. Review the [Copy summary](/mod/hybox/reading-a-report#sharing-a-report) before pasting it.
