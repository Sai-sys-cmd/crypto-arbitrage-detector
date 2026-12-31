package io.github.saisyscmd.arbitrage.scoring;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("scoring")
public record ScoringProperties(boolean enabled, URI url, Duration timeout) {}
