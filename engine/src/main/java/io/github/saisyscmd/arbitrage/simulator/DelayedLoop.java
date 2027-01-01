package io.github.saisyscmd.arbitrage.simulator;

import io.github.saisyscmd.arbitrage.detector.Loop;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

// loop is empty if a trade couldn't be filled
public record DelayedLoop(Duration delay, Instant pricedAt, Optional<Loop> loop) {}
