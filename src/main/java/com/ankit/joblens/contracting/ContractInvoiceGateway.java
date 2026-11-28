package com.ankit.joblens.contracting;

public interface ContractInvoiceGateway {
  PayPalInvoiceResult createDraft(ContractProposalView proposal, String recipientEmail);

  PayPalInvoiceResult send(String invoiceId);

  boolean verifyWebhook(PayPalWebhookRequest request);
}
