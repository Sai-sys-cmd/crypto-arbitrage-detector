package io.github.saisyscmd.arbitrage;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "feeds.enabled=false")
class EngineApplicationTests {

  @Test
  void contextLoads() {}
}
