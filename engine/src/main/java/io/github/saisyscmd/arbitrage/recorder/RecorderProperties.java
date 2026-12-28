package io.github.saisyscmd.arbitrage.recorder;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("recorder")
public record RecorderProperties(boolean enabled, Path directory) {}
