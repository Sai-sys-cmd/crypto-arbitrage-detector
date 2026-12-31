package io.github.saisyscmd.arbitrage.scoring;

// 0.7 means a 70% chance it survives, approved means that's over the model's cutoff
public record Score(double score, boolean approved) {}
