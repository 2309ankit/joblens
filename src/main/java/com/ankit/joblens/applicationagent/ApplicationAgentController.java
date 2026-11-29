package com.ankit.joblens.applicationagent;

import com.ankit.joblens.intelligence.CandidateProfileService;
import com.ankit.joblens.workspace.WorkspaceCandidateProfileService;
import com.ankit.joblens.workspace.WorkspaceContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/application-agent")
@Tag(name = "Application Agent", description = "Prepare bounded, non-submitting form actions")
public class ApplicationAgentController {
  private final ApplicationAgentPlanner planner;
  private final WorkspaceContext workspaceContext;
  private final WorkspaceCandidateProfileService workspaceProfiles;
  private final CandidateProfileService candidateProfiles;
  private final CoverLetterService coverLetters;

  public ApplicationAgentController(
      ApplicationAgentPlanner planner,
      WorkspaceContext workspaceContext,
      WorkspaceCandidateProfileService workspaceProfiles,
      CandidateProfileService candidateProfiles,
      CoverLetterService coverLetters) {
    this.planner = planner;
    this.workspaceContext = workspaceContext;
    this.workspaceProfiles = workspaceProfiles;
    this.candidateProfiles = candidateProfiles;
    this.coverLetters = coverLetters;
  }

  @PostMapping("/plan")
  @Operation(summary = "Plan one safe pass over the current application form")
  public ApplicationAgentPlan plan(
      @RequestBody ApplicationAgentPlanRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {
    long profileId =
        workspaceProfiles.requireCandidateProfile(
            workspaceContext.resolve(servletRequest, servletResponse));
    return planner.plan(request, candidateProfiles.load(profileId));
  }

  @PostMapping("/cover-letters")
  @Operation(summary = "Create or reuse an evidence-backed cover-letter draft")
  public CoverLetterView createCoverLetter(
      @RequestBody CoverLetterRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {
    UUID workspaceId = workspaceContext.resolve(servletRequest, servletResponse);
    long profileId = workspaceProfiles.requireCandidateProfile(workspaceId);
    return coverLetters.create(workspaceId, candidateProfiles.load(profileId), request);
  }

  @GetMapping(value = "/cover-letters/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
  @Operation(summary = "Download a verified workspace-owned cover-letter PDF")
  public ResponseEntity<byte[]> downloadCoverLetter(
      @PathVariable UUID id,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {
    UUID workspaceId = workspaceContext.resolve(servletRequest, servletResponse);
    workspaceProfiles.requireCandidateProfile(workspaceId);
    CoverLetterPdf pdf = coverLetters.pdf(workspaceId, id);
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(pdf.filename()).build().toString())
        .body(pdf.content());
  }
}
