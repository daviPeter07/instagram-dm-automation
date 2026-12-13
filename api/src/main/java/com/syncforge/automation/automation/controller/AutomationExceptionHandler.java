package com.syncforge.automation.automation.controller;

import com.syncforge.automation.automation.exception.AccountNotConnectedException;
import com.syncforge.automation.automation.exception.AutomationNotFoundException;
import com.syncforge.automation.automation.exception.InvalidAutomationException;
import java.util.List;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Erros de campo voltam em {@code errors}, para o formulário mostrar cada um no lugar certo. */
@RestControllerAdvice(basePackageClasses = AutomationController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class AutomationExceptionHandler {

    record FieldError(String field, String message) {}

    @ExceptionHandler
    ProblemDetail invalidFields(MethodArgumentNotValidException e) {
        return invalid(e.getFieldErrors().stream()
                .map(error -> new FieldError(listName(error.getField()), error.getDefaultMessage()))
                .toList());
    }

    @ExceptionHandler
    ProblemDetail brokenRule(InvalidAutomationException e) {
        return invalid(List.of(new FieldError(e.getField(), e.getMessage())));
    }

    @ExceptionHandler
    ProblemDetail notFound(AutomationNotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail notConnected(AccountNotConnectedException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    private static ProblemDetail invalid(List<FieldError> errors) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Confira os campos destacados");
        problem.setProperty("errors", errors);
        return problem;
    }

    /** {@code keywords[0]} vira {@code keywords}. */
    private static String listName(String field) {
        int bracket = field.indexOf('[');
        return bracket < 0 ? field : field.substring(0, bracket);
    }
}
