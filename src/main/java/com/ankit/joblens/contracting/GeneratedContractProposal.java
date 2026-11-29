package com.ankit.joblens.contracting;

import java.util.List;

public record GeneratedContractProposal(
    String title,
    String summary,
    List<Item> items,
    String modelId,
    String promptVersion,
    Integer inputTokens,
    Integer outputTokens) {

  public record Item(String title, String description, int percentage, String evidence) {}
}
