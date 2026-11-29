package com.ankit.joblens.applicationagent;

public class ApplicationAgentException extends RuntimeException {
  private final Reason reason;

  public ApplicationAgentException(Reason reason, String message) {
    super(message);
    this.reason = reason;
  }

  public ApplicationAgentException(Reason reason, String message, Throwable cause) {
    super(message, cause);
    this.reason = reason;
  }

  public Reason reason() {
    return reason;
  }

  public enum Reason {
    NOT_CONFIGURED,
    INVALID_REQUEST,
    PROVIDER_FAILURE,
    CONFLICT,
    NOT_FOUND
  }
}
