package io.github.saisyscmd.arbitrage.book;

import java.math.BigDecimal;

public record PriceLevel(BigDecimal price, BigDecimal quantity) {}
