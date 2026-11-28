package com.ankit.joblens.contracting;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record ContractProposalView(
    long id,
    long applicationId,
    String title,
    String summary,
    String currencyCode,
    BigDecimal totalAmount,
    ContractProposalStatus status,
    String generationSource,
    String modelId,
    String promptVersion,
    String paypalInvoiceId,
    String paypalInvoiceStatus,
    String recipientEmail,
    String payerViewUrl,
    OffsetDateTime reviewedAt,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt,
    List<Item> items) {

  public record Item(
      long id,
      int position,
      String title,
      String description,
      BigDecimal amount,
      String evidence) {}
}
