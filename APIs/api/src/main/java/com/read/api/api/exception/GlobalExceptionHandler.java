package com.read.api.api.exception;

import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.read.api.api.dto.ResponseHTTP;
import com.read.api.domain.utils.ValidationErrorItem;
import com.read.api.domain.utils.ValidationErrorResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(
            ConstraintViolationException.class
    )
    public ResponseEntity<ResponseHTTP<Void>> handleConstraintViolation(
            ConstraintViolationException exception
    ) {

        String message =
                exception.getConstraintViolations()
                        .stream()
                        .findFirst()
                        .map(ConstraintViolation::getMessage)
                        .orElse("Validation error");

        log.warn(
                "Validation error: {}",
                message
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(
                        ResponseHTTP.error(message)
                );
    }

    @ExceptionHandler(
            NoResourceFoundException.class
    )
    public ResponseEntity<ResponseHTTP<String>> handleNoResourceFound(
            NoResourceFoundException exception
    ) {

        log.warn(
                "Resource not found: {}",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(
                        ResponseHTTP.error(
                                exception.getMessage()
                        )
                );
    }

    @ExceptionHandler(
            UsernameNotFoundException.class
    )
    public ResponseEntity<ResponseHTTP<String>> handleNotFound(
            UsernameNotFoundException exception
    ) {

        log.warn(
                "User not found: {}",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(
                        ResponseHTTP.error(
                                exception.getMessage()
                        )
                );
    }

    @ExceptionHandler(
            ResponseStatusException.class
    )
    public ResponseEntity<ResponseHTTP<String>> handleResponseStatusException(
            ResponseStatusException exception
    ) {

        log.warn(
                exception.getMessage()
        );

        return ResponseEntity
                .status(exception.getStatusCode())
                .body(
                        ResponseHTTP.error(
                                exception.getReason()
                        )
                );
    }

    @ExceptionHandler(
            DisabledException.class
    )
    public ResponseEntity<ResponseHTTP<String>> handleDisabled(
            DisabledException exception
    ) {

        log.warn(
                "Disabled account access attempt: {}",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(
                        ResponseHTTP.error(
                                exception.getMessage()
                        )
                );
    }

    @ExceptionHandler(
            LockedException.class
    )
    public ResponseEntity<ResponseHTTP<String>> handleLocked(
            LockedException exception
    ) {

        log.warn(
                "Locked account access attempt: {}",
                exception.getMessage()
        );

        return ResponseEntity
                .status(HttpStatus.LOCKED)
                .body(
                        ResponseHTTP.error(
                                exception.getMessage()
                        )
                );
    }

    @ExceptionHandler(
            IllegalArgumentException.class
    )
    public ResponseEntity<ResponseHTTP<String>> handleBadRequest(
            IllegalArgumentException exception
    ) {

        log.warn(
                "Bad request: {}",
                exception.getMessage()
        );

        return ResponseEntity
                .badRequest()
                .body(
                        ResponseHTTP.error(
                                exception.getMessage()
                        )
                );
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ResponseHTTP<Void>> handleAccessDenied(AccessDeniedException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ResponseHTTP.error("Access denied"));
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ResponseHTTP<Void>> handleUnreadable(Exception exception) {
        return ResponseEntity.badRequest().body(ResponseHTTP.error("Invalid request"));
    }

    /** Erros que o próprio Spring já classifica: parâmetro ausente, método não permitido, entre outros. */
    @ExceptionHandler({ServletRequestBindingException.class, HttpRequestMethodNotSupportedException.class, HandlerMethodValidationException.class})
    public ResponseEntity<ResponseHTTP<Void>> handleSpring(Exception exception) {
        var status = ((ErrorResponse) exception).getStatusCode();
        return ResponseEntity.status(status).body(ResponseHTTP.error(((ErrorResponse) exception).getBody().getDetail()));
    }

    @ExceptionHandler(
            Exception.class
    )
    public ResponseEntity<ResponseHTTP<String>> handleGeneric(
            Exception exception
    ) {

        log.error(
                "Unexpected internal error",
                exception
        );

        return ResponseEntity
                .status(
                        HttpStatus.INTERNAL_SERVER_ERROR
                )
                .body(
                        ResponseHTTP.error(
                                "Internal server error"
                        )
                );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ResponseHTTP<ValidationErrorResponse>> handleMethodArgumentNotValid(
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
                .body(ResponseHTTP.error(response, "Input error", null));
    }

}