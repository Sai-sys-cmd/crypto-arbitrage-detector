package io.github.saisyscmd.arbitrage.api;

import java.time.Instant;

// everything added up until this minute
record ProfitPoint(Instant minute, Total everyLoop, Total approved) {

  record Total(long loops, long survived, double beforeFees, double afterFees) {}
}
