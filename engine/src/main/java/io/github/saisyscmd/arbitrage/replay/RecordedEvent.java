package io.github.saisyscmd.arbitrage.replay;

import io.github.saisyscmd.arbitrage.feed.ReceivedMessage;
import java.time.Instant;

// one line of a recording, message is only there for the MESSAGE type
record RecordedEvent(Type type, Instant receivedAt, String message) {

  enum Type {
    CONNECTED,
    MESSAGE,
    DISCONNECTED
  }

  private static final String TIME = "\"received_at\":\"";
  private static final String MESSAGE = "\"message\":";

  // cuts the line up by hand, parsing the json twice would be slow
  static RecordedEvent parse(String line) {

    int timeStart = line.indexOf(TIME) + TIME.length();
    int timeEnd = line.indexOf('"', timeStart);
    Instant receivedAt = Instant.parse(line.substring(timeStart, timeEnd));

    // skip the quote and the comma
    int contentStart = timeEnd + 2;

    if (line.startsWith(MESSAGE, contentStart)) {
      String message = line.substring(contentStart + MESSAGE.length(), line.length() - 1);
      return new RecordedEvent(Type.MESSAGE, receivedAt, message);
    }

    Type type = line.endsWith("\"connected\"}") ? Type.CONNECTED : Type.DISCONNECTED;

    return new RecordedEvent(type, receivedAt, null);
  }

  ReceivedMessage toReceivedMessage() {
    return new ReceivedMessage(receivedAt, message);
  }
}
