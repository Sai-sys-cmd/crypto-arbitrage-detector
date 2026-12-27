package io.github.saisyscmd.arbitrage.kraken;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("kraken")
public record KrakenProperties(
    boolean enabled,
    URI url,
    List<String> symbols,
    int depth,
    Duration silenceTimeout,
    Duration reconnectDelay) {}
