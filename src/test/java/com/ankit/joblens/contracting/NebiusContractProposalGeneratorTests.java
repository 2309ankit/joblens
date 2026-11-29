package com.ankit.joblens.contracting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;
import tools.jackson.databind.ObjectMapper;

class NebiusContractProposalGeneratorTests {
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
  void generatesEvidenceBackedDeliverablesWithoutChoosingMoney() throws Exception {
    server.enqueue(
        json(
            200,
            """
            {"choices":[{"message":{"content":"{\\"title\\":\\"Backend API delivery\\",\\"summary\\":\\"Implement and document the requested service.\\",\\"items\\":[{\\"title\\":\\"API implementation\\",\\"description\\":\\"Build the backend endpoints.\\",\\"percentage\\":70,\\"evidence\\":\\"The opportunity requests backend API development.\\"},{\\"title\\":\\"Handover\\",\\"description\\":\\"Document and demonstrate the service.\\",\\"percentage\\":30,\\"evidence\\":\\"The description asks for maintainable delivery.\\"}]}"}}],"usage":{"prompt_tokens":90,"completion_tokens":45}}
            """));

    GeneratedContractProposal result = generator().generate(opportunity());

    assertThat(result.title()).isEqualTo("Backend API delivery");
    assertThat(result.items()).hasSize(2);
    assertThat(result.items())
        .extracting(GeneratedContractProposal.Item::percentage)
        .containsExactly(70, 30);
    assertThat(result.modelId()).isEqualTo("nvidia/test-model");
    assertThat(result.inputTokens()).isEqualTo(90);
    var request = server.takeRequest();
    assertThat(request.getPath()).isEqualTo("/v1/chat/completions");
    assertThat(request.getHeader("Authorization")).isEqualTo("Bearer test-key");
    assertThat(request.getBody().readUtf8())
        .contains("Build a Java and PostgreSQL service", "percentage", "never invent")
        .doesNotContain("1000.00");
  }

  @Test
  void rejectsPercentagesThatDoNotSumToOneHundred() {
    server.enqueue(
        json(
            200,
            """
            {"choices":[{"message":{"content":"{\\"title\\":\\"Delivery\\",\\"summary\\":\\"Summary\\",\\"items\\":[{\\"title\\":\\"One\\",\\"description\\":\\"First\\",\\"percentage\\":60,\\"evidence\\":\\"Evidence\\"},{\\"title\\":\\"Two\\",\\"description\\":\\"Second\\",\\"percentage\\":30,\\"evidence\\":\\"Evidence\\"}]}"}}]}
            """));

    assertThatThrownBy(() -> generator().generate(opportunity()))
        .isInstanceOf(ContractModeException.class)
        .hasMessageContaining("sum to 100");
  }

  private NebiusContractProposalGenerator generator() {
    return new NebiusContractProposalGenerator(
        WebClient.builder(),
        new ObjectMapper(),
        new ContractModeProperties(
            true,
            server.url("/v1").toString(),
            "test-key",
            "nvidia/test-model",
            Duration.ofSeconds(2),
            900,
            "contract-test-v1"));
  }

  private static ContractOpportunity opportunity() {
    return new ContractOpportunity(
        1,
        2,
        "OFFER",
        "Backend contractor",
        "Example",
        "Remote",
        "Build a Java and PostgreSQL service with documented REST endpoints.",
        "CONTRACT",
        "https://example.test/job",
        "Backend engineer",
        "Java, PostgreSQL");
  }

  private static MockResponse json(int status, String body) {
    return new MockResponse()
        .setResponseCode(status)
        .setHeader("Content-Type", "application/json")
        .setBody(body);
  }
}
