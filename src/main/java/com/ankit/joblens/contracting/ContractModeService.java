package com.ankit.joblens.contracting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

public class ContractModeService {
  private static final Pattern CURRENCY = Pattern.compile("^[A-Z]{3}$");
  private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
  private static final BigDecimal MINIMUM_TOTAL = new BigDecimal("10.00");
  private static final BigDecimal MAXIMUM_TOTAL = new BigDecimal("1000000.00");

  private final ContractModeProperties properties;
  private final PayPalInvoiceProperties payPalProperties;
  private final ContractProposalGenerator generator;
  private final ContractInvoiceGateway invoiceGateway;
  private final ContractProposalRepository repository;
  private final TransactionTemplate transactions;

  public ContractModeService(
      ContractModeProperties properties,
      PayPalInvoiceProperties payPalProperties,
      ContractProposalGenerator generator,
      ContractInvoiceGateway invoiceGateway,
      ContractProposalRepository repository,
      TransactionTemplate transactions) {
    this.properties = properties;
    this.payPalProperties = payPalProperties;
    this.generator = generator;
    this.invoiceGateway = invoiceGateway;
    this.repository = repository;
    this.transactions = transactions;
  }

  public Map<String, Object> configuration() {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("enabled", properties.enabled());
    result.put("aiConfigured", properties.aiConfigured());
    result.put("paypalConfigured", payPalProperties.configured());
    result.put("sandbox", payPalProperties.sandbox());
    result.put("requiresReview", true);
    return result;
  }

  public ContractProposalView createDraft(
      long applicationId, long candidateProfileId, CreateContractProposalRequest request) {
    requireEnabled();
    if (request == null) {
      throw invalid("Proposal request body is required");
    }
    BigDecimal totalAmount = normalizeTotal(request.totalAmount());
    String currencyCode = normalizeCurrency(request.currencyCode());
    ContractOpportunity opportunity = repository.findOpportunity(applicationId, candidateProfileId);
    if (opportunity == null) {
      throw notFound("Application " + applicationId + " was not found");
    }
    if (repository.existsForApplication(applicationId)) {
      throw conflict("This application already has a contract proposal");
    }

    GeneratedContractProposal generated = generator.generate(opportunity);
    List<ContractProposalView.Item> items = allocate(totalAmount, generated.items());
    Long id =
        transactions.execute(
            ignored -> {
              if (repository.existsForApplication(applicationId)) {
                throw conflict("This application already has a contract proposal");
              }
              return repository.insert(opportunity, totalAmount, currencyCode, generated, items);
            });
    if (id == null) {
      throw new IllegalStateException("Contract proposal transaction did not return an ID");
    }
    return requireProposal(id, candidateProfileId);
  }

  public ContractProposalView findForApplication(long applicationId, long candidateProfileId) {
    requireEnabled();
    ContractProposalView proposal = repository.findByApplication(applicationId, candidateProfileId);
    if (proposal == null) {
      throw notFound("No contract proposal exists for application " + applicationId);
    }
    return proposal;
  }

  public List<ContractProposalView> list(long candidateProfileId) {
    requireEnabled();
    return repository.listByCandidate(candidateProfileId);
  }

  public ContractProposalView updateDraft(
      long proposalId, long candidateProfileId, UpdateContractProposalRequest request) {
    requireEnabled();
    if (request == null) {
      throw invalid("Proposal update body is required");
    }
    return transactions.execute(
        ignored -> {
          ContractProposalView existing =
              requireDraft(repository.findByIdForUpdate(proposalId, candidateProfileId));
          String title = requiredText(request.title(), "title", 160);
          String summary = requiredText(request.summary(), "summary", 2000);
          List<UpdateContractProposalRequest.Item> requestedItems = request.items();
          if (requestedItems == null || requestedItems.size() < 2 || requestedItems.size() > 6) {
            throw invalid("A proposal must contain between 2 and 6 deliverables");
          }
          List<ContractProposalView.Item> items = new ArrayList<>();
          BigDecimal total = BigDecimal.ZERO.setScale(2);
          for (int index = 0; index < requestedItems.size(); index++) {
            UpdateContractProposalRequest.Item requested = requestedItems.get(index);
            BigDecimal amount = normalizeItemAmount(requested.amount());
            total = total.add(amount);
            String evidence =
                index < existing.items().size()
                    ? existing.items().get(index).evidence()
                    : "Added during explicit user review.";
            items.add(
                new ContractProposalView.Item(
                    0,
                    index + 1,
                    requiredText(requested.title(), "item title", 120),
                    requiredText(requested.description(), "item description", 2000),
                    amount,
                    evidence));
          }
          if (total.compareTo(existing.totalAmount()) != 0) {
            throw invalid(
                "Deliverable amounts must add up to "
                    + existing.currencyCode()
                    + " "
                    + existing.totalAmount().toPlainString());
          }
          repository.updateDraft(proposalId, title, summary, total, items);
          return requireProposal(proposalId, candidateProfileId);
        });
  }

  public ContractProposalView createPayPalInvoice(
      long proposalId, long candidateProfileId, CreatePayPalInvoiceRequest request) {
    requireEnabled();
    if (request == null) {
      throw invalid("PayPal invoice request body is required");
    }
    String recipientEmail = normalizeEmail(request.recipientEmail());
    ContractProposalView proposal =
        requireDraft(repository.findById(proposalId, candidateProfileId));
    if (proposal.reviewedAt() == null) {
      throw conflict("Save and confirm the reviewed proposal before creating an invoice");
    }
    PayPalInvoiceResult invoice = invoiceGateway.createDraft(proposal, recipientEmail);
    transactions.executeWithoutResult(
        ignored -> {
          ContractProposalView locked =
              requireDraft(repository.findByIdForUpdate(proposalId, candidateProfileId));
          repository.markInvoiceCreated(locked.id(), recipientEmail, invoice);
        });
    return requireProposal(proposalId, candidateProfileId);
  }

  public ContractProposalView sendPayPalInvoice(long proposalId, long candidateProfileId) {
    requireEnabled();
    ContractProposalView proposal = requireProposal(proposalId, candidateProfileId);
    if (proposal.status() != ContractProposalStatus.INVOICE_CREATED) {
      throw conflict("Only a created PayPal invoice can be sent");
    }
    PayPalInvoiceResult sent = invoiceGateway.send(proposal.paypalInvoiceId());
    transactions.executeWithoutResult(
        ignored -> {
          ContractProposalView locked = requireProposalForUpdate(proposalId, candidateProfileId);
          if (locked.status() != ContractProposalStatus.INVOICE_CREATED) {
            throw conflict("The PayPal invoice is no longer ready to send");
          }
          repository.markSent(proposalId, sent);
        });
    return requireProposal(proposalId, candidateProfileId);
  }

  public Map<String, Object> processWebhook(PayPalWebhookRequest request, String rawPayload) {
    requireEnabled();
    if (!invoiceGateway.verifyWebhook(request)) {
      throw new ContractModeException(
          ContractModeException.Reason.INVALID_WEBHOOK,
          "PayPal webhook signature verification failed");
    }
    JsonNode event = request.event();
    String eventId = requiredEventText(event, "id");
    String eventType = requiredEventText(event, "event_type");
    String invoiceId = requiredEventText(event.path("resource"), "id");
    OffsetDateTime eventCreatedAt = parseOffsetDateTime(event.path("create_time").asString(null));
    boolean recorded =
        transactions.execute(
            ignored -> {
              boolean inserted =
                  repository.recordWebhookEvent(
                      eventId, invoiceId, eventType, sha256(rawPayload), eventCreatedAt);
              if (inserted) {
                applyEventStatus(invoiceId, eventType);
              }
              return inserted;
            });
    return Map.of("accepted", true, "duplicate", !recorded);
  }

  private void applyEventStatus(String invoiceId, String eventType) {
    switch (eventType) {
      case "INVOICING.INVOICE.PAID" ->
          repository.applyPayPalStatus(invoiceId, ContractProposalStatus.PAID, "PAID");
      case "INVOICING.INVOICE.CANCELLED" ->
          repository.applyPayPalStatus(invoiceId, ContractProposalStatus.CANCELLED, "CANCELLED");
      case "INVOICING.INVOICE.SENT" ->
          repository.applyPayPalStatus(invoiceId, ContractProposalStatus.SENT, "SENT");
      default -> {
        // Verified but non-state-changing invoice events remain in the immutable event ledger.
      }
    }
  }

  private ContractProposalView requireProposal(long proposalId, long candidateProfileId) {
    ContractProposalView proposal = repository.findById(proposalId, candidateProfileId);
    if (proposal == null) {
      throw notFound("Contract proposal " + proposalId + " was not found");
    }
    return proposal;
  }

  private ContractProposalView requireProposalForUpdate(long proposalId, long candidateProfileId) {
    ContractProposalView proposal = repository.findByIdForUpdate(proposalId, candidateProfileId);
    if (proposal == null) {
      throw notFound("Contract proposal " + proposalId + " was not found");
    }
    return proposal;
  }

  private ContractProposalView requireDraft(ContractProposalView proposal) {
    if (proposal == null) {
      throw notFound("Contract proposal was not found");
    }
    if (proposal.status() != ContractProposalStatus.DRAFT) {
      throw conflict("Only a draft proposal can be edited or invoiced");
    }
    return proposal;
  }

  private void requireEnabled() {
    if (!properties.enabled()) {
      throw new ContractModeException(
          ContractModeException.Reason.DISABLED, "Contract Mode is not enabled");
    }
  }

  private static List<ContractProposalView.Item> allocate(
      BigDecimal totalAmount, List<GeneratedContractProposal.Item> generatedItems) {
    if (generatedItems == null || generatedItems.size() < 2 || generatedItems.size() > 4) {
      throw new ContractModeException(
          ContractModeException.Reason.PROVIDER_FAILURE,
          "The AI returned an invalid number of deliverables");
    }
    int percentageTotal =
        generatedItems.stream().mapToInt(GeneratedContractProposal.Item::percentage).sum();
    if (percentageTotal != 100) {
      throw new ContractModeException(
          ContractModeException.Reason.PROVIDER_FAILURE,
          "The AI returned deliverables that do not total 100 percent");
    }
    List<ContractProposalView.Item> items = new ArrayList<>();
    BigDecimal allocated = BigDecimal.ZERO.setScale(2);
    for (int index = 0; index < generatedItems.size(); index++) {
      GeneratedContractProposal.Item generated = generatedItems.get(index);
      BigDecimal amount =
          index == generatedItems.size() - 1
              ? totalAmount.subtract(allocated)
              : totalAmount
                  .multiply(BigDecimal.valueOf(generated.percentage()))
                  .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
      if (amount.signum() <= 0) {
        throw new ContractModeException(
            ContractModeException.Reason.PROVIDER_FAILURE,
            "The AI returned a deliverable with no allocatable value");
      }
      allocated = allocated.add(amount);
      items.add(
          new ContractProposalView.Item(
              0,
              index + 1,
              generated.title(),
              generated.description(),
              amount,
              generated.evidence()));
    }
    return List.copyOf(items);
  }

  private static BigDecimal normalizeTotal(BigDecimal amount) {
    if (amount == null) {
      throw invalid("totalAmount is required");
    }
    BigDecimal normalized;
    try {
      normalized = amount.setScale(2, RoundingMode.UNNECESSARY);
    } catch (ArithmeticException exception) {
      throw invalid("totalAmount supports at most two decimal places");
    }
    if (normalized.compareTo(MINIMUM_TOTAL) < 0 || normalized.compareTo(MAXIMUM_TOTAL) > 0) {
      throw invalid("totalAmount must be between 10.00 and 1000000.00");
    }
    return normalized;
  }

  private static BigDecimal normalizeItemAmount(BigDecimal amount) {
    if (amount == null) {
      throw invalid("Every deliverable amount is required");
    }
    BigDecimal normalized;
    try {
      normalized = amount.setScale(2, RoundingMode.UNNECESSARY);
    } catch (ArithmeticException exception) {
      throw invalid("Deliverable amounts support at most two decimal places");
    }
    if (normalized.signum() <= 0) {
      throw invalid("Every deliverable amount must be positive");
    }
    return normalized;
  }

  private static String normalizeCurrency(String currencyCode) {
    if (currencyCode == null) {
      throw invalid("currencyCode is required");
    }
    String normalized = currencyCode.trim().toUpperCase(Locale.ROOT);
    if (!CURRENCY.matcher(normalized).matches()) {
      throw invalid("currencyCode must be a three-letter ISO code");
    }
    return normalized;
  }

  private static String normalizeEmail(String email) {
    if (email == null || email.isBlank() || email.length() > 254) {
      throw invalid("A valid recipientEmail is required");
    }
    String normalized = email.trim();
    if (!EMAIL.matcher(normalized).matches()) {
      throw invalid("A valid recipientEmail is required");
    }
    return normalized;
  }

  private static String requiredText(String value, String field, int maximumLength) {
    if (value == null || value.isBlank()) {
      throw invalid(field + " is required");
    }
    String normalized = value.trim();
    if (normalized.length() > maximumLength) {
      throw invalid(field + " is too long");
    }
    return normalized;
  }

  private static String requiredEventText(JsonNode node, String field) {
    JsonNode value = node.get(field);
    if (value == null || !value.isString() || value.stringValue().isBlank()) {
      throw new ContractModeException(
          ContractModeException.Reason.INVALID_WEBHOOK, "PayPal webhook is missing " + field);
    }
    return value.stringValue();
  }

  private static OffsetDateTime parseOffsetDateTime(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return OffsetDateTime.parse(value);
    } catch (RuntimeException ignored) {
      return null;
    }
  }

  private static String sha256(String value) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is unavailable", exception);
    }
  }

  private static ContractModeException invalid(String message) {
    return new ContractModeException(ContractModeException.Reason.INVALID, message);
  }

  private static ContractModeException notFound(String message) {
    return new ContractModeException(ContractModeException.Reason.NOT_FOUND, message);
  }

  private static ContractModeException conflict(String message) {
    return new ContractModeException(ContractModeException.Reason.CONFLICT, message);
  }
}
