package io.github.saisyscmd.arbitrage.metrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class EngineMetricsTest {

  private static final Instant ARRIVED = Instant.parse("2026-12-30T03:00:00Z");

  @Test
  void measuresTheMiddleAndTheSlowestOnePercent() {

    EngineMetrics metrics = new EngineMetrics(new SimpleMeterRegistry(), List.of());

    // 1 to 1000 ms
    for (int millis = 1; millis <= 1000; millis++) {
      metrics.recordLatency(ARRIVED, ARRIVED.plusMillis(millis));
    }

    assertThat(metrics.loopCount()).isEqualTo(1000);
    assertThat(metrics.latencyMillis(0.5)).isCloseTo(500, within(2.0));
    assertThat(metrics.latencyMillis(0.99)).isCloseTo(990, within(2.0));
  }
}
