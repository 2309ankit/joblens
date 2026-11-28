package com.ankit.joblens.applicationagent;

import java.util.List;

public record ApplicationAgentPlan(
    Status status,
    List<ApplicationAgentAction> actions,
    List<String> warnings,
    String model,
    String promptVersion,
    Integer inputTokens,
    Integer outputTokens) {

  public enum Status {
    READY,
    NEEDS_USER,
    COMPLETE
  }
}
