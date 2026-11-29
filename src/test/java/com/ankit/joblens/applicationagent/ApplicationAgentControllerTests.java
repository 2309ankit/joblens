package com.ankit.joblens.applicationagent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ankit.joblens.intelligence.CandidateProfileConfig;
import com.ankit.joblens.intelligence.CandidateProfileService;
import com.ankit.joblens.workspace.WorkspaceCandidateProfileService;
import com.ankit.joblens.workspace.WorkspaceContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ApplicationAgentControllerTests {
  private RecordingPlanner planner;
  private MockMvc mvc;

  @BeforeEach
  void setUp() {
    UUID workspaceId = UUID.randomUUID();
    WorkspaceContext workspaceContext =
        new WorkspaceContext(null, false) {
          @Override
          public UUID resolve(HttpServletRequest request, HttpServletResponse response) {
            return workspaceId;
          }
        };
    WorkspaceCandidateProfileService workspaceProfiles =
        new WorkspaceCandidateProfileService(null) {
          @Override
          public long requireCandidateProfile(UUID resolvedWorkspaceId) {
            assertThat(resolvedWorkspaceId).isEqualTo(workspaceId);
            return 41;
          }
        };
    CandidateProfileService candidateProfiles =
        new CandidateProfileService(null) {
          @Override
          public CandidateProfileConfig load(long profileId) {
            assertThat(profileId).isEqualTo(41);
            return candidate();
          }
        };
    planner = new RecordingPlanner();
    mvc =
        MockMvcBuilders.standaloneSetup(
                new ApplicationAgentController(
                    planner, workspaceContext, workspaceProfiles, candidateProfiles, null))
            .setControllerAdvice(new ApplicationAgentExceptionHandler())
            .build();
  }

  @Test
  void plansAgainstTheResolvedWorkspaceProfile() throws Exception {
    mvc.perform(
            post("/api/application-agent/plan")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "pageUrl":"https://example.test/apply",
                      "pageTitle":"Apply",
                      "jobText":"Backend role",
                      "fields":[{"id":"name","label":"Name","type":"text","required":true,"hasValue":false,"options":[]}]
                    }
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("NEEDS_USER"))
        .andExpect(jsonPath("$.actions[0].type").value("REQUEST_USER"))
        .andExpect(jsonPath("$.promptVersion").value("test-v1"));

    assertThat(planner.lastRequest.fields()).hasSize(1);
    assertThat(planner.lastProfile.id()).isEqualTo(41);
  }

  @Test
  void mapsPlannerFailureToAStableSafeError() throws Exception {
    planner.fail = true;

    mvc.perform(
            post("/api/application-agent/plan")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"pageUrl":"https://example.test","pageTitle":"Apply","jobText":"Role","fields":[{"id":"name","label":"Name","type":"text","required":true,"hasValue":false,"options":[]}]}
                    """))
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.error").value("APPLICATION_AGENT_NOT_CONFIGURED"))
        .andExpect(jsonPath("$.message").value("The application agent is disabled"));
  }

  private static CandidateProfileConfig candidate() {
    return new CandidateProfileConfig(
        41, "Singapore", List.of(), Set.of("Backend Engineer"), Set.of(), Map.of(), Map.of());
  }

  private static final class RecordingPlanner implements ApplicationAgentPlanner {
    private ApplicationAgentPlanRequest lastRequest;
    private CandidateProfileConfig lastProfile;
    private boolean fail;

    @Override
    public ApplicationAgentPlan plan(
        ApplicationAgentPlanRequest request, CandidateProfileConfig candidateProfile) {
      if (fail) {
        throw new ApplicationAgentException(
            ApplicationAgentException.Reason.NOT_CONFIGURED, "The application agent is disabled");
      }
      lastRequest = request;
      lastProfile = candidateProfile;
      return new ApplicationAgentPlan(
          ApplicationAgentPlan.Status.NEEDS_USER,
          List.of(
              new ApplicationAgentAction(
                  ApplicationAgentAction.Type.REQUEST_USER,
                  "name",
                  "",
                  "Name is not in the candidate profile",
                  1)),
          List.of(),
          "test-model",
          "test-v1",
          100,
          20);
    }
  }
}
