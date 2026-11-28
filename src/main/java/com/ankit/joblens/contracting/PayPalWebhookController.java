package com.ankit.joblens.contracting;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/api/paypal")
public class PayPalWebhookController {
  private final ContractModeService service;
  private final ObjectMapper objectMapper;

  public PayPalWebhookController(ContractModeService service, ObjectMapper objectMapper) {
    this.service = service;
    this.objectMapper = objectMapper;
  }

  @PostMapping("/webhooks")
  public ResponseEntity<?> webhook(
      @RequestHeader HttpHeaders headers, @RequestBody String rawPayload) {
    JsonNode event;
    try {
      event = objectMapper.readTree(rawPayload);
    } catch (JacksonException exception) {
      throw new ContractModeException(
          ContractModeException.Reason.INVALID_WEBHOOK, "PayPal webhook body is invalid JSON");
    }
    PayPalWebhookRequest request =
        new PayPalWebhookRequest(
            requiredHeader(headers, "PAYPAL-TRANSMISSION-ID"),
            requiredHeader(headers, "PAYPAL-TRANSMISSION-TIME"),
            requiredHeader(headers, "PAYPAL-CERT-URL"),
            requiredHeader(headers, "PAYPAL-AUTH-ALGO"),
            requiredHeader(headers, "PAYPAL-TRANSMISSION-SIG"),
            event);
    return ResponseEntity.ok(service.processWebhook(request, rawPayload));
  }

  private static String requiredHeader(HttpHeaders headers, String name) {
    String value = headers.getFirst(name);
    if (value == null || value.isBlank()) {
      throw new ContractModeException(
          ContractModeException.Reason.INVALID_WEBHOOK, "PayPal webhook is missing " + name);
    }
    return value;
  }
}
