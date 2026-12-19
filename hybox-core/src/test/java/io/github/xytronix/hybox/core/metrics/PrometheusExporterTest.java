package io.github.xytronix.hybox.core.metrics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PrometheusExporterTest {

    private static HealthGauges.Sample sample(List<HealthGauges.World> worlds) {
        return new HealthGauges.Sample(19.98, 12.40, 7, 1409286144L, 1879048192L,
            42.10, worlds);
    }

    @Test
    void render_emitsAggregateGaugesWithTypes() {
        HealthGauges gauges = new HealthGauges();
        gauges.set(sample(List.of()));
        String text = PrometheusExporter.render(gauges);

        assertTrue(text.contains("# TYPE hybox_tps gauge"), text);
        assertTrue(text.contains("\nhybox_tps 19.98\n"), text);
        assertTrue(text.contains("\nhybox_tick_avg_ms 12.40\n"), text);
        assertTrue(text.contains("\nhybox_players 7\n"), text);
        assertTrue(text.contains("\nhybox_heap_used_bytes 1409286144\n"), text);
        assertTrue(text.contains("\nhybox_rss_bytes 1879048192\n"), text);
        assertTrue(text.contains("\nhybox_cpu_percent 42.10\n"), text);
    }

    @Test
    void render_alwaysEmitsUp() {
        String text = PrometheusExporter.render(new HealthGauges());
        assertTrue(text.contains("\nhybox_up 1\n"), text);
    }

    @Test
    void render_omitsUnknownGauges() {
        HealthGauges gauges = new HealthGauges();
        gauges.set(new HealthGauges.Sample(-1, -1, -1, -1, -1, -1, List.of()));
        String text = PrometheusExporter.render(gauges);

        assertFalse(text.contains("hybox_tps"), text);
        assertFalse(text.contains("hybox_players"), text);
        assertFalse(text.contains("hybox_allocated_bytes_total"), text);
        assertTrue(text.contains("\nhybox_up 1\n"), text);
    }

    @Test
    void render_emitsPerWorldLabelledGauges() {
        HealthGauges gauges = new HealthGauges();
        gauges.set(sample(List.of(
            new HealthGauges.World("overworld", 19.98, 12.40, 5, 320, 41.5, 1024, -1, -1))));
        String text = PrometheusExporter.render(gauges);

        assertTrue(text.contains("\nhybox_world_tps{world=\"overworld\"} 19.98\n"), text);
        assertTrue(text.contains("\nhybox_world_tick_ms{world=\"overworld\"} 12.40\n"), text);
        assertTrue(text.contains("\nhybox_world_players{world=\"overworld\"} 5\n"), text);
        assertTrue(text.contains("\nhybox_world_entities{world=\"overworld\"} 320\n"), text);
        assertTrue(text.contains("\nhybox_world_avg_ping_ms{world=\"overworld\"} 41.50\n"), text);
        assertTrue(text.contains("\nhybox_world_chunks{world=\"overworld\"} 1024\n"), text);
    }

    @Test
    void render_escapesWorldLabelValues() {
        HealthGauges gauges = new HealthGauges();
        gauges.set(sample(List.of(
            new HealthGauges.World("a\"b\\c", 1.0, -1, -1, -1, -1, -1, -1, -1))));
        String text = PrometheusExporter.render(gauges);

        assertTrue(text.contains("hybox_world_tps{world=\"a\\\"b\\\\c\"} 1.00\n"), text);
    }

    @Test
    void render_emitsPerWorldChurnCounters() {
        HealthGauges gauges = new HealthGauges();
        gauges.set(sample(List.of(
            new HealthGauges.World("overworld", 19.98, 12.40, 5, 320, 41.5, 1024, 8000, 12000))));
        String text = PrometheusExporter.render(gauges);

        assertTrue(text.contains("# TYPE hybox_world_chunks_generated_total counter"), text);
        assertTrue(text.contains("\nhybox_world_chunks_generated_total{world=\"overworld\"} 8000\n"), text);
        assertTrue(text.contains("# TYPE hybox_world_chunks_loaded_total counter"), text);
        assertTrue(text.contains("\nhybox_world_chunks_loaded_total{world=\"overworld\"} 12000\n"), text);
    }

    @Test
    void render_omitsChurnCountersWhenUnknown() {
        HealthGauges gauges = new HealthGauges();
        gauges.set(sample(List.of(
            new HealthGauges.World("overworld", 19.98, 12.40, 5, 320, 41.5, 1024, -1, -1))));
        String text = PrometheusExporter.render(gauges);

        assertFalse(text.contains("hybox_world_chunks_generated_total"), text);
        assertFalse(text.contains("hybox_world_chunks_loaded_total"), text);
    }

    @Test
    void render_emitsCollectorTime() {
        HealthGauges gauges = new HealthGauges();
        gauges.setCollectorTimeMs(2.50);
        String text = PrometheusExporter.render(gauges);

        assertTrue(text.contains("# TYPE hybox_metrics_collector_time_ms gauge"), text);
        assertTrue(text.contains("\nhybox_metrics_collector_time_ms 2.50\n"), text);
    }

    @Test
    void render_omitsCollectorTimeWhenUnknown() {
        String text = PrometheusExporter.render(new HealthGauges());
        assertFalse(text.contains("hybox_metrics_collector_time_ms"), text);
    }

    @Test
    void render_emitsIncidentCounterAndLastTimestamp() {
        HealthGauges gauges = new HealthGauges();
        gauges.incrementIncident("HEAP_PRESSURE", "critical", 1718539200L);
        gauges.incrementIncident("HEAP_PRESSURE", "critical", 1718539260L);
        String text = PrometheusExporter.render(gauges);

        assertTrue(text.contains("# TYPE hybox_incidents_total counter"), text);
        assertTrue(text.contains(
            "\nhybox_incidents_total{trigger=\"HEAP_PRESSURE\",severity=\"critical\"} 2\n"), text);
        assertTrue(text.contains("\nhybox_last_incident_timestamp_seconds 1718539260\n"), text);
    }

    @Test
    void render_omitsLastTimestampWhenNoIncidents() {
        String text = PrometheusExporter.render(new HealthGauges());
        assertFalse(text.contains("hybox_last_incident_timestamp_seconds"), text);
    }

    @Test
    void render_emitsBuildInfoWhenVersionSet() {
        HealthGauges gauges = new HealthGauges();
        gauges.setVersion("0.3");
        String text = PrometheusExporter.render(gauges);
        assertTrue(text.contains("# TYPE hybox_build_info gauge"), text);
        assertTrue(text.contains("\nhybox_build_info{version=\"0.3\"} 1\n"), text);
    }

    @Test
    void render_emitsBundleStats() {
        HealthGauges gauges = new HealthGauges();
        gauges.setBundles(25, 1048576L);
        String text = PrometheusExporter.render(gauges);
        assertTrue(text.contains("\nhybox_bundles_count 25\n"), text);
        assertTrue(text.contains("\nhybox_bundles_bytes 1048576\n"), text);
    }

    @Test
    void render_omitsBundleStatsWhenUnknown() {
        String text = PrometheusExporter.render(new HealthGauges());
        assertFalse(text.contains("hybox_bundles_count"), text);
    }

    @Test
    void render_emitsPluginGaugesAndCounters() {
        HealthGauges gauges = new HealthGauges();
        gauges.setPluginMetrics(Map.of("Entities frozen", 42.0), Map.of("Chunks unloaded", 180.0));
        String text = PrometheusExporter.render(gauges);
        assertTrue(text.contains("# TYPE hybox_plugin_gauge gauge"), text);
        assertTrue(text.contains("\nhybox_plugin_gauge{name=\"Entities frozen\"} 42.00\n"), text);
        assertTrue(text.contains("# TYPE hybox_plugin_counter counter"), text);
        assertTrue(text.contains("\nhybox_plugin_counter{name=\"Chunks unloaded\"} 180.00\n"), text);
    }

    @Test
    void render_keepsPluginKeyVerbatimInLabel() {
        HealthGauges gauges = new HealthGauges();
        gauges.setPluginMetrics(Map.of("ai.throttled/sec", 5.0), Map.of());
        String text = PrometheusExporter.render(gauges);
        assertTrue(text.contains("\nhybox_plugin_gauge{name=\"ai.throttled/sec\"} 5.00\n"), text);
    }

    @Test
    void render_distinguishesCollidingPluginKeysByLabel() {
        HealthGauges gauges = new HealthGauges();
        gauges.setPluginMetrics(Map.of("ai.throttled/sec", 5.0, "ai_throttled_sec", 9.0), Map.of());
        String text = PrometheusExporter.render(gauges);
        assertEquals(1, text.lines().filter(l -> l.equals("# TYPE hybox_plugin_gauge gauge")).count(), text);
        assertTrue(text.contains("\nhybox_plugin_gauge{name=\"ai.throttled/sec\"} 5.00\n"), text);
        assertTrue(text.contains("\nhybox_plugin_gauge{name=\"ai_throttled_sec\"} 9.00\n"), text);
    }

    @Test
    void render_sameKeyAsGaugeAndCounterDoesNotConflict() {
        HealthGauges gauges = new HealthGauges();
        gauges.setPluginMetrics(Map.of("queue depth", 3.0), Map.of("queue depth", 7.0));
        String text = PrometheusExporter.render(gauges);
        assertTrue(text.contains("\nhybox_plugin_gauge{name=\"queue depth\"} 3.00\n"), text);
        assertTrue(text.contains("\nhybox_plugin_counter{name=\"queue depth\"} 7.00\n"), text);
    }

    @Test
    void render_emitsModCountersAsSumsAndGaugesAsLastValueWithModLabel() {
        HealthGauges gauges = new HealthGauges();
        ModMetrics mods = gauges.modMetrics();
        mods.add("IroriPowered:Refixes", "AiTickThrottler froze", true, 3);
        mods.add("IroriPowered:Refixes", "AiTickThrottler froze", true, 4);
        mods.add("IroriPowered:Refixes", "AiTickThrottler froze", true, -2);
        mods.add("IroriPowered:Refixes", "Chunk distance", false, 8);
        mods.add("IroriPowered:Refixes", "Chunk distance", false, 7);
        mods.add("My \"Mod\"", "queue", false, Double.NaN);
        String text = PrometheusExporter.render(gauges);
        assertEquals(1, text.lines().filter(l -> l.equals("# TYPE hybox_mod_gauge gauge")).count(), text);
        assertEquals(1, text.lines().filter(l -> l.equals("# TYPE hybox_mod_counter counter")).count(), text);
        assertTrue(text.contains(
            "\nhybox_mod_counter{mod=\"IroriPowered:Refixes\",name=\"AiTickThrottler froze\"} 7.00\n"), text);
        assertTrue(text.contains("\nhybox_mod_gauge{mod=\"IroriPowered:Refixes\",name=\"Chunk distance\"} 7.00\n"), text);
        assertFalse(text.contains("queue"), text);
    }

    @Test
    void render_escapesModLabelsAndDropsSeriesAfterClear() {
        HealthGauges gauges = new HealthGauges();
        gauges.modMetrics().add("My \"Mod\"", "a\\b", false, 1);
        assertTrue(PrometheusExporter.render(gauges)
            .contains("\nhybox_mod_gauge{mod=\"My \\\"Mod\\\"\",name=\"a\\\\b\"} 1.00\n"));
        gauges.modMetrics().clear();
        assertFalse(PrometheusExporter.render(gauges).contains("hybox_mod_"));
    }

    @Test
    void render_emitsCgroupCpuCounters() {
        HealthGauges gauges = new HealthGauges();
        gauges.setCgroupCpu(5_000_000L, 120_000L, 8L);
        String text = PrometheusExporter.render(gauges);

        assertTrue(text.contains("# TYPE hybox_cpu_usage_usec_total counter"), text);
        assertTrue(text.contains("\nhybox_cpu_usage_usec_total 5000000\n"), text);
        assertTrue(text.contains("\nhybox_cpu_throttled_usec_total 120000\n"), text);
        assertTrue(text.contains("\nhybox_cpu_throttled_periods_total 8\n"), text);
    }

    @Test
    void render_emitsGcAndAllocCounters() {
        HealthGauges gauges = new HealthGauges();
        gauges.setGcPauseMsec(1500L);
        gauges.setAllocatedBytes(1048576L);
        String text = PrometheusExporter.render(gauges);

        assertTrue(text.contains("# TYPE hybox_gc_pause_msec_total counter"), text);
        assertTrue(text.contains("\nhybox_gc_pause_msec_total 1500\n"), text);
        assertTrue(text.contains("# TYPE hybox_allocated_bytes_total counter"), text);
        assertTrue(text.contains("\nhybox_allocated_bytes_total 1048576\n"), text);
    }

    @Test
    void render_emitsDeadlockAndQueuedPackets() {
        HealthGauges gauges = new HealthGauges();
        gauges.setDeadlockedThreads(0);
        gauges.setQueuedPackets(15);
        String text = PrometheusExporter.render(gauges);

        assertTrue(text.contains("\nhybox_deadlocked_threads 0\n"), text);
        assertTrue(text.contains("\nhybox_queued_packets 15\n"), text);
    }

    @Test
    void render_emitsHeartbeatTimestampsPerScope() {
        HealthGauges gauges = new HealthGauges();
        gauges.setHeartbeats(Map.of("overworld", 1718539200000L));
        String text = PrometheusExporter.render(gauges);

        assertTrue(text.contains("# TYPE hybox_heartbeat_last_beat_millis gauge"), text);
        assertTrue(text.contains("\nhybox_heartbeat_last_beat_millis{scope=\"overworld\"} 1718539200000\n"), text);
    }

    @Test
    void serverMessagesCannotCreateUnboundedDisconnectSeries() {
        HealthGauges gauges = new HealthGauges();
        for (int i = 0; i < 100; i++) {
            gauges.incrementDisconnect("DisconnectReason{serverDisconnectReason='FormattedMessage@" + i + "'}");
        }
        assertEquals(Map.of("unknown", 100L), gauges.disconnects());
        assertFalse(PrometheusExporter.render(gauges).contains("FormattedMessage"));
    }

    @Test
    void render_emitsDisconnectCountersByReason() {
        HealthGauges gauges = new HealthGauges();
        gauges.incrementDisconnect("server");
        gauges.incrementDisconnect("server");
        gauges.incrementDisconnect("client_quit");
        String text = PrometheusExporter.render(gauges);

        assertTrue(text.contains("# TYPE hybox_player_disconnects_total counter"), text);
        assertTrue(text.contains("\nhybox_player_disconnects_total{reason=\"server\"} 2\n"), text);
        assertTrue(text.contains("\nhybox_player_disconnects_total{reason=\"client_quit\"} 1\n"), text);
    }

    @Test
    void render_omitsNewMetricsWhenUnknown() {
        String text = PrometheusExporter.render(new HealthGauges());

        assertFalse(text.contains("hybox_cpu_usage_usec_total"), text);
        assertFalse(text.contains("hybox_deadlocked_threads"), text);
        assertFalse(text.contains("hybox_queued_packets"), text);
        assertFalse(text.contains("hybox_heartbeat_last_beat_millis"), text);
        assertFalse(text.contains("hybox_player_disconnects_total"), text);
    }

    @Test
    void httpServer_servesRenderedMetricsAtPath() throws Exception {
        HealthGauges gauges = new HealthGauges();
        gauges.set(sample(List.of()));
        try (PrometheusExporter exporter = new PrometheusExporter(gauges, "127.0.0.1", 0, "/metrics")) {
            HttpResponse<String> resp = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(
                    URI.create("http://127.0.0.1:" + exporter.port() + "/metrics")).build(),
                HttpResponse.BodyHandlers.ofString());

            assertEquals(200, resp.statusCode());
            assertTrue(resp.body().contains("hybox_tps 19.98"), resp.body());
            assertTrue(resp.headers().firstValue("content-type").orElse("").startsWith("text/plain"),
                resp.headers().toString());
        }
    }
}
