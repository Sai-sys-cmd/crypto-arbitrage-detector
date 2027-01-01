package io.github.saisyscmd.arbitrage.storage;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// only on for the live demo, its free database would fill up
@Component
@ConditionalOnProperty("storage.keep-for")
class LoopCleanup {

  private final LoopStore store;
  private final Duration keepFor;

  LoopCleanup(LoopStore store, @Value("${storage.keep-for}") Duration keepFor) {
    this.store = store;
    this.keepFor = keepFor;
  }

  @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.HOURS)
  void deleteOldLoops() {
    store.deleteBefore(Instant.now().minus(keepFor));
  }
}
