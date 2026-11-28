package com.ankit.joblens.contracting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ankit.joblens.lifecycle.ApplicationLifecycleService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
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
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(
    properties = {
      "joblens.contract-mode.enabled=true",
      "joblens.contract-mode.ai-api-key=test-key",
      "joblens.contract-mode.ai-model=nvidia/test-model",
      "joblens.contract-mode.paypal.enabled=true",
      "joblens.contract-mode.paypal.client-id=test-client",
      "joblens.contract-mode.paypal.client-secret=test-secret",
      "joblens.contract-mode.paypal.webhook-id=test-webhook"
    },
    classes = {
      com.ankit.joblens.JoblensApplication.class,
      ContractModeIntegrationTests.Fakes.class
    })
@Testcontainers
class ContractModeIntegrationTests {
  @Container
  static final PostgreSQLContainer POSTGRES =
      new PostgreSQLContainer("postgres:17-alpine")
          .withDatabaseName("joblens_contract_test")
          .withUsername("joblens")
          .withPassword("joblens-test");

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
  }

  @Autowired private JdbcTemplate jdbc;
  @Autowired private ApplicationLifecycleService applications;
  @Autowired private ContractModeService contracts;
  @Autowired private ObjectMapper objectMapper;

  private long candidateProfileId;
  private long applicationId;

  @BeforeEach
  void createContractOpportunity() {
    jdbc.update("DELETE FROM contract_payment_event");
    jdbc.update("DELETE FROM contract_proposal_item");
    jdbc.update("DELETE FROM contract_proposal");
    jdbc.update("DELETE FROM job_application");
    jdbc.update("DELETE FROM normalized_job");
    jdbc.update("DELETE FROM raw_job_posting");
    jdbc.update("DELETE FROM source_fetch_run");
    jdbc.update("DELETE FROM search_profile WHERE profile_id='CONTRACT-TEST'");

    long instanceId = jdbc.queryForObject("SELECT nextval('batch_job_instance_seq')", Long.class);
    long executionId = jdbc.queryForObject("SELECT nextval('batch_job_execution_seq')", Long.class);
    jdbc.update(
        "INSERT INTO batch_job_instance(job_instance_id, version, job_name, job_key) VALUES (?, 0, ?, ?)",
        instanceId,
        "contract-test-" + instanceId,
        String.format("%032d", instanceId));
    jdbc.update(
        """
        INSERT INTO batch_job_execution(
            job_execution_id, version, job_instance_id, create_time, status, last_updated)
        VALUES (?, 0, ?, CURRENT_TIMESTAMP, 'COMPLETED', CURRENT_TIMESTAMP)
        """,
        executionId,
        instanceId);
    jdbc.update(
        """
        INSERT INTO search_profile(
            profile_id, source, source_key, keywords, location,
            include_skills, exclude_skills, employment_type, active)
        VALUES ('CONTRACT-TEST', 'ADZUNA', 'sg', 'backend contractor', 'Remote',
                '', '', 'CONTRACT', true)
        """);
    long fetchRunId =
        jdbc.queryForObject(
            """
            INSERT INTO source_fetch_run(
                source, search_profile_id, status, completed_at, pages_fetched,
                records_received, next_page, job_instance_id, job_execution_id)
            VALUES ('ADZUNA', 'CONTRACT-TEST', 'COMPLETED', CURRENT_TIMESTAMP, 1, 1, 2, ?, ?)
            RETURNING id
            """,
            Long.class,
            instanceId,
            executionId);
    long rawId =
        jdbc.queryForObject(
            """
            INSERT INTO raw_job_posting(
                source, external_job_id, search_profile_id, source_fetch_run_id,
                source_url, payload_hash, raw_payload_json, job_execution_id, processing_status)
            VALUES ('ADZUNA', ?, 'CONTRACT-TEST', ?, ?, ?, CAST(? AS JSONB), ?, 'NORMALIZED')
            RETURNING id
            """,
            Long.class,
            "CONTRACT-" + executionId,
            fetchRunId,
            "https://example.test/contracts/backend",
            "b".repeat(64),
            "{\"title\":\"Backend contractor\"}",
            executionId);
    long normalizedJobId =
        jdbc.queryForObject(
            """
            INSERT INTO normalized_job(
                raw_job_posting_id, source, external_job_id, title, company, location,
                description_text, employment_type, source_url, normalized_content_hash)
            VALUES (?, 'ADZUNA', ?, 'Backend contractor', 'Example Studio', 'Remote',
                    'Build a Java API and provide deployment documentation.', 'CONTRACT',
                    'https://example.test/contracts/backend', ?)
            RETURNING id
            """,
            Long.class,
            rawId,
            "CONTRACT-" + executionId,
            "c".repeat(64));
    candidateProfileId =
        jdbc.queryForObject("SELECT id FROM candidate_profile WHERE name='default'", Long.class);
    applicationId =
        applications.create(
            normalizedJobId,
            candidateProfileId,
            LocalDate.of(2030, 1, 1),
            "Potential freelance engagement");
  }

  @Test
  void keepsProposalReviewAndPayPalActionsSeparateAndAppliesVerifiedEventsIdempotently()
      throws Exception {
    ContractProposalView proposal =
        contracts.createDraft(
            applicationId,
            candidateProfileId,
            new CreateContractProposalRequest(new BigDecimal("1000.00"), "usd"));

    assertThat(proposal.status()).isEqualTo(ContractProposalStatus.DRAFT);
    assertThat(proposal.items())
        .extracting(ContractProposalView.Item::amount)
        .containsExactly(new BigDecimal("700.00"), new BigDecimal("300.00"));
    assertThat(proposal.items())
        .extracting(ContractProposalView.Item::evidence)
        .allMatch(evidence -> evidence.contains("opportunity"));
    assertThat(proposal.reviewedAt()).isNull();
    assertThatThrownBy(
            () ->
                contracts.createPayPalInvoice(
                    proposal.id(),
                    candidateProfileId,
                    new CreatePayPalInvoiceRequest("buyer@example.test")))
        .isInstanceOf(ContractModeException.class)
        .hasMessageContaining("reviewed proposal");

    ContractProposalView reviewed =
        contracts.updateDraft(
            proposal.id(),
            candidateProfileId,
            new UpdateContractProposalRequest(
                "Reviewed backend delivery",
                "Reviewed scope and deliverables.",
                List.of(
                    new UpdateContractProposalRequest.Item(
                        proposal.items().get(0).id(),
                        "API implementation",
                        "Build the reviewed endpoints.",
                        new BigDecimal("650.00")),
                    new UpdateContractProposalRequest.Item(
                        proposal.items().get(1).id(),
                        "Documentation",
                        "Provide reviewed handover notes.",
                        new BigDecimal("350.00")))));
    assertThat(reviewed.title()).isEqualTo("Reviewed backend delivery");
    assertThat(reviewed.reviewedAt()).isNotNull();
    assertThat(reviewed.items())
        .extracting(ContractProposalView.Item::amount)
        .containsExactly(new BigDecimal("650.00"), new BigDecimal("350.00"));

    ContractProposalView invoice =
        contracts.createPayPalInvoice(
            proposal.id(),
            candidateProfileId,
            new CreatePayPalInvoiceRequest("buyer@example.test"));
    assertThat(invoice.status()).isEqualTo(ContractProposalStatus.INVOICE_CREATED);
    assertThat(invoice.paypalInvoiceId()).isEqualTo("INV2-TEST");

    ContractProposalView sent = contracts.sendPayPalInvoice(proposal.id(), candidateProfileId);
    assertThat(sent.status()).isEqualTo(ContractProposalStatus.SENT);

    String payload =
        """
        {"id":"WH-PAID-1","event_type":"INVOICING.INVOICE.PAID",
         "create_time":"2030-01-05T10:15:30Z","resource":{"id":"INV2-TEST"}}
        """;
    var event = objectMapper.readTree(payload);
    PayPalWebhookRequest webhook =
        new PayPalWebhookRequest("transmission", "time", "cert", "algo", "signature", event);

    assertThat(contracts.processWebhook(webhook, payload)).containsEntry("duplicate", false);
    assertThat(contracts.processWebhook(webhook, payload)).containsEntry("duplicate", true);
    assertThat(contracts.list(candidateProfileId).getFirst().status())
        .isEqualTo(ContractProposalStatus.PAID);

    String lateSentPayload =
        """
        {"id":"WH-SENT-LATE","event_type":"INVOICING.INVOICE.SENT",
         "create_time":"2030-01-05T10:16:30Z","resource":{"id":"INV2-TEST"}}
        """;
    contracts.processWebhook(
        new PayPalWebhookRequest(
            "transmission",
            "time",
            "cert",
            "algo",
            "signature",
            objectMapper.readTree(lateSentPayload)),
        lateSentPayload);
    assertThat(contracts.list(candidateProfileId).getFirst().status())
        .isEqualTo(ContractProposalStatus.PAID);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM contract_payment_event", Integer.class))
        .isEqualTo(2);
  }

  @Test
  void rejectsMismatchedReviewedAmountsBeforeAnyPayPalAction() {
    ContractProposalView proposal =
        contracts.createDraft(
            applicationId,
            candidateProfileId,
            new CreateContractProposalRequest(new BigDecimal("1000.00"), "USD"));

    assertThatThrownBy(
            () ->
                contracts.updateDraft(
                    proposal.id(),
                    candidateProfileId,
                    new UpdateContractProposalRequest(
                        proposal.title(),
                        proposal.summary(),
                        List.of(
                            new UpdateContractProposalRequest.Item(
                                proposal.items().get(0).id(), "One", "One", new BigDecimal("1.00")),
                            new UpdateContractProposalRequest.Item(
                                proposal.items().get(1).id(),
                                "Two",
                                "Two",
                                new BigDecimal("1.00"))))))
        .isInstanceOf(ContractModeException.class)
        .hasMessageContaining("must add up");
  }

  @TestConfiguration
  static class Fakes {
    @Bean
    @Primary
    ContractProposalGenerator testContractProposalGenerator() {
      return opportunity ->
          new GeneratedContractProposal(
              "Backend API delivery",
              "Build and document the requested API.",
              List.of(
                  new GeneratedContractProposal.Item(
                      "Implementation",
                      "Build the requested endpoints.",
                      70,
                      "The opportunity requests a Java API."),
                  new GeneratedContractProposal.Item(
                      "Handover",
                      "Provide deployment documentation.",
                      30,
                      "The opportunity requests deployment documentation.")),
              "nvidia/test-model",
              "contract-test-v1",
              100,
              50);
    }

    @Bean
    @Primary
    ContractInvoiceGateway testContractInvoiceGateway() {
      return new ContractInvoiceGateway() {
        @Override
        public PayPalInvoiceResult createDraft(
            ContractProposalView proposal, String recipientEmail) {
          return new PayPalInvoiceResult(
              "INV2-TEST", "DRAFT", "https://sandbox.paypal.test/invoice/INV2-TEST");
        }

        @Override
        public PayPalInvoiceResult send(String invoiceId) {
          return new PayPalInvoiceResult(
              invoiceId, "SENT", "https://sandbox.paypal.test/invoice/INV2-TEST");
        }

        @Override
        public boolean verifyWebhook(PayPalWebhookRequest request) {
          return true;
        }
      };
    }
  }
}
