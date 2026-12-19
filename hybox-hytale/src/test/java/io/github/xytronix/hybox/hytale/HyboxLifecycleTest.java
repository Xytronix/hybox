package io.github.xytronix.hybox.hytale;

import static org.junit.jupiter.api.Assertions.*;

import com.hypixel.hytale.event.EventRegistry;
import com.hypixel.hytale.server.core.command.system.CommandRegistry;
import com.hypixel.hytale.server.core.plugin.PluginBase;
import io.github.xytronix.hybox.core.jfr.JfrController;
import io.github.xytronix.hybox.core.jfr.ProfileMode;
import io.github.xytronix.hybox.core.capture.CaptureResult;
import io.github.xytronix.hybox.core.config.HyboxConfig;
import io.github.xytronix.hybox.core.incident.IncidentId;
import io.github.xytronix.hybox.core.trigger.TriggerEvent;
import io.github.xytronix.hybox.core.trigger.TriggerKind;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.RunnableScheduledFuture;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import jdk.jfr.FlightRecorder;
import jdk.jfr.consumer.RecordingFile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import sun.misc.Unsafe;

class HyboxLifecycleTest {
    @TempDir Path dir;

    @AfterEach
    void cleanup() {
        HyboxApi.shutdown();
    }

    @Test
    void failedStartupClosesRecordingAndPropagatesToFramework() throws Exception {
        String recordingName = "hybox-startup-" + dir.getFileName();
        Files.writeString(dir.resolve("hybox.json"),
            "{\"Version\":1,\"Jfr\":{\"RecordingName\":\"" + recordingName + "\"}}");
        HyboxPlugin plugin = plugin();
        Path rolling = dir.resolve("live/rolling.jfr");
        Files.createDirectories(rolling.getParent());
        Files.writeString(rolling, "previous-session");
        try {
            IllegalStateException failure = assertThrows(IllegalStateException.class, plugin::start);
            assertInstanceOf(RuntimeException.class, failure.getCause());
            assertTrue(FlightRecorder.getFlightRecorder().getRecordings().stream()
                .noneMatch(recording -> recordingName.equals(recording.getName())));
            HyboxApi.registerConfig("probe", dir.resolve("probe.json"));
            assertTrue(HyboxApi.registeredConfigPaths().isEmpty());
            assertEquals("previous-session", Files.readString(rolling));
            assertDoesNotThrow(plugin::shutdown);
        } finally {
            FlightRecorder.getFlightRecorder().getRecordings().stream()
                .filter(recording -> recordingName.equals(recording.getName()))
                .forEach(jdk.jfr.Recording::close);
        }
    }

    @Test
    void partialShutdownContinuesAfterListenerCleanupFailureAndCannotRestart() throws Exception {
        HyboxPlugin plugin = plugin();
        AtomicInteger eventCleanup = new AtomicInteger();
        set(PluginBase.class, plugin, "eventRegistry", new EventRegistry(
            new ArrayList<>(List.of(force -> eventCleanup.incrementAndGet())), () -> true, "test", null));
        set(PluginBase.class, plugin, "commandRegistry", new CommandRegistry(
            new ArrayList<>(List.of(force -> { throw new IllegalStateException("cleanup failure"); })),
            () -> true, "test", plugin));
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ExecutorService worker = Executors.newSingleThreadExecutor();
        JfrController recorder = new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-close-test");
        recorder.start();
        var constructor = HyboxRuntime.class.getDeclaredConstructor(HyboxPlugin.class, Clock.class,
            System.Logger.class, Path.class, ScheduledExecutorService.class, ExecutorService.class,
            JfrController.class);
        constructor.setAccessible(true);
        HyboxRuntime runtime = (HyboxRuntime) constructor.newInstance(plugin, Clock.systemUTC(),
            System.getLogger("lifecycle-test"), dir, scheduler, worker, recorder);
        try {
            assertDoesNotThrow(runtime::close);
            assertTrue(scheduler.isShutdown());
            assertTrue(worker.isShutdown());
            assertEquals(1, eventCleanup.get());
            assertEquals(CaptureResult.Status.STOPPED, runtime.captureManual(null).join().status());
            assertTrue(runtime.reload().contains("not running"));
            assertNotNull(runtime.startProfileSession(ProfileMode.LAG, 1, false, null).join().error());
            assertDoesNotThrow(runtime::close);
            assertEquals(1, eventCleanup.get());
        } finally {
            scheduler.shutdownNow();
            worker.shutdownNow();
            recorder.close();
        }
    }

    @Test
    void profileFinishingAfterShutdownDoesNotRestartRecorder() throws Exception {
        String recordingName = "hybox-profile-" + dir.getFileName();
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        JfrController recorder = new JfrController(Duration.ofMinutes(1), 1024 * 1024, recordingName);
        CompletableFuture<CaptureResult> completedCapture = new CompletableFuture<>();
        ProfileSessionController profiles = new ProfileSessionController(Clock.systemUTC(),
            System.getLogger("lifecycle-test"), scheduler, recorder,
            event -> CaptureResult.captured(new IncidentId("lead-up")), event -> completedCapture, result -> {});
        recorder.start();
        try {
            assertNull(profiles.start(ProfileMode.LAG, 1, true, null, result -> {}));
            finishProfile(profiles);
            assertFalse(profiles.active());
            profiles.close();
            recorder.close();
            completedCapture.complete(CaptureResult.captured(new IncidentId("profile-result")));
            assertTrue(FlightRecorder.getFlightRecorder().getRecordings().stream()
                .noneMatch(recording -> recordingName.equals(recording.getName())));
        } finally {
            profiles.close();
            scheduler.shutdownNow();
            recorder.close();
        }
    }

    @Test
    void snapshotWriterCannotReplacePreviousRecordingBeforeRecoveryCompletes() throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ExecutorService worker = Executors.newSingleThreadExecutor();
        JfrController recorder = new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-snapshot-test");
        recorder.start();
        var constructor = HyboxRuntime.class.getDeclaredConstructor(HyboxPlugin.class, Clock.class,
            System.Logger.class, Path.class, ScheduledExecutorService.class, ExecutorService.class,
            JfrController.class);
        constructor.setAccessible(true);
        HyboxRuntime runtime = (HyboxRuntime) constructor.newInstance(plugin(), Clock.systemUTC(),
            System.getLogger("lifecycle-test"), dir, scheduler, worker, recorder);
        Field healthField = HyboxRuntime.class.getDeclaredField("healthScheduler");
        healthField.setAccessible(true);
        HytaleHealthScheduler health = (HytaleHealthScheduler) healthField.get(runtime);
        Path rolling = dir.resolve("live/rolling.jfr");
        Path recovered = dir.resolve("recovered.jfr");
        Files.createDirectories(rolling.getParent());
        Files.writeString(rolling, "previous-session");
        CompletableFuture<Void> recovery = new CompletableFuture<>();
        try {
            health.startSnapshotWriter(1, recovery);
            scheduler.schedule(() -> {}, 1100, TimeUnit.MILLISECONDS).get(5, TimeUnit.SECONDS);
            worker.submit(() -> {}).get(5, TimeUnit.SECONDS);
            assertEquals("previous-session", Files.readString(rolling));

            Files.move(rolling, recovered);
            recovery.complete(null);
            scheduler.schedule(() -> {}, 1100, TimeUnit.MILLISECONDS).get(5, TimeUnit.SECONDS);
            worker.submit(() -> {}).get(5, TimeUnit.SECONDS);
            assertEquals("previous-session", Files.readString(recovered));
            assertTrue(RecordingFile.readAllEvents(rolling).stream().anyMatch(event ->
                event.getEventType().getName().equals("io.github.xytronix.hybox.marker")
                    && event.getString("message").equals("hybox dump: rolling.jfr.tmp")));
        } finally {
            runtime.close();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void closingHealthSchedulerStopsSnapshotWriterWithoutShuttingDownExecutor(boolean recoveryPending)
        throws Exception {
        ScheduledThreadPoolExecutor scheduler = new ScheduledThreadPoolExecutor(1) {
            @Override
            public ScheduledFuture<?> scheduleAtFixedRate(Runnable task, long initialDelay,
                                                          long period, TimeUnit unit) {
                return super.scheduleAtFixedRate(task, 1, 1, TimeUnit.DAYS);
            }
        };
        ExecutorService worker = Executors.newSingleThreadExecutor();
        JfrController recorder = new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-cancel-snapshot");
        HyboxRuntime runtime = runtime(scheduler, worker, recorder);
        Field healthField = HyboxRuntime.class.getDeclaredField("healthScheduler");
        healthField.setAccessible(true);
        HytaleHealthScheduler health = (HytaleHealthScheduler) healthField.get(runtime);
        CompletableFuture<Void> recovery = new CompletableFuture<>();
        if (!recoveryPending) {
            recovery.complete(null);
        }
        try {
            health.startSnapshotWriter(1000, recovery);
            var periodicTasks = scheduler.getQueue().stream()
                .filter(task -> task instanceof RunnableScheduledFuture<?> future && future.isPeriodic())
                .map(task -> (ScheduledFuture<?>) task)
                .toList();
            assertEquals(recoveryPending ? 0 : 1, periodicTasks.size());

            health.close();
            recovery.complete(null);

            assertFalse(scheduler.isShutdown());
            assertTrue(periodicTasks.stream().allMatch(ScheduledFuture::isCancelled));
            assertTrue(scheduler.getQueue().stream().allMatch(task ->
                task instanceof ScheduledFuture<?> future && future.isCancelled()));
            scheduler.submit(() -> {}).get(5, TimeUnit.SECONDS);
        } finally {
            runtime.close();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void shutdownPreservesUnrecoveredSnapshotEvenDuringCapture(boolean capturePending) throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ExecutorService worker = Executors.newSingleThreadExecutor();
        JfrController recorder = new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-preserve-test");
        recorder.start();
        var constructor = HyboxRuntime.class.getDeclaredConstructor(HyboxPlugin.class, Clock.class,
            System.Logger.class, Path.class, ScheduledExecutorService.class, ExecutorService.class,
            JfrController.class);
        constructor.setAccessible(true);
        HyboxRuntime runtime = (HyboxRuntime) constructor.newInstance(plugin(), Clock.systemUTC(),
            System.getLogger("lifecycle-test"), dir, scheduler, worker, recorder);
        set(HyboxRuntime.class, runtime, "started", true);
        set(HyboxRuntime.class, runtime, "capturePending", new AtomicBoolean(capturePending));
        Field healthField = HyboxRuntime.class.getDeclaredField("healthScheduler");
        healthField.setAccessible(true);
        HytaleHealthScheduler health = (HytaleHealthScheduler) healthField.get(runtime);
        Path rolling = dir.resolve("live/rolling.jfr");
        Files.createDirectories(rolling.getParent());
        Files.writeString(rolling, "previous-session");
        try {
            health.startSnapshotWriter(1, CompletableFuture.completedFuture(null));
            runtime.close();
            assertEquals("previous-session", Files.readString(rolling));
        } finally {
            runtime.close();
        }
    }

    @Test
    void shutdownLetsInFlightRecordingDumpFinishBeforeClosingRecorder() throws Exception {
        CountDownLatch dumping = new CountDownLatch(1);
        CountDownLatch draining = new CountDownLatch(1);
        ExecutorService worker = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
            new LinkedBlockingQueue<>()) {
            @Override
            public void shutdown() {
                super.shutdown();
                draining.countDown();
            }
        };
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        JfrController recorder = new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-drain-test");
        recorder.start();
        var constructor = HyboxRuntime.class.getDeclaredConstructor(HyboxPlugin.class, Clock.class,
            System.Logger.class, Path.class, ScheduledExecutorService.class, ExecutorService.class,
            JfrController.class);
        constructor.setAccessible(true);
        HyboxRuntime runtime = (HyboxRuntime) constructor.newInstance(plugin(), Clock.systemUTC(),
            System.getLogger("lifecycle-test"), dir, scheduler, worker, recorder);
        Path dump = dir.resolve("completed.jfr");
        try {
            var capture = worker.submit(() -> {
                dumping.countDown();
                if (!draining.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Shutdown did not begin draining");
                }
                recorder.dump(dump);
                return dump;
            });
            assertTrue(dumping.await(5, TimeUnit.SECONDS));
            runtime.close();
            assertEquals(dump, capture.get(5, TimeUnit.SECONDS));
            assertTrue(RecordingFile.readAllEvents(dump).stream().anyMatch(event ->
                event.getEventType().getName().equals("io.github.xytronix.hybox.marker")
                    && event.getString("message").equals("hybox dump: completed.jfr")));
        } finally {
            draining.countDown();
            runtime.close();
            worker.shutdownNow();
            scheduler.shutdownNow();
        }
    }

    @Test
    void captureBurstAdmitsOneAndHealthDoesNotWaitForWorkerOrRecorder() throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ThreadPoolExecutor worker = (ThreadPoolExecutor) HyboxRuntime.newWorker();
        ThreadPoolExecutor capture = (ThreadPoolExecutor) HyboxRuntime.newCaptureExecutor();
        JfrController recorder = new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-admission-test");
        recorder.start();
        HyboxRuntime runtime = runtime(scheduler, worker, capture, recorder);
        CountDownLatch blocked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try {
            capture.execute(() -> {
                synchronized (recorder) {
                    blocked.countDown();
                    await(release);
                }
            });
            assertTrue(blocked.await(5, TimeUnit.SECONDS));
            CompletableFuture<CaptureResult> admitted = runtime.captureManual(null);
            for (int i = 0; i < 200; i++) {
                assertEquals(CaptureResult.Status.BUSY, runtime.captureManual(null).get(1, TimeUnit.SECONDS).status());
                runtime.scheduleCapture(new TriggerEvent(TriggerKind.MANUAL, "burst", Clock.systemUTC().instant(), Map.of()));
            }
            assertEquals(1, capture.getQueue().size());
            AtomicBoolean ran = new AtomicBoolean();
            runtime.submitWorker(() -> ran.set(true), () -> {});
            worker.submit(() -> {}).get(1, TimeUnit.SECONDS);
            assertTrue(ran.get());
            var health = CompletableFuture.supplyAsync(runtime::health).get(1, TimeUnit.SECONDS);
            assertTrue(health.running());
            assertTrue(health.captureBusy());
            assertEquals(200, health.busy());
            assertEquals(200, health.dropped());
            assertEquals(CaptureResult.Status.BUSY, health.lastOutcome().status());
            assertTrue(runtime.reload().contains("busy"));
            assertTrue(runtime.startProfileSession(ProfileMode.LAG, 1, false, null).get(1, TimeUnit.SECONDS).queued());
            assertEquals("Queued profile canceled. It never started. Started by the console.", runtime.cancelProfile(null).message());
            release.countDown();
            assertEquals(CaptureResult.Status.DISABLED, admitted.get(5, TimeUnit.SECONDS).status());
            assertFalse(runtime.health().captureBusy());
            assertEquals(CaptureResult.Status.DISABLED, runtime.health().lastOutcome().status());
            assertTrue(runtime.reload().startsWith("Reloaded."));
        } finally {
            release.countDown();
            runtime.close();
        }
        assertFalse(runtime.health().running());
        assertEquals(CaptureResult.Status.STOPPED, runtime.captureManual(null).join().status());
    }

    @Test
    void fullWorkerRejectsWithoutStrandingAdmissionOrPeriodicSnapshot() throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ThreadPoolExecutor worker = (ThreadPoolExecutor) HyboxRuntime.newWorker();
        JfrController recorder = new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-rejection-test");
        recorder.start();
        HyboxRuntime runtime = runtime(scheduler, worker, recorder);
        CountDownLatch blocked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch drained = new CountDownLatch(16);
        Field healthField = HyboxRuntime.class.getDeclaredField("healthScheduler");
        healthField.setAccessible(true);
        HytaleHealthScheduler health = (HytaleHealthScheduler) healthField.get(runtime);
        var snapshot = HytaleHealthScheduler.class.getDeclaredMethod("scheduleSnapshot");
        snapshot.setAccessible(true);
        try {
            worker.execute(() -> {
                blocked.countDown();
                await(release);
            });
            assertTrue(blocked.await(5, TimeUnit.SECONDS));
            for (int i = 0; i < 16; i++) {
                worker.execute(drained::countDown);
            }
            assertEquals(CaptureResult.Status.DISABLED, runtime.captureManual(null).get(5, TimeUnit.SECONDS).status());
            assertFalse(runtime.health().captureBusy());
            snapshot.invoke(health);
            snapshot.invoke(health);
            assertEquals(2, runtime.health().rejected());
            assertEquals(16, worker.getQueue().size());
            release.countDown();
            assertTrue(drained.await(5, TimeUnit.SECONDS));
            snapshot.invoke(health);
            worker.submit(() -> {}).get(5, TimeUnit.SECONDS);
            assertNotNull(runtime.health().lastSnapshot());
            assertNull(runtime.health().snapshotError());
            assertEquals(CaptureResult.Status.DISABLED, runtime.captureManual(null).get(5, TimeUnit.SECONDS).status());
        } finally {
            release.countDown();
            runtime.close();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void profileDeadlineRestoresPresetEvenWhenFinalCaptureCannotRun(boolean fullQueue) throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ThreadPoolExecutor worker = (ThreadPoolExecutor) HyboxRuntime.newWorker();
        ThreadPoolExecutor capture = (ThreadPoolExecutor) HyboxRuntime.newCaptureExecutor();
        String recordingName = "hybox-profile-bound-" + dir.getFileName();
        JfrController recorder = new JfrController(Duration.ofMinutes(1), 1024 * 1024, recordingName);
        recorder.start();
        var original = FlightRecorder.getFlightRecorder().getRecordings().stream()
            .filter(recording -> recordingName.equals(recording.getName())).findFirst().orElseThrow();
        var settings = original.getSettings();
        HyboxRuntime runtime = runtime(scheduler, worker, capture, recorder);
        CountDownLatch blocked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try {
            assertNull(runtime.startProfileSession(ProfileMode.LAG, 1, true, null).get(5, TimeUnit.SECONDS).error());
            capture.execute(() -> {
                blocked.countDown();
                await(release);
            });
            assertTrue(blocked.await(5, TimeUnit.SECONDS));
            if (fullQueue) {
                capture.execute(() -> {});
            }
            Field field = HyboxRuntime.class.getDeclaredField("profileSessions");
            field.setAccessible(true);
            ProfileSessionController profiles = (ProfileSessionController) field.get(runtime);
            finishProfile(profiles);
            assertFalse(profiles.active());
            assertTrue(recorder.isRunning());
            if (fullQueue) {
                assertEquals(settings, original.getSettings());
                assertEquals(CaptureResult.Status.FAILED, runtime.health().lastOutcome().status());
                assertNotNull(runtime.health().captureError());
                assertEquals(1, runtime.health().rejected());
                assertFalse(runtime.health().captureBusy());
            } else {
                assertNotEquals(settings, original.getSettings(), "Profile settings stay until the final bundle is written");
                assertEquals(1, capture.getQueue().size());
                assertTrue(runtime.health().captureBusy());
                HyboxRuntime.ProfileStart refused = runtime.startProfileSession(ProfileMode.LAG, 1, false, null).get(1, TimeUnit.SECONDS);
                assertFalse(refused.queued());
                assertEquals("The last profile is still being saved. Try again in a moment.", refused.error());
                release.countDown();
                awaitTrue(() -> {
                    try {
                        return settings.equals(original.getSettings());
                    } catch (java.util.ConcurrentModificationException writing) {
                        return false;
                    }
                });
            }
            release.countDown();
        } finally {
            release.countDown();
            runtime.close();
        }
    }

    @Test
    void rejectedProfileStartRestoresAndDoesNotRemainActive() throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        JfrController recorder = new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-profile-stopped");
        recorder.start();
        ProfileSessionController profiles = new ProfileSessionController(Clock.systemUTC(),
            System.getLogger("lifecycle-test"), scheduler, recorder,
            event -> CaptureResult.of(CaptureResult.Status.DISABLED),
            event -> CompletableFuture.completedFuture(CaptureResult.of(CaptureResult.Status.DISABLED)), result -> {});
        try {
            assertNotNull(profiles.start(ProfileMode.LAG, 1, false, null, result -> {}));
            assertFalse(profiles.active());
            scheduler.shutdownNow();
            assertNotNull(profiles.start(ProfileMode.LAG, 1, true, null, result -> {}));
            assertFalse(profiles.active());
            assertTrue(recorder.isRunning());
        } finally {
            profiles.close();
            scheduler.shutdownNow();
            recorder.close();
        }
    }

    private static void finishProfile(ProfileSessionController profiles) throws Exception {
        Field generation = ProfileSessionController.class.getDeclaredField("generation");
        generation.setAccessible(true);
        var finish = ProfileSessionController.class.getDeclaredMethod("finish", long.class);
        finish.setAccessible(true);
        finish.invoke(profiles, generation.getLong(profiles));
    }

    @Test
    void profileCompletionWaitsForBusyCaptureAndHoldsOnePending() throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ThreadPoolExecutor worker = (ThreadPoolExecutor) HyboxRuntime.newWorker();
        ThreadPoolExecutor capture = (ThreadPoolExecutor) HyboxRuntime.newCaptureExecutor();
        JfrController recorder = new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-profile-pending");
        recorder.start();
        HyboxRuntime runtime = runtime(scheduler, worker, capture, recorder);
        CountDownLatch blocked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try {
            capture.execute(() -> {
                blocked.countDown();
                await(release);
            });
            assertTrue(blocked.await(5, TimeUnit.SECONDS));
            CompletableFuture<CaptureResult> manual = runtime.captureManual(null);
            CompletableFuture<CaptureResult> profile = profileCapture(runtime);
            assertEquals(CaptureResult.Status.BUSY, profileCapture(runtime).get(1, TimeUnit.SECONDS).status());
            assertFalse(profile.isDone());
            assertEquals("The last profile is still being saved. Try again in a moment.",
                runtime.startProfileSession(ProfileMode.LAG, 1, true, null).get(1, TimeUnit.SECONDS).error());
            assertTrue(runtime.reload().contains("busy"));
            release.countDown();
            assertEquals(CaptureResult.Status.DISABLED, manual.get(5, TimeUnit.SECONDS).status());
            assertEquals(CaptureResult.Status.DISABLED, profile.get(5, TimeUnit.SECONDS).status());
            capture.submit(() -> {}).get(5, TimeUnit.SECONDS);
            assertFalse(runtime.health().captureBusy());
            assertNull(runtime.startProfileSession(ProfileMode.LAG, 1, true, null).get(5, TimeUnit.SECONDS).error());
        } finally {
            release.countDown();
            runtime.close();
        }
    }

    @Test
    void reloadReportsReadAndSyntaxFailuresWithoutReplacingSettings() throws Exception {
        HyboxRuntime runtime = runtime(Executors.newSingleThreadScheduledExecutor(), HyboxRuntime.newWorker(),
            new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-reload"));
        try {
            HyboxConfig previous = runtime.config();
            Path file = dir.resolve("hybox.json");
            Files.writeString(file, "{\"Discord\":{\"WebhookUrl\":\"privateValue\", ");
            String failure = "Reload failed: hybox.json could not be read. The old settings stay.";
            assertEquals(failure, runtime.reload());
            assertSame(previous, runtime.config());
            Files.delete(file);
            Files.createDirectory(file);
            assertEquals(failure, runtime.reload());
            assertSame(previous, runtime.config());
            Files.delete(file);
            Files.writeString(file, "{\"Version\":1}");
            assertTrue(runtime.reload().startsWith("Reloaded."));
            assertTrue(runtime.config().capturePolicy().enabled());
        } finally {
            runtime.close();
        }
    }

    @Test
    void startupReplaysLogFiltersOnLegacyBundles() throws Exception {
        HyboxRuntime runtime = runtime(Executors.newSingleThreadScheduledExecutor(), HyboxRuntime.newWorker(),
            new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-clean"));
        try {
            Path file = dir.resolve("incident-old.zip");
            String log = "[2026/11/19 10:00:00   INFO] [Hytale] Steve: privateChat\n"
                + "Steve executed command: give privateArgument\nserver ready";
            String report = """
                <script>const D = {"log":[["INFO","Hytale","Steve: privateChat"],
                ["INFO","CommandManager","Steve executed command: give privateArgument"],
                ["INFO","Hytale","server ready"]]}</script>
                """;
            try (var out = new java.util.zip.ZipOutputStream(Files.newOutputStream(file))) {
                for (var entry : Map.of("incident.json", "{\"meta\":{\"cleaned\":2}}", "extras/server-log.txt", log,
                        "report.html", report).entrySet()) {
                    out.putNextEntry(new java.util.zip.ZipEntry(entry.getKey()));
                    out.write(entry.getValue().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    out.closeEntry();
                }
            }
            var clean = HyboxRuntime.class.getDeclaredMethod("cleanBundle", Path.class);
            clean.setAccessible(true);
            clean.invoke(runtime, file);
            try (var zip = new java.util.zip.ZipFile(file.toFile())) {
                for (String path : List.of("extras/server-log.txt", "report.html")) {
                    String text = new String(zip.getInputStream(zip.getEntry(path)).readAllBytes(),
                        java.nio.charset.StandardCharsets.UTF_8);
                    assertFalse(text.contains("privateChat") || text.contains("privateArgument"), text);
                    assertTrue(text.contains("server ready"), text);
                }
            }
            assertEquals(false, clean.invoke(runtime, file));
        } finally {
            runtime.close();
        }
    }

    @Test
    void startupFiltersLegacyRowsWithColorsAndKeepsTheBundleAge() throws Exception {
        HyboxRuntime runtime = runtime(Executors.newSingleThreadScheduledExecutor(), HyboxRuntime.newWorker(),
            new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-legacy-rows"));
        try {
            Path file = dir.resolve("legacy-rows.zip");
            String log = "Alice: meetAtNoon\n"
                + "\u001B[31m[2026/11/19 10:00:00   INFO] [Hytale] Command not found! /login secretArg\n"
                + "[2026/11/19 10:00:01   INFO] [Hytale] Alice: I sent command: /hybox quotedChat\nserver ready";
            String report = """
                <script>const D = {"log":[["INFO","Hytale","Alice: meetAtNoon"],["INFO","Hytale","server ready"]]}</script>
                """;
            try (var out = new java.util.zip.ZipOutputStream(Files.newOutputStream(file))) {
                for (var entry : Map.of("incident.json", "{\"meta\":{\"id\":\"old\"}}", "extras/server-log.txt", log,
                        "report.html", report).entrySet()) {
                    out.putNextEntry(new java.util.zip.ZipEntry(entry.getKey()));
                    out.write(entry.getValue().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    out.closeEntry();
                }
            }
            Files.setLastModifiedTime(file, java.nio.file.attribute.FileTime.fromMillis(1_000_000_000_000L));
            var clean = HyboxRuntime.class.getDeclaredMethod("cleanBundle", Path.class);
            clean.setAccessible(true);
            assertEquals(true, clean.invoke(runtime, file));
            try (var zip = new java.util.zip.ZipFile(file.toFile())) {
                for (String path : List.of("extras/server-log.txt", "report.html")) {
                    String text = new String(zip.getInputStream(zip.getEntry(path)).readAllBytes(),
                        java.nio.charset.StandardCharsets.UTF_8);
                    assertFalse(text.contains("meetAtNoon") || text.contains("secretArg") || text.contains("quotedChat"), text);
                    assertTrue(text.contains("server ready"), text);
                }
            }
            assertEquals(1_000_000_000_000L, Files.getLastModifiedTime(file).toMillis());
        } finally {
            runtime.close();
        }
    }

    @Test
    void shutdownStopsBlockedCaptureAndResolvesQueuedFuturesBeforeClosingRecorder() throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ThreadPoolExecutor worker = (ThreadPoolExecutor) HyboxRuntime.newWorker();
        ThreadPoolExecutor capture = (ThreadPoolExecutor) HyboxRuntime.newCaptureExecutor();
        JfrController recorder = new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-capture-shutdown");
        recorder.start();
        HyboxRuntime runtime = runtime(scheduler, worker, capture, recorder);
        CountDownLatch blocked = new CountDownLatch(1);
        AtomicBoolean recorderOpenOnInterrupt = new AtomicBoolean();
        capture.execute(() -> {
            blocked.countDown();
            try {
                new CountDownLatch(1).await();
            } catch (InterruptedException interrupted) {
                recorderOpenOnInterrupt.set(recorder.isRunning());
            }
        });
        assertTrue(blocked.await(5, TimeUnit.SECONDS));
        CompletableFuture<CaptureResult> manual = runtime.captureManual(null);
        CompletableFuture<CaptureResult> profile = profileCapture(runtime);
        runtime.close();
        assertTrue(capture.isTerminated());
        assertTrue(recorderOpenOnInterrupt.get());
        assertFalse(recorder.isRunning());
        assertEquals(CaptureResult.Status.STOPPED, manual.get(1, TimeUnit.SECONDS).status());
        assertEquals(CaptureResult.Status.STOPPED, profile.get(1, TimeUnit.SECONDS).status());
        assertFalse(runtime.health().captureBusy());
    }

    @Test
    void orphanRecoveryHoldsAdmissionSoReloadAndCapturesWait() throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ThreadPoolExecutor worker = (ThreadPoolExecutor) HyboxRuntime.newWorker();
        ThreadPoolExecutor capture = (ThreadPoolExecutor) HyboxRuntime.newCaptureExecutor();
        JfrController recorder = new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-recovery-admission");
        recorder.start();
        HyboxRuntime runtime = runtime(scheduler, worker, capture, recorder);
        CountDownLatch blocked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try {
            capture.execute(() -> {
                blocked.countDown();
                await(release);
            });
            assertTrue(blocked.await(5, TimeUnit.SECONDS));
            var recover = HyboxRuntime.class.getDeclaredMethod("recoverOrphanedRecordings");
            recover.setAccessible(true);
            CompletableFuture<?> recovery = (CompletableFuture<?>) recover.invoke(runtime);
            assertTrue(runtime.health().captureBusy());
            assertTrue(runtime.reload().contains("busy"));
            assertEquals(CaptureResult.Status.BUSY, runtime.captureManual(null).get(1, TimeUnit.SECONDS).status());
            release.countDown();
            recovery.get(5, TimeUnit.SECONDS);
            assertFalse(runtime.health().captureBusy());
            assertTrue(runtime.reload().startsWith("Reloaded."));
            assertFalse(runtime.health().captureBusy());
            assertEquals(CaptureResult.Status.DISABLED, runtime.captureManual(null).get(5, TimeUnit.SECONDS).status());
        } finally {
            release.countDown();
            runtime.close();
        }
    }

    @Test
    void shutdownInterruptsBlockedProfileLeadUpBeforeClosingRecorder() throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ThreadPoolExecutor worker = (ThreadPoolExecutor) HyboxRuntime.newWorker();
        ThreadPoolExecutor capture = (ThreadPoolExecutor) HyboxRuntime.newCaptureExecutor();
        JfrController recorder = new JfrController(Duration.ofMinutes(1), 1024 * 1024, "hybox-leadup-shutdown");
        recorder.start();
        HyboxRuntime runtime = runtime(scheduler, worker, capture, recorder);
        CountDownLatch entered = new CountDownLatch(1);
        AtomicBoolean recorderOpenOnInterrupt = new AtomicBoolean();
        set(HyboxRuntime.class, runtime, "profileSessions", new ProfileSessionController(Clock.systemUTC(),
            System.getLogger("lifecycle-test"), scheduler, recorder, event -> {
                entered.countDown();
                try {
                    new CountDownLatch(1).await();
                } catch (InterruptedException interrupted) {
                    recorderOpenOnInterrupt.set(recorder.isRunning());
                    Thread.currentThread().interrupt();
                }
                return CaptureResult.of(CaptureResult.Status.CANCELLED);
            }, event -> new CompletableFuture<>(), result -> {}));
        CompletableFuture<HyboxRuntime.ProfileStart> started = runtime.startProfileSession(ProfileMode.LAG, 1, false, null);
        assertTrue(entered.await(5, TimeUnit.SECONDS));
        CompletableFuture.runAsync(runtime::close).get(15, TimeUnit.SECONDS);
        assertTrue(capture.isTerminated());
        assertTrue(recorderOpenOnInterrupt.get());
        assertFalse(recorder.isRunning());
        assertTrue(started.get(1, TimeUnit.SECONDS).error().contains("CANCELLED"));
        assertFalse(runtime.profileActive());
        assertFalse(runtime.health().captureBusy());
    }

    @SuppressWarnings("unchecked")
    private static CompletableFuture<CaptureResult> profileCapture(HyboxRuntime runtime) throws Exception {
        var method = HyboxRuntime.class.getDeclaredMethod("enqueueProfileCapture", TriggerEvent.class);
        method.setAccessible(true);
        return (CompletableFuture<CaptureResult>) method.invoke(runtime, new TriggerEvent(TriggerKind.MANUAL,
            "server", Clock.systemUTC().instant(), Map.of("reason", "profile session", "profileStartMs", "0")));
    }

    private static final String CAPTURING = "{\"Version\":1}";

    @Test
    void incidentDuringAProfileIsSavedAtOnceMarkedAndTheProfileBundleShowsIt() throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ThreadPoolExecutor worker = (ThreadPoolExecutor) HyboxRuntime.newWorker();
        JfrController recorder = new JfrController(Duration.ofMinutes(5), 64L * 1024 * 1024, "hybox-profile-incident");
        recorder.start();
        HyboxRuntime runtime = runtime(scheduler, worker, HyboxRuntime.newCaptureExecutor(), recorder, CAPTURING);
        try {
            assertNull(runtime.startProfileSession(ProfileMode.LAG, 5, true, null).get(5, TimeUnit.SECONDS).error());
            runtime.scheduleCapture(worldFailure());
            Path incident = awaitBundles(1).getFirst();
            assertTrue(runtime.profileActive(), "The profile keeps running");
            assertTrue(context(incident).contains("\"duringProfile\":\"lag\""), context(incident));
            assertNull(runtime.finishProfileNow());
            Path profile = awaitBundles(2).get(1);
            assertTrue(context(profile).contains("\"profileMode\":\"lag\""), context(profile));
            String id = incident.getFileName().toString().replace("incident-", "").replace(".zip", "");
            assertTrue(markers(profile).stream().anyMatch(marker -> marker.startsWith("hybox incident: " + id + " CRITICAL")),
                markers(profile).toString());
        } finally {
            runtime.close();
        }
    }

    @Test
    void profileStartedWhileAnIncidentIsWrittenIsQueuedAndStartsOnceTheBundleIsSaved() throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ThreadPoolExecutor worker = (ThreadPoolExecutor) HyboxRuntime.newWorker();
        ThreadPoolExecutor capture = (ThreadPoolExecutor) HyboxRuntime.newCaptureExecutor();
        JfrController recorder = new JfrController(Duration.ofMinutes(5), 64L * 1024 * 1024, "hybox-profile-queued");
        recorder.start();
        HyboxRuntime runtime = runtime(scheduler, worker, capture, recorder, CAPTURING);
        CountDownLatch release = new CountDownLatch(1);
        try {
            blockCapture(capture, release);
            runtime.scheduleCapture(worldFailure());
            assertTrue(runtime.health().captureBusy());
            assertTrue(runtime.startProfileSession(ProfileMode.MEMORY, 5, true, null).get(1, TimeUnit.SECONDS).queued());
            assertFalse(runtime.profileActive());
            assertEquals(ProfileMode.MEMORY, runtime.queuedProfile().mode());
            assertEquals("A profile is already queued. It starts once the incident is saved.",
                runtime.startProfileSession(ProfileMode.LAG, 5, true, null).get(1, TimeUnit.SECONDS).error());
            release.countDown();
            awaitTrue(runtime::profileActive);
            assertEquals(1, bundles().size(), "The incident bundle is written before the queued profile starts");
            assertEquals(ProfileMode.MEMORY, runtime.profileMode());
            assertNull(runtime.queuedProfile());
        } finally {
            release.countDown();
            runtime.close();
        }
    }

    @Test
    void cancellingARunningProfileSavesNothingAndNamesWhoStartedIt() throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ThreadPoolExecutor worker = (ThreadPoolExecutor) HyboxRuntime.newWorker();
        JfrController recorder = new JfrController(Duration.ofMinutes(5), 64L * 1024 * 1024, "hybox-profile-cancel-running");
        recorder.start();
        HyboxRuntime runtime = runtime(scheduler, worker, HyboxRuntime.newCaptureExecutor(), recorder, CAPTURING);
        try {
            assertNull(runtime.startProfileSession(ProfileMode.MEMORY, 5, true, null).get(5, TimeUnit.SECONDS).error());
            HyboxRuntime.ProfileCancel cancel = runtime.cancelProfile(null);
            assertTrue(cancel.cancelled());
            assertEquals("Profile canceled. Nothing was saved. Started by the console.", cancel.message());
            assertFalse(runtime.profileActive());
            assertEquals("No profile session is running.", runtime.cancelProfile(null).message());
            assertTrue(bundles().isEmpty());
        } finally {
            runtime.close();
        }
    }

    @Test
    void cancellingAQueuedStartMeansItNeverStartsAndTheIncidentIsStillSaved() throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ThreadPoolExecutor worker = (ThreadPoolExecutor) HyboxRuntime.newWorker();
        ThreadPoolExecutor capture = (ThreadPoolExecutor) HyboxRuntime.newCaptureExecutor();
        JfrController recorder = new JfrController(Duration.ofMinutes(5), 64L * 1024 * 1024, "hybox-profile-cancel-queued");
        recorder.start();
        HyboxRuntime runtime = runtime(scheduler, worker, capture, recorder, CAPTURING);
        CountDownLatch release = new CountDownLatch(1);
        try {
            blockCapture(capture, release);
            runtime.scheduleCapture(worldFailure());
            assertTrue(runtime.startProfileSession(ProfileMode.LAG, 5, true, null).get(1, TimeUnit.SECONDS).queued());
            HyboxRuntime.ProfileCancel cancel = runtime.cancelProfile(null);
            assertTrue(cancel.cancelled());
            assertEquals("Queued profile canceled. It never started. Started by the console.", cancel.message());
            assertNull(runtime.queuedProfile());
            release.countDown();
            assertEquals(1, awaitBundles(1).size());
            awaitTrue(() -> !runtime.health().captureBusy());
            assertFalse(runtime.profileActive(), "A cancelled queued profile never starts");
            assertNull(runtime.queuedProfile());
        } finally {
            release.countDown();
            runtime.close();
        }
    }

    @Test
    void cancellingAQueuedFinalBundleDropsOnlyTheProfileAndKeepsTheIncident() throws Exception {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        ThreadPoolExecutor worker = (ThreadPoolExecutor) HyboxRuntime.newWorker();
        ThreadPoolExecutor capture = (ThreadPoolExecutor) HyboxRuntime.newCaptureExecutor();
        String name = "hybox-profile-cancel-final";
        JfrController recorder = new JfrController(Duration.ofMinutes(5), 64L * 1024 * 1024, name);
        recorder.start();
        var original = FlightRecorder.getFlightRecorder().getRecordings().stream()
            .filter(recording -> name.equals(recording.getName())).findFirst().orElseThrow();
        var normal = original.getSettings();
        HyboxRuntime runtime = runtime(scheduler, worker, capture, recorder, CAPTURING);
        CountDownLatch release = new CountDownLatch(1);
        try {
            assertNull(runtime.startProfileSession(ProfileMode.MEMORY, 5, true, null).get(5, TimeUnit.SECONDS).error());
            blockCapture(capture, release);
            runtime.scheduleCapture(worldFailure());
            assertNull(runtime.finishProfileNow());
            assertTrue(runtime.profileFinalQueued());
            assertEquals("1 s", original.getSettings().get("jdk.OldObjectSample#cutoff"));
            HyboxRuntime.ProfileCancel cancel = runtime.cancelProfile(null);
            assertTrue(cancel.cancelled());
            assertEquals("Profile canceled. Nothing was saved. Started by the console.", cancel.message());
            assertFalse(runtime.profileFinalQueued());
            assertEquals(normal, original.getSettings());
            release.countDown();
            Path incident = awaitBundles(1).getFirst();
            awaitTrue(() -> !runtime.health().captureBusy());
            assertEquals(1, bundles().size(), "Only the incident bundle is saved");
            assertTrue(context(incident).contains("\"duringProfile\":\"memory\""), context(incident));
        } finally {
            release.countDown();
            runtime.close();
        }
    }

    private static TriggerEvent worldFailure() {
        return new TriggerEvent(TriggerKind.WORLD_FAILURE, "default", Clock.systemUTC().instant(), Map.of("error", "boom"));
    }

    private static void blockCapture(ThreadPoolExecutor capture, CountDownLatch release) throws Exception {
        CountDownLatch blocked = new CountDownLatch(1);
        capture.execute(() -> {
            blocked.countDown();
            await(release);
        });
        assertTrue(blocked.await(5, TimeUnit.SECONDS));
    }

    private List<Path> bundles() throws Exception {
        Path incidents = dir.resolve("incidents");
        if (!Files.isDirectory(incidents)) return List.of();
        try (var files = Files.list(incidents)) {
            return files.filter(file -> file.getFileName().toString().endsWith(".zip")).sorted().toList();
        }
    }

    private List<Path> awaitBundles(int count) throws Exception {
        for (int i = 0; i < 600 && bundles().size() < count; i++) Thread.sleep(50);
        List<Path> found = bundles();
        assertTrue(found.size() >= count, "Expected " + count + " bundles, found " + found);
        return found;
    }

    private static void awaitTrue(java.util.function.BooleanSupplier condition) throws Exception {
        for (int i = 0; i < 600 && !condition.getAsBoolean(); i++) Thread.sleep(50);
        assertTrue(condition.getAsBoolean());
    }

    private static String context(Path bundle) throws Exception {
        try (var zip = new java.util.zip.ZipFile(bundle.toFile())) {
            String json = new String(zip.getInputStream(zip.getEntry("incident.json")).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            return json.replaceAll("\\s", "");
        }
    }

    private List<String> markers(Path bundle) throws Exception {
        Path recording = Files.createTempFile(dir, "profile-", ".jfr");
        try (var zip = new java.util.zip.ZipFile(bundle.toFile())) {
            Files.write(recording, zip.getInputStream(zip.getEntry("recording.jfr")).readAllBytes());
        }
        List<String> markers = new ArrayList<>();
        try (RecordingFile file = new RecordingFile(recording)) {
            while (file.hasMoreEvents()) {
                var event = file.readEvent();
                if ("io.github.xytronix.hybox.marker".equals(event.getEventType().getName())) markers.add(event.getString("message"));
            }
        }
        return markers;
    }

    private HyboxRuntime runtime(ScheduledExecutorService scheduler, ExecutorService worker,
                                 JfrController recorder) throws Exception {
        return runtime(scheduler, worker, HyboxRuntime.newCaptureExecutor(), recorder);
    }

    private HyboxRuntime runtime(ScheduledExecutorService scheduler, ExecutorService worker,
                                 ExecutorService capture, JfrController recorder) throws Exception {
        return runtime(scheduler, worker, capture, recorder, "{\"Version\":1,\"Capture\":{\"Enabled\":false}}");
    }

    private HyboxRuntime runtime(ScheduledExecutorService scheduler, ExecutorService worker,
                                 ExecutorService capture, JfrController recorder, String config) throws Exception {
        Files.writeString(dir.resolve("hybox.json"), config);
        var constructor = HyboxRuntime.class.getDeclaredConstructor(HyboxPlugin.class, Clock.class,
            System.Logger.class, Path.class, ScheduledExecutorService.class, ExecutorService.class,
            ExecutorService.class, JfrController.class);
        constructor.setAccessible(true);
        HyboxRuntime runtime = (HyboxRuntime) constructor.newInstance(plugin(), Clock.systemUTC(),
            System.getLogger("lifecycle-test"), dir, scheduler, worker, capture, recorder);
        var build = HyboxRuntime.class.getDeclaredMethod("buildEngine", HyboxConfig.class);
        build.setAccessible(true);
        set(HyboxRuntime.class, runtime, "engine",
            build.invoke(runtime, HytaleHyboxConfig.loadOrCreate(dir, System.getLogger("lifecycle-test"))));
        return runtime;
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for release");
            }
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(failure);
        }
    }

    private HyboxPlugin plugin() throws Exception {
        Field field = Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        HyboxPlugin plugin = (HyboxPlugin) ((Unsafe) field.get(null)).allocateInstance(HyboxPlugin.class);
        set(PluginBase.class, plugin, "dataDirectory", dir);
        set(HyboxPlugin.class, plugin, "logger", System.getLogger("lifecycle-test"));
        set(PluginBase.class, plugin, "eventRegistry", new EventRegistry(new ArrayList<>(), () -> true, "test", null));
        set(PluginBase.class, plugin, "commandRegistry", new CommandRegistry(new ArrayList<>(), () -> true, "test", plugin));
        return plugin;
    }

    private static void set(Class<?> owner, Object target, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
