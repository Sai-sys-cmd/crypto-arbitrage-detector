package io.github.saisyscmd.arbitrage.recorder;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.zip.GZIPOutputStream;

/** Appends lines to gzip files in one directory, starting a new file every hour. */
final class RecordingWriter implements AutoCloseable {

  private static final DateTimeFormatter FILE_NAME =
      DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HHmmss'Z.ndjson.gz'").withZone(ZoneOffset.UTC);
  private static final Duration FLUSH_INTERVAL = Duration.ofSeconds(10);
  private static final int BUFFER_BYTES = 64 * 1024;

  private final Path directory;
  private BufferedWriter file;
  private Instant fileHour;
  private Instant lastFlush;

  RecordingWriter(Path directory) {
    this.directory = directory;
  }

  void write(Instant at, String line) throws IOException {
    if (file == null || !at.truncatedTo(ChronoUnit.HOURS).equals(fileHour)) {
      startFile(at);
    }
    file.write(line);
    file.write('\n');
    // Without this, a crash or power cut would lose everything still in memory.
    if (Duration.between(lastFlush, at).compareTo(FLUSH_INTERVAL) >= 0) {
      file.flush();
      lastFlush = at;
    }
  }

  @Override
  public void close() throws IOException {
    if (file != null) {
      file.close();
    }
  }

  private void startFile(Instant at) throws IOException {
    close();
    Files.createDirectories(directory);
    Path path = directory.resolve(FILE_NAME.format(at));
    boolean flushCompressedData = true;
    file =
        new BufferedWriter(
            new OutputStreamWriter(
                new GZIPOutputStream(
                    Files.newOutputStream(path, StandardOpenOption.CREATE_NEW),
                    BUFFER_BYTES,
                    flushCompressedData),
                StandardCharsets.UTF_8));
    fileHour = at.truncatedTo(ChronoUnit.HOURS);
    lastFlush = at;
  }
}
