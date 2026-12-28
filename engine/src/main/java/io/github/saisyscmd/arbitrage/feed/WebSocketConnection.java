package io.github.saisyscmd.arbitrage.feed;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** A WebSocket read one message at a time, so a feed can process everything on a single thread. */
public final class WebSocketConnection implements AutoCloseable {

  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
  private static final ReceivedMessage CLOSED = new ReceivedMessage(Instant.EPOCH, "");

  private final BlockingQueue<ReceivedMessage> messages = new LinkedBlockingQueue<>();
  private final WebSocket socket;

  public WebSocketConnection(HttpClient client, URI url) throws IOException, InterruptedException {
    try {
      socket =
          client
              .newWebSocketBuilder()
              .connectTimeout(CONNECT_TIMEOUT)
              .buildAsync(url, new QueueingListener(messages))
              .get();
    } catch (ExecutionException e) {
      throw new IOException("could not connect to " + url, e.getCause());
    }
  }

  public void send(String text) throws IOException, InterruptedException {
    try {
      socket.sendText(text, true).get();
    } catch (ExecutionException e) {
      throw new IOException("could not send message", e.getCause());
    }
  }

  /** Waits for the next message and fails if the connection closes or stays silent too long. */
  public ReceivedMessage next(Duration silenceTimeout) throws IOException, InterruptedException {
    ReceivedMessage message = messages.poll(silenceTimeout.toMillis(), TimeUnit.MILLISECONDS);
    if (message == null) {
      throw new IOException("no message for " + silenceTimeout.toMillis() + " ms");
    }
    if (message == CLOSED) {
      throw new IOException("connection closed");
    }
    return message;
  }

  @Override
  public void close() {
    socket.abort();
  }

  private static final class QueueingListener implements WebSocket.Listener {

    private final BlockingQueue<ReceivedMessage> messages;
    private final StringBuilder partialMessage = new StringBuilder();

    QueueingListener(BlockingQueue<ReceivedMessage> messages) {
      this.messages = messages;
    }

    @Override
    public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
      partialMessage.append(data);
      if (last) {
        messages.add(new ReceivedMessage(Instant.now(), partialMessage.toString()));
        partialMessage.setLength(0);
      }
      socket.request(1);
      return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket socket, int statusCode, String reason) {
      messages.add(CLOSED);
      return null;
    }

    @Override
    public void onError(WebSocket socket, Throwable error) {
      messages.add(CLOSED);
    }
  }
}
