package io.github.saisyscmd.arbitrage.replay;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RecordingReaderTest {

  @TempDir private Path directory;

  @Test
  void readsEveryKindOfLine() throws IOException {

    writeFile(
        "a.gz",
        line("2026-12-28T01:00:00Z", "\"event\":\"connected\""),
        line("2026-12-28T01:00:01.250Z", "\"message\":{\"qty\":0.10}"),
        line("2026-12-28T01:00:02Z", "\"event\":\"disconnected\""));

    assertThat(readAll())
        .containsExactly(
            new RecordedEvent(
                RecordedEvent.Type.CONNECTED, Instant.parse("2026-12-28T01:00:00Z"), null),
            new RecordedEvent(
                RecordedEvent.Type.MESSAGE,
                Instant.parse("2026-12-28T01:00:01.250Z"),
                "{\"qty\":0.10}"),
            new RecordedEvent(
                RecordedEvent.Type.DISCONNECTED, Instant.parse("2026-12-28T01:00:02Z"), null));
  }

  @Test
  void goesThroughTheFilesInOrder() throws IOException {

    writeFile("2026-12-28T020000Z.ndjson.gz", message("3"));
    writeFile("2026-12-28T010000Z.ndjson.gz", message("1"), message("2"));

    assertThat(readAll()).extracting(RecordedEvent::message).containsExactly("1", "2", "3");
  }

  @Test
  void readsLinesLongerThanTheBuffer() throws IOException {

    String longMessage = "\"" + "x".repeat(200_000) + "\"";
    writeFile("a.gz", message("1"), message(longMessage), message("2"));

    assertThat(readAll()).extracting(RecordedEvent::message).containsExactly("1", longMessage, "2");
  }

  @Test
  void keepsGoingAfterAFileThatWasCutOff() throws IOException {

    String[] lines = new String[5000];
    Arrays.setAll(lines, i -> message(String.valueOf(i)));

    writeFile("a.gz", lines);
    writeFile("b.gz", message("\"next file\""));

    byte[] whole = Files.readAllBytes(directory.resolve("a.gz"));
    Files.write(directory.resolve("a.gz"), Arrays.copyOf(whole, whole.length / 2));

    List<RecordedEvent> events = readAll();

    assertThat(events.size()).isBetween(1000, 4999);
    assertThat(events.getLast().message()).isEqualTo("\"next file\"");

    for (int i = 0; i < events.size() - 1; i++) {
      assertThat(events.get(i).message()).isEqualTo(String.valueOf(i));
    }
  }

  private List<RecordedEvent> readAll() throws IOException {

    List<RecordedEvent> events = new ArrayList<>();

    try (RecordingReader reader = new RecordingReader(directory)) {
      while (reader.peek() != null) {
        events.add(reader.next());
      }
    }

    return events;
  }

  private void writeFile(String name, String... lines) throws IOException {
    try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(directory.resolve(name)))) {
      for (String line : lines) {
        out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
      }
    }
  }

  private static String message(String content) {
    return line("2026-12-28T01:00:00Z", "\"message\":" + content);
  }

  private static String line(String time, String content) {
    return "{\"exchange\":\"kraken\",\"received_at\":\"" + time + "\"," + content + "}";
  }
}
