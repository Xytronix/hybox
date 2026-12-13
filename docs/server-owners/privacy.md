---
title: "Privacy"
order: 4
published: true
---

[Check the bundle before sharing](/mod/hybox/using-hybox#sharing-a-bundle). It can reveal server details, names and secrets.

## What a bundle contains

Set `Capture.Enabled` to `false` to stop all bundles. The last column names a `Capture.Artifacts` entry or another [Capture setting](/mod/hybox/configuration#capture).

| File | Contents | Controlled by |
| --- | --- | --- |
| `incident.json` | ID, time, severity, trigger, scope, headline and details | Always included |
| `report.html` | Charts, health, hot threads, history and [report sections](#report-sections) | `report` |
| `recording.jfr` | [Cleaned recording](#the-recording) up to `Jfr.MaxAge` | `jfr` |
| `env/jvm.txt`, `env/os.txt` | Java version, VM name and vendor, shortened `java.home`, OS name, version and architecture | `env` |
| `extras/threads.txt`, `extras/threads-<n>.txt` | Thread dumps with mod and Mixin labels on added or changed frames | `threads` |
| `extras/server.txt` | Server name, Hytale version and hosting plugin presence | `server` |
| `extras/plugins.txt` | Each plugin's ID, version and name | `plugins` |
| `extras/mixins.txt` | Hyinit's Mixin details below, with file names but no paths | `plugins` |
| `extras/worlds.txt` | Default world name and player count | `worlds` |
| `extras/heartbeats.txt` | Last heartbeat per world | `heartbeats` |
| `extras/server-log.txt` | [Filtered tail](#chat-and-commands) of the newest file in `logs/`, up to `Capture.LogTailLines` and 256 KiB | `serverLog` and `Capture.IncludeServerLog` |
| `extras/metrics/health-<date>.csv` | Two newest metrics files, numbers only, up to 1 MiB each | `metrics` |
| Plugin attachments | Any files plugins add, first file per path wins | `Capture.AllowPluginExtras` |

### Report sections

With `report` enabled, history can include usual values for this time of day. Bundles on disk can contribute time, trigger, world, top mod and method, never player names.

| Section | Contents |
| --- | --- |
| Environment, Plugins, Asset packs | Server name, Hytale version, container runtime, Mixin loaders, plugins and packs |
| Mixins | Mixin details and methods changed by multiple mods |
| Tick systems, Entities, Heartbeats, Thread progress, Memory pools, Stalled thread, Deadlock cycle | Engine, JVM and thread state |
| Start command | Recorded arguments with shortened paths and [private values hidden](#paths-and-start-arguments) |
| Heap histogram | Class names, counts and sizes with `Capture.HeapHistogram` |
| Server log | Same tail as `extras/server-log.txt` |
| `config.json` | With `Capture.IncludeServerConfig`, up to 96 KiB with `"Password"` values and `AuthCredentialStore` replaced by `<redacted>` |
| Mod config files | With `Capture.IncludeModConfigs`, up to 12 files of 96 KiB each, plugin registrations first |
| Plugin sections | Key and value pairs from plugins |
| Mod settings | Last value per [JFR setting](/mod/hybox/plugin-api#jfr-events) |

**Mod configs:** Only [redact patterns](#redaction) remove secrets. Check `config.json` and `<name>.json` in each folder directly under `mods/`. `<name>` is the lowercase part after the folder's last underscore.

**Mixins:** Hyinit includes Hyinit and Mixin versions, early plugin JARs with full SHA-256 hashes, configs and recorded problems with stack traces. Added or changed methods include Mixin, config, JAR, descriptor and line range. Other loaders can expose their version, registered configs, Mixin classes and classes changed by multiple configs.

## Masking and redaction

Hybox filters `incident.json`, `report.html`, `env/`, report sections, trigger details, headlines and attachments ending in `.txt`, `.json`, `.html`, `.log`, `.properties`, `.xml`, `.yaml`, `.yml`, `.cfg` or `.csv`. [Recordings](#the-recording) have separate rules. Other binary files pass through unchanged.

Only text values change in `incident.json` and report data. Keys, numbers, booleans and `null` stay. Report text, titles and tooltips mask names, not tags.

The bundle, game alerts, server log and Discord use the same filtered headline. Displayed or sent values always hide IP addresses, hosts with ports and `.local` names, even without address patterns in `Capture.RedactPatterns`.

### Player names

Known names and UUIDs become `player-1`, `player-2` and so on. Tokens reset each run. Hybox tracks up to 4096 names and UUIDs per run.

- Names match regardless of case next to nonletters and nondigits, including `_`. `Steve_home` matches, `Steve2` and `Steven` don't. Longest wins, so `Bob_Smith` comes before `Bob`.
- Common words like `Default`, `Info` and `Spawn` must match case. UUIDs match in any case with or without dashes.
- World and server names and unknown players remain visible. Crash recovery masks only players seen since restart.

Hybox learns names and UUIDs on connection and from these log entries:

- `Disconnecting <name> at `
- `Player '<name>' (<uuid>)`
- `, <name>, <uuid>}` and `, <uuid>, <name>}`

When cleaning a bundle or opening one in game, Hybox also checks its world player lists, `--owner-name`, `--owner-uuid` and logs. It ignores tokens like `player-3`, numbers, `true`, `false`, `null`, `unknown` and `player`.

Hybox masks names when recording connection and plugin events. Mod action messages and setting values get the report and recording filters.

### Chat and commands

These rules cover `extras/server-log.txt`, the report, the in-game log card and copies. Hybox strips color codes. Chat becomes `[chat line hidden]` with a player token if known:

```
[2026/11/19 10:00:05   INFO]                 [Hytale] Steve: the vault code is 4417
[2026/11/19 10:00:05   INFO]                 [Hytale] [chat line hidden, player-1]
```

Hybox remembers the last 256 messages in memory until restart, never on disk. It hides `Hytale` log lines containing them, even with custom formatting. It also hides default `Hytale` lines in `<name>: <message>` form and lines with a known player name followed by a colon and space, even before startup. Other colons don't qualify.

Command arguments become `[arguments hidden]`, including in `Command not found!` replies:

```
[2026/11/19 10:00:09   INFO]         [CommandManager] Steve executed command: lp user Alex permission set admin.*
[2026/11/19 10:00:09   INFO]         [CommandManager] player-1 executed command: lp [arguments hidden]
```

**Visible:** `/hybox` arguments, chat from other plugins' own loggers and command output such as `Could not look up "Alex"` after `/whitelist add Alex`.

### Paths and start arguments

- The server folder becomes `.`. Home folders become `~`, regardless of case, user or spaces. Examples include `/home/<name>`, `/Users/<name>`, `/root` and `C:\Users\<name>`.
- Other absolute paths keep only the last part. This includes network shares and paths with spaces starting with a drive letter or mounts like `/Volumes/` and `/media/`.
- Paths match after whitespace, quotes, separators like `=`, `:` or `|`, and `-I` or `-L`.

**Start command** hides values of `--owner-name`, `--owner-uuid`, `--session-token`, `--identity-token`, `--bind`, `-b` and `--boot-command`. It also hides values for argument names containing `token`, `secret`, `password`, `passwd`, `credential` or `apikey`, even in quotes.

`/hybox status --verbose` shortens paths in game. The console shows full paths.

### Redaction

`Capture.RedactPatterns` replaces all seven built-ins. Copy any you need to keep. Matches become `[REDACTED]`. Hybox also removes a port immediately after a redacted address.

| Pattern | Matches |
| --- | --- |
| IPv4 | Addresses like `203.0.113.7` |
| IPv6 | With or without brackets, including `fe80::1%en0` and `[::1]:5520`, not clock times |
| Host with port | `localhost`, common domains and two-letter country codes in any case, plus any host with port after `://` |
| `.local` name | `Alexs-MacBook-Pro.local` |
| Discord webhook | `https://discord.com/api/webhooks/<id>/<token>`, including versioned paths like `/api/v10/` |
| JSON secret | Value of any key containing `password`, `passwd`, `secret`, `token`, `apikey` or `credential` in any case |
| Plain text secret | Value after `=` or `:` following those words, except counts of 1 to 3 digits |

Four-part versions stay after `v`, `version`, `build` or `release`, or before `+`, `_` or `-` and a letter. Single names starting with a capital or resembling source files can stay, as can code locations like `Foo.java:123`, `script.pl:12`, `timeout.ms:5000` and `Thread.run:1583`. Closing brackets after secrets stay.

## Bundles from older versions

Check `meta` in `incident.json` for `"cleaned": 2`. Unmarked bundles may contain names, paths and addresses. At startup Hybox cleans them once in the background and logs the count. The viewer, Incidents list, `/hybox list`, `/hybox incident`, trends and errors use current masking regardless of bundle contents.

If cleaning fails, Hybox logs why and keeps the original. The list shows "Not cleaned". The viewer warns: "Saved by an older Hybox. It can hold names and paths. Do not share the zip."

## The recording

Hybox builds `report.html` from the full recording before cleaning `recording.jfr`. Charts, Start command and system facts remain complete.

Each hidden character becomes `*`, revealing the original length. Masks cover known player names and UUIDs, IP addresses with ports, `Capture.RedactPatterns`, [private arguments and shortened path parts](#paths-and-start-arguments). The OS user name is masked as a whole word everywhere, even in thread dumps or if it's a common word. The running Java version stays even if it resembles an IP address.

| Before | After |
| --- | --- |
| `/Users/alex/Library/Hytale/Server/HytaleServer.jar` | `***********/Library/Hytale/Server/HytaleServer.jar` |
| `--owner-name=Alex` | `--owner-name=****` |

Hybox removes environment variables, system and security properties, Java and native agents and options, running and started processes, socket reads and writes and TLS handshakes. It drops events that fail a final privacy check.

**Visible:** world, server, plugin, class and method names, unmasked thread and path details and mask lengths. If cleaning fails, Hybox omits `recording.jfr` and logs why. Remove `jfr` from `Capture.Artifacts` to omit it entirely.

## Prometheus

**No authentication.** Anyone who can reach `Metrics.Prometheus.Bind` and `Port` can read server health, world names, disconnect reasons, incident counts by trigger and plugin and mod metric names and values. The default bind address is `127.0.0.1`.

## Discord

With `Discord.WebhookUrl` set, Hybox posts when it accepts an automatic trigger, before the post-incident wait:

```text
**<server name>** Critical incident: World default stopped responding for 2.1 s
World default, incident <id>. Hybox is saving the bundle now.
```

After saving, it posts the final headline, `Cause:` or `Notable:` and the first next step:

```text
**<server name>** Critical incident saved: World default stopped responding for 4 min and was still frozen when the bundle was saved
World default, incident <id>.
Cause: <cause line>
Next step: <first next step>
```

Manual captures and profiles send only the saved message. After an initial alert, a failed capture sends `"<Severity> incident not saved"` and directs you to the server log.

[Discord settings](/mod/hybox/configuration#discord) control `Discord.ServerName` and `Discord.Cooldown`. Hybox masks and redacts the headline, cause and next step. It uploads no files and mentions nobody, even with `@everyone` in a headline. [Copy summary](/mod/hybox/reading-a-report#sharing-a-report) uses only masked report text.
