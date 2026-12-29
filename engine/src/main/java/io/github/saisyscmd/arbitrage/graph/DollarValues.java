package io.github.saisyscmd.arbitrage.graph;

import io.github.saisyscmd.arbitrage.book.PriceLevel;
import io.github.saisyscmd.arbitrage.pricing.Market;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// rough usd value of each coin, only used to size the trades
final class DollarValues {

  private DollarValues() {}

  static Map<String, Double> from(List<Market> markets) {

    Map<String, Double> values = new HashMap<>();
    values.put("USD", 1.0);

    int known;

    // EUR has no USD pair, so we need BTC first and then go around again
    do {
      known = values.size();
      markets.forEach(market -> addValue(values, market));
    } while (values.size() > known);

    return values;
  }

  private static void addValue(Map<String, Double> values, Market market) {

    List<PriceLevel> bids = market.book().bids();
    List<PriceLevel> asks = market.book().asks();

    if (bids.isEmpty() || asks.isEmpty()) {
      return;
    }

    double price =
        (bids.getFirst().price().doubleValue() + asks.getFirst().price().doubleValue()) / 2;

    Double baseValue = values.get(market.base());
    Double quoteValue = values.get(market.quote());

    if (baseValue == null && quoteValue != null) {
      values.put(market.base(), price * quoteValue);
    } else if (quoteValue == null && baseValue != null) {
      values.put(market.quote(), baseValue / price);
    }
  }
}
