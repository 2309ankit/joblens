package com.ankit.joblens.contracting;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("joblens.contract-mode")
public record ContractModeProperties(
    boolean enabled,
    String aiBaseUrl,
    String aiApiKey,
    String aiModel,
    Duration aiTimeout,
    int aiMaxOutputTokens,
    String promptVersion) {

  public ContractModeProperties {
    if (aiBaseUrl == null || aiBaseUrl.isBlank()) {
      throw new IllegalArgumentException("Contract Mode AI base URL is required");
    }
    if (aiTimeout == null || aiTimeout.isZero() || aiTimeout.isNegative()) {
      throw new IllegalArgumentException("Contract Mode AI timeout must be positive");
    }
    if (aiMaxOutputTokens < 1) {
      throw new IllegalArgumentException("Contract Mode AI output limit must be positive");
    }
    if (promptVersion == null || promptVersion.isBlank()) {
      throw new IllegalArgumentException("Contract Mode prompt version is required");
    }
  }

  public boolean aiConfigured() {
    return aiApiKey != null && !aiApiKey.isBlank() && aiModel != null && !aiModel.isBlank();
  }
}
