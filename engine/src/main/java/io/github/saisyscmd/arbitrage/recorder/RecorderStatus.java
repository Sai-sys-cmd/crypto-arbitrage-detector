package io.github.saisyscmd.arbitrage.recorder;

import io.github.saisyscmd.arbitrage.feed.ExchangeFeed;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Logs once a minute, because an exchange can ignore a request without sending any error. */
@Component
@ConditionalOnBooleanProperty("recorder.enabled")
class RecorderStatus {

  private static final Logger log = LoggerFactory.getLogger(RecorderStatus.class);

  private final Recorder recorder;
  private final List<ExchangeFeed> feeds;

  RecorderStatus(Recorder recorder, List<ExchangeFeed> feeds) {
    this.recorder = recorder;
    this.feeds = feeds;
  }

  @Scheduled(initialDelayString = "10s", fixedRateString = "60s")
  void logStatus() {
    for (ExchangeFeed feed : feeds) {
      log.info(
          "Recording {}: {} of {} books loaded, {} messages so far",
          feed.exchange(),
          feed.loadedBookCount(),
          feed.bookCount(),
          recorder.messageCount(feed.exchange()));
    }
  }
}
