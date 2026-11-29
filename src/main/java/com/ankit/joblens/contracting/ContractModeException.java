package com.ankit.joblens.contracting;

public class ContractModeException extends RuntimeException {
  private final Reason reason;

  public ContractModeException(Reason reason, String message) {
    super(message);
    this.reason = reason;
  }

  public ContractModeException(Reason reason, String message, Throwable cause) {
    super(message, cause);
    this.reason = reason;
  }

  public Reason reason() {
    return reason;
  }

  public enum Reason {
    DISABLED,
    NOT_CONFIGURED,
    NOT_FOUND,
    INVALID,
    CONFLICT,
    PROVIDER_FAILURE,
    INVALID_WEBHOOK
  }
}
