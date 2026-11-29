package com.ankit.joblens.applicationagent;

import java.util.List;

public record ApplicationAgentPlanRequest(
    String pageUrl, String pageTitle, String jobText, List<ApplicationFormField> fields) {}
