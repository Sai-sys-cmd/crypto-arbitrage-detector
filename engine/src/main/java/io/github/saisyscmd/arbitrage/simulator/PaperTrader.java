package io.github.saisyscmd.arbitrage.simulator;

import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.graph.TradeGraph;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import org.springframework.stereotype.Component;

@Component
public class PaperTrader {

  private final Duration delay;
  private final Queue<Waiting> waiting = new ArrayDeque<>();

  public PaperTrader(SimulatorProperties properties) {
    this.delay = properties.delay();
  }

  public void start(Loop loop, Instant now) {
    waiting.add(new Waiting(loop, now));
  }

  // prices every trade again on the books as they are now, after the delay
  public List<PaperTrade> finishDue(TradeGraph graph, Instant now) {

    List<PaperTrade> finished = new ArrayList<>();

    // the oldest is always first
    while (!waiting.isEmpty() && !waiting.peek().foundAt().plus(delay).isAfter(now)) {
      Waiting next = waiting.remove();

      finished.add(new PaperTrade(next.loop(), next.foundAt(), next.loop().repriceOn(graph), now));
    }

    return finished;
  }

  private record Waiting(Loop loop, Instant foundAt) {}
}
