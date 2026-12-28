package io.github.saisyscmd.arbitrage.feed;

import java.time.Instant;

public record ReceivedMessage(Instant receivedAt, String text) {}
