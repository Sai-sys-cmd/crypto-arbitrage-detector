package io.github.saisyscmd.arbitrage.feed;

import java.time.Instant;

public interface FeedListener {

  void connected(String exchange, Instant at);

  void received(String exchange, ReceivedMessage message);

  void disconnected(String exchange, Instant at);
}
