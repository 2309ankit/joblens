package com.ankit.joblens.applicationagent;

import com.ankit.joblens.intelligence.CandidateProfileConfig;
import com.ankit.joblens.intelligence.ChatCompletionResult;
import com.ankit.joblens.intelligence.NebiusChatCompletionClient;
import com.ankit.joblens.intelligence.NebiusChatCompletionException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.web.reactive.function.client.WebClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class NebiusCoverLetterGenerator implements CoverLetterGenerator {
  static final String PROMPT_VERSION = "application-cover-letter-v1";
  private static final String SYSTEM_PROMPT =
      """
      Draft a concise job-application cover letter from supplied evidence. Return JSON only:
      {"jobTitle":"exact supplied title","company":"exact supplied company or empty",
       "subject":"...","paragraphs":[
         {"text":"...","candidateEvidence":["exact supplied fact"],
          "jobEvidence":["exact excerpt copied from job_text"]}
       ]}

      Rules:
      - Return 2 or 3 paragraphs. Each paragraph must be 100-650 characters and the combined body
        must not exceed 1800 characters.
      - Every paragraph must cite 1-5 exact candidate facts and 1-3 exact excerpts from job_text.
      - Use only supplied facts. Never invent a name, contact detail, employer, project, years of
        experience, education, certification, achievement, availability, salary, visa, sponsorship,
        work authorization, or demographic information.
      - jobTitle and company must be exact strings visibly present in page_title or job_text. Use an
        empty company when it is not explicit.
      - Keep subject under 200 characters. Do not include a salutation, signature, or markdown in
        paragraph text; JobLens adds neutral fixed versions.
      - Prefer precise alignment between confirmed skills and the job's stated needs. If evidence is
        too weak, return the closest conservative draft without adding unsupported claims.
      """;

  private final ObjectMapper objectMapper;
  private final ApplicationAgentProperties properties;
  private final NebiusChatCompletionClient client;

  public NebiusCoverLetterGenerator(
      WebClient.Builder webClientBuilder,
      ObjectMapper objectMapper,
      ApplicationAgentProperties properties) {
    this.objectMapper = objectMapper;
    this.properties = properties;
    this.client =
        new NebiusChatCompletionClient(webClientBuilder, objectMapper, properties.baseUrl());
  }

  @Override
  public String promptVersion() {
    return PROMPT_VERSION;
  }

  @Override
  public GeneratedCoverLetter generate(
      CoverLetterInput input, CandidateProfileConfig candidateProfile) {
    if (!properties.coverLetterConfigured()) {
      throw new ApplicationAgentException(
          ApplicationAgentException.Reason.NOT_CONFIGURED,
          "The JobLens cover-letter assistant is not configured");
    }
    Set<String> candidateFacts = candidateFacts(candidateProfile);
    ChatCompletionResult completion;
    try {
      completion =
          client.complete(
              properties.apiKey(),
              properties.model(),
              SYSTEM_PROMPT,
              providerInput(input, candidateProfile, candidateFacts),
              properties.maxOutputTokens(),
              properties.timeout());
    } catch (NebiusChatCompletionException exception) {
      throw new ApplicationAgentException(
          ApplicationAgentException.Reason.PROVIDER_FAILURE,
          "The cover letter could not be generated right now",
          exception);
    }
    return parse(completion, input, candidateFacts);
  }

  private String providerInput(
      CoverLetterInput input, CandidateProfileConfig candidate, Set<String> candidateFacts) {
    Map<String, Object> root = new LinkedHashMap<>();
    root.put("page_title", input.pageTitle());
    root.put("job_text", input.jobText());
    root.put("prompt_version", PROMPT_VERSION);
    root.put("candidate_facts", candidateFacts);
    root.put("target_domains", candidate.domains());
    try {
      return objectMapper.writeValueAsString(root);
    } catch (JacksonException exception) {
      throw invalid("The cover-letter input could not be serialized", exception);
    }
  }

  private GeneratedCoverLetter parse(
      ChatCompletionResult completion, CoverLetterInput input, Set<String> candidateFacts) {
    try {
      JsonNode root = objectMapper.readTree(completion.content());
      String jobTitle = requiredText(root, "jobTitle", 200);
      String company = optionalText(root, "company", 200);
      String source = (input.pageTitle() + "\n" + input.jobText()).toLowerCase(Locale.ROOT);
      if (!source.contains(jobTitle.toLowerCase(Locale.ROOT))
          || (!company.isEmpty() && !source.contains(company.toLowerCase(Locale.ROOT)))) {
        throw invalid("The generated job title or company is not present in the supplied page");
      }
      String subject = requiredText(root, "subject", 200);
      JsonNode nodes = root.path("paragraphs");
      if (!nodes.isArray() || nodes.size() < 2 || nodes.size() > 3) {
        throw invalid("The cover letter must contain two or three paragraphs");
      }
      Map<String, String> allowedFacts = new LinkedHashMap<>();
      candidateFacts.forEach(fact -> allowedFacts.put(fact.toLowerCase(Locale.ROOT), fact));
      List<GeneratedCoverLetter.Paragraph> paragraphs = new ArrayList<>();
      int totalCharacters = 0;
      for (JsonNode node : nodes) {
        String text = requiredText(node, "text", 650);
        if (text.length() < 100) {
          throw invalid("Every paragraph must contain at least 100 characters");
        }
        totalCharacters += text.length();
        List<String> candidateEvidence =
            evidence(node, "candidateEvidence", 1, 5, 200).stream()
                .map(
                    evidence -> {
                      String allowed = allowedFacts.get(evidence.toLowerCase(Locale.ROOT));
                      if (allowed == null) {
                        throw invalid("A paragraph cited an unknown candidate fact");
                      }
                      return allowed;
                    })
                .toList();
        List<String> jobEvidence = evidence(node, "jobEvidence", 1, 3, 240);
        for (String excerpt : jobEvidence) {
          if (!input
              .jobText()
              .toLowerCase(Locale.ROOT)
              .contains(excerpt.toLowerCase(Locale.ROOT))) {
            throw invalid("A paragraph cited job evidence not present in the supplied page");
          }
        }
        paragraphs.add(new GeneratedCoverLetter.Paragraph(text, candidateEvidence, jobEvidence));
      }
      if (totalCharacters > 1800) {
        throw invalid("The cover-letter body exceeded its character limit");
      }
      return new GeneratedCoverLetter(
          jobTitle,
          company,
          subject,
          List.copyOf(paragraphs),
          properties.model(),
          PROMPT_VERSION,
          completion.inputTokens(),
          completion.outputTokens());
    } catch (ApplicationAgentException exception) {
      throw exception;
    } catch (JacksonException exception) {
      throw invalid("The cover-letter provider returned malformed JSON", exception);
    }
  }

  private static Set<String> candidateFacts(CandidateProfileConfig candidate) {
    Set<String> facts = new LinkedHashSet<>();
    candidate.roles().stream().filter(value -> !value.isBlank()).limit(3).forEach(facts::add);
    candidate.skills().values().stream()
        .filter(skill -> "PRODUCTION".equalsIgnoreCase(skill.status()))
        .map(CandidateProfileConfig.CandidateSkill::name)
        .filter(value -> !value.isBlank())
        .sorted()
        .limit(40)
        .forEach(facts::add);
    if (candidate.location() != null && !candidate.location().isBlank()) {
      facts.add(candidate.location().strip());
    }
    if (facts.isEmpty()) {
      throw new ApplicationAgentException(
          ApplicationAgentException.Reason.INVALID_REQUEST,
          "Confirm at least one role, skill, or location before creating a cover letter");
    }
    return Set.copyOf(facts);
  }

  private static List<String> evidence(
      JsonNode node, String field, int minimum, int maximum, int maximumLength) {
    JsonNode values = node.path(field);
    if (!values.isArray() || values.size() < minimum || values.size() > maximum) {
      throw invalid(field + " has an invalid number of entries");
    }
    List<String> result = new ArrayList<>();
    for (JsonNode value : values) {
      if (!value.isString()) {
        throw invalid(field + " must contain text");
      }
      String text = value.stringValue().strip();
      if (text.isEmpty() || text.length() > maximumLength) {
        throw invalid(field + " contains invalid text");
      }
      result.add(text);
    }
    return List.copyOf(result);
  }

  private static String requiredText(JsonNode node, String field, int maximumLength) {
    String value = optionalText(node, field, maximumLength);
    if (value.isEmpty()) {
      throw invalid(field + " must be non-empty text");
    }
    return value;
  }

  private static String optionalText(JsonNode node, String field, int maximumLength) {
    JsonNode value = node.get(field);
    if (value == null || value.isNull()) {
      return "";
    }
    if (!value.isString()) {
      throw invalid(field + " must be text");
    }
    String text = value.stringValue().strip();
    if (text.length() > maximumLength) {
      throw invalid(field + " exceeded its character limit");
    }
    return text;
  }

  private static ApplicationAgentException invalid(String message) {
    return new ApplicationAgentException(
        ApplicationAgentException.Reason.PROVIDER_FAILURE,
        "The cover-letter provider returned invalid evidence: " + message);
  }

  private static ApplicationAgentException invalid(String message, Throwable cause) {
    return new ApplicationAgentException(
        ApplicationAgentException.Reason.PROVIDER_FAILURE,
        "The cover-letter provider returned invalid evidence: " + message,
        cause);
  }
}
