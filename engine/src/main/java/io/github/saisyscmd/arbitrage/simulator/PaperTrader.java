package io.github.saisyscmd.arbitrage.simulator;

import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.features.TradeFeatures;
import io.github.saisyscmd.arbitrage.graph.TradeGraph;
import io.github.saisyscmd.arbitrage.scoring.Score;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import org.springframework.stereotype.Component;

@Component
public class PaperTrader {

  private final Duration delay;
  private final List<Duration> otherDelays;
  private final Queue<Waiting> waiting = new ArrayDeque<>();

  public PaperTrader(SimulatorProperties properties) {
    this.delay = properties.delay();
    this.otherDelays = properties.otherDelays().stream().sorted().toList();
  }

  public void start(
      Loop loop,
      List<TradeFeatures> features,
      CompletableFuture<Optional<Score>> score,
      Instant now) {
    waiting.add(new Waiting(loop, features, score, now));
  }

  // prices every trade again on the books as they are now, after the delay
  public List<PaperTrade> finishDue(TradeGraph graph, Instant now) {

    for (Waiting next : waiting) {
      next.priceIfDue(graph, now);
    }

    List<PaperTrade> finished = new ArrayList<>();

    // the oldest is always first
    while (!waiting.isEmpty() && waiting.peek().isDone()) {
      finished.add(waiting.remove().toPaperTrade());
    }

    return finished;
  }

  private final class Waiting {

    private final Loop loop;
    private final List<TradeFeatures> features;
    private final CompletableFuture<Optional<Score>> score;
    private final Instant foundAt;

    private DelayedLoop result;
    private Optional<Score> scoreInTime;
    private final List<DelayedLoop> otherResults = new ArrayList<>();

    private Waiting(
        Loop loop,
        List<TradeFeatures> features,
        CompletableFuture<Optional<Score>> score,
        Instant foundAt) {
      this.loop = loop;
      this.features = features;
      this.score = score;
      this.foundAt = foundAt;
    }

    private void priceIfDue(TradeGraph graph, Instant now) {

      if (result == null && isDue(delay, now)) {
        result = new DelayedLoop(delay, now, loop.repriceOn(graph));

        // doesn't wait, a score that isn't here by now came too late
        scoreInTime = score.getNow(Optional.empty());
      }

      // sorted, so the ones that are still missing are at the end
      for (Duration next : otherDelays.subList(otherResults.size(), otherDelays.size())) {
        if (isDue(next, now)) {
          otherResults.add(new DelayedLoop(next, now, loop.repriceOn(graph)));
        }
      }
    }

    private boolean isDue(Duration wait, Instant now) {
      return !foundAt.plus(wait).isAfter(now);
    }

    private boolean isDone() {
      return result != null && otherResults.size() == otherDelays.size();
    }

    private PaperTrade toPaperTrade() {
      return new PaperTrade(
          loop, foundAt, features, scoreInTime, result.loop(), result.pricedAt(), otherResults);
    }
  }
}
