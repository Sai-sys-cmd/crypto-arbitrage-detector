package io.github.saisyscmd.arbitrage.api;

// everything since the engine started
record EngineStats(
    long loops,
    long updatesPerSecond,
    double latencyP50Ms,
    double latencyP99Ms,
    int booksLoaded,
    int books) {}
