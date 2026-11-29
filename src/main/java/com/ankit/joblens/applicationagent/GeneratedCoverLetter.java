package com.ankit.joblens.applicationagent;

import java.util.List;

public record GeneratedCoverLetter(
    String jobTitle,
    String company,
    String subject,
    List<Paragraph> paragraphs,
    String model,
    String promptVersion,
    Integer inputTokens,
    Integer outputTokens) {

  public record Paragraph(String text, List<String> candidateEvidence, List<String> jobEvidence) {}
}
