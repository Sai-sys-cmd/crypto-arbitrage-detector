package io.github.saisyscmd.arbitrage.simulator;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

// otherDelays are only for replays, to see what being faster or slower would change
@ConfigurationProperties("simulator")
public record SimulatorProperties(Duration delay, @DefaultValue List<Duration> otherDelays) {}
