package io.github.saisyscmd.arbitrage.replay;

import java.time.Instant;
import org.springframework.boot.context.properties.ConfigurationProperties;

// until can be left out to replay everything
@ConfigurationProperties("replay")
public record ReplayProperties(boolean enabled, Instant until) {}
