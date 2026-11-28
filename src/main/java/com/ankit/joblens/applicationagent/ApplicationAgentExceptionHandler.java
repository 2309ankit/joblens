package com.ankit.joblens.applicationagent;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = ApplicationAgentController.class)
public class ApplicationAgentExceptionHandler {

  @ExceptionHandler(ApplicationAgentException.class)
  ResponseEntity<Map<String, String>> handle(ApplicationAgentException exception) {
    HttpStatus status =
        switch (exception.reason()) {
          case NOT_CONFIGURED -> HttpStatus.SERVICE_UNAVAILABLE;
          case INVALID_REQUEST -> HttpStatus.BAD_REQUEST;
          case PROVIDER_FAILURE -> HttpStatus.BAD_GATEWAY;
          case CONFLICT -> HttpStatus.CONFLICT;
          case NOT_FOUND -> HttpStatus.NOT_FOUND;
        };
    return ResponseEntity.status(status)
        .body(
            Map.of(
                "error",
                "APPLICATION_AGENT_" + exception.reason().name(),
                "message",
                exception.getMessage()));
  }
}
