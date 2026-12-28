package io.github.saisyscmd.arbitrage.recorder;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.saisyscmd.arbitrage.feed.ReceivedMessage;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RecorderTest {

  @TempDir private Path directory;
  private Recorder recorder;

  @BeforeEach
  void createRecorder() {
    recorder = new Recorder(new RecorderProperties(true, directory));
  }

  @Test
  void writesOneLinePerEventWithTheRawMessageUntouched() throws IOException {
    recorder.connected("kraken", Instant.parse("2026-12-28T01:00:00Z"));
    recorder.received("kraken", message("2026-12-28T01:00:01.250Z", "{\"qty\":0.10000000}"));
    recorder.disconnected("kraken", Instant.parse("2026-12-28T01:00:02Z"));
    recorder.close();

    assertThat(readLines(directory.resolve("kraken/2026-12-28T010000Z.ndjson.gz")))
        .containsExactly(
            "{\"exchange\":\"kraken\",\"received_at\":\"2026-12-28T01:00:00Z\",\"event\":\"connected\"}",
            "{\"exchange\":\"kraken\",\"received_at\":\"2026-12-28T01:00:01.250Z\",\"message\":{\"qty\":0.10000000}}",
            "{\"exchange\":\"kraken\",\"received_at\":\"2026-12-28T01:00:02Z\",\"event\":\"disconnected\"}");
  }

  @Test
  void startsANewFileEveryHour() throws IOException {
    recorder.received("kraken", message("2026-12-28T01:59:59Z", "1"));
    recorder.received("kraken", message("2026-12-28T02:00:01Z", "2"));
    recorder.received("kraken", message("2026-12-28T02:30:00Z", "3"));
    recorder.close();

    assertThat(fileNames("kraken"))
        .containsExactly("2026-12-28T015959Z.ndjson.gz", "2026-12-28T020001Z.ndjson.gz");
    assertThat(readLines(directory.resolve("kraken/2026-12-28T020001Z.ndjson.gz"))).hasSize(2);
  }

  @Test
  void keepsExchangesInSeparateFolders() throws IOException {
    recorder.received("kraken", message("2026-12-28T01:00:00Z", "1"));
    recorder.received("coinbase", message("2026-12-28T01:00:00Z", "2"));
    recorder.close();

    assertThat(fileNames("kraken")).hasSize(1);
    assertThat(fileNames("coinbase")).hasSize(1);
  }

  @Test
  void keepsFlushedLinesWhenTheRecorderNeverCloses() throws IOException {
    recorder.received("kraken", message("2026-12-28T01:00:00Z", "1"));
    recorder.received("kraken", message("2026-12-28T01:00:11Z", "2"));
    recorder.received("kraken", message("2026-12-28T01:00:12Z", "3"));

    assertThat(readLines(directory.resolve("kraken/2026-12-28T010000Z.ndjson.gz"))).hasSize(2);
  }

  private static ReceivedMessage message(String receivedAt, String text) {
    return new ReceivedMessage(Instant.parse(receivedAt), text);
  }

  private List<String> fileNames(String exchange) throws IOException {
    try (Stream<Path> files = Files.list(directory.resolve(exchange))) {
      return files.map(file -> file.getFileName().toString()).sorted().toList();
    }
  }

  private static List<String> readLines(Path path) throws IOException {
    ByteArrayOutputStream content = new ByteArrayOutputStream();
    try (InputStream in = new GZIPInputStream(Files.newInputStream(path))) {
      byte[] buffer = new byte[1024];
      int length;
      while ((length = in.read(buffer)) != -1) {
        content.write(buffer, 0, length);
      }
    } catch (EOFException e) {
      // An unclosed gzip file has no ending, but everything flushed before that is readable.
    }
    return content.toString(StandardCharsets.UTF_8).lines().toList();
  }
}
