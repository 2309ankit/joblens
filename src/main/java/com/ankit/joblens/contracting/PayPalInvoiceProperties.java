package com.ankit.joblens.contracting;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("joblens.contract-mode.paypal")
public record PayPalInvoiceProperties(
    boolean enabled,
    String baseUrl,
    String clientId,
    String clientSecret,
    String webhookId,
    Duration timeout) {

  public PayPalInvoiceProperties {
    if (baseUrl == null || baseUrl.isBlank()) {
      throw new IllegalArgumentException("PayPal base URL is required");
    }
    if (timeout == null || timeout.isZero() || timeout.isNegative()) {
      throw new IllegalArgumentException("PayPal timeout must be positive");
    }
  }

  public boolean configured() {
    return enabled
        && safeEndpoint()
        && clientId != null
        && !clientId.isBlank()
        && clientSecret != null
        && !clientSecret.isBlank();
  }

  public boolean sandbox() {
    URI endpoint = endpoint();
    return endpoint != null
        && "https".equalsIgnoreCase(endpoint.getScheme())
        && "api-m.sandbox.paypal.com".equalsIgnoreCase(endpoint.getHost());
  }

  public boolean webhookConfigured() {
    return configured() && webhookId != null && !webhookId.isBlank();
  }

  private boolean safeEndpoint() {
    if (sandbox()) {
      return true;
    }
    URI endpoint = endpoint();
    if (endpoint == null
        || !("http".equalsIgnoreCase(endpoint.getScheme())
            || "https".equalsIgnoreCase(endpoint.getScheme()))) {
      return false;
    }
    String host = endpoint.getHost();
    return "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host) || "::1".equals(host);
  }

  private URI endpoint() {
    try {
      return URI.create(baseUrl);
    } catch (IllegalArgumentException ignored) {
      return null;
    }
  }
}
