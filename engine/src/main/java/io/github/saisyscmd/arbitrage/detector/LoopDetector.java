package io.github.saisyscmd.arbitrage.detector;

import io.github.saisyscmd.arbitrage.graph.GraphBuilder;
import io.github.saisyscmd.arbitrage.pricing.Market;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class LoopDetector {

  private final GraphBuilder graphBuilder;
  private final LoopFinder loopFinder;
  private final Duration forgetAfter;
  private final Map<Set<String>, Instant> lastSeen = new HashMap<>();

  public LoopDetector(
      GraphBuilder graphBuilder, LoopFinder loopFinder, DetectorProperties properties) {
    this.graphBuilder = graphBuilder;
    this.loopFinder = loopFinder;
    this.forgetAfter = properties.forgetAfter();
  }

  // only returns loops that just opened, some stay open for hours
  public List<Loop> findNew(List<Market> markets, Instant now) {

    lastSeen.values().removeIf(seen -> seen.isBefore(now.minus(forgetAfter)));

    return loopFinder.findAll(graphBuilder.build(markets)).stream()
        .filter(loop -> lastSeen.put(key(loop), now) == null)
        .toList();
  }

  // the same loop can start from a different place each time, so the order can't matter
  private static Set<String> key(Loop loop) {
    return loop.trades().stream()
        .map(trade -> trade.from() + " -> " + trade.to())
        .collect(Collectors.toSet());
  }
}
