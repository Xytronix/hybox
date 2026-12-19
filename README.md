# Hybox

Investigate lag, freezes and crashes on Hytale servers. Hybox keeps a rolling Java Flight Recorder recording and saves incident bundles with an HTML report, JFR data and thread dumps. Plugins can add their own diagnostics and metrics through a small API.

Download `Hybox-X.X.X.jar` from the [releases](https://github.com/Xytronix/hybox/releases), put it in the server's `mods` folder and restart. Run `/hybox` in game to open the dashboard. Players need the permissions `xytronix.hybox.command.hybox` and `xytronix.hybox.command.hybox.ui` for it.

Read the [documentation](https://wiki.hytalemodding.dev/mod/hybox) for installation, configuration, triggers, privacy and the plugin API.

[MIT license](LICENSE). Fork of [Blackbox](https://github.com/ZECHEESELORD/blackbox).

## Building

Run `./gradlew clean build` with Java 27. The JAR targets Java 25 and lands in `hybox-hytale/build/libs`. It builds against the newest Hytale Server release on [maven.hytale.com](https://maven.hytale.com/release/com/hypixel/hytale/Server/maven-metadata.xml). Add `-PhytaleChannel=pre-release` for the newest pre-release, written to `hybox-hytale/build/pre-release/libs`. Add `-PhytaleVersion=<version>` for an exact version. The JAR manifest records the Hytale version it was built against as `Hytale-Release` or `Hytale-Pre-Release`.

