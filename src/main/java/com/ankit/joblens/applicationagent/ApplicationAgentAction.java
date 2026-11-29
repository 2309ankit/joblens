package com.ankit.joblens.applicationagent;

public record ApplicationAgentAction(
    Type type, String fieldId, String value, String reason, double confidence) {

  public enum Type {
    SET_TEXT,
    SELECT,
    CHECK,
    REQUEST_USER,
    COMPLETE
  }
}
