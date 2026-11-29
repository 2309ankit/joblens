package com.ankit.joblens.applicationagent;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("joblens.application-agent")
public record ApplicationAgentProperties(
    boolean enabled,
    boolean coverLetterEnabled,
    String baseUrl,
    String apiKey,
    String model,
    Duration timeout,
    int maxOutputTokens,
    int maxFields,
    int maxActions,
    int maxJobTextCharacters,
    String promptVersion) {

  public ApplicationAgentProperties {
    if (baseUrl == null || baseUrl.isBlank()) {
      throw new IllegalArgumentException("Application agent base URL is required");
    }
    if (timeout == null || timeout.isZero() || timeout.isNegative()) {
      throw new IllegalArgumentException("Application agent timeout must be positive");
    }
    if (maxOutputTokens < 1 || maxOutputTokens > 2000) {
      throw new IllegalArgumentException(
          "Application agent output limit must be between 1 and 2000");
    }
    if (maxFields < 1 || maxFields > 200) {
      throw new IllegalArgumentException("Application agent field limit must be between 1 and 200");
    }
    if (maxActions < 1 || maxActions > 100) {
      throw new IllegalArgumentException(
          "Application agent action limit must be between 1 and 100");
    }
    if (maxJobTextCharacters < 100 || maxJobTextCharacters > 30000) {
      throw new IllegalArgumentException(
          "Application agent job-text limit must be between 100 and 30000");
    }
    if (promptVersion == null || promptVersion.isBlank()) {
      throw new IllegalArgumentException("Application agent prompt version is required");
    }
  }

  public boolean formPlannerConfigured() {
    return enabled && providerConfigured();
  }

  public boolean coverLetterConfigured() {
    return coverLetterEnabled && providerConfigured();
  }

  private boolean providerConfigured() {
    return apiKey != null && !apiKey.isBlank() && model != null && !model.isBlank();
  }
}
