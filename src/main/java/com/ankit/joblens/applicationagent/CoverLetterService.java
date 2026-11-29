package com.ankit.joblens.applicationagent;

import com.ankit.joblens.intelligence.CandidateProfileConfig;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

public class CoverLetterService {
  private final CoverLetterRepository repository;
  private final CoverLetterGenerator generator;
  private final CoverLetterPdfRenderer pdfRenderer;
  private final ApplicationAgentProperties properties;
  private final ObjectMapper objectMapper;

  public CoverLetterService(
      CoverLetterRepository repository,
      CoverLetterGenerator generator,
      CoverLetterPdfRenderer pdfRenderer,
      ApplicationAgentProperties properties,
      ObjectMapper objectMapper) {
    this.repository = repository;
    this.generator = generator;
    this.pdfRenderer = pdfRenderer;
    this.properties = properties;
    this.objectMapper = objectMapper;
  }

  public CoverLetterView create(
      UUID workspaceId, CandidateProfileConfig candidateProfile, CoverLetterRequest request) {
    if (!properties.coverLetterConfigured()) {
      throw new ApplicationAgentException(
          ApplicationAgentException.Reason.NOT_CONFIGURED,
          "The JobLens cover-letter assistant is not configured");
    }
    CoverLetterInput input = normalize(request);
    Long profileVersionId = repository.profileVersionId(workspaceId, candidateProfile.id());
    if (profileVersionId == null) {
      throw new ApplicationAgentException(
          ApplicationAgentException.Reason.INVALID_REQUEST,
          "Confirm the current resume profile before creating a cover letter");
    }
    String jobTextHash = hash(input.jobText());
    String cacheKey =
        hash(
            candidateProfile.id()
                + "|"
                + profileVersionId
                + "|"
                + generator.promptVersion()
                + "|"
                + properties.model()
                + "|"
                + input.pageUrl()
                + "|"
                + input.pageTitle()
                + "|"
                + jobTextHash);
    CoverLetterRepository.StoredCoverLetter stored = repository.findByCache(workspaceId, cacheKey);
    if (stored != null && "READY".equals(stored.status())) {
      return view(stored, true);
    }

    UUID id = stored == null ? UUID.randomUUID() : stored.id();
    boolean ownsReservation;
    if (stored == null) {
      ownsReservation =
          repository.reserve(
              id,
              workspaceId,
              candidateProfile.id(),
              cacheKey,
              input.pageUrl(),
              input.pageTitle(),
              jobTextHash,
              properties.model(),
              generator.promptVersion());
      if (!ownsReservation) {
        stored = repository.findByCache(workspaceId, cacheKey);
        if (stored != null && "READY".equals(stored.status())) {
          return view(stored, true);
        }
      }
    } else {
      ownsReservation = repository.reclaim(stored.id(), workspaceId);
    }
    if (!ownsReservation) {
      throw new ApplicationAgentException(
          ApplicationAgentException.Reason.CONFLICT,
          "This cover letter is already being generated; try again shortly");
    }

    try {
      GeneratedCoverLetter generated = generator.generate(input, candidateProfile);
      String contentJson = objectMapper.writeValueAsString(generated);
      repository.complete(id, workspaceId, generated, contentJson);
      return view(repository.findById(workspaceId, id), false);
    } catch (ApplicationAgentException exception) {
      repository.fail(id, workspaceId, exception.reason().name());
      throw exception;
    } catch (RuntimeException exception) {
      repository.fail(id, workspaceId, "INTERNAL_FAILURE");
      throw new ApplicationAgentException(
          ApplicationAgentException.Reason.PROVIDER_FAILURE,
          "The cover letter could not be saved safely",
          exception);
    }
  }

  public CoverLetterPdf pdf(UUID workspaceId, UUID id) {
    CoverLetterRepository.StoredCoverLetter stored = repository.findById(workspaceId, id);
    if (stored == null || !"READY".equals(stored.status())) {
      throw new ApplicationAgentException(
          ApplicationAgentException.Reason.NOT_FOUND, "The requested cover letter was not found");
    }
    GeneratedCoverLetter draft = content(stored);
    return new CoverLetterPdf(filename(draft), pdfRenderer.renderAndVerify(draft));
  }

  private CoverLetterView view(CoverLetterRepository.StoredCoverLetter stored, boolean cached) {
    if (stored == null || !"READY".equals(stored.status())) {
      throw new ApplicationAgentException(
          ApplicationAgentException.Reason.PROVIDER_FAILURE,
          "The generated cover letter is unavailable");
    }
    GeneratedCoverLetter draft = content(stored);
    return new CoverLetterView(
        stored.id(),
        cached,
        draft.jobTitle(),
        draft.company(),
        draft.subject(),
        "Dear Hiring Team,",
        draft.paragraphs(),
        "Sincerely,",
        filename(draft),
        "/api/application-agent/cover-letters/" + stored.id() + "/pdf",
        stored.model(),
        stored.promptVersion(),
        stored.inputTokens(),
        stored.outputTokens());
  }

  private GeneratedCoverLetter content(CoverLetterRepository.StoredCoverLetter stored) {
    try {
      return objectMapper.readValue(stored.contentJson(), GeneratedCoverLetter.class);
    } catch (JacksonException exception) {
      throw new ApplicationAgentException(
          ApplicationAgentException.Reason.PROVIDER_FAILURE,
          "The stored cover letter could not be read safely",
          exception);
    }
  }

  private CoverLetterInput normalize(CoverLetterRequest request) {
    if (request == null) {
      throw invalid("Cover-letter page details are required");
    }
    String jobText = bounded(request.jobText(), properties.maxJobTextCharacters());
    if (jobText.length() < 80) {
      throw invalid("The page contains too little job information for a supported cover letter");
    }
    return new CoverLetterInput(
        safeUrl(request.pageUrl()), bounded(request.pageTitle(), 300), jobText);
  }

  private static String safeUrl(String rawUrl) {
    try {
      URI parsed = new URI(rawUrl == null ? "" : rawUrl.strip());
      if (!("http".equalsIgnoreCase(parsed.getScheme())
              || "https".equalsIgnoreCase(parsed.getScheme()))
          || parsed.getHost() == null) {
        throw invalid("The application page URL must use HTTP or HTTPS");
      }
      return new URI(
              parsed.getScheme().toLowerCase(Locale.ROOT),
              null,
              parsed.getHost().toLowerCase(Locale.ROOT),
              parsed.getPort(),
              parsed.getRawPath(),
              null,
              null)
          .toString();
    } catch (URISyntaxException exception) {
      throw invalid("The application page URL is invalid");
    }
  }

  private static String filename(GeneratedCoverLetter draft) {
    String slug =
        draft
            .jobTitle()
            .toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("(^-|-$)", "");
    if (slug.isEmpty()) {
      slug = "job-application";
    }
    return slug.substring(0, Math.min(slug.length(), 60)) + "-cover-letter.pdf";
  }

  private static String bounded(String value, int maximumLength) {
    String normalized = value == null ? "" : value.strip();
    return normalized.length() <= maximumLength
        ? normalized
        : normalized.substring(0, maximumLength);
  }

  private static String hash(String value) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is unavailable", exception);
    }
  }

  private static ApplicationAgentException invalid(String message) {
    return new ApplicationAgentException(ApplicationAgentException.Reason.INVALID_REQUEST, message);
  }
}
