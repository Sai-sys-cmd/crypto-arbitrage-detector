package io.github.saisyscmd.arbitrage.kraken;

import io.github.saisyscmd.arbitrage.book.OrderBook;
import io.github.saisyscmd.arbitrage.book.PriceLevel;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/** Answers every subscribe request with a one-level book at the current price. */
class FakeKraken extends TextWebSocketHandler {

  final List<String> requests = new CopyOnWriteArrayList<>();
  volatile String bidPrice;
  private volatile WebSocketSession session;

  @Override
  public void afterConnectionEstablished(WebSocketSession newSession) {
    session = newSession;
  }

  @Override
  protected void handleTextMessage(WebSocketSession sender, TextMessage message)
      throws IOException {
    requests.add(message.getPayload());
    if (message.getPayload().contains("\"subscribe\"")) {
      send("snapshot", checksumOf(bidPrice));
    }
  }

  void sendUpdateWithWrongChecksum() throws IOException {
    send("update", 1);
  }

  void dropConnection() throws IOException {
    session.close(CloseStatus.SERVICE_RESTARTED);
  }

  private void send(String type, long checksum) throws IOException {
    session.sendMessage(
        new TextMessage(
            """
            {"channel":"book","type":"%s","data":[{"symbol":"BTC/USD",
            "bids":[{"price":%s,"qty":1.0}],"asks":[],"checksum":%d}]}
            """
                .formatted(type, bidPrice, checksum)));
  }

  private static long checksumOf(String bidPrice) {
    OrderBook book = new OrderBook(10);
    book.load(List.of(new PriceLevel(new BigDecimal(bidPrice), new BigDecimal("1.0"))), List.of());
    return KrakenChecksum.of(book);
  }
}
