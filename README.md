# Hybox

Investigate lag, freezes and crashes on Hytale servers. Hybox keeps a rolling Java Flight Recorder (JFR) recording and saves incident bundles with an HTML report, JFR data and thread dumps. Plugins can add their own diagnostics and metrics through a small API.

Download `Hybox-X.X.X.jar` from the [releases](https://github.com/Xytronix/hybox/releases), put it in the server's `mods` folder and restart. Run `/hybox` in game to open the dashboard. To build from source, run `./gradlew clean build` with Java 27. The JAR targets Java 25 and lands in `hybox-hytale/build/libs`.

The build compiles and tests against the newest Hytale Server release on [maven.hytale.com](https://maven.hytale.com/release/com/hypixel/hytale/Server/maven-metadata.xml) and records it as `Hytale-Release` in the JAR manifest. Add `-PhytaleChannel=pre-release` to use the newest pre-release instead; that build goes to `hybox-hytale/build/pre-release/libs` and is recorded as `Hytale-Pre-Release`. To build against an exact version, for example to reproduce a build or work offline, add `-PhytaleVersion=<version>`.

Read the [documentation](https://wiki.hytalemodding.dev/mod/hybox) for installation, configuration, triggers, privacy and the plugin API.

[MIT license](LICENSE). Fork of [Blackbox](https://github.com/ZECHEESELORD/blackbox).
