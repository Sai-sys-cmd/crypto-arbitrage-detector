package io.github.saisyscmd.arbitrage.coinbase;

import java.io.IOException;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/** Numbers its messages from 0 on each connection and sends a one-level book when asked. */
class FakeCoinbase extends TextWebSocketHandler {

  volatile String bidPrice;
  volatile boolean rejectNextSubscribe;
  private volatile WebSocketSession session;
  private volatile long nextSequence;

  @Override
  public void afterConnectionEstablished(WebSocketSession newSession) {
    session = newSession;
    nextSequence = 0;
  }

  @Override
  protected void handleTextMessage(WebSocketSession sender, TextMessage message)
      throws IOException {
    if (!message.getPayload().contains("\"level2\"")) {
      return;
    }
    if (rejectNextSubscribe) {
      rejectNextSubscribe = false;
      sender.sendMessage(
          new TextMessage("{\"type\":\"error\",\"message\":\"too many L2 streams\"}"));
    } else {
      send("snapshot", bidPrice);
    }
  }

  void sendUpdate(String price) throws IOException {
    send("update", price);
  }

  void loseAMessage() {
    nextSequence++;
  }

  private void send(String type, String price) throws IOException {
    session.sendMessage(
        new TextMessage(
            """
            {"channel":"l2_data","sequence_num":%d,"events":[{"type":"%s","product_id":"BTC-USD",
            "updates":[{"side":"bid","price_level":"%s","new_quantity":"1"}]}]}
            """
                .formatted(nextSequence++, type, price)));
  }
}
