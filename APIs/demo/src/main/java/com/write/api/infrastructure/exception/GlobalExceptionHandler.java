package com.write.api.infrastructure.exception;

import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.ErrorResponse;
import org.springframework.http.converter.HttpMessageNotReadableException;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import org.springframework.security.access.AccessDeniedException;
import com.write.api.core.domain.exception.ConcurrentUpdateException;
import com.write.api.core.domain.exception.ConflictRuleException;
import com.write.api.core.domain.exception.BusinessRuleException;
import com.write.api.core.domain.exception.HttpException;
import lombok.extern.slf4j.Slf4j;
import com.write.api.adapters.in.web.shared.response.ResponseHttp;
import com.write.api.application.shared.validation.ValidationErrorItem;
import com.write.api.application.shared.validation.ValidationErrorResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(HttpException.class)
    public ResponseEntity<ResponseHttp<Void>> handleHttp(HttpException ex) {
        return error(ex.getStatus(), ex.getMessage());
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ResponseHttp<Void>> handleBusinessRule(BusinessRuleException ex) {
        return error(ex.getStatus(), ex.getMessage());
    }

    @ExceptionHandler({ConflictRuleException.class, ConcurrentUpdateException.class})
    public ResponseEntity<ResponseHttp<Void>> handleConflict(RuntimeException ex) {
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ResponseHttp<Void>> handleAccessDenied(AccessDeniedException ex) {
        return error(HttpStatus.FORBIDDEN, "You do not have permission to access this resource");
    }

    @ExceptionHandler(RequestNotPermitted.class)
    public ResponseEntity<ResponseHttp<Void>> handleRateLimit(RequestNotPermitted ex) {
        return error(HttpStatus.TOO_MANY_REQUESTS, "Too many requests");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ResponseHttp<Void>> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return error(HttpStatus.BAD_REQUEST, "Malformed request body");
    }

    /** O detalhe vai para o log; o cliente nunca recebe mensagem interna. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ResponseHttp<Void>> handleUnexpected(Exception ex) {
        if (ex instanceof ErrorResponse response) {
            HttpStatus status = HttpStatus.valueOf(response.getStatusCode().value());
            return error(status, status.getReasonPhrase());
        }

        if (ex instanceof MethodArgumentTypeMismatchException) {
            return error(HttpStatus.BAD_REQUEST, "Invalid parameter");
        }

        log.error("Unhandled exception", ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error");
    }

    private ResponseEntity<ResponseHttp<Void>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(ResponseHttp.error(message, null));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ResponseHttp<Void>> handleConstraintViolation(
            ConstraintViolationException ex
    ) {

        String message = ex.getConstraintViolations()
                .stream()
                .findFirst()
                .map(ConstraintViolation::getMessage)
                .orElse("Validation error");

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(
                        ResponseHttp.error(
                                message,
                                null
                        )
                );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ResponseHttp<ValidationErrorResponse>> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex
    ) {

        Map<String, List<ValidationErrorItem>> errors =
                ex.getBindingResult()
                        .getFieldErrors()
                        .stream()
                        .collect(Collectors.groupingBy(
                                FieldError::getField,
                                Collectors.mapping(
                                        fieldError -> new ValidationErrorItem(
                                                fieldError.getCode(),
                                                fieldError.getDefaultMessage()
                                        ),
                                        Collectors.toList()
                                )
                        ));

        ValidationErrorResponse response =
                new ValidationErrorResponse(
                        false,
                        "Validation error",
                        errors,
                        null
                );

        return ResponseEntity
                .badRequest()
                .body(ResponseHttp.error(response, "Input error", null));
    }

}