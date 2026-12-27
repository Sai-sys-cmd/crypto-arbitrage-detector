package io.github.saisyscmd.arbitrage.book;

import java.util.List;

public record BookSnapshot(List<PriceLevel> bids, List<PriceLevel> asks) {}
