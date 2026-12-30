package io.github.saisyscmd.arbitrage.replay;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

// goes through all the files of one exchange like they're one long file
final class RecordingReader implements AutoCloseable {

  private static final int BUFFER_BYTES = 64 * 1024;

  private final Queue<Path> files;
  private final byte[] buffer = new byte[BUFFER_BYTES];
  private int position;
  private int length;
  private InputStream file;
  private RecordedEvent next;

  RecordingReader(Path directory) throws IOException {

    try (Stream<Path> paths = Files.list(directory)) {
      files = new ArrayDeque<>(paths.sorted().toList());
    }

    next = read();
  }

  // null at the end
  RecordedEvent peek() {
    return next;
  }

  RecordedEvent next() throws IOException {

    RecordedEvent current = next;
    next = read();

    return current;
  }

  @Override
  public void close() throws IOException {
    if (file != null) {
      file.close();
    }
  }

  private RecordedEvent read() throws IOException {

    while (true) {
      String line = file == null ? null : readLine();

      if (line != null) {
        return RecordedEvent.parse(line);
      }

      if (files.isEmpty()) {
        return null;
      }

      close();
      file = new GZIPInputStream(Files.newInputStream(files.remove()), BUFFER_BYTES);
    }
  }

  // BufferedReader loses the last block if the file was cut off, so this does it by hand
  private String readLine() throws IOException {

    ByteArrayOutputStream line = new ByteArrayOutputStream(512);

    while (true) {
      int start = position;

      while (position < length && buffer[position] != '\n') {
        position++;
      }

      line.write(buffer, start, position - start);

      if (position < length) {
        position++;
        return line.toString(StandardCharsets.UTF_8);
      }

      // half a line at the end gets thrown away
      if (!fillBuffer()) {
        return null;
      }
    }
  }

  private boolean fillBuffer() throws IOException {

    position = 0;
    length = 0;

    try {
      length = Math.max(0, file.read(buffer));
    } catch (EOFException e) {
      // the recorder got killed or is still writing this file
    }

    return length > 0;
  }
}
