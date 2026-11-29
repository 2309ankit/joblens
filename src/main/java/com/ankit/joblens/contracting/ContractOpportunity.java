package com.ankit.joblens.contracting;

public record ContractOpportunity(
    long applicationId,
    long candidateProfileId,
    String applicationStatus,
    String title,
    String company,
    String location,
    String description,
    String employmentType,
    String sourceUrl,
    String candidateSummary,
    String candidateSkills) {}
