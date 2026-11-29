package com.ankit.joblens.applicationagent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ankit.joblens.intelligence.CandidateProfileConfig;
import com.ankit.joblens.intelligence.CandidateProfileService;
import com.ankit.joblens.workspace.WorkspaceCandidateProfileService;
import com.ankit.joblens.workspace.WorkspaceContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ApplicationAgentCoverLetterControllerTests {
  private static final UUID WORKSPACE_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
  private static final UUID COVER_LETTER_ID =
      UUID.fromString("22222222-2222-2222-2222-222222222222");

  private MockMvc mvc;

  @BeforeEach
  void setUp() {
    WorkspaceContext workspaceContext =
        new WorkspaceContext(null, false) {
          @Override
          public UUID resolve(HttpServletRequest request, HttpServletResponse response) {
            return WORKSPACE_ID;
          }
        };
    WorkspaceCandidateProfileService workspaceProfiles =
        new WorkspaceCandidateProfileService(null) {
          @Override
          public long requireCandidateProfile(UUID workspaceId) {
            assertThat(workspaceId).isEqualTo(WORKSPACE_ID);
            return 41;
          }
        };
    CandidateProfileService candidateProfiles =
        new CandidateProfileService(null) {
          @Override
          public CandidateProfileConfig load(long profileId) {
            return candidate();
          }
        };
    CoverLetterService coverLetters =
        new CoverLetterService(null, null, null, null, null) {
          @Override
          public CoverLetterView create(
              UUID workspaceId,
              CandidateProfileConfig candidateProfile,
              CoverLetterRequest request) {
            assertThat(workspaceId).isEqualTo(WORKSPACE_ID);
            assertThat(request.jobText()).contains("Java services");
            return view();
          }

          @Override
          public CoverLetterPdf pdf(UUID workspaceId, UUID id) {
            assertThat(workspaceId).isEqualTo(WORKSPACE_ID);
            assertThat(id).isEqualTo(COVER_LETTER_ID);
            return new CoverLetterPdf(
                "backend-cover-letter.pdf", "%PDF-1.4 test".getBytes(StandardCharsets.US_ASCII));
          }
        };
    mvc =
        MockMvcBuilders.standaloneSetup(
                new ApplicationAgentController(
                    null, workspaceContext, workspaceProfiles, candidateProfiles, coverLetters))
            .setControllerAdvice(new ApplicationAgentExceptionHandler())
            .build();
  }

  @Test
  void createsCoverLetterAgainstResolvedWorkspace() throws Exception {
    mvc.perform(
            post("/api/application-agent/cover-letters")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"pageUrl":"https://example.test/jobs/backend","pageTitle":"Backend Engineer","jobText":"Build Java services for reliable customer workflows and documented operational needs."}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(COVER_LETTER_ID.toString()))
        .andExpect(jsonPath("$.cached").value(false))
        .andExpect(jsonPath("$.paragraphs[0].candidateEvidence[0]").value("Java"));
  }

  @Test
  void downloadsOwnedPdfWithPrivateAttachmentHeaders() throws Exception {
    mvc.perform(get("/api/application-agent/cover-letters/{id}/pdf", COVER_LETTER_ID))
        .andExpect(status().isOk())
        .andExpect(content().contentType(MediaType.APPLICATION_PDF))
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "private, no-store"))
        .andExpect(
            header()
                .string(
                    HttpHeaders.CONTENT_DISPOSITION,
                    "attachment; filename=\"backend-cover-letter.pdf\""))
        .andExpect(content().bytes("%PDF-1.4 test".getBytes(StandardCharsets.US_ASCII)));
  }

  private static CandidateProfileConfig candidate() {
    return new CandidateProfileConfig(
        41, "Singapore", List.of(), Set.of("Backend Engineer"), Set.of(), Map.of(), Map.of());
  }

  private static CoverLetterView view() {
    return new CoverLetterView(
        COVER_LETTER_ID,
        false,
        "Backend Engineer",
        "Example Labs",
        "Application for Backend Engineer",
        "Dear Hiring Team,",
        List.of(
            new GeneratedCoverLetter.Paragraph(
                "I bring confirmed Java alignment to this role.",
                List.of("Java"),
                List.of("Java services"))),
        "Sincerely,",
        "backend-cover-letter.pdf",
        "/api/application-agent/cover-letters/" + COVER_LETTER_ID + "/pdf",
        "nvidia/test-model",
        "application-cover-letter-v1",
        100,
        50);
  }
}
