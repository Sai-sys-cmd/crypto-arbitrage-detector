package io.github.saisyscmd.arbitrage.replay;

import io.github.saisyscmd.arbitrage.detector.DetectorProperties;
import io.github.saisyscmd.arbitrage.detector.LoopScanner;
import io.github.saisyscmd.arbitrage.feed.ExchangeFeed;
import io.github.saisyscmd.arbitrage.feed.MessageSender;
import io.github.saisyscmd.arbitrage.recorder.RecorderProperties;
import io.github.saisyscmd.arbitrage.storage.LoopStore;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnBooleanProperty("replay.enabled")
public class Replay implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(Replay.class);

  // there's nobody to send anything to
  private static final MessageSender NOBODY = text -> {};

  private final List<ExchangeFeed> feeds;
  private final LoopScanner scanner;
  private final LoopStore store;
  private final RecorderProperties recorderProperties;
  private final Duration scanInterval;
  private final Instant until;

  public Replay(
      List<ExchangeFeed> feeds,
      LoopScanner scanner,
      LoopStore store,
      RecorderProperties recorderProperties,
      DetectorProperties detectorProperties,
      ReplayProperties replayProperties) {
    this.feeds = feeds;
    this.scanner = scanner;
    this.store = store;
    this.recorderProperties = recorderProperties;
    this.scanInterval = detectorProperties.interval();
    this.until = replayProperties.until() == null ? Instant.MAX : replayProperties.until();
  }

  @Override
  public void run(ApplicationArguments arguments) throws IOException, InterruptedException {

    Map<ExchangeFeed, RecordingReader> recordings = new LinkedHashMap<>();

    try {
      for (ExchangeFeed feed : feeds) {
        recordings.put(
            feed, new RecordingReader(recorderProperties.directory().resolve(feed.exchange())));
      }

      store.deleteSource();
      replay(recordings);
    } finally {
      for (RecordingReader recording : recordings.values()) {
        recording.close();
      }
    }
  }

  private void replay(Map<ExchangeFeed, RecordingReader> recordings)
      throws IOException, InterruptedException {

    Instant nextScan = null;
    Instant hour = Instant.MIN;
    long messages = 0;
    long started = System.nanoTime();

    while (true) {
      ExchangeFeed feed = earliest(recordings);

      if (feed == null) {
        break;
      }

      RecordedEvent event = recordings.get(feed).next();

      if (event.receivedAt().isAfter(until)) {
        break;
      }

      if (nextScan == null) {
        nextScan = event.receivedAt().plus(scanInterval);
      }

      // the books have everything up to nextScan now, same as they did live
      if (event.receivedAt().isAfter(nextScan)) {
        scanner.scan(nextScan, loop -> {});
        nextScan = event.receivedAt().plus(scanInterval);
      }

      apply(feed, event);
      messages++;

      if (!event.receivedAt().truncatedTo(ChronoUnit.HOURS).equals(hour)) {
        hour = event.receivedAt().truncatedTo(ChronoUnit.HOURS);
        log.info("Replaying {}, {} messages so far", hour, messages);
      }
    }

    long updates = feeds.stream().mapToLong(ExchangeFeed::updateCount).sum();
    double seconds = (System.nanoTime() - started) / 1e9;

    log.info(
        "Replayed {} messages in {} s, {} book updates per second",
        messages,
        Math.round(seconds),
        Math.round(updates / seconds));
  }

  private static ExchangeFeed earliest(Map<ExchangeFeed, RecordingReader> recordings) {

    ExchangeFeed earliest = null;
    Instant earliestTime = Instant.MAX;

    for (Map.Entry<ExchangeFeed, RecordingReader> recording : recordings.entrySet()) {
      RecordedEvent event = recording.getValue().peek();

      if (event != null && event.receivedAt().isBefore(earliestTime)) {
        earliest = recording.getKey();
        earliestTime = event.receivedAt();
      }
    }

    return earliest;
  }

  private void apply(ExchangeFeed feed, RecordedEvent event) throws InterruptedException {
    try {
      switch (event.type()) {
        case CONNECTED -> feed.connect(NOBODY);
        case MESSAGE -> feed.process(NOBODY, event.toReceivedMessage());
        case DISCONNECTED -> feed.disconnect();
      }
    } catch (IOException e) {
      // live, this is where it would reconnect
      log.warn("{} at {}: {}", feed.exchange(), event.receivedAt(), e.getMessage());
      feed.disconnect();
    }
  }
}
