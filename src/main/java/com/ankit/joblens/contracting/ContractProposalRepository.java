package com.ankit.joblens.contracting;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

public class ContractProposalRepository {
  private final NamedParameterJdbcTemplate jdbc;

  public ContractProposalRepository(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public ContractOpportunity findOpportunity(long applicationId, long candidateProfileId) {
    List<ContractOpportunity> rows =
        jdbc.query(
            """
            SELECT a.id AS application_id, a.candidate_profile_id, a.status,
                   job.title, job.company, job.location, job.description_text,
                   job.employment_type, job.source_url, candidate.summary,
                   COALESCE((
                       SELECT string_agg(skill.canonical_name, ', ' ORDER BY skill.canonical_name)
                       FROM candidate_skill candidate_skill
                       JOIN skill ON skill.id = candidate_skill.skill_id
                       WHERE candidate_skill.candidate_profile_id = candidate.id
                         AND candidate_skill.status = 'PRODUCTION'
                   ), '') AS candidate_skills
            FROM job_application a
            JOIN normalized_job job ON job.id = a.normalized_job_id
            JOIN candidate_profile candidate ON candidate.id = a.candidate_profile_id
            WHERE a.id = :applicationId AND a.candidate_profile_id = :candidateProfileId
            """,
            Map.of("applicationId", applicationId, "candidateProfileId", candidateProfileId),
            ContractProposalRepository::opportunity);
    return rows.isEmpty() ? null : rows.getFirst();
  }

  public boolean existsForApplication(long applicationId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM contract_proposal WHERE application_id=:applicationId)",
            Map.of("applicationId", applicationId),
            Boolean.class));
  }

  public long insert(
      ContractOpportunity opportunity,
      BigDecimal totalAmount,
      String currencyCode,
      GeneratedContractProposal generated,
      List<ContractProposalView.Item> items) {
    Map<String, Object> parameters = new HashMap<>();
    parameters.put("applicationId", opportunity.applicationId());
    parameters.put("candidateProfileId", opportunity.candidateProfileId());
    parameters.put("title", generated.title());
    parameters.put("summary", generated.summary());
    parameters.put("currencyCode", currencyCode);
    parameters.put("totalAmount", totalAmount);
    parameters.put("modelId", generated.modelId());
    parameters.put("promptVersion", generated.promptVersion());
    parameters.put("inputTokens", generated.inputTokens());
    parameters.put("outputTokens", generated.outputTokens());
    Long id =
        jdbc.queryForObject(
            """
            INSERT INTO contract_proposal(
                application_id, candidate_profile_id, title, summary, currency_code,
                total_amount, status, generation_source, model_id, prompt_version,
                input_tokens, output_tokens)
            VALUES (:applicationId, :candidateProfileId, :title, :summary, :currencyCode,
                    :totalAmount, 'DRAFT', 'NVIDIA_NEBIUS', :modelId, :promptVersion,
                    :inputTokens, :outputTokens)
            RETURNING id
            """,
            parameters,
            Long.class);
    if (id == null) {
      throw new IllegalStateException("Contract proposal insert did not return an ID");
    }
    insertItems(id, items);
    return id;
  }

  public ContractProposalView findByApplication(long applicationId, long candidateProfileId) {
    List<ContractProposalView> rows =
        jdbc.query(
            proposalSelect()
                + " WHERE proposal.application_id=:applicationId"
                + " AND proposal.candidate_profile_id=:candidateProfileId",
            Map.of("applicationId", applicationId, "candidateProfileId", candidateProfileId),
            this::proposal);
    return rows.isEmpty() ? null : rows.getFirst();
  }

  public List<ContractProposalView> listByCandidate(long candidateProfileId) {
    return jdbc.query(
        proposalSelect()
            + " WHERE proposal.candidate_profile_id=:candidateProfileId"
            + " ORDER BY proposal.updated_at DESC, proposal.id DESC",
        Map.of("candidateProfileId", candidateProfileId),
        this::proposal);
  }

  public ContractProposalView findById(long id, long candidateProfileId) {
    List<ContractProposalView> rows =
        jdbc.query(
            proposalSelect()
                + " WHERE proposal.id=:id AND proposal.candidate_profile_id=:candidateProfileId",
            Map.of("id", id, "candidateProfileId", candidateProfileId),
            this::proposal);
    return rows.isEmpty() ? null : rows.getFirst();
  }

  public ContractProposalView findByIdForUpdate(long id, long candidateProfileId) {
    List<ContractProposalView> rows =
        jdbc.query(
            proposalSelect()
                + " WHERE proposal.id=:id AND proposal.candidate_profile_id=:candidateProfileId"
                + " FOR UPDATE",
            Map.of("id", id, "candidateProfileId", candidateProfileId),
            this::proposal);
    return rows.isEmpty() ? null : rows.getFirst();
  }

  public void updateDraft(
      long id,
      String title,
      String summary,
      BigDecimal totalAmount,
      List<ContractProposalView.Item> items) {
    jdbc.update(
        """
        UPDATE contract_proposal
        SET title=:title, summary=:summary, total_amount=:totalAmount,
            reviewed_at=CURRENT_TIMESTAMP, updated_at=CURRENT_TIMESTAMP
        WHERE id=:id
        """,
        Map.of("id", id, "title", title, "summary", summary, "totalAmount", totalAmount));
    jdbc.update(
        "DELETE FROM contract_proposal_item WHERE contract_proposal_id=:id", Map.of("id", id));
    insertItems(id, items);
  }

  public void markInvoiceCreated(
      long id, String recipientEmail, PayPalInvoiceResult invoiceResult) {
    Map<String, Object> parameters = new HashMap<>();
    parameters.put("id", id);
    parameters.put("recipientEmail", recipientEmail);
    parameters.put("invoiceId", invoiceResult.invoiceId());
    parameters.put("invoiceStatus", invoiceResult.status());
    parameters.put("payerViewUrl", invoiceResult.payerViewUrl());
    jdbc.update(
        """
        UPDATE contract_proposal
        SET status='INVOICE_CREATED', recipient_email=:recipientEmail,
            paypal_invoice_id=:invoiceId, paypal_invoice_status=:invoiceStatus,
            payer_view_url=:payerViewUrl, updated_at=CURRENT_TIMESTAMP
        WHERE id=:id
        """,
        parameters);
  }

  public void markSent(long id, PayPalInvoiceResult invoiceResult) {
    Map<String, Object> parameters = new HashMap<>();
    parameters.put("id", id);
    parameters.put("invoiceStatus", invoiceResult.status());
    parameters.put("payerViewUrl", invoiceResult.payerViewUrl());
    jdbc.update(
        """
        UPDATE contract_proposal
        SET status='SENT', paypal_invoice_status=:invoiceStatus,
            payer_view_url=COALESCE(:payerViewUrl, payer_view_url), updated_at=CURRENT_TIMESTAMP
        WHERE id=:id
        """,
        parameters);
  }

  public boolean recordWebhookEvent(
      String eventId,
      String invoiceId,
      String eventType,
      String payloadHash,
      OffsetDateTime eventCreatedAt) {
    MapSqlParameterSource parameters =
        new MapSqlParameterSource()
            .addValue("eventId", eventId)
            .addValue("invoiceId", invoiceId)
            .addValue("eventType", eventType)
            .addValue("payloadHash", payloadHash)
            .addValue("eventCreatedAt", eventCreatedAt);
    int inserted =
        jdbc.update(
            """
            INSERT INTO contract_payment_event(
                provider_event_id, contract_proposal_id, event_type, payload_sha256,
                event_created_at)
            SELECT :eventId, id, :eventType, :payloadHash, :eventCreatedAt
            FROM contract_proposal
            WHERE paypal_invoice_id=:invoiceId
            ON CONFLICT (provider_event_id) DO NOTHING
            """,
            parameters);
    return inserted == 1;
  }

  public void applyPayPalStatus(
      String invoiceId, ContractProposalStatus status, String providerStatus) {
    jdbc.update(
        """
        UPDATE contract_proposal
        SET status=:status, paypal_invoice_status=:providerStatus,
            updated_at=CURRENT_TIMESTAMP
        WHERE paypal_invoice_id=:invoiceId
          AND (
              (:status = 'PAID' AND status IN ('INVOICE_CREATED', 'SENT'))
              OR (:status = 'CANCELLED' AND status IN ('INVOICE_CREATED', 'SENT'))
              OR (:status = 'SENT' AND status = 'INVOICE_CREATED')
          )
        """,
        Map.of("invoiceId", invoiceId, "status", status.name(), "providerStatus", providerStatus));
  }

  private void insertItems(long proposalId, List<ContractProposalView.Item> items) {
    for (ContractProposalView.Item item : items) {
      jdbc.update(
          """
          INSERT INTO contract_proposal_item(
              contract_proposal_id, position, title, description, amount, evidence)
          VALUES (:proposalId, :position, :title, :description, :amount, :evidence)
          """,
          Map.of(
              "proposalId",
              proposalId,
              "position",
              item.position(),
              "title",
              item.title(),
              "description",
              item.description(),
              "amount",
              item.amount(),
              "evidence",
              item.evidence()));
    }
  }

  private ContractProposalView proposal(ResultSet resultSet, int ignored) throws SQLException {
    long id = resultSet.getLong("id");
    return new ContractProposalView(
        id,
        resultSet.getLong("application_id"),
        resultSet.getString("title"),
        resultSet.getString("summary"),
        resultSet.getString("currency_code"),
        resultSet.getBigDecimal("total_amount"),
        ContractProposalStatus.valueOf(resultSet.getString("status")),
        resultSet.getString("generation_source"),
        resultSet.getString("model_id"),
        resultSet.getString("prompt_version"),
        resultSet.getString("paypal_invoice_id"),
        resultSet.getString("paypal_invoice_status"),
        resultSet.getString("recipient_email"),
        resultSet.getString("payer_view_url"),
        resultSet.getObject("reviewed_at", OffsetDateTime.class),
        resultSet.getObject("created_at", OffsetDateTime.class),
        resultSet.getObject("updated_at", OffsetDateTime.class),
        jdbc.query(
            """
            SELECT id, position, title, description, amount, evidence
            FROM contract_proposal_item
            WHERE contract_proposal_id=:proposalId
            ORDER BY position
            """,
            Map.of("proposalId", id),
            ContractProposalRepository::item));
  }

  private static ContractProposalView.Item item(ResultSet resultSet, int ignored)
      throws SQLException {
    return new ContractProposalView.Item(
        resultSet.getLong("id"),
        resultSet.getInt("position"),
        resultSet.getString("title"),
        resultSet.getString("description"),
        resultSet.getBigDecimal("amount"),
        resultSet.getString("evidence"));
  }

  private static ContractOpportunity opportunity(ResultSet resultSet, int ignored)
      throws SQLException {
    return new ContractOpportunity(
        resultSet.getLong("application_id"),
        resultSet.getLong("candidate_profile_id"),
        resultSet.getString("status"),
        resultSet.getString("title"),
        resultSet.getString("company"),
        resultSet.getString("location"),
        resultSet.getString("description_text"),
        resultSet.getString("employment_type"),
        resultSet.getString("source_url"),
        resultSet.getString("summary"),
        resultSet.getString("candidate_skills"));
  }

  private static String proposalSelect() {
    return """
        SELECT proposal.id, proposal.application_id, proposal.title, proposal.summary,
               proposal.currency_code, proposal.total_amount, proposal.status,
               proposal.generation_source, proposal.model_id, proposal.prompt_version,
               proposal.paypal_invoice_id, proposal.paypal_invoice_status,
               proposal.recipient_email, proposal.payer_view_url,
               proposal.reviewed_at, proposal.created_at, proposal.updated_at
        FROM contract_proposal proposal
        """;
  }
}
