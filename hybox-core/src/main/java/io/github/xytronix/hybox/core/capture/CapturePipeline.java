package io.github.xytronix.hybox.core.capture;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import io.github.xytronix.hybox.core.bundle.BundleArtifacts;
import io.github.xytronix.hybox.core.bundle.BundleAttachment;
import io.github.xytronix.hybox.core.bundle.BundleBuilder;
import io.github.xytronix.hybox.core.env.PrivateArguments;
import io.github.xytronix.hybox.core.env.StructuredText;
import io.github.xytronix.hybox.core.env.TextRedactor;
import io.github.xytronix.hybox.core.health.DeadlockCycle;
import io.github.xytronix.hybox.core.health.HealthCollector;
import io.github.xytronix.hybox.core.health.HealthSnapshot;
import io.github.xytronix.hybox.core.health.JfrHotThreads;
import io.github.xytronix.hybox.core.health.JfrSnapshot;
import io.github.xytronix.hybox.core.health.JfrThreadDump;
import io.github.xytronix.hybox.core.health.StalledThread;
import io.github.xytronix.hybox.core.health.WorldStatsProvider;
import io.github.xytronix.hybox.core.incident.DiagnosticSection;
import io.github.xytronix.hybox.core.incident.IncidentId;
import io.github.xytronix.hybox.core.incident.IncidentIds;
import io.github.xytronix.hybox.core.incident.IncidentMetadata;
import io.github.xytronix.hybox.core.incident.IncidentReport;
import io.github.xytronix.hybox.core.incident.Severity;
import io.github.xytronix.hybox.core.jfr.IncidentMark;
import io.github.xytronix.hybox.core.jfr.JfrRepository;
import io.github.xytronix.hybox.core.retention.RetentionManager;
import io.github.xytronix.hybox.core.retention.RetentionText;
import io.github.xytronix.hybox.core.retention.RetentionUsage;
import io.github.xytronix.hybox.core.trigger.TriggerDecision;
import io.github.xytronix.hybox.core.trigger.TriggerEngine;
import io.github.xytronix.hybox.core.trigger.TriggerEvent;
import io.github.xytronix.hybox.core.trigger.TriggerResult;

public final class CapturePipeline {
    private static final TextRedactor ADDRESSES = new TextRedactor(TextRedactor.NETWORK_PATTERNS);

    private static final String FAILED_DIR_NAME = "failed";

    private final Clock clock;
    private final TriggerEngine triggerEngine;
    private final RecordingDumper dumper;
    private final BundleBuilder bundleBuilder;
    private final RetentionManager retentionManager;
    private final IncidentNotifier notifier;
    private final BundleExtrasProvider extrasProvider;
    private final Path incidentDir;
    private final Path tempDir;
    private final CapturePolicy policy;
    private final System.Logger logger;
    private final TextRedactor redactor;
    private final WorldStatsProvider worldStatsProvider;
    private final DiagnosticsProvider diagnosticsProvider;
    private final PostIncidentWaiter postIncidentWaiter;
    private volatile boolean recoveryStorageWithinBudget = true;
    private final java.util.concurrent.atomic.AtomicBoolean stagingBudgetChecked = new java.util.concurrent.atomic.AtomicBoolean();
    private volatile String storagePressure;
    private volatile boolean storageChecked;

    public CapturePipeline(
        Clock clock,
        TriggerEngine triggerEngine,
        RecordingDumper dumper,
        BundleBuilder bundleBuilder,
        RetentionManager retentionManager,
        IncidentNotifier notifier,
        Path incidentDir,
        Path tempDir,
        CapturePolicy policy,
        System.Logger logger
    ) {
        this(
            clock,
            triggerEngine,
            dumper,
            bundleBuilder,
            retentionManager,
            notifier,
            BundleExtrasProvider.none(),
            incidentDir,
            tempDir,
            policy,
            logger
        );
    }

    public CapturePipeline(
        Clock clock,
        TriggerEngine triggerEngine,
        RecordingDumper dumper,
        BundleBuilder bundleBuilder,
        RetentionManager retentionManager,
        IncidentNotifier notifier,
        BundleExtrasProvider extrasProvider,
        Path incidentDir,
        Path tempDir,
        CapturePolicy policy,
        System.Logger logger
    ) {
        this(clock, triggerEngine, dumper, bundleBuilder, retentionManager, notifier, extrasProvider,
            WorldStatsProvider.none(), incidentDir, tempDir, policy, logger);
    }

    public CapturePipeline(
        Clock clock,
        TriggerEngine triggerEngine,
        RecordingDumper dumper,
        BundleBuilder bundleBuilder,
        RetentionManager retentionManager,
        IncidentNotifier notifier,
        BundleExtrasProvider extrasProvider,
        WorldStatsProvider worldStatsProvider,
        Path incidentDir,
        Path tempDir,
        CapturePolicy policy,
        System.Logger logger
    ) {
        this(clock, triggerEngine, dumper, bundleBuilder, retentionManager, notifier, extrasProvider,
            worldStatsProvider, DiagnosticsProvider.none(),
            PostIncidentWaiter.none(), incidentDir, tempDir, policy, logger);
    }

    public CapturePipeline(
        Clock clock,
        TriggerEngine triggerEngine,
        RecordingDumper dumper,
        BundleBuilder bundleBuilder,
        RetentionManager retentionManager,
        IncidentNotifier notifier,
        BundleExtrasProvider extrasProvider,
        WorldStatsProvider worldStatsProvider,
        DiagnosticsProvider diagnosticsProvider,
        PostIncidentWaiter postIncidentWaiter,
        Path incidentDir,
        Path tempDir,
        CapturePolicy policy,
        System.Logger logger
    ) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.triggerEngine = Objects.requireNonNull(triggerEngine, "triggerEngine");
        this.dumper = Objects.requireNonNull(dumper, "dumper");
        this.bundleBuilder = Objects.requireNonNull(bundleBuilder, "bundleBuilder");
        this.retentionManager = Objects.requireNonNull(retentionManager, "retentionManager");
        this.notifier = Objects.requireNonNull(notifier, "notifier");
        this.extrasProvider = Objects.requireNonNull(extrasProvider, "extrasProvider");
        this.worldStatsProvider = Objects.requireNonNull(worldStatsProvider, "worldStatsProvider");
        this.diagnosticsProvider = Objects.requireNonNull(diagnosticsProvider, "diagnosticsProvider");
        this.postIncidentWaiter = Objects.requireNonNull(postIncidentWaiter, "postIncidentWaiter");
        this.incidentDir = Objects.requireNonNull(incidentDir, "incidentDir");
        this.tempDir = Objects.requireNonNull(tempDir, "tempDir");
        this.policy = Objects.requireNonNull(policy, "policy");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.redactor = new TextRedactor(policy.redactPatterns());
    }

    public boolean isEnabled() {
        return policy.enabled();
    }

    public String storagePressure() {
        return storagePressure;
    }

    public boolean storageChecked() {
        return storageChecked;
    }

    public RetentionUsage storageUsage() {
        return retentionManager.usage(incidentDir, policy.retention());
    }

    public CaptureResult handle(TriggerEvent event) {
        if (Thread.currentThread().isInterrupted()) {
            return CaptureResult.of(CaptureResult.Status.CANCELLED);
        }
        if (!policy.enabled()) {
            return CaptureResult.of(CaptureResult.Status.DISABLED);
        }
        boolean stagingChecked = stagingBudgetChecked.getAndSet(false);
        if (!recoveryStorageWithinBudget) {
            return new CaptureResult(CaptureResult.Status.STORAGE_PRESSURE, null, storagePressure);
        }
        if (!stagingChecked) {
            storagePressure = retentionManager.enforceStaging(tempDir, policy.retention())
                ? null : "Staging storage budget reached or unavailable";
            storageChecked = true;
        }
        if (storagePressure != null) {
            return new CaptureResult(CaptureResult.Status.STORAGE_PRESSURE, null, storagePressure);
        }
        Path tempRecording = null;
        Path dumpedRecording = null;
        boolean bundled = false;
        IncidentMetadata announced = null;
        try {
            TriggerResult result = triggerEngine.evaluate(event);
            if (result.decision() != TriggerDecision.ACCEPT) {
                return CaptureResult.of(switch (result.decision()) {
                    case COOLDOWN -> CaptureResult.Status.COOLDOWN;
                    case DEBOUNCE -> CaptureResult.Status.DEBOUNCE;
                    case ACCEPT -> throw new IllegalStateException("Accepted trigger was rejected");
                });
            }

            IncidentId id = IncidentIds.next(clock);
            Instant createdAt = event.at();
            if (!event.attrs().containsKey("profileStartMs")) {
                String headline = headline(result);
                IncidentMark.commit(id.value(), result.severity().name(), headline);
                announced = new IncidentMetadata(id, createdAt, result.severity(), event.kind().name(), event.scope(),
                    headline);
                accepted(announced);
            }

            boolean wantReport = policy.artifacts().contains(BundleArtifacts.REPORT);
            HealthSnapshot snapshot = wantReport ? captureSnapshot() : null;

            Files.createDirectories(tempDir);
            Files.createDirectories(incidentDir);

            tempRecording = tempDir.resolve(id.value() + ".jfr");
            if (result.severity() == Severity.DEGRADED) {
                postIncidentWaiter.awaitResolution(event);
                TriggerEvent settled = postIncidentWaiter.settle(event);
                if (settled != null && !settled.equals(event)) {
                    event = settled;
                    result = triggerEngine.describe(settled);
                }
            }
            if (Thread.currentThread().isInterrupted()) {
                return CaptureResult.of(CaptureResult.Status.CANCELLED);
            }
            dumpedRecording = dumper.dump(tempRecording);
            if (Thread.currentThread().isInterrupted()) {
                return CaptureResult.of(CaptureResult.Status.CANCELLED);
            }

            if (wantReport) {
                snapshot = withHotThreads(snapshot, dumpedRecording);
            }
            List<DiagnosticSection> diagnostics = wantReport ? safeDiagnostics(false) : List.of();
            if (wantReport) {
                diagnostics = StalledThread.prependTo(diagnostics, event, policy.frameworkPrefixes());
                diagnostics = DeadlockCycle.prependTo(diagnostics, event);
                diagnostics = MemoryPools.appendTo(diagnostics);
            }
            if (wantReport && policy.heapHistogram()) {
                diagnostics = HeapHistogram.appendTo(diagnostics);
            }
            if (wantReport && redactor.hasPatterns()) {
                diagnostics = redactDiagnostics(diagnostics);
            }
            IncidentReport report = buildReport(id, createdAt, result, event, snapshot, diagnostics);

            Path outputZip = incidentDir.resolve("incident-" + id.value() + ".zip");

            List<BundleAttachment> extras = List.of();
            try {
                extras = extrasProvider.extras(report, event);
            } catch (Exception e) {
                logger.log(System.Logger.Level.WARNING, "Bundle extras provider failed.", e);
            }

            if (redactor.hasPatterns()) {
                extras = redactExtras(extras);
            }
            if (Thread.currentThread().isInterrupted()) {
                return CaptureResult.of(CaptureResult.Status.CANCELLED);
            }

            bundleBuilder.build(report, dumpedRecording, outputZip, extras, policy.artifacts());
            bundled = true;

            String retention = null;
            try {
                retention = RetentionText.removalLine(retentionManager.enforce(incidentDir, policy.retention()),
                    policy.retention());
            } catch (Exception e) {
                logger.log(System.Logger.Level.WARNING, "Retention enforcement failed.", e);
            }

            try {
                notifier.onIncident(report, outputZip);
            } catch (Exception e) {
                logger.log(System.Logger.Level.WARNING, "Incident notification failed.", e);
            }

            return CaptureResult.captured(id, retention);
        } catch (InterruptedException | java.nio.channels.ClosedByInterruptException e) {
            Thread.currentThread().interrupt();
            return CaptureResult.of(CaptureResult.Status.CANCELLED);
        } catch (Exception e) {
            if (Thread.currentThread().isInterrupted()) {
                return CaptureResult.of(CaptureResult.Status.CANCELLED);
            }
            logger.log(System.Logger.Level.WARNING, "Capture pipeline failed.", e);
            return CaptureResult.failed(e.getClass().getSimpleName());
        } finally {
            if (announced != null && !bundled) {
                notSaved(announced);
            }
            finishTemporaryRecording(tempRecording, bundled);
            if (dumpedRecording != null && !dumpedRecording.equals(tempRecording)
                && dumpedRecording.toAbsolutePath().normalize().getParent().equals(tempDir.toAbsolutePath().normalize())) {
                finishTemporaryRecording(dumpedRecording, bundled);
            }
        }
    }

    private void finishTemporaryRecording(Path recording, boolean bundled) {
        if (recording == null || !Files.isRegularFile(recording, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        try {
            if (bundled || Files.size(recording) == 0) {
                Files.deleteIfExists(recording);
            } else {
                setAsideRecording(tempDir.resolve("pending"), recording);
            }
        } catch (Exception e) {
            logger.log(System.Logger.Level.WARNING, "Failed to preserve or clean temporary recording " + recording + ".", e);
        }
    }

    public void recoverTemporaryRecordings() {
        if (!policy.enabled() || Thread.currentThread().isInterrupted()) {
            return;
        }
        Path failedDir = tempDir.resolve(FAILED_DIR_NAME);
        recoverOrphans(failedDir, failedDir);
        recoverOrphans(tempDir.resolve("pending"), failedDir);
        recoverOrphans(tempDir, failedDir);
        if (!Thread.currentThread().isInterrupted()) {
            retentionManager.enforceStaging(tempDir, policy.retention());
        }
    }

    public void checkRecoveryStorage(List<Path> repositories, Path recoveryDir) {
        if (!policy.enabled() || Thread.currentThread().isInterrupted()) {
            return;
        }
        boolean stagingWithinBudget = retentionManager.enforceStaging(tempDir, policy.retention(), recoveryDir);
        boolean repositoryWithinBudget = retentionManager.checkRepositoryBudget(repositories, policy.retention());
        storagePressure = !stagingWithinBudget ? "Staging storage budget reached or unavailable"
            : !repositoryWithinBudget ? "Recovery repository budget reached or unavailable" : null;
        recoveryStorageWithinBudget = repositoryWithinBudget && stagingWithinBudget;
        storageChecked = true;
        stagingBudgetChecked.set(true);
    }

    public Optional<IncidentId> recoverFromRecording(Path recording, Instant occurredAt) {
        Objects.requireNonNull(recording, "recording");
        if (!policy.enabled() || Thread.currentThread().isInterrupted()
            || !Files.isRegularFile(recording, LinkOption.NOFOLLOW_LINKS)) {
            return Optional.empty();
        }
        try {
            try {
                JfrRepository.finalizeOrphan(recording);
            } catch (Exception e) {
                logger.log(System.Logger.Level.WARNING,
                    "Failed to finalize recovered recording " + recording + ". It may be unreadable.", e);
            }
            IncidentId id = IncidentIds.next(clock);
            Instant when = occurredAt != null ? occurredAt : clock.instant();
            boolean wantReport = policy.artifacts().contains(BundleArtifacts.REPORT);
            HealthSnapshot snapshot = wantReport ? JfrSnapshot.parse(recording, 1000) : null;
            List<DiagnosticSection> diagnostics = wantReport ? safeDiagnostics(true) : List.of();
            String threadDump = wantReport ? JfrThreadDump.lastDump(recording) : null;
            if (wantReport && threadDump != null) {
                DiagnosticSection stuck = JfrThreadDump.stuckSection(threadDump, policy.frameworkPrefixes());
                if (stuck != null) {
                    List<DiagnosticSection> withStuck = new ArrayList<>(diagnostics.size() + 1);
                    withStuck.add(stuck);
                    withStuck.addAll(diagnostics);
                    diagnostics = withStuck;
                }
            }
            if (wantReport && redactor.hasPatterns()) {
                diagnostics = redactDiagnostics(diagnostics);
            }
            IncidentMetadata meta = new IncidentMetadata(
                id, when, Severity.DEGRADED, "UNCLEAN_SHUTDOWN", null, "Recovered after an unclean shutdown");
            IncidentReport report = new IncidentReport(
                meta, Map.of("recovered", "true"), snapshot, diagnostics);
            Files.createDirectories(incidentDir);
            Path outputZip = incidentDir.resolve("incident-" + id.value() + ".zip");
            List<BundleAttachment> extras = new ArrayList<>(extrasProvider.historicalExtras());
            extras.addAll(extrasProvider.configExtras());
            if (threadDump != null) {
                extras.add(new BundleAttachment("extras/threads.txt",
                    threadDump.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            }
            if (redactor.hasPatterns()) {
                extras = redactExtras(extras);
            }
            bundleBuilder.build(report, recording, outputZip, extras, policy.artifacts());
            try {
                retentionManager.enforce(incidentDir, policy.retention());
            } catch (Exception e) {
                logger.log(System.Logger.Level.WARNING, "Retention enforcement failed.", e);
            }
            try {
                notifier.onIncident(report, outputZip);
            } catch (Exception e) {
                logger.log(System.Logger.Level.WARNING, "Recovery notification failed.", e);
            }
            logger.log(System.Logger.Level.INFO, "Rebuilt incident bundle " + id.value() + " from a recovered recording.");
            return Optional.of(id);
        } catch (Exception e) {
            logger.log(System.Logger.Level.WARNING, "Failed to rebuild bundle from recovered recording " + recording + ".", e);
            return Optional.empty();
        }
    }

    public List<IncidentId> recoverOrphans(Path dir) {
        Path failedDir = dir.resolve(FAILED_DIR_NAME);
        List<IncidentId> recovered = new ArrayList<>(recoverOrphans(failedDir, failedDir));
        recovered.addAll(recoverOrphans(dir, failedDir));
        if (policy.enabled() && !Thread.currentThread().isInterrupted()) {
            retentionManager.enforceStaging(dir, policy.retention());
        }
        return recovered;
    }

    private List<IncidentId> recoverOrphans(Path dir, Path failedDir) {
        Objects.requireNonNull(dir, "dir");
        if (!policy.enabled() || Thread.currentThread().isInterrupted()) {
            return List.of();
        }
        List<IncidentId> recovered = new ArrayList<>();
        if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) {
            return recovered;
        }
        List<Path> recordings;
        try (Stream<Path> stream = Files.list(dir)) {
            recordings = stream
                .filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                .filter(p -> p.getFileName().toString().endsWith(".jfr"))
                .sorted()
                .toList();
        } catch (Exception e) {
            logger.log(System.Logger.Level.WARNING, "Failed to scan " + dir + " for recovered recordings.", e);
            return recovered;
        }
        for (Path recording : recordings) {
            if (Thread.currentThread().isInterrupted()) {
                break;
            }
            Optional<IncidentId> id = recoverFromRecording(recording, lastModified(recording));
            if (id.isPresent()) {
                recovered.add(id.get());
                try {
                    Files.deleteIfExists(recording);
                } catch (Exception e) {
                    logger.log(System.Logger.Level.WARNING, "Failed to delete recovered recording " + recording + ".", e);
                }
            } else {
                setAsideRecording(failedDir, recording);
            }
        }
        return recovered;
    }

    private void setAsideRecording(Path failedDir, Path recording) {
        if (recording.getParent().equals(failedDir)) {
            return;
        }
        try {
            if (Files.exists(failedDir, LinkOption.NOFOLLOW_LINKS)
                && !Files.isDirectory(failedDir, LinkOption.NOFOLLOW_LINKS)) {
                throw new java.io.IOException("Not a real staging directory: " + failedDir);
            }
            Files.createDirectories(failedDir);
            Path target = failedDir.resolve(recording.getFileName().toString());
            if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                target = failedDir.resolve(java.util.UUID.randomUUID() + "-" + recording.getFileName());
            }
            Files.move(recording, target);
            logger.log(System.Logger.Level.WARNING,
                "Preserved recording " + recording + " at " + target + " for recovery or inspection.");
        } catch (Exception e) {
            logger.log(System.Logger.Level.WARNING,
                "Failed to set aside unrecoverable recording " + recording + ".", e);
        }
    }


    private Instant lastModified(Path file) {
        try {
            return Files.getLastModifiedTime(file).toInstant();
        } catch (Exception e) {
            return clock.instant();
        }
    }

    private List<DiagnosticSection> safeDiagnostics(boolean recovered) {
        try {
            return recovered ? diagnosticsProvider.recoveredSections() : diagnosticsProvider.sections();
        } catch (Exception e) {
            logger.log(System.Logger.Level.WARNING, "Diagnostics provider failed.", e);
            return List.of();
        }
    }

    private IncidentReport buildReport(
        IncidentId id,
        Instant createdAt,
        TriggerResult result,
        TriggerEvent event,
        HealthSnapshot snapshot,
        List<DiagnosticSection> diagnostics
    ) {
        Map<String, String> context = event.attrs();
        if (redactor.hasPatterns()) {
            context = redactContext(context);
        }

        IncidentMetadata meta = new IncidentMetadata(
            id,
            createdAt,
            result.severity(),
            event.kind().name(),
            event.scope(),
            headline(result)
        );

        return new IncidentReport(meta, context, snapshot, diagnostics);
    }

    private String headline(TriggerResult result) {
        String headline = redactor.hasPatterns() ? scrub(result.headline()) : result.headline();
        return bundleBuilder.masker().value(headline);
    }

    private void accepted(IncidentMetadata meta) {
        try {
            notifier.onAccepted(meta);
        } catch (Exception e) {
            logger.log(System.Logger.Level.WARNING, "Incident alert failed.", e);
        }
    }

    private void notSaved(IncidentMetadata meta) {
        try {
            notifier.onFailed(meta);
        } catch (Exception e) {
            logger.log(System.Logger.Level.WARNING, "Incident alert failed.", e);
        }
    }

    private HealthSnapshot captureSnapshot() {
        try {
            WorldStatsProvider.Worlds worlds = worldStatsProvider.worlds();
            return new HealthSnapshot(
                worlds.targetTps(),
                worlds.maxViewRadius(),
                HealthCollector.cpu(),
                HealthCollector.memory(),
                HealthCollector.gc(),
                HealthCollector.system(),
                HealthCollector.disk(),
                HealthCollector.threads(),
                worlds.onlinePlayers(),
                worlds.worlds(),
                List.of()
            );
        } catch (Exception e) {
            logger.log(System.Logger.Level.WARNING, "Health snapshot capture failed.", e);
            return null;
        }
    }

    private HealthSnapshot withHotThreads(HealthSnapshot snapshot, Path recording) {
        if (snapshot == null) {
            return null;
        }
        try {
            return new HealthSnapshot(
                snapshot.targetTps(),
                snapshot.maxViewRadius(),
                snapshot.cpu(),
                snapshot.memory(),
                snapshot.gc(),
                snapshot.system(),
                snapshot.disk(),
                snapshot.threads(),
                snapshot.onlinePlayers(),
                snapshot.worlds(),
                JfrHotThreads.parse(recording, 1000)
            );
        } catch (Exception e) {
            logger.log(System.Logger.Level.WARNING, "JFR hot-thread parse failed.", e);
            return snapshot;
        }
    }

    private List<BundleAttachment> redactExtras(List<BundleAttachment> extras) {
        List<BundleAttachment> result = new ArrayList<>(extras.size());
        for (BundleAttachment extra : extras) {
            if (extra.isText()) {
                result.add(new BundleAttachment(extra.pathInZip(), scrub(extra.data())));
            } else {
                result.add(extra);
            }
        }
        return result;
    }

    private List<DiagnosticSection> redactDiagnostics(List<DiagnosticSection> sections) {
        List<DiagnosticSection> out = new ArrayList<>(sections.size());
        for (DiagnosticSection section : sections) {
            Map<String, String> entries = new LinkedHashMap<>();
            for (Map.Entry<String, String> entry : section.entries().entrySet()) {
                entries.put(entry.getKey(), scrub(entry.getValue()));
            }
            String pre = section.preformatted() == null ? null : scrub(section.preformatted());
            out.add(new DiagnosticSection(section.title(), entries, pre));
        }
        return out;
    }

    private Map<String, String> redactContext(Map<String, String> context) {
        Map<String, String> redacted = new LinkedHashMap<>(context.size());
        for (Map.Entry<String, String> entry : context.entrySet()) {
            redacted.put(entry.getKey(), scrub(entry.getValue()));
        }
        return redacted;
    }

    private String scrub(String text) {
        String addressed = ADDRESSES.redact(text);
        return redactor.redact(StructuredText.isDocument(addressed)
            ? StructuredText.json(addressed, PrivateArguments::mask) : PrivateArguments.mask(addressed));
    }

    private byte[] scrub(byte[] data) {
        String text = new String(data, StandardCharsets.UTF_8);
        String scrubbed = scrub(text);
        return text.equals(scrubbed) ? data : scrubbed.getBytes(StandardCharsets.UTF_8);
    }
}
