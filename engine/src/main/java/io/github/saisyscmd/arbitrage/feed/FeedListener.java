package io.github.saisyscmd.arbitrage.feed;

import java.time.Instant;

/** Sees everything a feed receives, on that feed's own thread and before the books change. */
public interface FeedListener {

  void connected(String exchange, Instant at);

  void received(String exchange, ReceivedMessage message);

  void disconnected(String exchange, Instant at);
}
