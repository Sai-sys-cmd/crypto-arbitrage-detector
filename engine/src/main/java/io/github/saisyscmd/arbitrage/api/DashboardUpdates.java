package io.github.saisyscmd.arbitrage.api;

import io.github.saisyscmd.arbitrage.simulator.PaperTrade;
import java.util.List;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnWebApplication
class DashboardUpdates {

  private final SimpMessagingTemplate messages;
  private final CurrentPrices prices;
  private Set<Price> lastSent = Set.of();

  DashboardUpdates(SimpMessagingTemplate messages, CurrentPrices prices) {
    this.messages = messages;
    this.prices = prices;
  }

  @EventListener
  void sendLoop(PaperTrade trade) {
    messages.convertAndSend("/topic/loops", LoopView.of(trade));
  }

  // only the ones that changed, so the dashboard knows which lines to flicker
  @Scheduled(fixedDelay = 200)
  void sendPrices() {

    List<Price> current = prices.all();
    List<Price> changed = current.stream().filter(price -> !lastSent.contains(price)).toList();
    lastSent = Set.copyOf(current);

    if (!changed.isEmpty()) {
      messages.convertAndSend("/topic/prices", changed);
    }
  }
}
