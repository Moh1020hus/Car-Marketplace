package com.souqsayarat.shared.error;

import com.souqsayarat.shared.web.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

    /**
     * Converts a transport-neutral application exception into a consistent HTTP error response.
     *
     * @param exception application failure raised by a use case or adapter
     * @param request failed HTTP request
     * @return standardized HTTP error response
     */
    @ExceptionHandler(ApplicationException.class)
    ResponseEntity<ApiError> handleApplicationException(
            ApplicationException exception, HttpServletRequest request) {
        return response(statusFor(exception.type()), exception.type().name(),
                exception.getMessage(), Map.of(), request);
    }

    /**
     * Returns field-level details for request-body bean validation failures.
     *
     * @param exception body validation failure
     * @param request failed HTTP request
     * @return standardized validation error response
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> handleValidation(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        Map<String, String> fields = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                fields.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return response(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED",
                "Request validation failed", fields, request);
    }

    /**
     * Returns path-level details for constraint violations raised outside request-body binding.
     *
     * @param exception constraint validation failure
     * @param request failed HTTP request
     * @return standardized validation error response
     */
    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<ApiError> handleConstraintViolation(
            ConstraintViolationException exception, HttpServletRequest request) {
        Map<String, String> fields = new LinkedHashMap<>();
        exception.getConstraintViolations().forEach(violation ->
                fields.putIfAbsent(violation.getPropertyPath().toString(), violation.getMessage()));
        return response(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED",
                "Request validation failed", fields, request);
    }

    /**
     * Converts malformed JSON bodies into a client-safe bad-request response.
     *
     * @param exception unreadable request body failure
     * @param request failed HTTP request
     * @return standardized malformed-request response
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> handleMalformedBody(
            HttpMessageNotReadableException exception, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST",
                "Request body is malformed", Map.of(), request);
    }

    /**
     * Converts invalid parameter types into a client-safe bad-request response.
     *
     * @param exception request parameter conversion failure
     * @param request failed HTTP request
     * @return standardized parameter error response
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiError> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER",
                "Invalid value for parameter " + exception.getName(), Map.of(), request);
    }

    /**
     * Converts missing query parameters into a client-safe bad-request response.
     *
     * @param exception missing request parameter failure
     * @param request failed HTTP request
     * @return standardized parameter error response
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<ApiError> handleMissingParameter(
            MissingServletRequestParameterException exception, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, "MISSING_PARAMETER",
                "Missing required parameter " + exception.getParameterName(), Map.of(), request);
    }

    /**
     * Converts missing multipart fields into a client-safe bad-request response.
     *
     * @param exception missing multipart request part failure
     * @param request failed HTTP request
     * @return standardized multipart error response
     */
    @ExceptionHandler(MissingServletRequestPartException.class)
    ResponseEntity<ApiError> handleMissingPart(
            MissingServletRequestPartException exception, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, "MISSING_REQUEST_PART",
                "Missing required request part " + exception.getRequestPartName(), Map.of(), request);
    }

    /**
     * Converts multipart size-limit failures into HTTP 413 responses.
     *
     * @param exception upload size failure
     * @param request failed HTTP request
     * @return standardized payload-too-large response
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiError> handleUploadTooLarge(
            MaxUploadSizeExceededException exception, HttpServletRequest request) {
        return response(HttpStatus.PAYLOAD_TOO_LARGE, ErrorType.PAYLOAD_TOO_LARGE.name(),
                "Uploaded file exceeds the configured size limit", Map.of(), request);
    }

    /**
     * Converts database uniqueness and integrity races into a safe conflict response.
     *
     * @param exception persistence integrity failure
     * @param request failed HTTP request
     * @return standardized conflict response
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> handleDataIntegrity(
            DataIntegrityViolationException exception, HttpServletRequest request) {
        return response(HttpStatus.CONFLICT, ErrorType.CONFLICT.name(),
                "Request conflicts with existing data", Map.of(), request);
    }

    /**
     * Builds the shared API error envelope.
     *
     * @param status response status
     * @param code stable machine-readable error code
     * @param message safe user-facing message
     * @param fieldErrors optional field validation failures
     * @param request failed HTTP request
     * @return standardized response entity
     */
    private ResponseEntity<ApiError> response(HttpStatus status, String code, String message,
                                              Map<String, String> fieldErrors, HttpServletRequest request) {
        ApiError error = new ApiError(
                code,
                message,
                fieldErrors,
                Instant.now(),
                request.getRequestURI(),
                requestId(request)
        );
        return ResponseEntity.status(status).body(error);
    }

    /**
     * Maps each application error category to its corresponding HTTP status.
     *
     * @param type transport-neutral error category
     * @return matching HTTP status
     */
    private HttpStatus statusFor(ErrorType type) {
        return switch (type) {
            case BAD_REQUEST -> HttpStatus.BAD_REQUEST;
            case UNAUTHORIZED -> HttpStatus.UNAUTHORIZED;
            case EMAIL_NOT_VERIFIED -> HttpStatus.FORBIDDEN;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            case PAYMENT_REQUIRED -> HttpStatus.PAYMENT_REQUIRED;
            case PAYLOAD_TOO_LARGE -> HttpStatus.PAYLOAD_TOO_LARGE;
            case SERVICE_UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
        };
    }

    /**
     * Reads the correlation identifier assigned by the request filter.
     *
     * @param request current HTTP request
     * @return request identifier, or an empty string when unavailable
     */
    private String requestId(HttpServletRequest request) {
        Object requestId = request.getAttribute(RequestIdFilter.REQUEST_ATTRIBUTE);
        return requestId instanceof String value ? value : "";
    }

    record ApiError(
            String code,
            String message,
            Map<String, String> fieldErrors,
            Instant timestamp,
            String path,
            String requestId
    ) {
    }
}
