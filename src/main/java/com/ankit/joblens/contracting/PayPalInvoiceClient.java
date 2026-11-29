package com.ankit.joblens.contracting;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class PayPalInvoiceClient implements ContractInvoiceGateway {
  private final WebClient webClient;
  private final ObjectMapper objectMapper;
  private final PayPalInvoiceProperties properties;

  private String cachedAccessToken;
  private Instant accessTokenExpiresAt = Instant.EPOCH;

  public PayPalInvoiceClient(
      WebClient.Builder webClientBuilder,
      ObjectMapper objectMapper,
      PayPalInvoiceProperties properties) {
    this.webClient = webClientBuilder.baseUrl(properties.baseUrl()).build();
    this.objectMapper = objectMapper;
    this.properties = properties;
  }

  @Override
  public PayPalInvoiceResult createDraft(ContractProposalView proposal, String recipientEmail) {
    requireConfigured();
    Map<String, Object> detail = new LinkedHashMap<>();
    detail.put("reference", "JobLens contract proposal " + proposal.id());
    detail.put("invoice_date", LocalDate.now().toString());
    detail.put("currency_code", proposal.currencyCode());
    detail.put("category_code", "SERVICES");
    detail.put("note", "Created from an explicitly reviewed JobLens contract proposal.");
    detail.put("memo", bounded(proposal.summary(), 400));
    detail.put("payment_term", Map.of("term_type", "DUE_ON_RECEIPT"));
    detail.put("project_details", bounded(proposal.title(), 400));

    List<Map<String, Object>> items = new ArrayList<>();
    for (ContractProposalView.Item item : proposal.items()) {
      items.add(
          Map.of(
              "name",
              bounded(item.title(), 200),
              "description",
              bounded(item.description(), 1000),
              "quantity",
              "1",
              "unit_amount",
              Map.of(
                  "currency_code", proposal.currencyCode(), "value", item.amount().toPlainString()),
              "unit_of_measure",
              "QUANTITY"));
    }

    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("detail", detail);
    payload.put(
        "primary_recipients",
        List.of(Map.of("billing_info", Map.of("email_address", recipientEmail))));
    payload.put("items", items);
    payload.put("configuration", Map.of("auto_populate_invoicer", true, "allow_tip", false));

    JsonNode response =
        postJson(
            "/v2/invoicing/invoices",
            payload,
            Map.of("PayPal-Request-Id", "joblens-contract-" + proposal.id()));
    String invoiceId = requiredText(response, "id", "PayPal invoice ID");
    return new PayPalInvoiceResult(
        invoiceId, optionalText(response, "status", "DRAFT"), payerViewUrl(response));
  }

  @Override
  public PayPalInvoiceResult send(String invoiceId) {
    requireConfigured();
    JsonNode response =
        postJson(
            "/v2/invoicing/invoices/" + invoiceId + "/send",
            Map.of("send_to_invoicer", false, "send_to_recipient", true),
            Map.of("PayPal-Request-Id", "joblens-send-" + invoiceId));
    return new PayPalInvoiceResult(invoiceId, "SENT", payerViewUrl(response));
  }

  @Override
  public boolean verifyWebhook(PayPalWebhookRequest request) {
    if (!properties.webhookConfigured()) {
      throw new ContractModeException(
          ContractModeException.Reason.NOT_CONFIGURED,
          "PayPal webhook verification is not configured");
    }
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("transmission_id", request.transmissionId());
    payload.put("transmission_time", request.transmissionTime());
    payload.put("cert_url", request.certificateUrl());
    payload.put("auth_algo", request.authenticationAlgorithm());
    payload.put("transmission_sig", request.transmissionSignature());
    payload.put("webhook_id", properties.webhookId());
    payload.put("webhook_event", request.event());
    JsonNode response = postJson("/v1/notifications/verify-webhook-signature", payload, Map.of());
    return "SUCCESS".equals(response.path("verification_status").asString());
  }

  private JsonNode postJson(
      String path, Map<String, Object> payload, Map<String, String> additionalHeaders) {
    try {
      String response =
          webClient
              .post()
              .uri(path)
              .headers(
                  headers -> {
                    headers.setBearerAuth(accessToken());
                    additionalHeaders.forEach(headers::set);
                  })
              .contentType(MediaType.APPLICATION_JSON)
              .accept(MediaType.APPLICATION_JSON)
              .bodyValue(payload)
              .exchangeToMono(
                  httpResponse -> {
                    if (httpResponse.statusCode().is2xxSuccessful()) {
                      return httpResponse.bodyToMono(String.class).defaultIfEmpty("{}");
                    }
                    int status = httpResponse.statusCode().value();
                    return httpResponse
                        .bodyToMono(String.class)
                        .defaultIfEmpty("")
                        .flatMap(
                            ignored ->
                                Mono.error(
                                    providerFailure("PayPal returned HTTP status " + status)));
                  })
              .timeout(properties.timeout())
              .block();
      return objectMapper.readTree(response == null || response.isBlank() ? "{}" : response);
    } catch (ContractModeException exception) {
      throw exception;
    } catch (JacksonException exception) {
      throw providerFailure("PayPal returned an invalid response", exception);
    } catch (RuntimeException exception) {
      throw providerFailure("PayPal could not complete the request", exception);
    }
  }

  private synchronized String accessToken() {
    requireConfigured();
    if (cachedAccessToken != null && Instant.now().isBefore(accessTokenExpiresAt)) {
      return cachedAccessToken;
    }
    try {
      String response =
          webClient
              .post()
              .uri("/v1/oauth2/token")
              .headers(
                  headers -> headers.setBasicAuth(properties.clientId(), properties.clientSecret()))
              .contentType(MediaType.APPLICATION_FORM_URLENCODED)
              .accept(MediaType.APPLICATION_JSON)
              .bodyValue("grant_type=client_credentials")
              .exchangeToMono(
                  httpResponse -> {
                    if (httpResponse.statusCode().is2xxSuccessful()) {
                      return httpResponse.bodyToMono(String.class);
                    }
                    int status = httpResponse.statusCode().value();
                    return httpResponse
                        .bodyToMono(String.class)
                        .defaultIfEmpty("")
                        .flatMap(
                            ignored ->
                                Mono.error(
                                    providerFailure(
                                        "PayPal authentication returned HTTP status " + status)));
                  })
              .timeout(properties.timeout())
              .block();
      JsonNode token = objectMapper.readTree(response);
      cachedAccessToken = requiredText(token, "access_token", "PayPal access token");
      long expiresIn = Math.max(60, token.path("expires_in").asLong(300));
      accessTokenExpiresAt = Instant.now().plusSeconds(Math.max(30, expiresIn - 60));
      return cachedAccessToken;
    } catch (ContractModeException exception) {
      throw exception;
    } catch (JacksonException exception) {
      throw providerFailure("PayPal returned an invalid authentication response", exception);
    } catch (RuntimeException exception) {
      throw providerFailure("PayPal authentication failed", exception);
    }
  }

  private void requireConfigured() {
    if (!properties.configured()) {
      throw new ContractModeException(
          ContractModeException.Reason.NOT_CONFIGURED,
          "PayPal sandbox invoicing is not configured");
    }
  }

  private static String payerViewUrl(JsonNode response) {
    JsonNode metadata = response.path("detail").path("metadata");
    if (metadata.path("recipient_view_url").isString()) {
      return metadata.path("recipient_view_url").stringValue();
    }
    JsonNode links = response.path("links");
    if (links.isArray()) {
      for (JsonNode link : links) {
        if ("payer-view".equals(link.path("rel").asString()) && link.path("href").isString()) {
          return link.path("href").stringValue();
        }
      }
    }
    return null;
  }

  private static String optionalText(JsonNode node, String field, String fallback) {
    JsonNode value = node.get(field);
    return value != null && value.isString() && !value.stringValue().isBlank()
        ? value.stringValue()
        : fallback;
  }

  private static String requiredText(JsonNode node, String field, String label) {
    JsonNode value = node.get(field);
    if (value == null || !value.isString() || value.stringValue().isBlank()) {
      throw providerFailure(label + " was missing");
    }
    return value.stringValue();
  }

  private static String bounded(String value, int maximumLength) {
    if (value == null) {
      return "";
    }
    return value.length() <= maximumLength ? value : value.substring(0, maximumLength);
  }

  private static ContractModeException providerFailure(String message) {
    return new ContractModeException(ContractModeException.Reason.PROVIDER_FAILURE, message);
  }

  private static ContractModeException providerFailure(String message, Throwable cause) {
    return new ContractModeException(ContractModeException.Reason.PROVIDER_FAILURE, message, cause);
  }
}
