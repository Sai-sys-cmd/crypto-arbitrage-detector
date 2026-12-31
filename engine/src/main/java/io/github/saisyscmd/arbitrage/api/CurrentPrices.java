package io.github.saisyscmd.arbitrage.api;

import io.github.saisyscmd.arbitrage.book.OrderBook;
import io.github.saisyscmd.arbitrage.feed.ExchangeFeed;
import io.github.saisyscmd.arbitrage.feed.FeedProperties;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class CurrentPrices {

  private final List<ExchangeFeed> feeds;
  private final List<String> symbols;

  CurrentPrices(List<ExchangeFeed> feeds, FeedProperties properties) {
    this.feeds = feeds;
    this.symbols = properties.symbols();
  }

  List<Price> all() {

    List<Price> prices = new ArrayList<>();

    for (ExchangeFeed feed : feeds) {
      for (String symbol : symbols) {
        OrderBook book = feed.book(symbol);
        Double bid = book.bestBid().map(BigDecimal::doubleValue).orElse(null);
        Double ask = book.bestAsk().map(BigDecimal::doubleValue).orElse(null);

        prices.add(new Price(feed.exchange(), symbol, bid, ask));
      }
    }

    return prices;
  }
}
