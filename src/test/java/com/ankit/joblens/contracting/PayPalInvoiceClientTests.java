package com.ankit.joblens.contracting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;
import tools.jackson.databind.ObjectMapper;

class PayPalInvoiceClientTests {
  private MockWebServer server;

  @BeforeEach
  void startServer() throws Exception {
    server = new MockWebServer();
    server.start();
  }

  @AfterEach
  void stopServer() throws Exception {
    server.shutdown();
  }

  @Test
  void createsAndSendsASandboxInvoiceWithOneCachedAccessToken() throws Exception {
    server.enqueue(json(200, "{\"access_token\":\"sandbox-token\",\"expires_in\":3600}"));
    server.enqueue(
        json(
            201,
            "{\"id\":\"INV2-DEMO\",\"status\":\"DRAFT\",\"detail\":{\"metadata\":{\"recipient_view_url\":\"https://sandbox.paypal.test/invoice/DEMO\"}}}"));
    server.enqueue(
        json(
            200, "{\"href\":\"https://sandbox.paypal.test/invoice/DEMO\",\"rel\":\"payer-view\"}"));

    PayPalInvoiceClient client = client();
    PayPalInvoiceResult created = client.createDraft(proposal(), "buyer@example.test");
    PayPalInvoiceResult sent = client.send(created.invoiceId());

    assertThat(created.invoiceId()).isEqualTo("INV2-DEMO");
    assertThat(created.payerViewUrl()).contains("sandbox.paypal.test");
    assertThat(sent.status()).isEqualTo("SENT");

    var tokenRequest = server.takeRequest();
    assertThat(tokenRequest.getPath()).isEqualTo("/v1/oauth2/token");
    assertThat(tokenRequest.getHeader("Authorization")).startsWith("Basic ");
    assertThat(tokenRequest.getBody().readUtf8()).isEqualTo("grant_type=client_credentials");

    var createRequest = server.takeRequest();
    assertThat(createRequest.getPath()).isEqualTo("/v2/invoicing/invoices");
    assertThat(createRequest.getHeader("Authorization")).isEqualTo("Bearer sandbox-token");
    assertThat(createRequest.getHeader("PayPal-Request-Id")).isEqualTo("joblens-contract-9");
    assertThat(createRequest.getBody().readUtf8())
        .contains(
            "buyer@example.test", "Backend API", "700.00", "300.00", "auto_populate_invoicer");

    var sendRequest = server.takeRequest();
    assertThat(sendRequest.getPath()).isEqualTo("/v2/invoicing/invoices/INV2-DEMO/send");
    assertThat(sendRequest.getHeader("Authorization")).isEqualTo("Bearer sandbox-token");
    assertThat(server.getRequestCount()).isEqualTo(3);
  }

  @Test
  void doesNotExposeProviderResponseBodyOnFailure() {
    server.enqueue(json(200, "{\"access_token\":\"sandbox-token\",\"expires_in\":3600}"));
    server.enqueue(json(422, "{\"secret\":\"provider detail\"}"));

    assertThatThrownBy(() -> client().createDraft(proposal(), "buyer@example.test"))
        .isInstanceOf(ContractModeException.class)
        .hasMessage("PayPal returned HTTP status 422")
        .hasMessageNotContaining("provider detail");
  }

  private PayPalInvoiceClient client() {
    return new PayPalInvoiceClient(
        WebClient.builder(),
        new ObjectMapper(),
        new PayPalInvoiceProperties(
            true,
            server.url("/").toString(),
            "client-id",
            "client-secret",
            "webhook-id",
            Duration.ofSeconds(2)));
  }

  private static ContractProposalView proposal() {
    return new ContractProposalView(
        9,
        3,
        "Backend API delivery",
        "Build and document the API.",
        "USD",
        new BigDecimal("1000.00"),
        ContractProposalStatus.DRAFT,
        "NVIDIA_NEBIUS",
        "nvidia/test",
        "contract-v1",
        null,
        null,
        null,
        null,
        OffsetDateTime.now(),
        OffsetDateTime.now(),
        OffsetDateTime.now(),
        List.of(
            new ContractProposalView.Item(
                1,
                1,
                "Backend API",
                "Implement endpoints.",
                new BigDecimal("700.00"),
                "Requested API work."),
            new ContractProposalView.Item(
                2,
                2,
                "Handover",
                "Document the service.",
                new BigDecimal("300.00"),
                "Requested maintainability.")));
  }

  private static MockResponse json(int status, String body) {
    return new MockResponse()
        .setResponseCode(status)
        .setHeader("Content-Type", "application/json")
        .setBody(body);
  }

  @Test
  void refusesLivePayPalEndpointsEvenWhenCredentialsArePresent() {
    PayPalInvoiceProperties properties =
        new PayPalInvoiceProperties(
            true,
            "https://api-m.paypal.com",
            "client-id",
            "client-secret",
            "webhook-id",
            Duration.ofSeconds(2));

    assertThat(properties.configured()).isFalse();
    assertThat(properties.sandbox()).isFalse();
  }
}
