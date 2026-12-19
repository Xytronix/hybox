---
title: "Privacy"
order: 4
published: true
---

A bundle can reveal server details, names and secrets. Share only files you checked. Do not send the whole Hybox folder. Raw recordings under `live/` and `temp/` are not the cleaned bundle copy. Unzip the bundle and inspect attachment names and contents and any captured webhook URL.

## What a bundle contains

The last column names a `Capture.Artifacts` entry or another [Capture setting](/mod/hybox/configuration#capture).

| File | Contents | Controlled by |
| --- | --- | --- |
| `incident.json` | ID, time, severity, trigger, scope, headline and details | Always included |
| `report.html` | Charts, health, hot threads, history, [report sections](#report-sections) and the server log when `Capture.IncludeServerLog` is on and `Capture.LogTailLines` is positive. The report reads the latest `.log` in `logs/`. The default tail is 500 lines from at most 256 KiB of input. Turn `IncludeServerLog` off to exclude the log from both files. | `report` |
| `recording.jfr` | [Cleaned copy of the recording](#the-recording). `Jfr.MaxAge` and `Jfr.MaxSizeBytes` control the rolling recorder. Check the full time span of a recovered recording before sharing. | `jfr` |
| `env/jvm.txt`, `env/os.txt` | Java and OS versions, shortened `java.home` | `env` |
| `extras/threads.txt`, `extras/threads-<n>.txt` | Thread dumps with mod and Mixin labels | `threads` |
| `extras/server.txt` | Server name, Hytale version and hosting plugin presence | `server` |
| `extras/plugins.txt` | Each plugin's ID, version and name | `plugins` |
| `extras/mixins.txt` | Hyinit’s Mixin details, including file names and recorded problems. Check paths in messages and stack traces. | `plugins` |
| `extras/worlds.txt` | Default world name and player count | `worlds` |
| `extras/heartbeats.txt` | Last heartbeat per world | `heartbeats` |
| `extras/server-log.txt` | [Filtered tail](#chat-and-commands) of the newest file in `logs/`, `Capture.LogTailLines` lines and at most 256 KiB | `serverLog` and `Capture.IncludeServerLog` |
| `extras/metrics/health-<date>.csv` | Tails of the two newest metrics CSVs, up to 1 MiB of input each. Hybox writes a header, UTC timestamps and numeric readings. | `metrics` |
| Plugin attachments | Any files plugins add, first file per path wins | `Capture.AllowPluginExtras` |

### Report sections

History can include usual values for this time of day and the time, trigger, world, top mod and method of earlier incidents. It does not import player lists. Check historical labels for names.

| Section | Contents |
| --- | --- |
| Environment, Plugins, Asset packs | Server name, Hytale version, container runtime, Mixin loaders, plugins with website links and packs |
| Mixins | Mixin details and methods changed by multiple mods |
| Tick systems, Entities, Heartbeats, Thread progress, Memory pools, Stalled thread, Deadlock cycle | Engine and thread state |
| Start command | Recorded arguments with shortened paths and [partial masking](#paths-and-start-arguments) |
| Heap histogram | Class names, counts and sizes with `Capture.HeapHistogram` |
| `config.json` | With `Capture.IncludeServerConfig`, the first 96 KiB. Hybox masks recognized complete `Password` strings and the first complete `AuthCredentialStore` object. Do not rely on masking at a truncation boundary. |
| Mod config files | Check Config files and Captured diagnostics in `report.html`. Plugins can supply files outside `mods/`, and the report may show only a file name. Set `Capture.AllowModConfigOptIn` and `Capture.IncludeModConfigs` to false to exclude registered and scraped files from new reports. Check attachments separately. Up to 12 files of 96 KiB each. |
| Plugin sections | Key and value pairs from plugins |
| Mod settings | Last value per [JFR setting](/mod/hybox/plugin-api#jfr-events) |

**Mod configs:** The default [secret rules](#redaction) check included files. Inspect every captured file before sharing it. Check `config.json` and `<name>.json` in each folder directly under `mods/`. `<name>` is the lowercase part after the folder's last underscore.

**Mixins:** Hyinit adds its and Mixin's versions, early plugin JARs with SHA-256 hashes, configs, recorded problems with stack traces and each added or changed method. Other loaders can add their version, configs and Mixin classes.

## Masking and redaction

Hybox filters `incident.json`, `report.html`, `env/`, report sections, headlines and attachments ending in `.txt`, `.json`, `.html`, `.log`, `.properties`, `.xml`, `.yaml`, `.yml`, `.toml`, `.cfg` or `.csv`. [Recordings](#the-recording) have separate rules. Other files pass through unchanged.

Hybox applies name and path masking and `Capture.RedactPatterns` to decoded JSON string values. The default filters also use recognized secret keys to locate private values. Check world and plugin keys, file names and historical world labels for identifying text.

Four fixed address patterns apply even with custom filters. They check exported text, JSON keys and strings, report headings, alerts, in-game incident text and the recording strings Hybox checks. Inspect the ZIP and copied summary separately, especially world labels. An address hidden in the viewer can remain visible elsewhere.

### Player names

In text, Hybox replaces recognized occurrences of tracked names and UUIDs with `player-1`, `player-2` and so on. Even a tracked name or UUID can remain visible. Tokens reset each run. Hybox stops learning new names at about 4,096 name and UUID entries combined, roughly 2,048 players with both. Some names are not tracked even before that limit. Check names and UUIDs throughout the bundle, including names in longer labels. Connection events use `player-?` for untracked names.

- World and server names and unknown players remain visible. Crash recovery masks only players seen since restart.

Hybox learns names and UUIDs on connection and from these log entries:

- `Disconnecting <name> at `
- `Player '<name>' (<uuid>)`
- `, <name>, <uuid>}` and `, <uuid>, <name>}`

When cleaning a bundle or opening one in game, Hybox also checks its world player lists, `--owner-name`, `--owner-uuid` and logs.

Hybox masks the player field of connection events and checks known names in `HyboxApi.recordEvent` categories and messages while running. Check plugin labels, metrics and other event data separately.

### Chat and commands

Hybox checks recognized lines in the saved server log and report, including during [startup cleanup](#uncleaned-bundles). In game the Server log row gives counts. Check reformatted chat, continuation lines, command output and other plugins’ logs. Hybox strips color codes. A chat line like `[Hytale] Steve: the vault code is 4417` becomes `[Hytale] [chat line hidden, player-1]`, with the token only if the player is known.

Hybox keeps a temporary in-memory cache of up to 256 distinct chat snippets to recognize chat in the log. It does not edit the original server log. Chat can still appear in logs and bundles, so check both before sharing.

Command arguments become `[arguments hidden]`, including in `Command not found!` replies. `Steve executed command: lp user Alex permission set admin.*` becomes `player-1 executed command: lp [arguments hidden]`.

**Visible:** `/hybox` arguments, chat from other plugins' own loggers and command output.

### Paths and start arguments

- The server folder becomes `.` and home folders like `/home/<name>` or `C:\Users\<name>` become `~`.
- Hybox shortens recognized absolute paths. Check remaining folders, especially names with spaces or non-ASCII characters.

**Start command** shows recorded arguments with shortened paths and partial masking. The recording can lose quotation marks. Hybox hides the rest of the recorded command after `--boot-command` and can omit later words after other private options. Check Start command, the server log and `recording.jfr` separately.

### Redaction

When customizing `Capture.RedactPatterns`, start from the seven defaults. An unchanged legacy default list uses the current defaults automatically. A custom list replaces the configurable rules. An empty list turns those rules off, including the secret checks. The fixed IPv4, IPv6, host-with-port and `.local` checks still run. Hybox replaces matches with `[REDACTED]` and removes a port immediately after a redacted address. Check the result in a new bundle.

| Pattern | Matches |
| --- | --- |
| IPv4 | Addresses like `203.0.113.7` |
| IPv6 | Including `fe80::1%en0` and `[::1]:5520` |
| Host with port | Recognized domains with a port and host:port directly after `://`. Check bare server names after SNI and the kick messages in the log. |
| `.local` name | `Alexs-MacBook-Pro.local` |
| Discord webhook | `https://discord.com/api/webhooks/<id>/<token>` |
| JSON secret | Values under recognized keys containing password, passwd, secret, token, apikey, api_key, api-key or credential, ignoring case. Hybox can replace a number as well as a string with `"[REDACTED]"`. |
| Plain text secret | Recognized quoted and simple unquoted settings in files such as YAML, TOML and properties. This rule also hides the user information and host in recognized URLs containing credentials. Check paths, query strings, unusual formatting and fields such as `pass`, `pwd`, `auth` and `access_key` yourself. |

Address rules are patterns, not guarantees. They can hide a version number that looks like an address in text or a recording. Code locations like `Foo.java:123` and `Thread.run:1583` stay visible with the defaults.

## Uncleaned bundles

At startup Hybox reapplies privacy filters to older bundles, including those marked `"cleaned": 2`. It checks recognized chat and commands in saved logs and report log rows, but cannot recover the original chat cache. The marker `"cleaned": 3` in `meta` of `incident.json` records a completed pass, not a guarantee. Check for chat, commands and plugin output before sharing. After one successful cleanup the log reads `Applied privacy filters to 1 bundle saved by an older Hybox.`

If cleaning fails, Hybox logs why and keeps the original. The list shows "Not cleaned". The viewer warns: "Saved by an older Hybox. It can hold names and paths. Do not share the zip."

## The recording

`report.html` is built from the full recording. Only the copy saved as `recording.jfr` is cleaned. The report uses the text file rules, not the recording’s extra OS account name check.

Hidden text can become stars. Mask lengths can reveal the size of hidden text. Masks cover known player names and UUIDs, recognized addresses, `Capture.RedactPatterns`, [private arguments and shortened path parts](#paths-and-start-arguments). Hybox looks for OS account names of at least three characters in the recording strings it checks. The account name can remain visible. Check the recording separately before sharing it.

Hybox drops the events listing initial properties and agents. JVM and Java arguments can remain. Check other `-D` values, agent JAR names, options and file names. Hybox masks recognized private arguments, including the rest of the command after `--boot-command`. If the result fails the final check, the entire argument event is omitted.

**Visible:** world, server, plugin, class and method names. Also check thread and file names, JVM flags, process ID, mod event text and network interface names. System & hardware shows OS, CPU, RAM, disk and container details. Player tokens link connection times and activity within a run. If Hybox cannot clean a new recording, it logs the error and omits `recording.jfr` from the new bundle. If cleanup of an older ZIP fails, the original ZIP and its recording remain. Do not share it.

## Prometheus

**No authentication.** Prometheus is off by default. It listens on `127.0.0.1:9099` by default without authentication. Labels are not masked. Depending on the available samples and settings, the figures can include player counts, ping, entities, chunks, heartbeat times, CPU throttling, GC, queued packets and deadlocks. Allocation counts require `Metrics.Allocation`. Disconnect reasons are `client_quit`, `client_crash`, `server` or `unknown`. Server kicks share one label without their messages. Anyone who can reach `Metrics.Prometheus.Bind` and `Port` can read world, plugin and mod names, incident counts, bundle count and size and the Hybox version.

## Discord

Discord alerts are off by default. With `Discord.WebhookUrl` set and subject to cooldown, Hybox attempts an alert before the wait for an accepted automatic incident. It includes the server name, severity, headline, incident ID and world if applicable. After saving, it attempts a final alert with the headline and any available Cause or Notable and first Next step from `report.html`. Long messages can be shortened. Manual captures, profiles and recovery only attempt a saved post. If an announced capture fails, Hybox attempts a failure notice pointing to the server log. A new message starts the cooldown on admission, even if delivery fails. Critical messages bypass and restart it. Follow-ups bypass it without restarting it.

Configured server name, username and world names are sent without privacy masks. Headline, `Cause:`, `Notable:` and `Next step:` use the masks above. Hybox uploads no files and mentions nobody, even with `@everyone` in a headline. [Copy summary](/mod/hybox/reading-a-report#sharing-a-report) and full text use `report.html`, not the viewer masks.
