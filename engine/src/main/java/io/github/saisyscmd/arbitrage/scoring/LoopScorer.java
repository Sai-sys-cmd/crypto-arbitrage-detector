package io.github.saisyscmd.arbitrage.scoring;

import io.github.saisyscmd.arbitrage.detector.Loop;
import io.github.saisyscmd.arbitrage.features.TradeFeatures;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class LoopScorer {

  private static final Logger log = LoggerFactory.getLogger(LoopScorer.class);

  private final ScoringProperties properties;
  private final JsonMapper json;
  private final AtomicBoolean working = new AtomicBoolean(true);

  // the python server doesn't speak http 2
  private final HttpClient client =
      HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

  public LoopScorer(ScoringProperties properties, JsonMapper json) {
    this.properties = properties;
    this.json = json;
  }

  // returns right away and the score shows up later, empty if the model couldn't answer
  public CompletableFuture<Optional<Double>> score(Loop loop, List<TradeFeatures> features) {

    if (!properties.enabled()) {
      return CompletableFuture.completedFuture(Optional.empty());
    }

    String body = json.writeValueAsString(ScoreRequest.of(loop, features));

    HttpRequest request =
        HttpRequest.newBuilder(properties.url())
            .timeout(properties.timeout())
            .header("Content-Type", "application/json")
            .POST(BodyPublishers.ofString(body))
            .build();

    return client
        .sendAsync(request, BodyHandlers.ofString())
        .thenApply(this::readScore)
        .handle(this::logProblems);
  }

  private double readScore(HttpResponse<String> response) {

    if (response.statusCode() != 200) {
      throw new UncheckedIOException(new IOException("got " + response));
    }

    return json.readValue(response.body(), ScoreResponse.class).score();
  }

  // only logs when it breaks or comes back, not for every loop
  private Optional<Double> logProblems(Double score, Throwable error) {

    if (error != null && working.getAndSet(false)) {
      log.warn("Can't get scores from the model, saving loops without them: {}", error.toString());
    }

    if (error == null && !working.getAndSet(true)) {
      log.info("The model is answering again");
    }

    return Optional.ofNullable(score);
  }

  private record ScoreResponse(double score) {}
}
