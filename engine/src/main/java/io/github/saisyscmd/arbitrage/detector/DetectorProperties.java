package io.github.saisyscmd.arbitrage.detector;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("detector")
public record DetectorProperties(boolean enabled, Duration interval, Duration forgetAfter) {}
