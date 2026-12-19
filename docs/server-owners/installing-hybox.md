---
title: "Installing Hybox"
order: 1
published: true
---

## Installation

1. Download `Hybox-X.X.X.jar` from the [releases](https://github.com/Xytronix/hybox/releases).
2. Put it in the server's `mods` folder.
3. Start the server. Hybox logs `Hybox started.` and `Config: <path>`. On the first start it also logs `Wrote default config: <path>`.

For Mixin details in reports, install [Hyinit](https://github.com/IroriPowered/hyinit/releases).

To uninstall, stop the server and delete the JAR. Your data remains in `mods/Xytronix_Hybox/`. The missing manifest warning is harmless. After uninstalling, move `mods/Xytronix_Hybox/` outside mods/ to stop it without losing settings, bundles or metrics.

## Data folder

All paths start at `mods/Xytronix_Hybox/`.

| Path | Contents |
| --- | --- |
| `hybox.json` | [Settings](/mod/hybox/configuration) with defaults on first start |
| `incidents/incident-<id>.zip` | Incident bundles |
| `temp/` | Active captures, with unbundled recordings in `temp/failed/` or `temp/pending/` |
| `live/rolling.jfr` | Crash recovery snapshot |
| `live/recover/`, `live/jfr-session` | Staged recovery recordings and the list of current and unrecovered JFR repositories. |
| `live/hyinit.json` | Mixin details from startup for crash reports |
| `metrics/health-<yyyyMMdd>.csv` | Health metrics, one file per UTC day |
| `trend-report.html` | Written by `/hybox trend` from the console or by **Save trend as HTML** on the in-game trend page |

## Permissions

Players need `xytronix.hybox.command.hybox` and each node on the path to a [command](/mod/hybox/using-hybox#commands). For example, stopping a profile also needs `.profile` and `.profile.stop`. Dashboard buttons check the same permissions.

Grant all commands to a [LuckPerms](https://luckperms.net) group, including `.incident` for staff alerts:

```
/lp group admin permission set xytronix.hybox.command.hybox true
/lp group admin permission set xytronix.hybox.command.hybox.* true
```
