package com.ankit.joblens.applicationagent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ankit.joblens.intelligence.CandidateProfileConfig;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;
import tools.jackson.databind.ObjectMapper;

class NebiusCoverLetterGeneratorTests {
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
  void sendsOnlyStructuredFactsAndAcceptsExactEvidence() throws Exception {
    server.enqueue(completion(validContent(), 520, 180));

    GeneratedCoverLetter result = generator().generate(input(), candidate());

    assertThat(result.jobTitle()).isEqualTo("Backend Engineer");
    assertThat(result.company()).isEqualTo("Example Labs");
    assertThat(result.paragraphs()).hasSize(2);
    assertThat(result.inputTokens()).isEqualTo(520);
    String requestBody = server.takeRequest().getBody().readUtf8();
    String userInput =
        new ObjectMapper()
            .readTree(requestBody)
            .path("messages")
            .path(1)
            .path("content")
            .stringValue();
    assertThat(userInput)
        .contains("Backend Engineer", "Java", "Singapore", "application-cover-letter-v1")
        .doesNotContain("salary", "resume bytes", "candidate name");
  }

  @Test
  void rejectsCandidateOrJobEvidenceThatWasNotSupplied() {
    server.enqueue(
        completion(
            validContent()
                .replace("\"Java\"", "\"Kubernetes\"")
                .replaceFirst("Build Java services", "Led a global transformation"),
            200,
            100));

    assertThatThrownBy(() -> generator().generate(input(), candidate()))
        .isInstanceOf(ApplicationAgentException.class)
        .hasMessageContaining("unknown candidate fact");
  }

  @Test
  void remainsDisabledWhenOnlyFinishFormIsEnabled() {
    ApplicationAgentProperties properties = properties(false);
    NebiusCoverLetterGenerator generator =
        new NebiusCoverLetterGenerator(WebClient.builder(), new ObjectMapper(), properties);

    assertThat(properties.formPlannerConfigured()).isTrue();
    assertThat(properties.coverLetterConfigured()).isFalse();
    assertThatThrownBy(() -> generator.generate(input(), candidate()))
        .isInstanceOf(ApplicationAgentException.class)
        .hasMessage("The JobLens cover-letter assistant is not configured");
    assertThat(server.getRequestCount()).isZero();
  }

  private NebiusCoverLetterGenerator generator() {
    return new NebiusCoverLetterGenerator(
        WebClient.builder(), new ObjectMapper(), properties(true));
  }

  private ApplicationAgentProperties properties(boolean coverLetterEnabled) {
    return new ApplicationAgentProperties(
        true,
        coverLetterEnabled,
        server.url("/v1").toString(),
        "test-key",
        "nvidia/test-model",
        Duration.ofSeconds(2),
        900,
        80,
        20,
        12000,
        "application-form-test-v1");
  }

  private static CoverLetterInput input() {
    return new CoverLetterInput(
        "https://example.test/jobs/backend",
        "Backend Engineer at Example Labs",
        "Example Labs seeks a Backend Engineer. Build Java services for reliable customer workflows. "
            .repeat(4));
  }

  private static CandidateProfileConfig candidate() {
    return new CandidateProfileConfig(
        7,
        "Singapore",
        List.of(),
        Set.of("Backend Engineer"),
        Set.of("technology"),
        Map.of(1L, new CandidateProfileConfig.CandidateSkill("Java", "PRODUCTION", 1)),
        Map.of());
  }

  private static String validContent() {
    return """
        {"jobTitle":"Backend Engineer","company":"Example Labs","subject":"Application for Backend Engineer","paragraphs":[
          {"text":"I am applying for the Backend Engineer role and can bring confirmed Java capability to the reliable service work described by your team.","candidateEvidence":["Backend Engineer","Java"],"jobEvidence":["Build Java services"]},
          {"text":"My confirmed location in Singapore and backend focus align with the role, and I would welcome a discussion about supporting reliable customer workflows.","candidateEvidence":["Singapore","Backend Engineer"],"jobEvidence":["reliable customer workflows"]}
        ]}
        """;
  }

  private static MockResponse completion(String content, int inputTokens, int outputTokens) {
    try {
      String body =
          new ObjectMapper()
              .writeValueAsString(
                  Map.of(
                      "choices",
                      List.of(Map.of("message", Map.of("content", content.strip()))),
                      "usage",
                      Map.of(
                          "prompt_tokens", inputTokens,
                          "completion_tokens", outputTokens)));
      return new MockResponse()
          .setResponseCode(200)
          .setHeader("Content-Type", "application/json")
          .setBody(body);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }
}
