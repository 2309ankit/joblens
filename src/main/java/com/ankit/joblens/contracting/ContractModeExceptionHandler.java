package com.ankit.joblens.contracting;

import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ContractModeExceptionHandler {

  @ExceptionHandler(ContractModeException.class)
  ResponseEntity<Map<String, Object>> handle(ContractModeException exception) {
    HttpStatus status =
        switch (exception.reason()) {
          case DISABLED, NOT_CONFIGURED, CONFLICT -> HttpStatus.CONFLICT;
          case NOT_FOUND -> HttpStatus.NOT_FOUND;
          case INVALID, INVALID_WEBHOOK -> HttpStatus.BAD_REQUEST;
          case PROVIDER_FAILURE -> HttpStatus.BAD_GATEWAY;
        };
    return ResponseEntity.status(status)
        .body(
            Map.of(
                "timestamp",
                Instant.now().toString(),
                "status",
                status.value(),
                "error",
                "CONTRACT_MODE_" + exception.reason().name(),
                "message",
                exception.getMessage()));
  }
}
