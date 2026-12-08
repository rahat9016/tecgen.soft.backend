/*
 * Copyright (c) 2026 FamilieMunshi. All rights reserved.
 * Author: Minhazur Rahman <minhazur>
 */
package com.tecgensoft.common.exceptions;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.security.authentication.BadCredentialsException;

@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final ErrorUtils errorUtils;

    // 1. DTO Payload Field Validation Failures (@Valid @RequestBody) -> 400
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpServletRequest request) {

        List<FieldErrorDto> fieldErrors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> new FieldErrorDto(
                        error.getField(),
                        formatValidationCode(error.getCode()),
                        error.getDefaultMessage()
                ))
                .toList();

        log.warn("Validation failed on {} '{}': {} field error(s)",
                request.getMethod(), request.getRequestURI(), fieldErrors.size());

        ErrorResponse response = ErrorResponse.withFieldErrors(
                HttpStatus.BAD_REQUEST.value(),
                "VALIDATION_FAILED",
                "Input validation failed for one or more fields",
                fieldErrors
        );

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    // 2. Query / Path Parameter Constraint Violations -> 400
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(
            ConstraintViolationException ex, HttpServletRequest request) {

        List<FieldErrorDto> fieldErrors = ex.getConstraintViolations()
                .stream()
                .map(violation -> {
                    String propertyPath = violation.getPropertyPath().toString();
                    String fieldName = propertyPath.contains(".")
                            ? propertyPath.substring(propertyPath.lastIndexOf('.') + 1)
                            : propertyPath;
                    String annotationCode = violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName();

                    return new FieldErrorDto(
                            fieldName,
                            formatValidationCode(annotationCode),
                            violation.getMessage()
                    );
                })
                .toList();

        log.warn("Constraint violation on {} '{}'", request.getMethod(), request.getRequestURI());

        ErrorResponse response = ErrorResponse.withFieldErrors(
                HttpStatus.BAD_REQUEST.value(),
                "CONSTRAINT_VIOLATION",
                "Parameter validation failed",
                fieldErrors
        );

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    // 3. Resource Not Found Exception -> 404
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleResourceNotFoundException(
            ResourceNotFoundException ex, HttpServletRequest request, Locale locale) {

        log.warn("Resource not found on {} '{}': {}", request.getMethod(), request.getRequestURI(), ex.getMessageKey());

        String resolvedMessage = errorUtils.resolveMessage(ex.getMessageKey(), ex.getMessageParams(), locale);

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                "RESOURCE_NOT_FOUND",
                resolvedMessage
        );

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    // 4. Conflict Exception -> 409
    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ErrorResponse> handleConflictException(
            ConflictException ex, HttpServletRequest request, Locale locale) {

        log.warn("Conflict Exception on {} '{}': key='{}'", request.getMethod(), request.getRequestURI(), ex.getMessageKey());

        String resolvedMessage = errorUtils.resolveMessage(ex.getMessageKey(), ex.getMessageParams(), locale);

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                "RESOURCE_CONFLICT",
                resolvedMessage
        );

        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    // 5. Custom Business Rule Exceptions -> 400
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinessException(
            BusinessException ex, HttpServletRequest request, Locale locale) {

        log.warn("Business Exception on {} '{}': key='{}'", request.getMethod(), request.getRequestURI(), ex.getMessageKey());

        String resolvedMessage = errorUtils.resolveMessage(ex.getMessageKey(), ex.getMessageParams(), locale);

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                "BUSINESS_RULE_VIOLATION",
                resolvedMessage
        );

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    // 6. Spring Security Authentication Failure -> 401
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationException(
            AuthenticationException ex, HttpServletRequest request) {

        log.warn("Authentication failed on {} '{}'", request.getMethod(), request.getRequestURI());

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.UNAUTHORIZED.value(),
                "UNAUTHORIZED",
                "Full authentication is required to access this resource"
        );

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
    }

    // 6.1 Spring Security Bad Credentials -> 401
    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentials(
            BadCredentialsException ex
    ) {
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(
                        ErrorResponse.of(
                                HttpStatus.UNAUTHORIZED.value(),
                                "INVALID_CREDENTIALS",
                                "Invalid email or password"
                        )
                );
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatusException(
            ResponseStatusException ex,
            HttpServletRequest request
    ) {
        log.warn(
                "Response status exception on {} '{}': {}",
                request.getMethod(),
                request.getRequestURI(),
                ex.getReason()
        );

        ErrorResponse response = ErrorResponse.of(
                ex.getStatusCode().value(),
                "INVALID_REFRESH_TOKEN",
                ex.getReason() != null
                        ? ex.getReason()
                        : "Request failed"
        );

        return ResponseEntity
                .status(ex.getStatusCode())
                .body(response);
    }

    // 7. Spring Security Access Denied -> 403
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException(
            AccessDeniedException ex, HttpServletRequest request) {

        log.warn("Access denied on {} '{}'", request.getMethod(), request.getRequestURI());

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.FORBIDDEN.value(),
                "FORBIDDEN",
                "You do not have permission to access this resource"
        );

        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    // 8. Malformed JSON Request -> 400
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpServletRequest request) {

        log.warn("Malformed JSON request on {} '{}'", request.getMethod(), request.getRequestURI());

        // VALID JSON, BUT A FIELD HAS THE WRONG TYPE OR AN UNKNOWN ENUM VALUE
        if (ex.getMostSpecificCause() instanceof MismatchedInputException mismatch) {
            String field = mismatch.getPath().stream()
                    .map(ref -> ref.getPropertyName() != null ? ref.getPropertyName() : "[" + ref.getIndex() + "]")
                    .collect(Collectors.joining(".")).replace(".[", "[");
            Class<?> targetType = mismatch.getTargetType();

            String message;
            if (mismatch instanceof InvalidFormatException invalid && targetType != null && targetType.isEnum()) {
                String allowed = Arrays.stream(targetType.getEnumConstants())
                        .map(Object::toString)
                        .collect(Collectors.joining(", "));
                message = String.format("Invalid value '%s' for field '%s'. Allowed values: %s",
                        invalid.getValue(), field, allowed);
            } else {
                String expected = targetType != null ? targetType.getSimpleName() : "a different type";
                message = String.format("Field '%s' must be of type '%s'", field, expected);
            }

            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ErrorResponse.withFieldErrors(
                    HttpStatus.BAD_REQUEST.value(),
                    "INVALID_FIELD_VALUE",
                    message,
                    List.of(new FieldErrorDto(field, "INVALID_VALUE", message))
            ));
        }

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                "MALFORMED_JSON_REQUEST",
                "Failed to read HTTP request body. Verify JSON syntax."
        );

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    // 9. Method Argument Type Mismatch -> 400
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatch(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {

        String requiredType = ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "unknown";
        String message = String.format("Parameter '%s' must be of type '%s'", ex.getName(), requiredType);

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                "TYPE_MISMATCH",
                message
        );

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    // 10. HTTP Method Not Supported -> 405 (Preserves Allow Header)
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {

        String message = String.format("HTTP method '%s' is not supported for this endpoint.", ex.getMethod());

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.METHOD_NOT_ALLOWED.value(),
                "METHOD_NOT_ALLOWED",
                message
        );

        ResponseEntity.BodyBuilder builder = ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED);
        if (ex.getSupportedHttpMethods() != null && !ex.getSupportedHttpMethods().isEmpty()) {
            builder.allow(ex.getSupportedHttpMethods().toArray(HttpMethod[]::new));
        }

        return builder.body(response);
    }

    // 11. Unsupported Media Type -> 415
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMediaTypeNotSupported(
            HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {

        String message = String.format("Media type '%s' is not supported.", ex.getContentType());

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE.value(),
                "UNSUPPORTED_MEDIA_TYPE",
                message
        );

        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(response);
    }

    // 12. Endpoint Route Not Found -> 404
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFound(
            NoResourceFoundException ex, HttpServletRequest request) {

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                "ENDPOINT_NOT_FOUND",
                String.format("No route found for %s %s", request.getMethod(), request.getRequestURI())
        );

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    // 13. Database Constraint Violations -> 409
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(
            DataIntegrityViolationException ex, HttpServletRequest request) {

        log.warn("Database constraint violation on {} '{}': {}",
                request.getMethod(), request.getRequestURI(), ex.getMostSpecificCause().getMessage());

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                "DATA_INTEGRITY_VIOLATION",
                "Database constraint violation. Operation conflicts with existing data."
        );

        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    // 14. Database Service Unavailability -> 503
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorResponse> handleDataAccessException(
            DataAccessException ex, HttpServletRequest request) {

        log.error("Database Failure on {} '{}' | Cause: {}",
                request.getMethod(), request.getRequestURI(), ex.getMostSpecificCause().getMessage(), ex);

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                "DATABASE_UNAVAILABLE",
                "Database service is currently unavailable. Please try again later."
        );

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
    }

    // 15. Downstream Service Unavailability -> 503
    @ExceptionHandler({RestClientException.class, WebClientResponseException.class})
    public ResponseEntity<ErrorResponse> handleExternalServiceException(
            Exception ex, HttpServletRequest request) {

        log.error("Downstream Service Failure on {} '{}': {}",
                request.getMethod(), request.getRequestURI(), ex.getMessage(), ex);

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                "EXTERNAL_SERVICE_UNAVAILABLE",
                "Downstream service is currently unavailable. Please try again later."
        );

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
    }

    // 16. File System & MinIO S3 I/O Failures -> 500
    @ExceptionHandler(IOException.class)
    public ResponseEntity<ErrorResponse> handleIOException(
            IOException ex, HttpServletRequest request) {

        log.error("File I/O Failure on {} '{}': {}",
                request.getMethod(), request.getRequestURI(), ex.getMessage(), ex);

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "STORAGE_ERROR",
                "File storage system encountered an error processing your request."
        );

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    // 17. Custom Infrastructure Exceptions -> 500
    @ExceptionHandler(SystemException.class)
    public ResponseEntity<ErrorResponse> handleSystemException(
            SystemException ex, HttpServletRequest request, Locale locale) {

        log.error("System Exception [{}] on {} '{}': {}",
                ex.getCode(), request.getMethod(), request.getRequestURI(), ex.getMessage(), ex);

        String resolvedMessage = errorUtils.resolveMessage(ex.getCode(), ex.getParams(), locale);
        if (resolvedMessage.equals(ex.getCode())) {
            resolvedMessage = "An internal infrastructure error occurred. Please try again later.";
        }

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                ex.getCode(),
                resolvedMessage
        );

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    // 18. Unhandled Runtime Fallback -> 500
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnhandledException(
            Exception ex, HttpServletRequest request, Locale locale) {

        log.error("Unhandled Runtime Bug on {} '{}'", request.getMethod(), request.getRequestURI(), ex);

        String resolvedMessage = errorUtils.resolveMessage("internalServerError", null, locale);
        if (resolvedMessage.equals("internalServerError")) {
            resolvedMessage = "An unexpected error occurred. Please contact support.";
        }

        ErrorResponse response = ErrorResponse.of(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "INTERNAL_SERVER_ERROR",
                resolvedMessage
        );

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    private String formatValidationCode(String code) {
        if (code == null || code.isBlank()) return "INVALID";
        return code.replaceAll("([a-z])([A-Z])", "$1_$2").toUpperCase();
    }
}