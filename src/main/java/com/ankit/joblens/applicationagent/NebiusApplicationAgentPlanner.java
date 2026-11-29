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

public class NebiusApplicationAgentPlanner implements ApplicationAgentPlanner {
  private static final int MAX_FIELD_ID_CHARACTERS = 200;
  private static final int MAX_LABEL_CHARACTERS = 300;
  private static final int MAX_OPTION_CHARACTERS = 200;
  private static final int MAX_OPTIONS_PER_FIELD = 40;
  private static final int MAX_ACTION_VALUE_CHARACTERS = 1000;
  private static final Set<String> REVIEW_ONLY_FIELD_TERMS =
      Set.of(
          "first name",
          "last name",
          "full name",
          "email",
          "e-mail",
          "phone",
          "mobile",
          "street address",
          "postal code",
          "zip code",
          "gender",
          "sex",
          "race",
          "ethnicity",
          "nationality",
          "citizenship",
          "religion",
          "marital",
          "date of birth",
          "age",
          "disability",
          "criminal",
          "veteran",
          "salary",
          "compensation",
          "visa",
          "sponsorship",
          "work authorization",
          "authorized to work",
          "eligible to work",
          "consent",
          "signature",
          "certify",
          "declaration");
  private static final Set<String> TEXT_TYPES =
      Set.of("text", "email", "tel", "url", "number", "date", "month", "textarea");
  private static final String SYSTEM_PROMPT =
      """
      You plan one safe pass over a job-application form. Return JSON only:
      {"status":"READY|NEEDS_USER|COMPLETE","actions":[
        {"type":"SET_TEXT|SELECT|CHECK|REQUEST_USER|COMPLETE","fieldId":"...",
         "value":"...","reason":"...","confidence":0.0}
      ],"warnings":["..."]}

      Rules:
      - Use only supplied candidate facts. Never invent an answer or infer protected information.
      - REQUEST_USER for identity or contact details that are not present in candidate facts,
        including name, email, phone, and postal address.
      - REQUEST_USER for demographic, disability, veteran, criminal-history, salary, visa,
        sponsorship, work-authorization, consent, signature, or legal-declaration questions.
      - Never submit, continue, upload a file, enter a password, solve a CAPTCHA, or navigate.
      - Reference only supplied field IDs. Skip fields that already have a value unless correction is
        unambiguously required by supplied facts.
      - SET_TEXT is only for text-like controls. SELECT must use one supplied option exactly. CHECK
        must use value "true" or "false". COMPLETE has an empty fieldId and value.
      - Prefer REQUEST_USER over a low-confidence action. Return at most the requested action limit.
      """;

  private final ObjectMapper objectMapper;
  private final ApplicationAgentProperties properties;
  private final NebiusChatCompletionClient client;

  public NebiusApplicationAgentPlanner(
      WebClient.Builder webClientBuilder,
      ObjectMapper objectMapper,
      ApplicationAgentProperties properties) {
    this.objectMapper = objectMapper;
    this.properties = properties;
    this.client =
        new NebiusChatCompletionClient(webClientBuilder, objectMapper, properties.baseUrl());
  }

  @Override
  public ApplicationAgentPlan plan(
      ApplicationAgentPlanRequest request, CandidateProfileConfig candidateProfile) {
    if (!properties.formPlannerConfigured()) {
      throw new ApplicationAgentException(
          ApplicationAgentException.Reason.NOT_CONFIGURED,
          "The JobLens application agent is not configured");
    }
    NormalizedRequest normalized = normalize(request);
    ChatCompletionResult completion;
    try {
      completion =
          client.complete(
              properties.apiKey(),
              properties.model(),
              SYSTEM_PROMPT,
              input(normalized, candidateProfile),
              properties.maxOutputTokens(),
              properties.timeout());
    } catch (NebiusChatCompletionException exception) {
      throw new ApplicationAgentException(
          ApplicationAgentException.Reason.PROVIDER_FAILURE,
          "The application agent could not prepare this form right now",
          exception);
    }
    return parse(completion, normalized.fields());
  }

  private NormalizedRequest normalize(ApplicationAgentPlanRequest request) {
    if (request == null || request.fields() == null || request.fields().isEmpty()) {
      throw invalid("At least one editable form field is required");
    }
    if (request.fields().size() > properties.maxFields()) {
      throw invalid("The form contains more fields than this agent session allows");
    }
    List<ApplicationFormField> fields = new ArrayList<>();
    Set<String> ids = new LinkedHashSet<>();
    for (ApplicationFormField field : request.fields()) {
      if (field == null || blank(field.id())) {
        throw invalid("Every field must have a unique bounded identifier");
      }
      String fieldId = field.id().strip();
      if (fieldId.length() > MAX_FIELD_ID_CHARACTERS || !ids.add(fieldId)) {
        throw invalid("Every field must have a unique identifier");
      }
      String type = bounded(field.type(), 40).toLowerCase(Locale.ROOT);
      if (!TEXT_TYPES.contains(type) && !Set.of("select", "checkbox", "radio").contains(type)) {
        throw invalid("Unsupported form field type");
      }
      List<String> options =
          field.options() == null
              ? List.of()
              : field.options().stream()
                  .filter(option -> !blank(option))
                  .limit(MAX_OPTIONS_PER_FIELD)
                  .map(option -> bounded(option, MAX_OPTION_CHARACTERS))
                  .toList();
      fields.add(
          new ApplicationFormField(
              fieldId,
              bounded(field.label(), MAX_LABEL_CHARACTERS),
              type,
              field.required(),
              field.hasValue(),
              options));
    }
    return new NormalizedRequest(
        bounded(request.pageUrl(), 2000),
        bounded(request.pageTitle(), 300),
        bounded(request.jobText(), properties.maxJobTextCharacters()),
        List.copyOf(fields));
  }

  private String input(NormalizedRequest request, CandidateProfileConfig candidate) {
    Map<String, Object> root = new LinkedHashMap<>();
    root.put("page_url", request.pageUrl());
    root.put("page_title", request.pageTitle());
    root.put("job_text", request.jobText());
    root.put("prompt_version", properties.promptVersion());
    root.put("max_actions", properties.maxActions());
    root.put("fields", request.fields());

    Map<String, Object> facts = new LinkedHashMap<>();
    facts.put("primary_location", candidate.location());
    facts.put("search_locations", candidate.locationPreferences());
    facts.put("target_roles", candidate.roles());
    facts.put("target_domains", candidate.domains());
    facts.put(
        "confirmed_skills",
        candidate.skills().values().stream()
            .filter(skill -> "PRODUCTION".equalsIgnoreCase(skill.status()))
            .map(CandidateProfileConfig.CandidateSkill::name)
            .limit(80)
            .toList());
    facts.put(
        "preferences",
        candidate.preferences().entrySet().stream()
            .filter(
                entry ->
                    Set.of("employment.preference", "work.preference").contains(entry.getKey()))
            .collect(
                java.util.stream.Collectors.toMap(
                    Map.Entry::getKey,
                    Map.Entry::getValue,
                    (left, right) -> left,
                    LinkedHashMap::new)));
    root.put("candidate_facts", facts);
    try {
      return objectMapper.writeValueAsString(root);
    } catch (JacksonException exception) {
      throw invalid("The form could not be prepared for the application agent", exception);
    }
  }

  private ApplicationAgentPlan parse(
      ChatCompletionResult completion, List<ApplicationFormField> fields) {
    try {
      JsonNode root = objectMapper.readTree(completion.content());
      ApplicationAgentPlan.Status status =
          enumValue(ApplicationAgentPlan.Status.class, requiredText(root, "status", 30));
      JsonNode actionNodes = root.path("actions");
      if (!actionNodes.isArray() || actionNodes.size() > properties.maxActions()) {
        throw providerInvalid("actions must be an array within the configured limit");
      }
      Map<String, ApplicationFormField> fieldById =
          fields.stream()
              .collect(java.util.stream.Collectors.toMap(ApplicationFormField::id, field -> field));
      List<ApplicationAgentAction> actions = new ArrayList<>();
      boolean needsUser = false;
      for (JsonNode actionNode : actionNodes) {
        ApplicationAgentAction.Type type =
            enumValue(ApplicationAgentAction.Type.class, requiredText(actionNode, "type", 30));
        String fieldId = optionalText(actionNode, "fieldId", 200);
        String value = optionalText(actionNode, "value", MAX_ACTION_VALUE_CHARACTERS);
        String reason = requiredText(actionNode, "reason", 500);
        JsonNode confidenceNode = actionNode.get("confidence");
        if (confidenceNode == null || !confidenceNode.isNumber()) {
          throw providerInvalid("confidence must be a number between 0 and 1");
        }
        double confidence = confidenceNode.doubleValue();
        if (confidence < 0 || confidence > 1) {
          throw providerInvalid("confidence must be between 0 and 1");
        }
        ApplicationFormField target = fieldById.get(fieldId);
        if (target != null
            && type != ApplicationAgentAction.Type.COMPLETE
            && requiresUserReview(target)) {
          type = ApplicationAgentAction.Type.REQUEST_USER;
          value = "";
          reason =
              "Review required for protected or unconfirmed personal question: " + target.label();
          confidence = 1.0;
        }
        validateAction(type, fieldId, value, fieldById);
        needsUser |= type == ApplicationAgentAction.Type.REQUEST_USER;
        actions.add(new ApplicationAgentAction(type, fieldId, value, reason, confidence));
      }
      List<String> warnings = new ArrayList<>();
      JsonNode warningNodes = root.path("warnings");
      if (!warningNodes.isMissingNode() && !warningNodes.isArray()) {
        throw providerInvalid("warnings must be an array");
      }
      if (warningNodes.isArray()) {
        for (JsonNode warning : warningNodes) {
          if (!warning.isString() || warning.stringValue().length() > 500) {
            throw providerInvalid("warnings must contain bounded text");
          }
          warnings.add(warning.stringValue().strip());
        }
      }
      return new ApplicationAgentPlan(
          needsUser ? ApplicationAgentPlan.Status.NEEDS_USER : status,
          List.copyOf(actions),
          List.copyOf(warnings),
          properties.model(),
          properties.promptVersion(),
          completion.inputTokens(),
          completion.outputTokens());
    } catch (ApplicationAgentException exception) {
      throw exception;
    } catch (JacksonException | IllegalArgumentException exception) {
      throw providerInvalid("The agent returned invalid JSON", exception);
    }
  }

  private static void validateAction(
      ApplicationAgentAction.Type type,
      String fieldId,
      String value,
      Map<String, ApplicationFormField> fieldById) {
    if (type == ApplicationAgentAction.Type.COMPLETE) {
      if (!fieldId.isEmpty() || !value.isEmpty()) {
        throw providerInvalid("COMPLETE cannot target a field");
      }
      return;
    }
    ApplicationFormField field = fieldById.get(fieldId);
    if (field == null) {
      throw providerInvalid("An action referenced an unknown field");
    }
    if (type != ApplicationAgentAction.Type.REQUEST_USER && requiresUserReview(field)) {
      throw providerInvalid("A review-only field must be returned as REQUEST_USER");
    }
    switch (type) {
      case SET_TEXT -> {
        if (!TEXT_TYPES.contains(field.type()) || value.isBlank()) {
          throw providerInvalid("SET_TEXT requires a text-like field and a non-empty value");
        }
      }
      case SELECT -> {
        if (!Set.of("select", "radio").contains(field.type())
            || field.options().stream().noneMatch(value::equals)) {
          throw providerInvalid("SELECT must use an exact supplied option");
        }
      }
      case CHECK -> {
        if (!"checkbox".equals(field.type()) || !Set.of("true", "false").contains(value)) {
          throw providerInvalid("CHECK requires a checkbox and a boolean value");
        }
      }
      case REQUEST_USER -> {
        if (!value.isEmpty()) {
          throw providerInvalid("REQUEST_USER cannot supply a value");
        }
      }
      case COMPLETE -> throw new IllegalStateException("COMPLETE is validated separately");
    }
  }

  private static boolean requiresUserReview(ApplicationFormField field) {
    String normalizedLabel = field.label().toLowerCase(Locale.ROOT);
    return REVIEW_ONLY_FIELD_TERMS.stream().anyMatch(normalizedLabel::contains);
  }

  private static <T extends Enum<T>> T enumValue(Class<T> type, String value) {
    try {
      return Enum.valueOf(type, value);
    } catch (IllegalArgumentException exception) {
      throw providerInvalid("The agent returned an unsupported enum value", exception);
    }
  }

  private static String requiredText(JsonNode node, String field, int maximumLength) {
    String value = optionalText(node, field, maximumLength);
    if (value.isEmpty()) {
      throw providerInvalid(field + " must be non-empty text");
    }
    return value;
  }

  private static String optionalText(JsonNode node, String field, int maximumLength) {
    JsonNode value = node.get(field);
    if (value == null || value.isNull()) {
      return "";
    }
    if (!value.isString() || value.stringValue().length() > maximumLength) {
      throw providerInvalid(field + " must be bounded text");
    }
    return value.stringValue().strip();
  }

  private static boolean blank(String value) {
    return value == null || value.isBlank();
  }

  private static String bounded(String value, int maximumLength) {
    if (value == null) {
      return "";
    }
    String stripped = value.strip();
    return stripped.length() <= maximumLength ? stripped : stripped.substring(0, maximumLength);
  }

  private static ApplicationAgentException invalid(String message) {
    return new ApplicationAgentException(ApplicationAgentException.Reason.INVALID_REQUEST, message);
  }

  private static ApplicationAgentException invalid(String message, Throwable cause) {
    return new ApplicationAgentException(
        ApplicationAgentException.Reason.INVALID_REQUEST, message, cause);
  }

  private static ApplicationAgentException providerInvalid(String message) {
    return new ApplicationAgentException(
        ApplicationAgentException.Reason.PROVIDER_FAILURE,
        "The application agent returned an invalid plan: " + message);
  }

  private static ApplicationAgentException providerInvalid(String message, Throwable cause) {
    return new ApplicationAgentException(
        ApplicationAgentException.Reason.PROVIDER_FAILURE,
        "The application agent returned an invalid plan: " + message,
        cause);
  }

  private record NormalizedRequest(
      String pageUrl, String pageTitle, String jobText, List<ApplicationFormField> fields) {}
}
