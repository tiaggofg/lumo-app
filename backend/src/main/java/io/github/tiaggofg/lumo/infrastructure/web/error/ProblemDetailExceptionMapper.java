package io.github.tiaggofg.lumo.infrastructure.web.error;

import io.github.tiaggofg.lumo.domain.auth.AccountDisabledException;
import io.github.tiaggofg.lumo.domain.auth.DevLoginDisabledException;
import io.github.tiaggofg.lumo.domain.auth.EmailNotAllowedException;
import io.github.tiaggofg.lumo.domain.auth.UnauthorizedException;
import io.github.tiaggofg.lumo.domain.openfinance.InvalidWebhookSignatureException;
import io.github.tiaggofg.lumo.domain.openfinance.OpenFinanceUnavailableException;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyGatewayException;
import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceConflictException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logging.Logger;

import java.sql.SQLException;
import java.util.List;

@Provider
@ApplicationScoped
public class ProblemDetailExceptionMapper implements ExceptionMapper<Throwable> {

    public static final String PROBLEM_JSON = "application/problem+json";
    private static final String PROBLEM_NOT_FOUND = "https://lumo.local/problems/not-found";
    private static final Logger LOG = Logger.getLogger(ProblemDetailExceptionMapper.class);

    @Context
    UriInfo uriInfo;

    @Override
    public Response toResponse(Throwable exception) {
        String instance = resolveInstance();

        if (exception instanceof DomainValidationException validationEx) {
            List<ProblemDetail.FieldError> fieldErrors = validationEx.getField() != null
                    ? List.of(new ProblemDetail.FieldError(validationEx.getField(), validationEx.getMessage()))
                    : null;
            return buildResponse(
                    Response.Status.BAD_REQUEST.getStatusCode(),
                    "https://lumo.local/problems/validation-error",
                    "Validation Error",
                    validationEx.getMessage(),
                    instance,
                    fieldErrors
            );
        }

        if (exception instanceof ConstraintViolationException cve) {
            List<ProblemDetail.FieldError> fieldErrors = cve.getConstraintViolations().stream()
                    .map(this::toFieldError)
                    .toList();
            return buildResponse(
                    Response.Status.BAD_REQUEST.getStatusCode(),
                    "https://lumo.local/problems/validation-error",
                    "Validation Error",
                    "One or more fields failed validation.",
                    instance,
                    fieldErrors
            );
        }

        if (exception instanceof UnauthorizedException || exception instanceof InvalidWebhookSignatureException) {
            return buildResponse(
                    Response.Status.UNAUTHORIZED.getStatusCode(),
                    "https://lumo.local/problems/unauthorized",
                    "Unauthorized",
                    exception.getMessage(),
                    instance,
                    null
            );
        }

        if (exception instanceof OpenFinanceUnavailableException unavailableEx) {
            return buildResponse(
                    Response.Status.SERVICE_UNAVAILABLE.getStatusCode(),
                    "https://lumo.local/problems/service-unavailable",
                    "Service Unavailable",
                    unavailableEx.getMessage(),
                    instance,
                    null
            );
        }

        if (exception instanceof PluggyGatewayException gatewayEx) {
            int status = gatewayEx.getHttpStatus() >= 400 ? gatewayEx.getHttpStatus() : 502;
            String title = switch (status) {
                case 429 -> "Too Many Requests";
                case 504 -> "Gateway Timeout";
                default -> "Bad Gateway";
            };
            ProblemDetail body = new ProblemDetail(
                    "https://lumo.local/problems/open-finance-gateway",
                    title,
                    status,
                    gatewayEx.getMessage(),
                    instance,
                    null
            );
            Response.ResponseBuilder builder = Response.status(status)
                    .type(PROBLEM_JSON)
                    .entity(body);
            if (gatewayEx.getRetryAfterSeconds() != null && gatewayEx.getRetryAfterSeconds() > 0) {
                builder.header("Retry-After", gatewayEx.getRetryAfterSeconds());
            }
            return builder.build();
        }

        if (exception instanceof AccountDisabledException || exception instanceof EmailNotAllowedException) {
            return buildResponse(
                    Response.Status.FORBIDDEN.getStatusCode(),
                    "https://lumo.local/problems/forbidden",
                    "Forbidden",
                    exception.getMessage(),
                    instance,
                    null
            );
        }

        if (exception instanceof DevLoginDisabledException devDisabledEx) {
            return buildResponse(
                    Response.Status.NOT_FOUND.getStatusCode(),
                    PROBLEM_NOT_FOUND,
                    "Resource Not Found",
                    devDisabledEx.getMessage(),
                    instance,
                    null
            );
        }

        if (exception instanceof ResourceNotFoundException notFoundEx) {
            return buildResponse(
                    Response.Status.NOT_FOUND.getStatusCode(),
                    PROBLEM_NOT_FOUND,
                    "Resource Not Found",
                    notFoundEx.getMessage(),
                    instance,
                    null
            );
        }

        if (exception instanceof ResourceConflictException conflictEx) {
            return buildResponse(
                    Response.Status.CONFLICT.getStatusCode(),
                    "https://lumo.local/problems/resource-conflict",
                    "Resource Conflict",
                    conflictEx.getMessage(),
                    instance,
                    null
            );
        }

        if (exception instanceof BusinessRuleViolationException ruleEx) {
            return buildResponse(
                    422,
                    "https://lumo.local/problems/business-rule-violation",
                    "Business Rule Violation",
                    ruleEx.getMessage(),
                    instance,
                    null
            );
        }

        SQLException sqlException = findSqlException(exception);
        if (sqlException != null && ("23505".equals(sqlException.getSQLState()) || "23503".equals(sqlException.getSQLState()))) {
            String detail = "23505".equals(sqlException.getSQLState())
                    ? "A resource with the same unique key already exists."
                    : "The operation conflicts with existing related records.";
            return buildResponse(
                    Response.Status.CONFLICT.getStatusCode(),
                    "https://lumo.local/problems/resource-conflict",
                    "Resource Conflict",
                    detail,
                    instance,
                    null
            );
        }

        if (exception instanceof WebApplicationException webEx) {
            int status = webEx.getResponse() != null ? webEx.getResponse().getStatus() : 500;
            String title = status >= 400 && status < 500 ? "Client Error" : "Internal Server Error";
            String type = status == 404
                    ? PROBLEM_NOT_FOUND
                    : "https://lumo.local/problems/http-" + status;
            return buildResponse(
                    status,
                    type,
                    title,
                    webEx.getMessage() != null ? webEx.getMessage() : title,
                    instance,
                    null
            );
        }

        LOG.errorf(exception, "Unhandled exception at %s", instance);
        return buildResponse(
                Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(),
                "https://lumo.local/problems/internal-error",
                "Internal Server Error",
                "An unexpected error occurred.",
                instance,
                null
        );
    }

    private ProblemDetail.FieldError toFieldError(ConstraintViolation<?> violation) {
        String path = violation.getPropertyPath() != null ? violation.getPropertyPath().toString() : "";
        int lastDot = path.lastIndexOf('.');
        String field = lastDot >= 0 ? path.substring(lastDot + 1) : path;
        return new ProblemDetail.FieldError(field, violation.getMessage());
    }

    private SQLException findSqlException(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof SQLException sqlEx) {
                return sqlEx;
            }
            current = current.getCause();
        }
        return null;
    }

    private String resolveInstance() {
        if (uriInfo == null) {
            return "";
        }
        String path = uriInfo.getPath();
        if (path == null) {
            return "";
        }
        return path.startsWith("/") ? path : "/" + path;
    }

    private Response buildResponse(
            int status,
            String type,
            String title,
            String detail,
            String instance,
            List<ProblemDetail.FieldError> errors
    ) {
        ProblemDetail body = new ProblemDetail(type, title, status, detail, instance, errors);
        return Response.status(status)
                .type(PROBLEM_JSON)
                .entity(body)
                .build();
    }
}
