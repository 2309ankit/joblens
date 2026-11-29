package com.ankit.joblens.applicationagent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ankit.joblens.intelligence.CandidateProfileConfig;
import com.ankit.joblens.intelligence.CandidateProfileService;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(
    properties = {
      "joblens.application-agent.enabled=true",
      "joblens.application-agent.cover-letter-enabled=true",
      "joblens.application-agent.api-key=test-key",
      "joblens.application-agent.model=nvidia/test-model"
    },
    classes = {com.ankit.joblens.JoblensApplication.class, CoverLetterIntegrationTests.Fakes.class})
@Testcontainers
class CoverLetterIntegrationTests {
  @Container
  static final PostgreSQLContainer POSTGRES =
      new PostgreSQLContainer("postgres:17-alpine")
          .withDatabaseName("joblens_cover_letter_test")
          .withUsername("joblens")
          .withPassword("joblens-test");

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
  }

  @Autowired private JdbcTemplate jdbc;
  @Autowired private CoverLetterService coverLetters;
  @Autowired private CoverLetterRepository repository;
  @Autowired private CandidateProfileService profiles;
  @Autowired private AtomicInteger generationCalls;

  private UUID workspaceId;
  private long candidateProfileId;

  @BeforeEach
  void createWorkspaceProfile() {
    generationCalls.set(0);
    jdbc.update("DELETE FROM application_cover_letter");
    jdbc.update("DELETE FROM workspace_candidate_profile");
    jdbc.update("DELETE FROM workspace_profile_version");
    jdbc.update("DELETE FROM workspace");
    workspaceId = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO workspace(id, display_name) VALUES (?, 'Cover Letter Test')", workspaceId);
    long profileVersionId =
        jdbc.queryForObject(
            """
            INSERT INTO workspace_profile_version(
                workspace_id, version, status, summary, target_roles, primary_location, confirmed_at)
            VALUES (?, 1, 'ACTIVE', 'Backend Engineer', ARRAY['Backend Engineer'],
                    'Singapore', CURRENT_TIMESTAMP)
            RETURNING id
            """,
            Long.class,
            workspaceId);
    candidateProfileId =
        jdbc.queryForObject("SELECT id FROM candidate_profile WHERE name='default'", Long.class);
    jdbc.update(
        """
        INSERT INTO workspace_candidate_profile(
            workspace_id, candidate_profile_id, profile_version_id)
        VALUES (?, ?, ?)
        """,
        workspaceId,
        candidateProfileId,
        profileVersionId);
  }

  @Test
  void cachesOneGenerationAndEnforcesWorkspacePdfOwnership() {
    CandidateProfileConfig candidate = profiles.load(candidateProfileId);
    CoverLetterRequest request =
        new CoverLetterRequest(
            "https://example.test/jobs/backend?tracking=private",
            "Backend Engineer at Example Labs",
            "Example Labs seeks a Backend Engineer. Build Java services for reliable customer workflows. "
                .repeat(4));

    CoverLetterView first = coverLetters.create(workspaceId, candidate, request);
    CoverLetterView second = coverLetters.create(workspaceId, candidate, request);
    CoverLetterPdf pdf = coverLetters.pdf(workspaceId, first.id());

    assertThat(first.cached()).isFalse();
    assertThat(second.cached()).isTrue();
    assertThat(second.id()).isEqualTo(first.id());
    assertThat(generationCalls).hasValue(1);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM application_cover_letter", Integer.class))
        .isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT source_url FROM application_cover_letter WHERE id=?",
                String.class,
                first.id()))
        .isEqualTo("https://example.test/jobs/backend");
    assertThat(pdf.content())
        .startsWith("%PDF-1.4".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    assertThatThrownBy(() -> coverLetters.pdf(UUID.randomUUID(), first.id()))
        .isInstanceOf(ApplicationAgentException.class)
        .hasMessageContaining("not found");
  }

  @Test
  void activeCacheReservationRejectsAConcurrentDuplicate() {
    String cacheKey = "a".repeat(64);
    boolean first =
        repository.reserve(
            UUID.randomUUID(),
            workspaceId,
            candidateProfileId,
            cacheKey,
            "https://example.test/jobs/backend",
            "Backend Engineer",
            "b".repeat(64),
            "nvidia/test-model",
            NebiusCoverLetterGenerator.PROMPT_VERSION);
    boolean duplicate =
        repository.reserve(
            UUID.randomUUID(),
            workspaceId,
            candidateProfileId,
            cacheKey,
            "https://example.test/jobs/backend",
            "Backend Engineer",
            "b".repeat(64),
            "nvidia/test-model",
            NebiusCoverLetterGenerator.PROMPT_VERSION);

    assertThat(first).isTrue();
    assertThat(duplicate).isFalse();
    assertThat(jdbc.queryForObject("SELECT count(*) FROM application_cover_letter", Integer.class))
        .isEqualTo(1);
  }

  @TestConfiguration
  static class Fakes {
    @Bean
    AtomicInteger coverLetterGenerationCalls() {
      return new AtomicInteger();
    }

    @Bean
    @Primary
    CoverLetterGenerator testCoverLetterGenerator(AtomicInteger calls) {
      return new CoverLetterGenerator() {
        @Override
        public String promptVersion() {
          return NebiusCoverLetterGenerator.PROMPT_VERSION;
        }

        @Override
        public GeneratedCoverLetter generate(
            CoverLetterInput input, CandidateProfileConfig candidateProfile) {
          calls.incrementAndGet();
          return new GeneratedCoverLetter(
              "Backend Engineer",
              "Example Labs",
              "Application for Backend Engineer",
              List.of(
                  new GeneratedCoverLetter.Paragraph(
                      "I am applying for the Backend Engineer role and bring confirmed Java alignment to the reliable service work described by your team.",
                      List.of("Backend Engineer", "Java"),
                      List.of("Build Java services")),
                  new GeneratedCoverLetter.Paragraph(
                      "My confirmed background aligns with the stated backend needs, and I welcome a discussion about supporting reliable customer workflows.",
                      List.of("Backend Engineer"),
                      List.of("reliable customer workflows"))),
              "nvidia/test-model",
              NebiusCoverLetterGenerator.PROMPT_VERSION,
              400,
              150);
        }
      };
    }
  }
}
