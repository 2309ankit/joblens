package com.ankit.joblens.contracting;

import com.ankit.joblens.workspace.WorkspaceCandidateProfileService;
import com.ankit.joblens.workspace.WorkspaceContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(
    name = "Contract Mode",
    description = "Create reviewed AI-assisted contract proposals and PayPal sandbox invoices")
public class ContractModeController {
  private final ContractModeService service;
  private final WorkspaceContext workspaceContext;
  private final WorkspaceCandidateProfileService candidateProfiles;

  public ContractModeController(
      ContractModeService service,
      WorkspaceContext workspaceContext,
      WorkspaceCandidateProfileService candidateProfiles) {
    this.service = service;
    this.workspaceContext = workspaceContext;
    this.candidateProfiles = candidateProfiles;
  }

  @GetMapping("/contract-mode")
  @Operation(summary = "Inspect Contract Mode availability")
  public Map<String, Object> configuration() {
    return service.configuration();
  }

  @GetMapping("/contract-proposals")
  @Operation(summary = "List this workspace's contract proposals")
  public List<ContractProposalView> proposals(
      HttpServletRequest servletRequest, HttpServletResponse servletResponse) {
    return service.list(candidateProfileId(servletRequest, servletResponse));
  }

  @PostMapping("/applications/{applicationId}/contract-proposals")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Generate an evidence-backed contract proposal draft")
  public ContractProposalView create(
      @PathVariable long applicationId,
      @RequestBody CreateContractProposalRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {
    return service.createDraft(
        applicationId, candidateProfileId(servletRequest, servletResponse), request);
  }

  @PutMapping("/contract-proposals/{proposalId}")
  @Operation(summary = "Update a proposal during explicit user review")
  public ContractProposalView update(
      @PathVariable long proposalId,
      @RequestBody UpdateContractProposalRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {
    return service.updateDraft(
        proposalId, candidateProfileId(servletRequest, servletResponse), request);
  }

  @PostMapping("/contract-proposals/{proposalId}/paypal-invoice")
  @Operation(summary = "Create a PayPal sandbox invoice after explicit review")
  public ContractProposalView createInvoice(
      @PathVariable long proposalId,
      @RequestBody CreatePayPalInvoiceRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {
    return service.createPayPalInvoice(
        proposalId, candidateProfileId(servletRequest, servletResponse), request);
  }

  @PostMapping("/contract-proposals/{proposalId}/paypal-invoice/send")
  @Operation(summary = "Send a previously created PayPal sandbox invoice")
  public ContractProposalView sendInvoice(
      @PathVariable long proposalId,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {
    return service.sendPayPalInvoice(
        proposalId, candidateProfileId(servletRequest, servletResponse));
  }

  private long candidateProfileId(
      HttpServletRequest servletRequest, HttpServletResponse servletResponse) {
    return candidateProfiles.requireCandidateProfile(
        workspaceContext.resolve(servletRequest, servletResponse));
  }
}
