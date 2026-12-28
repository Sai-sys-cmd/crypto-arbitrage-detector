package io.github.saisyscmd.arbitrage.recorder;

import io.github.saisyscmd.arbitrage.feed.FeedListener;
import io.github.saisyscmd.arbitrage.feed.ReceivedMessage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

/** Saves every message exactly as it arrived, so the same data can be replayed later. */
@Component
@ConditionalOnBooleanProperty("recorder.enabled")
public class Recorder implements FeedListener, AutoCloseable {

  private final RecorderProperties properties;
  private final Map<String, RecordingWriter> writers = new ConcurrentHashMap<>();
  private final Map<String, Long> messageCounts = new ConcurrentHashMap<>();

  public Recorder(RecorderProperties properties) {
    this.properties = properties;
  }

  @Override
  public void connected(String exchange, Instant at) {
    write(exchange, at, "\"event\":\"connected\"");
  }

  @Override
  public void received(String exchange, ReceivedMessage message) {
    write(exchange, message.receivedAt(), "\"message\":" + message.text());
    messageCounts.merge(exchange, 1L, Long::sum);
  }

  @Override
  public void disconnected(String exchange, Instant at) {
    write(exchange, at, "\"event\":\"disconnected\"");
  }

  long messageCount(String exchange) {
    return messageCounts.getOrDefault(exchange, 0L);
  }

  @Override
  public void close() throws IOException {
    for (RecordingWriter writer : writers.values()) {
      writer.close();
    }
  }

  private void write(String exchange, Instant at, String content) {
    RecordingWriter writer =
        writers.computeIfAbsent(
            exchange, name -> new RecordingWriter(properties.directory().resolve(name)));
    try {
      writer.write(
          at, "{\"exchange\":\"" + exchange + "\",\"received_at\":\"" + at + "\"," + content + "}");
    } catch (IOException e) {
      throw new UncheckedIOException("could not write the " + exchange + " recording", e);
    }
  }
}
