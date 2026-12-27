package io.github.saisyscmd.arbitrage;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "kraken.enabled=false")
class EngineApplicationTests {

  @Test
  void contextLoads() {}
}
