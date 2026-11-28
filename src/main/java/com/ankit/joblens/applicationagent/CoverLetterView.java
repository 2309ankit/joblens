package com.ankit.joblens.applicationagent;

import java.util.List;
import java.util.UUID;

public record CoverLetterView(
    UUID id,
    boolean cached,
    String jobTitle,
    String company,
    String subject,
    String salutation,
    List<GeneratedCoverLetter.Paragraph> paragraphs,
    String closing,
    String filename,
    String downloadUrl,
    String model,
    String promptVersion,
    Integer inputTokens,
    Integer outputTokens) {}
