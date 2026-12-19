---
title: "Troubleshooting"
order: 5
published: true
---

Run `/hybox status --verbose`. It adds the config and incident paths, the last capture error, the recording storage state and callback problems. In the tables, `<...>` marks variable text.

## Startup

| Message | Fix |
| --- | --- |
| `Hybox failed to start.` | Check the stack trace that follows. |
| `Failed to load Hybox config from <path>. The existing configuration was not replaced.` | Fix `hybox.json` or move it aside for defaults. |
| `Failed to write default Hybox config to <path>` | Give the server user write access to `mods/Xytronix_Hybox/`. |
| `Skipping pack at Xytronix_Hybox: missing or invalid manifest.json` | Harmless. |
| `Failed to load JFR configurations. Falling back to an unconfigured recording.` | Check the selected preset and whether Java can read and parse the files in lib/jfr. Restore the presets or repair Java if needed, then restart. |
| `JFR recording has no age or size cap (both unlimited). <...>` | Set `Jfr.MaxAge` or `Jfr.MaxSizeBytes` above 0 and restart. |
| `Universe.get() failed. Heartbeats are off until restart.`, `Failed to subscribe to the server log. Log-error captures are off.` | Restart. |
| `Failed to start the network sampler. Net-saturation captures are off.` | Run `/hybox reload` or restart. |
| `Failed to start Prometheus metrics endpoint.` | Choose a free `Metrics.Prometheus.Port` or another `Metrics.Prometheus.Bind`, then reload. A reload retries only when `Enabled`, `Port` or `Bind` changed. Otherwise restart. |
| `Prometheus cannot read mod JFR events, so it exports no mod metrics until the server restarts.` | Restart. |

## Configuration

| Message | Fix |
| --- | --- |
| `Config <key> must be >= 0. Using default <value>.`, `must be > 0`, `must be within 0..100 (0 = disabled)`, `must be non-blank` | Correct the rejected value and reload. Restart for keys marked restart. If you see ``Invalid Hybox config. Falling back to defaults.`` check the whole file. |
| `Config Trigger.StallCriticalMs (<n>) is < Trigger.StallDegradedMs (<n>). Clamping.`, the same for `Trigger.TickAvgCriticalMs` | Hybox raises critical to degraded. Set critical at or above degraded and reload. |
| `Config <key> (<setting>) is <value>, outside the allowed range <min> to <max>. Using <value>. hybox.json was not changed.` | Save a value inside the [range](/mod/hybox/configuration) in `hybox.json` or settings. |
| `Skipping invalid Trigger.LogErrorIgnore pattern: <regex>`, `Skipping invalid redact pattern: <regex>` | Fix the regex. A skipped pattern hides nothing. |
| `Reload failed: hybox.json could not be read. The old settings stay.` | Fix `hybox.json` and reload. Check JSON syntax, duration and number formats and read access. Opening `/hybox settings` in game logs a read failure as `Unable to read Hybox settings.` |
| `Reload failed: Hybox could not initialize the new settings. The old settings stay.` | Check the cause type in the server log. |
| `Reload failed: capture or profile session is busy.` | Reload after the capture or profile ends. |
| `<setting> must be between <min> and <max>.`, `<setting> must be a whole number between <min> and <max>.`, `<setting> must be 0 for Auto, or between <min> and <max>.`, `<setting> must be a whole number, 0 for Auto, or between <min> and <max>.`, `<group>: Critical must be at least Degraded.` | The settings page saved nothing. |
| `Unable to read hybox.json. The settings were not changed.` | Fix `hybox.json`. The log has `Unable to read Hybox settings.` with the cause. |
| `Unable to save hybox.json: <error>` | Check file and folder permissions. |

## Captures and storage

| Message | Fix |
| --- | --- |
| `Capture skipped. Another capture ran too recently. See the cooldown in /hybox settings.` | Wait out `Trigger.Cooldown`. |
| `Capture skipped. Recording storage is full. Run /hybox status --verbose.` | See the next two rows. |
| `Combined staging byte budget reached at <directories>. <...>` | Check `temp/` and `live/recover/`, then delete old recordings or raise `Retention.StagingMaxTotalBytes`. |
| `Retained JFR repository age or byte budget reached. <...>` | Check the crashed repositories listed in `live/jfr-session`, then delete them or raise `Retention.RepositoryMaxTotalBytes` or `RepositoryMaxAge`. |
| `Capture failed. Run /hybox status --verbose for the reason.` | Look for `Capture pipeline failed.` in the server log. |
| `Preserved recording <path> at <path> for recovery or inspection.` | Hybox retries it at startup. |
| `Rolling snapshot writer disabled to preserve an unrecovered recording at <path>` | `live/rolling.jfr` from a crash was not turned into a bundle, usually because `Capture.Enabled` is `false`. Set it to `true` and restart to rebuild the bundle, or move `live/rolling.jfr` away and restart. |
| `Failed to write rolling JFR snapshot.` | Check free space and `live/` permissions. |
| `Retention removed <file> (<size>): <rule>.` | `<rule>` starts with `age`, `count` or `size`. Raise `Retention.MaxAge`, `MaxCount` or `MaxTotalBytes` to keep more. |
| `Retention removed failed recording <file> (<size>): <rule>.` | `<rule>` maps to `Retention.StagingMaxAge`, `FailedRecordingMaxCount` or `StagingMaxTotalBytes`. |
| `Retention would remove the newest incident. Stopping deletions.` | Raise `Retention.MaxTotalBytes` or lower `Jfr.MaxSizeBytes`. |
| `Failed to delete incident <path>` | Check `incidents/` permissions. |
| `Skipping duplicate bundle entry <path> from plugin '<owner>'. The first entry is kept.` | Report it to the plugin author. |

## Commands and profiling

| Message | Fix |
| --- | --- |
| `<action> requires permission to use /hybox <command>.`, `<action> require permission to use /hybox <command>.` | Grant the missing [permission](/mod/hybox/installing-hybox#permissions). |
| `Profile lead-up capture: <status>. The recording is unchanged.` | With `--keep-buffer=false`, the first save failed, so no profile started. |
| `Failed to switch to the profile settings. The server log has the error.` | The log line starts with `Profile session not started:`. |
| `Unknown profile mode "<mode>". Use lag or memory.` | Check the [profile command](/mod/hybox/using-hybox#commands). |
| `A profile session is already running (<n>s remaining).` | Wait, or stop or cancel the running profile. |
| `A profile is already queued. It starts once the incident is saved.` | Run `/hybox profile cancel` to replace the one queued profile. |
| `The last profile is still being saved. Try again in a moment.` | Wait for the bundle to finish writing. |
| `The profile bundle is being written now and can no longer be canceled.` | Delete the unwanted bundle after saving. |
| `The profile is still starting. Try again in a moment.` | Cancel again after a few seconds. |

## Discord

Every Discord message below ends with "Hybox logs this again only after a message goes through." Hybox skips consecutive failures with the same status. A different status, successful request or notifier reload clears that suppression.

| Message | Fix |
| --- | --- |
| `Could not reach the Discord webhook, so the alert was not delivered.` | Check the stack trace. |
| `Discord refused the webhook with HTTP <status>. Check Discord.WebhookUrl, the webhook may have been deleted.` | Recopy the channel webhook into `Discord.WebhookUrl` and reload. |
| `Discord answered the webhook with HTTP <status>, so the alert was not delivered.` | Later alerts continue after errors such as 5xx. |
| `Discord rate limited the webhook again after Hybox waited, so the alert was dropped.` | After two 429s, separate servers' webhooks or increase `Discord.Cooldown`. |
| `Discord rate limited the webhook and asked Hybox to wait <n> s, longer than 60 s, so the alert was dropped.` | Same as above. |

## Plugin callbacks

`/hybox status` lists `Warnings:`. With `--verbose`, `Callbacks:` ends with `Last failure: <label>: <reason>`, where the label starts with the plugin name.

| Warning | Meaning |
| --- | --- |
| `1 callback failure`, `<n> callback failures` | A plugin callback threw an error. |
| `1 callback timeout`, `<n> callback timeouts`, `1 callback quarantined`, `<n> callbacks quarantined` | A callback exceeded its deadline and was disabled. |
| `1 callback rejected`, `<n> callbacks rejected` | Earlier calls were running, so Hybox skipped new ones. |
| `callback workers exhausted` | Both callback threads are busy. |

Report failures and timeouts to the plugin author.
