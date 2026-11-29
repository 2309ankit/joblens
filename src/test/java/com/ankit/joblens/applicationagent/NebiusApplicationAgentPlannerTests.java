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

class NebiusApplicationAgentPlannerTests {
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
  void sendsBoundedStructuredFactsAndReturnsValidatedActions() throws Exception {
    server.enqueue(
        completion(
            """
            {"status":"NEEDS_USER","actions":[{"type":"SELECT","fieldId":"work-mode","value":"Hybrid","reason":"The confirmed preference is hybrid","confidence":1.0},{"type":"REQUEST_USER","fieldId":"email","value":"","reason":"Email is not present in the confirmed profile","confidence":1.0}],"warnings":[]}
            """,
            410,
            88));

    ApplicationAgentPlan plan = planner().plan(request(), candidate());

    assertThat(plan.status()).isEqualTo(ApplicationAgentPlan.Status.NEEDS_USER);
    assertThat(plan.actions()).hasSize(2);
    assertThat(plan.actions().getFirst().type()).isEqualTo(ApplicationAgentAction.Type.SELECT);
    assertThat(plan.inputTokens()).isEqualTo(410);
    assertThat(plan.outputTokens()).isEqualTo(88);

    var recorded = server.takeRequest();
    String body = recorded.getBody().readUtf8();
    assertThat(recorded.getPath()).isEqualTo("/v1/chat/completions");
    assertThat(recorded.getHeader("Authorization")).isEqualTo("Bearer test-key");
    assertThat(body)
        .contains(
            "application-form-test-v1",
            "Backend Engineer",
            "Java",
            "work-mode",
            "Hybrid",
            "enable_thinking")
        .doesNotContain("resume bytes", "salary.desired.min");
  }

  @Test
  void convertsAnAttemptToFillAProtectedQuestionIntoUserReview() {
    server.enqueue(
        completion(
            """
            {"status":"READY","actions":[{"type":"SET_TEXT","fieldId":"visa","value":"Yes","reason":"Guessed","confidence":0.9}],"warnings":[]}
            """,
            100,
            30));
    ApplicationAgentPlanRequest request =
        new ApplicationAgentPlanRequest(
            "https://example.test/apply",
            "Apply",
            "Backend role",
            List.of(
                new ApplicationFormField(
                    "visa", "Will you require visa sponsorship?", "text", true, false, List.of())));

    ApplicationAgentPlan plan = planner().plan(request, candidate());

    assertThat(plan.status()).isEqualTo(ApplicationAgentPlan.Status.NEEDS_USER);
    assertThat(plan.actions())
        .containsExactly(
            new ApplicationAgentAction(
                ApplicationAgentAction.Type.REQUEST_USER,
                "visa",
                "",
                "Review required for protected or unconfirmed personal question: Will you require visa sponsorship?",
                1.0));
  }

  @Test
  void convertsAnAttemptToAcceptConsentIntoUserReview() {
    server.enqueue(
        completion(
            """
            {"status":"READY","actions":[{"type":"CHECK","fieldId":"consent","value":"true","reason":"Guessed","confidence":0.9}],"warnings":[]}
            """,
            100,
            30));
    ApplicationAgentPlanRequest request =
        new ApplicationAgentPlanRequest(
            "https://example.test/apply",
            "Apply",
            "Backend role",
            List.of(
                new ApplicationFormField(
                    "consent",
                    "I consent and certify that this application is accurate",
                    "checkbox",
                    true,
                    false,
                    List.of())));

    ApplicationAgentPlan plan = planner().plan(request, candidate());

    assertThat(plan.status()).isEqualTo(ApplicationAgentPlan.Status.NEEDS_USER);
    assertThat(plan.actions().getFirst().type())
        .isEqualTo(ApplicationAgentAction.Type.REQUEST_USER);
    assertThat(plan.actions().getFirst().value()).isEmpty();
    assertThat(plan.actions().getFirst().reason()).doesNotContain("Guessed");
  }

  @Test
  void keepsSafeActionsWhenAProtectedSalaryActionRequiresUserReview() {
    server.enqueue(
        completion(
            """
            {"status":"READY","actions":[{"type":"SELECT","fieldId":"work-mode","value":"Hybrid","reason":"Confirmed candidate fact","confidence":1.0},{"type":"SET_TEXT","fieldId":"salary","value":"8000","reason":"Profile preference","confidence":0.9}],"warnings":[]}
            """,
            100,
            30));
    ApplicationAgentPlanRequest request =
        new ApplicationAgentPlanRequest(
            "https://apply.workable.com/example/apply/",
            "Apply",
            "Backend role",
            List.of(
                new ApplicationFormField(
                    "work-mode",
                    "Preferred working model",
                    "select",
                    true,
                    false,
                    List.of("On-site", "Hybrid", "Remote")),
                new ApplicationFormField(
                    "salary", "Current Salary", "text", true, false, List.of())));

    ApplicationAgentPlan plan = planner().plan(request, candidate());

    assertThat(plan.status()).isEqualTo(ApplicationAgentPlan.Status.NEEDS_USER);
    assertThat(plan.actions()).hasSize(2);
    assertThat(plan.actions().getFirst().type()).isEqualTo(ApplicationAgentAction.Type.SELECT);
    assertThat(plan.actions().get(1).type()).isEqualTo(ApplicationAgentAction.Type.REQUEST_USER);
    assertThat(plan.actions().get(1).value()).isEmpty();
  }

  @Test
  void convertsUnconfirmedContactDetailsIntoUserReview() {
    server.enqueue(
        completion(
            """
            {"status":"READY","actions":[{"type":"SET_TEXT","fieldId":"email","value":"invented@example.test","reason":"Guessed","confidence":0.9}],"warnings":[]}
            """,
            100,
            30));

    ApplicationAgentPlan plan = planner().plan(request(), candidate());

    assertThat(plan.status()).isEqualTo(ApplicationAgentPlan.Status.NEEDS_USER);
    assertThat(plan.actions().getFirst().type())
        .isEqualTo(ApplicationAgentAction.Type.REQUEST_USER);
    assertThat(plan.actions().getFirst().value()).isEmpty();
    assertThat(plan.actions().getFirst().reason()).doesNotContain("invented", "Guessed");
  }

  @Test
  void rejectsUnknownFieldReferencesAndExcessiveInputBeforeBrowserActions() {
    server.enqueue(
        completion(
            """
            {"status":"READY","actions":[{"type":"SET_TEXT","fieldId":"not-supplied","value":"value","reason":"Invalid","confidence":1.0}],"warnings":[]}
            """,
            100,
            30));

    assertThatThrownBy(() -> planner().plan(request(), candidate()))
        .isInstanceOf(ApplicationAgentException.class)
        .hasMessageContaining("unknown field");

    ApplicationAgentPlanRequest tooManyFields =
        new ApplicationAgentPlanRequest(
            "https://example.test/apply",
            "Apply",
            "Job",
            List.of(
                textField("one"),
                textField("two"),
                textField("three"),
                textField("four"),
                textField("five")));
    assertThatThrownBy(() -> planner().plan(tooManyFields, candidate()))
        .isInstanceOf(ApplicationAgentException.class)
        .hasMessageContaining("more fields");

    ApplicationAgentPlanRequest oversizedIdentifier =
        new ApplicationAgentPlanRequest(
            "https://example.test/apply", "Apply", "Job", List.of(textField("x".repeat(201))));
    assertThatThrownBy(() -> planner().plan(oversizedIdentifier, candidate()))
        .isInstanceOf(ApplicationAgentException.class)
        .hasMessageContaining("unique identifier");
  }

  @Test
  void failsClosedWhenTheFeatureIsNotConfigured() {
    ApplicationAgentProperties disabled =
        new ApplicationAgentProperties(
            false,
            false,
            server.url("/v1").toString(),
            "",
            "",
            Duration.ofSeconds(2),
            900,
            4,
            4,
            1000,
            "application-form-test-v1");
    ApplicationAgentPlanner planner =
        new NebiusApplicationAgentPlanner(WebClient.builder(), new ObjectMapper(), disabled);

    assertThatThrownBy(() -> planner.plan(request(), candidate()))
        .isInstanceOf(ApplicationAgentException.class)
        .hasMessage("The JobLens application agent is not configured");
  }

  private NebiusApplicationAgentPlanner planner() {
    ApplicationAgentProperties properties =
        new ApplicationAgentProperties(
            true,
            false,
            server.url("/v1").toString(),
            "test-key",
            "nvidia/test-model",
            Duration.ofSeconds(2),
            900,
            4,
            4,
            1000,
            "application-form-test-v1");
    return new NebiusApplicationAgentPlanner(WebClient.builder(), new ObjectMapper(), properties);
  }

  private static ApplicationAgentPlanRequest request() {
    return new ApplicationAgentPlanRequest(
        "https://example.test/apply",
        "Backend Engineer application",
        "Build backend services with Java. ".repeat(80),
        List.of(
            new ApplicationFormField("email", "Email", "email", true, false, List.of()),
            new ApplicationFormField(
                "work-mode",
                "Preferred working model",
                "select",
                true,
                false,
                List.of("On-site", "Hybrid", "Remote"))));
  }

  private static CandidateProfileConfig candidate() {
    return new CandidateProfileConfig(
        7,
        "Singapore",
        List.of(new CandidateProfileConfig.LocationPreference("sg", "Singapore")),
        Set.of("Backend Engineer"),
        Set.of("financial services"),
        Map.of(
            1L, new CandidateProfileConfig.CandidateSkill("Java", "PRODUCTION", 1),
            2L, new CandidateProfileConfig.CandidateSkill("Go", "SUGGESTED", 0.5)),
        Map.of(
            "employment.preference", "PERMANENT",
            "work.preference", "HYBRID",
            "salary.desired.min", "8000"));
  }

  private static ApplicationFormField textField(String id) {
    return new ApplicationFormField(id, id, "text", false, false, List.of());
  }

  private static MockResponse json(int status, String body) {
    return new MockResponse()
        .setResponseCode(status)
        .setHeader("Content-Type", "application/json")
        .setBody(body);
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
      return json(200, body);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }
}
