package com.payinsight.service.rest;

import com.payinsight.exception.AccessDeniedException;
import com.payinsight.exception.AuthenticationException;
import com.payinsight.exception.ConflictException;
import com.payinsight.exception.NotFoundException;
import com.payinsight.exception.PayInsightException;
import com.payinsight.exception.TooManyAttemptsException;
import com.payinsight.exception.ValidationException;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Turns application exceptions into HTTP status codes with a JSON {@link ApiError} body. */
public final class ApiExceptionMappers {

    private static final Logger LOGGER = Logger.getLogger(ApiExceptionMappers.class.getName());

    private ApiExceptionMappers() {
    }

    private static Response json(int status, String error, String message, List<String> details) {
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ApiError(status, error, message, details))
                .build();
    }

    /** 401 Unauthorized */
    @Provider
    public static class Unauthenticated implements ExceptionMapper<AuthenticationException> {
        @Override
        public Response toResponse(AuthenticationException e) {
            return Response.status(401).header("WWW-Authenticate", "Bearer realm=\"PayInsight\"").type(MediaType.APPLICATION_JSON)
                    .entity(new ApiError(401, "UNAUTHORIZED", e.getMessage(), List.of())).build();
        }
    }

    /** 403 Forbidden */
    @Provider
    public static class Forbidden implements ExceptionMapper<AccessDeniedException> {
        @Override
        public Response toResponse(AccessDeniedException e) {
            return json(403, "FORBIDDEN", e.getMessage(), List.of());
        }
    }

    /** 429 Too Many Requests */
    @Provider
    public static class TooMany implements ExceptionMapper<TooManyAttemptsException> {
        @Override
        public Response toResponse(TooManyAttemptsException e) {
            return Response.status(429).header("Retry-After", "900").type(MediaType.APPLICATION_JSON)
                    .entity(new ApiError(429, "TOO_MANY_ATTEMPTS", e.getMessage(), List.of())).build();
        }
    }

    /** 400 Bad Request */
    @Provider
    public static class Validation implements ExceptionMapper<ValidationException> {
        @Override
        public Response toResponse(ValidationException e) {
            return json(400, "VALIDATION_FAILED", e.getMessage(), e.getErrors());
        }
    }

    /** 404 Not Found */
    @Provider
    public static class NotFound implements ExceptionMapper<NotFoundException> {
        @Override
        public Response toResponse(NotFoundException e) {
            return json(404, "NOT_FOUND", e.getMessage(), List.of());
        }
    }

    /** 409 Conflict */
    @Provider
    public static class Conflict implements ExceptionMapper<ConflictException> {
        @Override
        public Response toResponse(ConflictException e) {
            return json(409, "CONFLICT", e.getMessage(), List.of());
        }
    }

    /** 500 Internal Server Error: details are logged, never sent to the client. */
    @Provider
    public static class Internal implements ExceptionMapper<PayInsightException> {
        @Override
        public Response toResponse(PayInsightException e) {
            LOGGER.log(Level.SEVERE, "Unexpected error in REST service", e);
            return json(500, "INTERNAL_ERROR", "The service could not complete the request.", List.of());
        }
    }

    /** Errors raised by Jersey itself (404 unknown URL, 405 wrong verb, 415 wrong media type...). */
    @Provider
    public static class Web implements ExceptionMapper<WebApplicationException> {
        @Override
        public Response toResponse(WebApplicationException e) {
            int status = e.getResponse().getStatus();
            return json(status, "HTTP_" + status, e.getMessage(), List.of());
        }
    }
}
