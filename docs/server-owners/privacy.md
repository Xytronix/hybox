---
title: "Privacy"
order: 4
published: true
---

A bundle can reveal server details, names and secrets. Before sharing, unzip it and check the text files, especially `extras/server-log.txt`, configs in `report.html`, plugin files and [what the cleaned recording reveals](#the-recording).

## What a bundle contains

The last column names a `Capture.Artifacts` entry or another [Capture setting](/mod/hybox/configuration#capture).

| File | Contents | Controlled by |
| --- | --- | --- |
| `incident.json` | ID, time, severity, trigger, scope, headline and details | Always included |
| `report.html` | Charts, health, hot threads, history and [report sections](#report-sections) | `report` |
| `recording.jfr` | [Cleaned recording](#the-recording) up to `Jfr.MaxAge` | `jfr` |
| `env/jvm.txt`, `env/os.txt` | Java and OS versions, shortened `java.home` | `env` |
| `extras/threads.txt`, `extras/threads-<n>.txt` | Thread dumps with mod and Mixin labels | `threads` |
| `extras/server.txt` | Server name, Hytale version and hosting plugin presence | `server` |
| `extras/plugins.txt` | Each plugin's ID, version and name | `plugins` |
| `extras/mixins.txt` | Hyinit's Mixin details below, without paths | `plugins` |
| `extras/worlds.txt` | Default world name and player count | `worlds` |
| `extras/heartbeats.txt` | Last heartbeat per world | `heartbeats` |
| `extras/server-log.txt` | [Filtered tail](#chat-and-commands) of the newest file in `logs/`, also shown in the report | `serverLog` and `Capture.IncludeServerLog` |
| `extras/metrics/health-<date>.csv` | Two newest metrics files, numbers only, up to 1 MiB each | `metrics` |
| Plugin attachments | Any files plugins add, first file per path wins | `Capture.AllowPluginExtras` |

### Report sections

History in the report can include usual values for this time of day and the time, trigger, world, top mod and method of other bundles, never player names.

| Section | Contents |
| --- | --- |
| Environment, Plugins, Asset packs | Server name, Hytale version, container runtime, Mixin loaders, plugins and packs |
| Mixins | Mixin details and methods changed by multiple mods |
| Tick systems, Entities, Heartbeats, Thread progress, Memory pools, Stalled thread, Deadlock cycle | Engine and thread state |
| Start command | Recorded arguments with shortened paths and [private values hidden](#paths-and-start-arguments) |
| Heap histogram | Class names, counts and sizes with `Capture.HeapHistogram` |
| `config.json` | With `Capture.IncludeServerConfig`, up to 96 KiB with `"Password"` values and `AuthCredentialStore` replaced by `<redacted>` |
| Mod config files | With `Capture.IncludeModConfigs`, up to 12 files of 96 KiB each |
| Plugin sections | Key and value pairs from plugins |
| Mod settings | Last value per [JFR setting](/mod/hybox/plugin-api#jfr-events) |

**Mod configs:** Only [redact patterns](#redaction) remove secrets. Check `config.json` and `<name>.json` in each folder directly under `mods/`. `<name>` is the lowercase part after the folder's last underscore.

**Mixins:** Hyinit adds its and Mixin's versions, early plugin JARs with SHA-256 hashes, configs, recorded problems with stack traces and each added or changed method. Other loaders can add their version, configs and Mixin classes.

## Masking and redaction

Hybox filters `incident.json`, `report.html`, `env/`, report sections, headlines and attachments ending in `.txt`, `.json`, `.html`, `.log`, `.properties`, `.xml`, `.yaml`, `.yml`, `.cfg` or `.csv`. [Recordings](#the-recording) have separate rules. Other files pass through unchanged.

Only text values change in `incident.json` and report data. Keys, numbers, booleans and `null` stay.

The bundle, game alerts, server log and Discord use the same filtered headline. Displayed or sent values always hide IP addresses, hosts with ports and `.local` names.

### Player names

Known names and UUIDs become `player-1`, `player-2` and so on. Tokens reset each run. Hybox tracks up to 4,096 names and UUIDs combined per run.

- Names match in any case next to nonletters and nondigits, including `_`. `Steve_home` matches, `Steve2` and `Steven` don't.
- Common words like `Default` and `Spawn` must match case. UUIDs match with or without dashes.
- World and server names and unknown players remain visible. Crash recovery masks only players seen since restart.

Hybox learns names and UUIDs on connection and from these log entries:

- `Disconnecting <name> at `
- `Player '<name>' (<uuid>)`
- `, <name>, <uuid>}` and `, <uuid>, <name>}`

When cleaning a bundle or opening one in game, Hybox also checks its world player lists, `--owner-name`, `--owner-uuid` and logs.

Hybox masks names when recording connection and plugin events.

### Chat and commands

These rules cover `extras/server-log.txt`, the report, the in-game log card and copies. Hybox strips color codes. A chat line like `[Hytale] Steve: the vault code is 4417` becomes `[Hytale] [chat line hidden, player-1]`, with the token only if the player is known.

Hybox remembers the last 256 chat messages in memory, never on disk, and hides `Hytale` log lines containing them. It also hides `Hytale` lines in `<name>: <message>` form and lines with a known player name followed by a colon and space.

Command arguments become `[arguments hidden]`, including in `Command not found!` replies. `Steve executed command: lp user Alex permission set admin.*` becomes `player-1 executed command: lp [arguments hidden]`.

**Visible:** `/hybox` arguments, chat from other plugins' own loggers and command output.

### Paths and start arguments

- The server folder becomes `.` and home folders like `/home/<name>` or `C:\Users\<name>` become `~`.
- Other absolute paths keep only the last part.

**Start command** hides values of `--owner-name`, `--owner-uuid`, `--session-token`, `--identity-token`, `--bind`, `-b` and `--boot-command`. It also hides values for argument names containing `token`, `secret`, `password`, `passwd`, `credential` or `apikey`, even in quotes.

### Redaction

`Capture.RedactPatterns` replaces all seven built-ins, so copy any you need to keep. Matches become `[REDACTED]`, including a port right after an address.

| Pattern | Matches |
| --- | --- |
| IPv4 | Addresses like `203.0.113.7` |
| IPv6 | Including `fe80::1%en0` and `[::1]:5520` |
| Host with port | `localhost` and common domains with a port, plus any host with port after `://` |
| `.local` name | `Alexs-MacBook-Pro.local` |
| Discord webhook | `https://discord.com/api/webhooks/<id>/<token>` |
| JSON secret | Value of any key containing `password`, `passwd`, `secret`, `token`, `apikey` or `credential` in any case |
| Plain text secret | Value after `=` or `:` following those words, except counts of 1 to 3 digits |

Four-part versions after `v`, `version`, `build` or `release` stay, as do code locations like `Foo.java:123` and `Thread.run:1583`.

## Uncleaned bundles

Cleaned bundles have `"cleaned": 2` in `meta` of `incident.json`. Others may contain names, paths and addresses. At startup Hybox cleans them once in the background and logs the count. The viewer, lists, trends and errors mask their contents either way.

If cleaning fails, Hybox logs why and keeps the original. The list shows "Not cleaned". The viewer warns: "Saved by an older Hybox. It can hold names and paths. Do not share the zip."

## The recording

Hybox builds `report.html` from the full recording before cleaning `recording.jfr`.

Each hidden character becomes `*`, revealing the original length. Masks cover known player names and UUIDs, IP addresses with ports, `Capture.RedactPatterns`, [private arguments and shortened path parts](#paths-and-start-arguments). An OS user name of 3 or more characters is masked as a whole word everywhere, even in thread dumps or if it's a common word. The running Java version stays even if it resembles an IP address.

Hybox removes environment variables, system properties, agents, JVM options, process lists, socket and TLS events. It drops events that fail a final privacy check.

**Visible:** world, server, plugin, class and method names and mask lengths. If cleaning fails, Hybox omits `recording.jfr` and logs why.

## Prometheus

**No authentication.** Anyone who can reach `Metrics.Prometheus.Bind` and `Port` can read server health, world names, disconnect reasons, incident counts and plugin and mod metrics.

## Discord

With `Discord.WebhookUrl` set, Hybox posts when it accepts an automatic trigger, before the post-incident wait. The message has the server name in bold, severity, headline, world and incident ID, ending "Hybox is saving the bundle now." After saving, it posts the final headline, a `Cause:` or `Notable:` line and the first `Next step:`. Manual captures and profiles send only the saved message. After an initial alert, a failed capture sends `"<Severity> incident not saved"` and points to the server log.

Hybox masks and redacts the headline, cause and next step. It uploads no files and mentions nobody, even with `@everyone` in a headline. [Copy summary](/mod/hybox/reading-a-report#sharing-a-report) uses only masked report text.
