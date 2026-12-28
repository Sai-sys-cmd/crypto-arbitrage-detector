package io.github.saisyscmd.arbitrage.pricing;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class PricingPropertiesTest {

  @Test
  void readsTheFeesFromTheRealSettings() {
    new ApplicationContextRunner()
        .withInitializer(new ConfigDataApplicationContextInitializer())
        .withUserConfiguration(Settings.class)
        .run(context -> {
          PricingProperties pricing = context.getBean(PricingProperties.class);

          assertThat(pricing.takerFee("kraken", "BTC/USD")).isEqualTo(0.0080);
          assertThat(pricing.takerFee("kraken", "USDT/USD")).isEqualTo(0.0020);
          assertThat(pricing.takerFee("coinbase", "USDT/USD")).isEqualTo(0.0090);
        });
  }

  @Configuration
  @EnableConfigurationProperties(PricingProperties.class)
  static class Settings {}
}
