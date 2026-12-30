package io.github.saisyscmd.arbitrage.feed;

import java.io.IOException;

public interface MessageSender {

  void send(String text) throws IOException, InterruptedException;
}
