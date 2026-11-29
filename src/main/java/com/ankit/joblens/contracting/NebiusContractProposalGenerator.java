package com.ankit.joblens.contracting;

import com.ankit.joblens.intelligence.ChatCompletionResult;
import com.ankit.joblens.intelligence.NebiusChatCompletionClient;
import com.ankit.joblens.intelligence.NebiusChatCompletionException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.reactive.function.client.WebClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class NebiusContractProposalGenerator implements ContractProposalGenerator {
  private static final String SYSTEM_PROMPT =
      """
      You turn one freelance or contract opportunity into a concise, evidence-backed service
      proposal. Return JSON only with this exact shape:
      {"title":"...","summary":"...","items":[
        {"title":"...","description":"...","percentage":40,"evidence":"..."}
      ]}

      Rules:
      - Create 2 to 4 deliverable items.
      - Percentages are positive integers and must sum to exactly 100.
      - Use only work supported by the supplied opportunity description and candidate evidence.
      - Evidence must quote or tightly paraphrase the supplied opportunity; never invent claims.
      - Do not choose a price, currency, dates, legal terms, or payment terms.
      - Do not claim employment, certification, availability, or experience absent from the input.
      - Keep the title under 120 characters, summary under 600 characters, item titles under 100
        characters, descriptions under 500 characters, and evidence under 400 characters.
      """;

  private final ObjectMapper objectMapper;
  private final ContractModeProperties properties;
  private final NebiusChatCompletionClient client;

  public NebiusContractProposalGenerator(
      WebClient.Builder webClientBuilder,
      ObjectMapper objectMapper,
      ContractModeProperties properties) {
    this.objectMapper = objectMapper;
    this.properties = properties;
    this.client =
        new NebiusChatCompletionClient(webClientBuilder, objectMapper, properties.aiBaseUrl());
  }

  @Override
  public GeneratedContractProposal generate(ContractOpportunity opportunity) {
    if (!properties.aiConfigured()) {
      throw new ContractModeException(
          ContractModeException.Reason.NOT_CONFIGURED, "Contract proposal AI is not configured");
    }
    ChatCompletionResult completion;
    try {
      completion =
          client.complete(
              properties.aiApiKey(),
              properties.aiModel(),
              SYSTEM_PROMPT,
              input(opportunity),
              properties.aiMaxOutputTokens(),
              properties.aiTimeout());
    } catch (NebiusChatCompletionException exception) {
      throw new ContractModeException(
          ContractModeException.Reason.PROVIDER_FAILURE,
          "The AI proposal could not be generated right now",
          exception);
    }
    return parse(completion);
  }

  private String input(ContractOpportunity opportunity) {
    Map<String, Object> input = new LinkedHashMap<>();
    input.put("role_title", bounded(opportunity.title(), 300));
    input.put("company", bounded(opportunity.company(), 200));
    input.put("location", bounded(opportunity.location(), 200));
    input.put("employment_type", bounded(opportunity.employmentType(), 80));
    input.put("opportunity_description", bounded(opportunity.description(), 8000));
    input.put("candidate_summary", bounded(opportunity.candidateSummary(), 1200));
    input.put("candidate_production_skills", bounded(opportunity.candidateSkills(), 2000));
    try {
      return objectMapper.writeValueAsString(input);
    } catch (JacksonException exception) {
      throw new ContractModeException(
          ContractModeException.Reason.INVALID,
          "The opportunity could not be prepared for proposal generation",
          exception);
    }
  }

  private GeneratedContractProposal parse(ChatCompletionResult completion) {
    try {
      JsonNode root = objectMapper.readTree(completion.content());
      String title = requiredText(root, "title", 120);
      String summary = requiredText(root, "summary", 600);
      JsonNode itemNodes = root.path("items");
      if (!itemNodes.isArray() || itemNodes.size() < 2 || itemNodes.size() > 4) {
        throw invalid("items must contain between 2 and 4 deliverables");
      }
      List<GeneratedContractProposal.Item> items = new ArrayList<>();
      int totalPercentage = 0;
      for (JsonNode itemNode : itemNodes) {
        int percentage = itemNode.path("percentage").asInt(-1);
        if (percentage < 1 || percentage > 99) {
          throw invalid("every item percentage must be between 1 and 99");
        }
        totalPercentage += percentage;
        items.add(
            new GeneratedContractProposal.Item(
                requiredText(itemNode, "title", 100),
                requiredText(itemNode, "description", 500),
                percentage,
                requiredText(itemNode, "evidence", 400)));
      }
      if (totalPercentage != 100) {
        throw invalid("item percentages must sum to 100");
      }
      return new GeneratedContractProposal(
          title,
          summary,
          List.copyOf(items),
          properties.aiModel(),
          properties.promptVersion(),
          completion.inputTokens(),
          completion.outputTokens());
    } catch (ContractModeException exception) {
      throw exception;
    } catch (JacksonException exception) {
      throw new ContractModeException(
          ContractModeException.Reason.PROVIDER_FAILURE,
          "The AI returned an invalid proposal",
          exception);
    }
  }

  private static String requiredText(JsonNode node, String field, int maximumLength) {
    JsonNode value = node.get(field);
    if (value == null || !value.isString()) {
      throw invalid(field + " must be text");
    }
    String text = value.stringValue().trim();
    if (text.isEmpty() || text.length() > maximumLength) {
      throw invalid(field + " has an invalid length");
    }
    return text;
  }

  private static String bounded(String value, int maximumLength) {
    if (value == null) {
      return "";
    }
    String normalized = value.strip();
    return normalized.length() <= maximumLength
        ? normalized
        : normalized.substring(0, maximumLength);
  }

  private static ContractModeException invalid(String reason) {
    return new ContractModeException(
        ContractModeException.Reason.PROVIDER_FAILURE,
        "The AI returned an invalid proposal: " + reason);
  }
}
