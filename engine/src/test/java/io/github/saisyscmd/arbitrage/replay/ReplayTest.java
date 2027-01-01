package io.github.saisyscmd.arbitrage.replay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import io.github.saisyscmd.arbitrage.coinbase.CoinbaseFeed;
import io.github.saisyscmd.arbitrage.detector.DetectorProperties;
import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.detector.LoopDetector;
import io.github.saisyscmd.arbitrage.detector.LoopFinder;
import io.github.saisyscmd.arbitrage.detector.LoopScanner;
import io.github.saisyscmd.arbitrage.features.FeatureBuilder;
import io.github.saisyscmd.arbitrage.features.MarketHistory;
import io.github.saisyscmd.arbitrage.feed.ExchangeFeed;
import io.github.saisyscmd.arbitrage.feed.FeedProperties;
import io.github.saisyscmd.arbitrage.feed.ReceivedMessage;
import io.github.saisyscmd.arbitrage.graph.BellmanFord;
import io.github.saisyscmd.arbitrage.graph.GraphBuilder;
import io.github.saisyscmd.arbitrage.pricing.PricingProperties;
import io.github.saisyscmd.arbitrage.pricing.PricingProperties.Fees;
import io.github.saisyscmd.arbitrage.pricing.TradePricer;
import io.github.saisyscmd.arbitrage.recorder.Recorder;
import io.github.saisyscmd.arbitrage.recorder.RecorderProperties;
import io.github.saisyscmd.arbitrage.scoring.LoopScorer;
import io.github.saisyscmd.arbitrage.scoring.ScoringProperties;
import io.github.saisyscmd.arbitrage.simulator.PaperTrade;
import io.github.saisyscmd.arbitrage.simulator.PaperTrader;
import io.github.saisyscmd.arbitrage.simulator.SimulatorProperties;
import io.github.saisyscmd.arbitrage.storage.LoopStore;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class ReplayTest {

  private static final Instant START = Instant.parse("2026-12-28T01:00:00Z");

  @TempDir private Path directory;
  private Recorder recorder;
  private int nextSequence;

  @BeforeEach
  void recordAGap() throws IOException {

    recorder = new Recorder(new RecorderProperties(true, directory));
    recorder.connected("coinbase", START);

    // $50000 -> 1 BTC -> 50100 USDT -> $50100
    book(10, "snapshot", "BTC-USD", "49990", "50000");
    book(20, "snapshot", "BTC-USDT", "50100", "50110");
    book(30, "snapshot", "USDT-USD", "1.0", "1.001");
  }

  @Test
  void findsTheLoopAndTradesItAfterTheDelay() throws Exception {

    heartbeats(40, 190);

    // the price drops halfway through the delay
    book(200, "update", "BTC-USDT", "50050", "50110");
    remove(200, "BTC-USDT", "50100");
    heartbeats(250, 1500);

    PaperTrade trade = replay(null).getFirst();

    assertThat(trade.found().profitBeforeFees()).isCloseTo(0.002, within(1e-9));
    assertThat(trade.afterDelay().orElseThrow().profitBeforeFees()).isCloseTo(0.001, within(1e-9));
    assertThat(trade.foundAt()).isBetween(START.plusMillis(30), START.plusMillis(250));
    assertThat(trade.features()).hasSize(3);

    assertThat(Duration.between(trade.foundAt(), trade.finishedAt()))
        .isBetween(Duration.ofMillis(300), Duration.ofMillis(410));

    List<Loop> otherDelays =
        trade.otherDelays().stream().map(delayed -> delayed.loop().orElseThrow()).toList();

    // after 50 ms the price hasn't dropped yet
    assertThat(otherDelays).hasSize(2);
    assertThat(otherDelays.getFirst().profitBeforeFees()).isCloseTo(0.002, within(1e-9));
    assertThat(otherDelays.getLast().profitBeforeFees()).isCloseTo(0.001, within(1e-9));
  }

  @Test
  void givesTheSameResultEveryTime() throws Exception {

    heartbeats(50, 1500);

    assertThat(replay(null)).hasSize(1).isEqualTo(replay(null));
  }

  @Test
  void emptiesTheBooksWhenTheConnectionWasLost() throws Exception {

    heartbeats(50, 200);
    recorder.disconnected("coinbase", START.plusMillis(210));

    nextSequence = 0;
    recorder.connected("coinbase", START.plusMillis(300));
    heartbeats(310, 1500);

    assertThat(replay(null)).hasSize(1).allSatisfy(t -> assertThat(t.afterDelay()).isEmpty());
  }

  @Test
  void stopsAtTheGivenTime() throws Exception {

    heartbeats(50, 1000);

    assertThat(replay(START.plusMillis(200))).isEmpty();
  }

  private List<PaperTrade> replay(Instant until) throws Exception {

    recorder.close();

    Fees fees = new Fees(0.009, Map.of());
    PricingProperties pricing =
        new PricingProperties(1000, Map.of("coinbase", fees, "kraken", fees));

    FeedProperties feedProperties =
        new FeedProperties(
            false,
            List.of("BTC/USD", "BTC/USDT", "USDT/USD"),
            Duration.ofSeconds(10),
            Duration.ofSeconds(5),
            null,
            new FeedProperties.Coinbase(URI.create("ws://unused")));

    DetectorProperties detectorProperties =
        new DetectorProperties(false, Duration.ofMillis(50), Duration.ofSeconds(5));

    List<ExchangeFeed> feeds =
        List.of(new CoinbaseFeed(feedProperties, new JsonMapper(), List.of()));

    List<PaperTrade> saved = new ArrayList<>();
    LoopStore store = mock(LoopStore.class);
    doAnswer(call -> saved.add(call.getArgument(0))).when(store).save(any());

    MarketHistory history = new MarketHistory();

    LoopScanner scanner =
        new LoopScanner(
            feeds,
            feedProperties,
            new GraphBuilder(new TradePricer(pricing), pricing),
            new LoopDetector(new LoopFinder(new BellmanFord()), detectorProperties),
            history,
            new FeatureBuilder(history),
            new LoopScorer(new ScoringProperties(false, null, null), new JsonMapper()),
            new PaperTrader(
                new SimulatorProperties(
                    Duration.ofMillis(300), List.of(Duration.ofMillis(50), Duration.ofSeconds(1)))),
            store,
            event -> {},
            pricing);

    new Replay(
            feeds,
            scanner,
            store,
            new RecorderProperties(false, directory),
            detectorProperties,
            new ReplayProperties(true, until))
        .run(null);

    return saved;
  }

  private void book(int millis, String type, String product, String bid, String ask) {
    levels(
        millis, type, product, level("bid", bid, "9999999") + "," + level("offer", ask, "9999999"));
  }

  private void remove(int millis, String product, String bid) {
    levels(millis, "update", product, level("bid", bid, "0"));
  }

  private void heartbeats(int from, int to) {
    for (int millis = from; millis <= to; millis += 10) {
      send(millis, "\"channel\":\"heartbeats\",\"events\":[]");
    }
  }

  private void levels(int millis, String type, String product, String levels) {
    send(
        millis,
        "\"channel\":\"l2_data\",\"events\":[{\"type\":\"%s\",\"product_id\":\"%s\",\"updates\":[%s]}]"
            .formatted(type, product, levels));
  }

  private void send(int millis, String content) {
    String text = "{\"sequence_num\":" + nextSequence++ + "," + content + "}";
    recorder.received("coinbase", new ReceivedMessage(START.plusMillis(millis), text));
  }

  private static String level(String side, String price, String quantity) {
    return "{\"side\":\"%s\",\"price_level\":\"%s\",\"new_quantity\":\"%s\"}"
        .formatted(side, price, quantity);
  }
}
