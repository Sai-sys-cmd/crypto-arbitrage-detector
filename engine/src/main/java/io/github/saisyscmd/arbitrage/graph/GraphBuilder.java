package io.github.saisyscmd.arbitrage.graph;

import io.github.saisyscmd.arbitrage.pricing.Market;
import io.github.saisyscmd.arbitrage.pricing.PricingProperties;
import io.github.saisyscmd.arbitrage.pricing.TradePricer;
import io.github.saisyscmd.arbitrage.pricing.TradeRate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class GraphBuilder {

  // free because we already hold coins on both exchanges
  private static final TradeRate SAME_CURRENCY = new TradeRate(1, 1);

  private final TradePricer pricer;
  private final double tradeSizeUsd;

  public GraphBuilder(TradePricer pricer, PricingProperties properties) {
    this.pricer = pricer;
    this.tradeSizeUsd = properties.tradeSizeUsd();
  }

  public TradeGraph build(List<Market> markets) {

    List<Edge> edges = new ArrayList<>();

    markets.stream()
        .collect(Collectors.groupingBy(Market::exchange))
        .values()
        .forEach(exchangeMarkets -> addTrades(edges, exchangeMarkets));

    addTransfers(edges);

    return new TradeGraph(List.copyOf(edges));
  }

  private void addTrades(List<Edge> edges, List<Market> markets) {

    Map<String, Double> dollarValues = DollarValues.from(markets);

    for (Market market : markets) {
      Double baseValue = dollarValues.get(market.base());
      Double quoteValue = dollarValues.get(market.quote());

      if (!market.hasPrices() || baseValue == null || quoteValue == null) {
        continue;
      }

      Node base = new Node(market.base(), market.exchange());
      Node quote = new Node(market.quote(), market.exchange());

      pricer
          .sell(market, tradeSizeUsd / baseValue)
          .ifPresent(rate -> edges.add(new Edge(base, quote, rate)));

      pricer
          .buy(market, tradeSizeUsd / quoteValue)
          .ifPresent(rate -> edges.add(new Edge(quote, base, rate)));
    }
  }

  private static void addTransfers(List<Edge> edges) {

    List<Node> nodes = new TradeGraph(edges).nodes();

    for (Node from : nodes) {
      for (Node to : nodes) {
        if (from.currency().equals(to.currency()) && !from.equals(to)) {
          edges.add(new Edge(from, to, SAME_CURRENCY));
        }
      }
    }
  }
}
