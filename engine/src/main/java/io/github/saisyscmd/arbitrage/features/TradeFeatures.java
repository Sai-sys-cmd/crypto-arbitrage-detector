package io.github.saisyscmd.arbitrage.features;

import java.util.Optional;

// what the book looked like for one trade when the loop was found
public record TradeFeatures(
    double bestLevelUsd,
    double depthUsd,

    // 0.8 means 80% of what's waiting at the best prices is on the side we trade on
    double imbalance,
    double spread,

    // empty until there's enough history
    Optional<Double> volatility,
    long priceAgeMillis,

    // over the last second or two, positive is good for us
    double recentMove) {}
