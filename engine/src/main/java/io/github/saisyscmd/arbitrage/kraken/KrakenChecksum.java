package io.github.saisyscmd.arbitrage.kraken;

import io.github.saisyscmd.arbitrage.book.BookSnapshot;
import io.github.saisyscmd.arbitrage.book.OrderBook;
import io.github.saisyscmd.arbitrage.book.PriceLevel;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.CRC32;

final class KrakenChecksum {

  private static final int LEVELS = 10;

  private KrakenChecksum() {}

  static long of(OrderBook book) {
    BookSnapshot top = book.snapshot(LEVELS);
    String input = digits(top.asks()) + digits(top.bids());
    CRC32 crc = new CRC32();
    crc.update(input.getBytes(StandardCharsets.US_ASCII));
    return crc.getValue();
  }

  private static String digits(List<PriceLevel> levels) {
    StringBuilder result = new StringBuilder();
    for (PriceLevel level : levels) {
      result.append(digits(level.price())).append(digits(level.quantity()));
    }
    return result.toString();
  }

  // Kraken drops the decimal point and leading zeros but keeps trailing zeros, which is exactly
  // the unscaled value: 0.00100000 becomes 100000.
  private static String digits(BigDecimal value) {
    return value.unscaledValue().toString();
  }
}
