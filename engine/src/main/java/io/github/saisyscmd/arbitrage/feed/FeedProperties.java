package io.github.saisyscmd.arbitrage.feed;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("feeds")
public record FeedProperties(
    boolean enabled,
    List<String> symbols,
    Duration silenceTimeout,
    Duration reconnectDelay,
    Kraken kraken,
    Coinbase coinbase) {

  public record Kraken(URI url, int depth) {}

  public record Coinbase(URI url) {}
}
