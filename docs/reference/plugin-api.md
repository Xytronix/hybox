---
title: "Plugin API"
order: 3
published: true
---

Prefer JDK Flight Recorder events for metrics, timeline events and settings. They need no Hybox dependency. `io.github.xytronix.hybox.hytale.HyboxApi` also supports report sections, bundle attachments and config files.

## JFR events

Give each event the category `{"Mods", "<Mod name>"}`. Hybox recognizes three shapes by their field names:

| Shape | Fields | In the report |
| --- | --- | --- |
| Metric | `name`: string, `kind`: `counter` or `gauge` string, `value`: number | [Chart](#methods) under Plugin metrics |
| Action | `category` and `message`: strings | Action markers appear on `report.html` charts only. Hybox groups nearby events of the same kind, then keeps the newest 120 markers across all kinds. The four mods with the most actions in those markers get separate legend entries. The rest share other mods. |
| Setting | `name`: string, `value`: string, number or boolean | Last value per name in the Plugins card "`<mod>` settings" |

Send the change since the previous event for counters and the current value for gauges. Write only nondefault settings and version or state rows.

The second category entry names the mod. A matching loaded plugin supplies its ID instead, like `IroriPowered:Refixes` for `Refixes`. Event names starting with `jdk.` or `io.github.xytronix.hybox.` don't qualify.

Character limits: 48 for mod names, 64 for metric and setting names, 40 for action categories and 200 for messages and setting values. Hybox reads up to 64 metrics and 128 settings per mod and the last 2,000 actions. Action messages and setting values are [masked](/mod/hybox/privacy#masking-and-redaction).

[`Metrics.Prometheus.Enabled`](/mod/hybox/configuration#metrics) exports metric events on `/metrics`. Events in `Jfr.DisabledEvents` are not written by Hybox's recording.

JFR writes only during recording. Schedule metrics with a period like `@Period("5 s")` and settings with `@Period("beginChunk")` to cover every chunk.

```java
@Name("mymod.Metric")
@Label("My Mod Metric")
@Category({"Mods", "My Mod"})
@Period("5 s")
@StackTrace(false)
public final class MetricEvent extends Event {
    @Label("Name")
    public String name;

    @Label("Kind")
    public String kind;

    @Label("Value")
    public double value;
}
```

Register the hook once, for example in `start()`. Commit action events directly where they happen.

```java
Runnable hook = () -> {
    MetricEvent event = new MetricEvent();
    event.name = "cache entries";
    event.kind = "gauge";
    event.value = cacheSize.get();
    event.commit();
};
FlightRecorder.addPeriodicEvent(MetricEvent.class, hook);
```

Give settings their own periodic hook. Remove each hook with `FlightRecorder.removePeriodicEvent(hook)` in `shutdown()`.

## HyboxApi setup

Download the [release JAR](https://github.com/Xytronix/hybox/releases) into your project’s `libs/` and add it as a `compileOnly` dependency. Replace `<version>` with the version you downloaded.

```kotlin
dependencies {
    compileOnly(files("libs/Hybox-<version>.jar"))
}
```

In `manifest.json`:

```json
{
  "Dependencies": {
    "Xytronix:Hybox": "*"
  }
}
```

For optional support, use `OptionalDependencies`. Keep all references to Hybox types in an optional integration class. Load it only if `PluginManager.get().getPlugin(new PluginIdentifier("Xytronix", "Hybox"))` is not `null`. Register in `start()`.

## Methods

All methods are static and thread-safe. Pass your plugin name first, up to 48 characters. Hybox replaces `/` with `_` in it. Metric names are cut to 64 characters. At each owner's limit, `register*` throws `IllegalStateException` and `record*` ignores new names.

| Method | Limit | Behavior |
| --- | --- | --- |
| `void recordEvent(String plugin, String category, String message)` | None | Add a timeline point as `io.github.xytronix.hybox.PluginEvent`. |
| `void recordCount(String plugin, String name, long delta)` | 64 names | Add `delta` to counter `<owner>/<name>`. |
| `void recordGauge(String plugin, String name, double value)` | 64 names | Set gauge `<owner>/<name>`. |
| `Registration registerGauge(String plugin, String name, DoubleSupplier supplier)` | 64 | Read the supplier every `Jfr.SampleInterval`, replacing any supplier of that name. |
| `Registration registerDiagnostics(String plugin, String title, Supplier<Map<String, String>> supplier)` | 64 | Show the supplied map as a titled section at each capture. |
| `Registration registerExtras(String plugin, BundleExtrasProvider provider)` | 64 | Attach [bundle files](#bundle-files). |
| `Registration registerConfig(String plugin, Path file)` | 64 | Read a [config file](/mod/hybox/privacy#report-sections) into each report. |
| `void clearPlugin(String plugin)` | | Close all owner registrations and delete its counters and gauges. |

`record*` never throws. `recordEvent` masks player names and cuts categories to 40 characters, `<owner>/<category>` to 64 and messages to 200. `registerGauge` throws `IllegalArgumentException` for a blank name. Registering the same config again returns a handle to remove the existing registration.

Recorded metrics appear in reports and enabled [Prometheus metrics](/mod/hybox/configuration#metrics). Blank names and nonfinite values are ignored.

Both APIs chart gauges as recorded and counters as a rate per second. Counters reported once are listed with their total, and metrics at zero the whole time are listed by name. Reports chart up to 64 metrics and list totals for the rest. In game, the two metrics with the most events get charts.

`registerExtras` returns an inactive handle when Hybox isn't running or `Capture.AllowPluginExtras` is off. `registerConfig` does the same for `Capture.AllowModConfigOptIn`.

On plugin shutdown, call `unregister()` or `close()` on each `HyboxApi.Registration`, or call `clearPlugin` once.

## Bundle files

`BundleExtrasProvider` is in `io.github.xytronix.hybox.core.capture`:

| Method | Called |
| --- | --- |
| `List<BundleAttachment> extras(IncidentReport report, TriggerEvent triggerEvent) throws Exception` | Required at each capture |
| `List<BundleAttachment> historicalExtras()` | Crash recovery, none by default |
| `List<BundleAttachment> configExtras()` | Crash recovery with `Capture.AllowModConfigOptIn` enabled, none by default |

`BundleAttachment(String pathInZip, byte[] data)` is in `io.github.xytronix.hybox.core.bundle`. Use a relative path under `extras/<your plugin>/` with `/` separators. If a path is already taken, Hybox keeps the first entry. Text files are [masked and redacted](/mod/hybox/privacy#masking-and-redaction).

## Callbacks

Gauge suppliers, diagnostic suppliers and extras providers run on Hybox's threads `hybox-callback-<n>`, two at a time, never on a world thread.

| Rule | Value |
| --- | --- |
| Deadline per call | 100 ms |
| Deadline for all callbacks of one kind in one collection | 500 ms |
| Calls in flight per registration | 1, skipping calls while busy or both threads are occupied |
| Call past its deadline | Canceled and quarantined until you register again |
| Call that throws | Counted as a failure and retried next time |

Keep callbacks fast and thread-safe. Read precomputed state, since waiting on a stalled world thread misses the deadline. [`/hybox status`](/mod/hybox/troubleshooting#plugin-callbacks) shows problems.

## Example

```java
private static final String OWNER = "my-plugin";
private final AtomicInteger cacheSize = new AtomicInteger();

@Override
protected void start() {
    HyboxApi.registerDiagnostics(OWNER, "My Plugin", () -> Map.of(
        "Cache entries", Integer.toString(cacheSize.get())));
    HyboxApi.registerGauge(OWNER, "cache_entries", cacheSize::get);
    HyboxApi.registerExtras(OWNER, (report, event) -> List.of(
        new BundleAttachment("extras/my-plugin/state.txt",
            ("cache=" + cacheSize.get() + "\n").getBytes(StandardCharsets.UTF_8))));
}

void rebuildCache(int entries, long startedNanos) {
    cacheSize.set(entries);
    HyboxApi.recordGauge(OWNER, "rebuild_ms", (System.nanoTime() - startedNanos) / 1e6);
    HyboxApi.recordCount(OWNER, "cache_rebuilds", 1);
    HyboxApi.recordEvent(OWNER, "cache", "Cache rebuilt");
}

@Override
protected void shutdown() {
    HyboxApi.clearPlugin(OWNER);
}
```
