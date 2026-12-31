package io.github.saisyscmd.arbitrage.api;

// bid and ask are null while the book is loading
record Price(String exchange, String symbol, Double bid, Double ask) {}
