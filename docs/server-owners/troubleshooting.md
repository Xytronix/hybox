---
title: "Troubleshooting"
order: 5
published: true
---

Run `/hybox status --verbose`. `<...>` marks variable text.

## Startup

| Message | Fix |
| --- | --- |
| `Hybox failed to start.` | Check the following stack trace for the cause. |
| `Failed to load Hybox config from <path>. The existing configuration was not replaced.` | Fix `hybox.json` or move it aside to regenerate defaults. |
| `Failed to write default Hybox config to <path>` | Give the server user write access to `mods/Xytronix_Hybox/`. |
| `Skipping pack at Xytronix_Hybox: missing or invalid manifest.json` | Ignore this asset pack check on the data folder. |
| `Failed to load JFR configurations. Falling back to an unconfigured recording.` | Both presets failed, so set `Jfr.Configuration` to `default` and restart. |
| `JFR recording has no age or size cap (both unlimited). <...>` | Set `Jfr.MaxAge` or `Jfr.MaxSizeBytes` above 0 and restart. |
| `Universe.get() failed. Heartbeats are off until restart.` | Restart to restore heartbeats. |
| `Failed to subscribe to the server log. Log-error captures are off.` | Restart to restore log-error captures. |
| `Failed to start the network sampler. Net-saturation captures are off.` | Retry with `/hybox reload` or restart. |
| `Failed to start Prometheus metrics endpoint.` | Choose a free port and a local `Metrics.Prometheus.Bind`, then reload. |
| `Prometheus cannot read mod JFR events, so it exports no mod metrics until the server restarts.` | Other exports work, but restoring mod metrics requires a restart. |

Report recurring detector or mod metric failures with the stack trace.

## Configuration

| Message | Fix |
| --- | --- |
| `Config <key> must be <rule>. Using default <value>.` | Correct the rejected value. |
| `Config Trigger.StallCriticalMs (<n>) is < Trigger.StallDegradedMs (<n>). Clamping.` | Hybox raises critical to degraded, including `TickAvgCriticalMs` when both tick limits are fixed. |
| `Config <key> (<setting>) is <value>, outside the allowed range <min> to <max>. Using <value>. hybox.json was not changed.` | Save the nearest [allowed value](/mod/hybox/configuration#allowed-ranges) in `hybox.json` or settings. |
| `Skipping invalid Trigger.LogErrorIgnore pattern: <regex>`, `Skipping invalid redact pattern: <regex>` | Fix the regex because a skipped pattern hides nothing. |
| `Reload failed. hybox.json could not be read, so the old settings stay. The server log has the error.` | Fix `hybox.json` and reload. |
| `<setting> must be between <min> and <max>.`, `<setting> must be a whole number between <min> and <max>.`, `<setting> must be 0 for Auto, or between <min> and <max>.`, `<group>: Critical must be at least Degraded.` | The settings page saved nothing. |
| `Unable to read hybox.json. The settings were not changed.` | Check `Unable to read Hybox settings.` in the log and fix `hybox.json`. |
| `Unable to save hybox.json: <error>` | Check read and write permissions on the file and folder. |

## Captures and storage

| Message | Fix |
| --- | --- |
| `Capture skipped. Another capture ran too recently. See the cooldown in /hybox settings.` | Wait out `Trigger.Cooldown`, which includes manual captures. |
| `Capture skipped. Recording storage is full. Run /hybox status --verbose.` | Check the two storage limits below. |
| `Combined staging byte budget reached at <directories>. <...>` | Inspect `temp/` and `live/recover/` before deleting old recordings or raising `Retention.StagingMaxTotalBytes`. |
| `Retained JFR repository age or byte budget reached. <...>` | Inspect crashed repositories listed in `live/jfr-session` before deletion or raising `Retention.RepositoryMaxTotalBytes` or `Retention.RepositoryMaxAge`. |
| `Capture failed. Run /hybox status --verbose for the reason.` | Look for `Capture pipeline failed.` in the server log. |
| `Preserved recording <path> at <path> for recovery or inspection.` | Hybox retries `temp/failed/` recordings at startup. |
| `Rolling snapshot writer disabled to preserve an unrecovered recording at <path>` | Check `live/` permissions to recover `live/rolling.jfr`, then restart. |
| `Failed to write rolling JFR snapshot.` | Check free space and `live/` permissions. |
| `Retention removed <file> (<size>): <rule>.` | Raise `Retention.MaxAge`, `MaxCount` or `MaxTotalBytes` for deletions by `age`, `count` or `size`. |
| `Retention removed failed recording <file> (<size>): <rule>.` | Check `Retention.FailedRecordingMaxCount`, `StagingMaxAge` and `StagingMaxTotalBytes` for `temp/failed/` deletions. |
| `Retention would remove the newest incident. Stopping deletions.` | Raise `Retention.MaxTotalBytes` to fit the newest bundle or lower `Jfr.MaxSizeBytes`. |
| `Failed to delete incident <path>` | Check `incidents/` permissions. |
| `Skipping duplicate bundle entry <path> from plugin '<owner>'. The first entry is kept.` | Report the duplicate path to the plugin author. |

## Commands and profiling

| Message | Fix |
| --- | --- |
| `<action> require(s) permission to use /hybox <command>.` | Grant the missing [permission](/mod/hybox/installing-hybox#permissions). |
| `Profile lead-up capture: <status>. The recording is unchanged.` | With `--keep-buffer=false`, a failed first save prevents profiling. |
| `Failed to switch to the profile settings. The server log has the error.` | Check `Profile session not started:` for the cause. |
| `Unknown profile mode "<mode>". Use lag or memory.` | Check the [profile command](/mod/hybox/using-hybox#commands). |
| `A profile is already queued. It starts once the incident is saved.` | Run `/hybox profile cancel` to replace the one queued profile. |
| `The last profile is still being saved. Try again in a moment.` | Wait for the bundle to finish writing. |
| `The profile bundle is being written now and can no longer be canceled.` | Delete the unwanted bundle after saving. |

## Discord

After a failed delivery, Hybox logs another failure only after a successful delivery.

| Message | Fix |
| --- | --- |
| `Could not reach the Discord webhook, so the alert was not delivered.` | Check the stack trace for a failed request or timeout. |
| `Discord refused the webhook with HTTP <status>. Check Discord.WebhookUrl, the webhook may have been deleted.` | For 401, 403 or 404, recopy the channel webhook into `Discord.WebhookUrl` and run `/hybox reload`. |
| `Discord answered the webhook with HTTP <status>, so the alert was not delivered.` | Later alerts continue after errors such as 5xx. |
| `Discord rate limited the webhook again after Hybox waited, so the alert was dropped.` | After two 429s, separate servers' webhooks or increase `Discord.Cooldown`. |
| `Discord rate limited the webhook and asked Hybox to wait <n> s, longer than 60 s, so the alert was dropped.` | Use the same rate limit fix above. |

## Plugin callbacks

`/hybox status` lists `Warnings:`. With `--verbose`, `Callbacks:` ends with `Last failure: <label>: <reason>`. Labels are `<owner>/diagnostics/<title>`, `<owner>/gauge/<name>` or `<owner>/extras`.

| Warning | Meaning |
| --- | --- |
| `<n> callback failures` | A plugin callback threw an error. |
| `<n> callback timeouts`, `<n> callbacks quarantined` | A callback exceeded its deadline and was disabled. |
| `<n> callbacks rejected` | Earlier calls were running, so Hybox skipped new ones. |
| `callback workers exhausted` | Both callback threads are busy. |

Report failures and timeouts to the plugin author.
