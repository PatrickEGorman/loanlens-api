package com.loanlens.loanlens_api.web;

import com.loanlens.loanlens_api.loan.InvalidStatusTransitionException;
import com.loanlens.loanlens_api.loan.LoanApplicationNotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ElementKind;
import jakarta.validation.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns exceptions into RFC 9457 problem responses ({@code application/problem+json}).
 *
 * <ul>
 *   <li>400: invalid request bodies, parameters and service arguments. The response has an
 *       {@code errors} list of {@code {field, message}} entries. Unreadable JSON and wrongly typed
 *       parameters (for example an unknown enum value) are 400s too, handled by the superclass.
 *   <li>404: {@link LoanApplicationNotFoundException}.
 *   <li>409: {@link InvalidStatusTransitionException}, and optimistic locking failures (another
 *       request changed the application first).
 * </ul>
 *
 * <p>Extending {@link ResponseEntityExceptionHandler} also gives problem responses for Spring MVC's
 * own exceptions, such as 405 Method Not Allowed and 415 Unsupported Media Type.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    /** One invalid field or parameter in a 400 response. */
    public record FieldViolation(String field, String message) {
    }

    private static final Comparator<FieldViolation> BY_FIELD =
            Comparator.comparing(FieldViolation::field).thenComparing(FieldViolation::message);

    // ---- 400 ----

    /** {@code @Valid @RequestBody} failures. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> errors = new ArrayList<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> errors.add(new FieldViolation(e.getField(), e.getDefaultMessage())));
        ex.getBindingResult().getGlobalErrors()
                .forEach(e -> errors.add(new FieldViolation(e.getObjectName(), e.getDefaultMessage())));
        return handleExceptionInternal(ex, invalidRequest(errors), headers, status, request);
    }

    /** Constraint annotations on controller method parameters, such as {@code @Positive Long id}. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        List<FieldViolation> errors = new ArrayList<>();
        ex.getParameterValidationResults().forEach(result -> {
            String parameter = result.getMethodParameter().getParameterName();
            result.getResolvableErrors().forEach(error -> {
                String field = result instanceof ParameterErrors && error instanceof FieldError fe
                        ? fe.getField()
                        : parameter;
                errors.add(new FieldViolation(field, error.getDefaultMessage()));
            });
        });
        return handleExceptionInternal(ex, invalidRequest(errors), headers, status, request);
    }

    /** Validation by {@code @Validated} beans, such as the service layer. */
    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail handleConstraintViolation(ConstraintViolationException ex) {
        List<FieldViolation> errors = ex.getConstraintViolations().stream()
                .map(v -> new FieldViolation(fieldName(v), v.getMessage()))
                .toList();
        return invalidRequest(errors);
    }

    /** A {@code sort} parameter naming a property that doesn't exist. */
    @ExceptionHandler(PropertyReferenceException.class)
    public ProblemDetail handleUnknownSortProperty(PropertyReferenceException ex) {
        return invalidRequest(List.of(new FieldViolation("sort",
                "unknown property '" + ex.getPropertyName() + "'")));
    }

    // ---- 404 ----

    @ExceptionHandler(LoanApplicationNotFoundException.class)
    public ProblemDetail handleNotFound(LoanApplicationNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Loan application not found");
        problem.setProperty("applicationId", ex.getApplicationId());
        return problem;
    }

    // ---- 409 ----

    @ExceptionHandler(InvalidStatusTransitionException.class)
    public ProblemDetail handleInvalidTransition(InvalidStatusTransitionException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "A loan application in status " + ex.getFrom() + " cannot move to " + ex.getTo() + ".");
        problem.setTitle("Invalid status transition");
        problem.setProperty("applicationId", ex.getApplicationId());
        problem.setProperty("currentStatus", ex.getFrom());
        problem.setProperty("requestedStatus", ex.getTo());
        problem.setProperty("allowedStatuses", ex.getFrom().allowedNextStatuses().stream().sorted().toList());
        return problem;
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail handleOptimisticLock(OptimisticLockingFailureException ex) {
        // Don't echo ex.getMessage(): it names internal classes.
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "The loan application was changed by another request. Reload it and try again.");
        problem.setTitle("Concurrent modification");
        return problem;
    }

    // ---- helpers ----

    private static ProblemDetail invalidRequest(List<FieldViolation> errors) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "The request has invalid fields.");
        problem.setTitle("Invalid request");
        problem.setProperty("errors", errors.stream().sorted(BY_FIELD).toList());
        return problem;
    }

    /**
     * The path of a violation without its method and parameter names: {@code applicantEmail}
     * rather than {@code create.details.applicantEmail}. Falls back to the parameter name when the
     * parameter itself is invalid (for example null).
     */
    private static String fieldName(ConstraintViolation<?> violation) {
        List<String> properties = new ArrayList<>();
        String parameter = null;
        for (Path.Node node : violation.getPropertyPath()) {
            if (node.getKind() == ElementKind.PARAMETER) {
                parameter = node.getName();
            } else if (node.getKind() == ElementKind.PROPERTY) {
                properties.add(node.getName());
            }
        }
        if (!properties.isEmpty()) {
            return String.join(".", properties);
        }
        return parameter != null ? parameter : violation.getPropertyPath().toString();
    }
}
