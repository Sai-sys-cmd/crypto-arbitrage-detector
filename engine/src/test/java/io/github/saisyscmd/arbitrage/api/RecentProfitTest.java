package io.github.saisyscmd.arbitrage.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;

class RecentProfitTest {

  @Test
  void asksTheDatabaseOnceForSeveralVisitors() {

    LoopHistory history = mock();
    when(history.profitSince(any())).thenReturn(List.of());

    RecentProfit profit = new RecentProfit(history);

    assertThat(profit.points()).isEmpty();
    assertThat(profit.points()).isEmpty();

    verify(history, times(1)).profitSince(any());
  }
}
