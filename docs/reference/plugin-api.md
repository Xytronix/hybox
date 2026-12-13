---
title: "Plugin API"
order: 3
published: true
---

Prefer JDK Flight Recorder events for metrics, timeline events and settings. They need no Hybox dependency and work in any JFR tool. `io.github.xytronix.hybox.hytale.HyboxApi` also supports report sections, bundle attachments and config files.

## JFR events

Give each event the category `{"Mods", "<Mod name>"}`. Hybox recognizes three shapes by their field names:

| Shape | Fields | In the report |
| --- | --- | --- |
| Metric | `name`: string, `kind`: `counter` or `gauge` string, `value`: number | [Chart](#methods) under Plugin metrics |
| Action | `category` and `message`: strings | Marker on every chart, legend entry per mod and in-game event under Key metrics |
| Setting | `name`: string, `value`: string, number or boolean | Last value per name in the Plugins card "`<mod>` settings" |

Send the change since the previous event of that name for counters, the current value for gauges. Write only nondefault settings and version or state rows. The card shows six rows and a button for the rest.

The second category entry names the mod. A matching loaded plugin supplies its ID instead, like `IroriPowered:Refixes` for `Refixes`. Event names starting with `jdk.` or `io.github.xytronix.hybox.` don't qualify.

Character limits: 48 for mod names, 64 for metric and setting names, 40 for action categories and 200 for messages and setting values. Hybox reads up to 64 metrics and 128 settings per mod and the last 2,000 actions. [Masking and redaction](/mod/hybox/privacy#masking-and-redaction) cover action messages and setting values.

[`Metrics.Prometheus.Enabled`](/mod/hybox/configuration#metrics) exports metric events on `/metrics` except those in `Jfr.DisabledEvents`.

JFR writes only during recording. Schedule metrics with a period like `@Period("5 s")` and settings with `@Period("beginChunk")` to cover every chunk.

```java
import jdk.jfr.Category;
import jdk.jfr.Event;
import jdk.jfr.FlightRecorder;
import jdk.jfr.Label;
import jdk.jfr.Name;
import jdk.jfr.Period;
import jdk.jfr.StackTrace;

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

@Name("mymod.Action")
@Label("My Mod Action")
@Category({"Mods", "My Mod"})
@StackTrace(false)
public final class ActionEvent extends Event {
    @Label("Category")
    public String category;

    @Label("Message")
    public String message;
}
```

Register the metric hook once, for example in `start()`:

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

Hybox isn't on Maven. Download the [release JAR](https://github.com/Xytronix/hybox/releases) into your project's `libs/` and add it as a dependency:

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

For optional support, use `OptionalDependencies` and load the class with `HyboxApi` calls only when Hybox is installed. Register in `start()`. Hybox clears registrations and recorded metrics on shutdown.

## Methods

All methods are static and thread-safe. Pass your plugin name first. Hybox trims it, replaces `/` with `_`, truncates to 48 characters and uses `unknown` for blanks. At each owner's limit, `register*` throws `IllegalStateException` and `record*` ignores new names.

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

`record*` never throws. `recordEvent` masks player names, cuts categories to 40 characters, `<owner>/<category>` to 64 and messages to 200. `registerGauge` throws `IllegalArgumentException` for a blank name. Registering the same config again returns a handle to remove the existing registration.

Recorded metrics use `io.github.xytronix.hybox.PluginMetric` and appear in reports and enabled [Prometheus metrics](/mod/hybox/configuration#metrics). Names truncate at 64 characters. Blank names and nonfinite values are ignored.

Both APIs use the same charts:
- **Gauges** are drawn as recorded.
- **Counters** are drawn as a rate per second, starting at the second delta.
- **Counters reported once** in the window get no chart and are listed with their total.
- **Metrics that stay at zero** for the whole window are listed by name under the charts.

Reports chart up to 64 metrics across plugins and mods and list totals for the rest. In game, the two metrics with the most events get charts and up to eight more get listed.

`registerExtras` and `registerConfig` return inactive handles when Hybox isn't running or their respective switches `Capture.AllowPluginExtras` and `Capture.AllowModConfigOptIn` are off. Enabling a switch doesn't revive registrations.

On plugin shutdown, call `unregister()` or `close()` on each `HyboxApi.Registration`, or call `clearPlugin` once.

## Bundle files

`BundleExtrasProvider` is in `io.github.xytronix.hybox.core.capture`:

| Method | Called |
| --- | --- |
| `List<BundleAttachment> extras(IncidentReport report, TriggerEvent triggerEvent)` | Required at each capture |
| `List<BundleAttachment> historicalExtras()` | Crash recovery, none by default |
| `List<BundleAttachment> configExtras()` | Crash recovery with `Capture.AllowModConfigOptIn` enabled, none by default |

`BundleAttachment(String pathInZip, byte[] data)` is in `io.github.xytronix.hybox.core.bundle`. The path must be relative, use `/`, and have no empty, `.` or `..` segments. Use `extras/<your plugin>/`. If a path is already taken, Hybox keeps the first entry and logs a warning. Text files are masked and redacted. See [Privacy](/mod/hybox/privacy#masking-and-redaction).

## Callbacks

Gauge suppliers, diagnostic suppliers and extras providers run on Hybox's threads `hybox-callback-<n>`, two at a time, never on a world thread.

| Rule | Value |
| --- | --- |
| Deadline per call | 100 ms |
| Deadline for all callbacks of one kind in one collection | 500 ms |
| Calls in flight per registration | 1, skipping calls while busy or both threads are occupied |
| Call past its deadline | Canceled and quarantined until you register again |
| Call that throws | Counted as a failure and retried next time |

`/hybox status` shows callback failures, timeouts, quarantined registrations and skipped calls.

Keep callbacks fast and thread-safe. Read precomputed state. Waiting on a stalled world thread misses the deadline.

## Example

```java
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import io.github.xytronix.hybox.core.bundle.BundleAttachment;
import io.github.xytronix.hybox.hytale.HyboxApi;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public final class MyPlugin extends JavaPlugin {
    private static final String OWNER = "my-plugin";
    private final AtomicInteger cacheSize = new AtomicInteger();

    public MyPlugin(JavaPluginInit init) {
        super(init);
    }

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
}
```
