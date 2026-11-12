package br.com.anybank.pixautomatico.authorizationapi.presentation.rest;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.util.List;

@RestControllerAdvice
@RequiredArgsConstructor
public class ApiExceptionHandler {

    private final JsonMapper jsonMapper;

    public record FieldViolation(String field, String message) {
    }

    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<ProblemDetail> handleDownstreamError(RestClientResponseException ex) {
        ProblemDetail downstreamProblem = extractDownstreamProblem(ex);
        if (downstreamProblem != null) {
            return ResponseEntity.status(ex.getStatusCode()).body(downstreamProblem);
        }
        ProblemDetail fallback = createProblem(ex.getStatusCode(), "Downstream Service Error", ex.getStatusText());
        return ResponseEntity.status(ex.getStatusCode()).body(fallback);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleRequestBodyValidation(MethodArgumentNotValidException ex) {
        ProblemDetail problem = createProblem(HttpStatus.BAD_REQUEST, "Invalid Request", "Request body validation failed");
        List<FieldViolation> violations = ex.getBindingResult().getAllErrors().stream()
                .map(ApiExceptionHandler::toFieldViolation)
                .toList();
        problem.setProperty("violations", violations);
        return problem;
    }

    @ExceptionHandler({
            DomainValidationException.class,
            MissingRequestHeaderException.class,
            HttpMessageNotReadableException.class
    })
    public ProblemDetail handleBadRequest(Exception ex) {
        return createProblem(HttpStatus.BAD_REQUEST, "Invalid Request", ex.getMessage());
    }

    private ProblemDetail extractDownstreamProblem(RestClientResponseException ex) {
        byte[] body = ex.getResponseBodyAsByteArray();
        if (body.length == 0) {
            return null;
        }
        try {
            return jsonMapper.readValue(body, ProblemDetail.class);
        } catch (JacksonException parseEx) {
            return null;
        }
    }

    private static FieldViolation toFieldViolation(ObjectError error) {
        if (error instanceof FieldError fieldError) {
            return new FieldViolation(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return new FieldViolation(error.getObjectName(), error.getDefaultMessage());
    }

    private static ProblemDetail createProblem(HttpStatusCode status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("https://anybank.com.br/problems/" + status.value()));
        return problem;
    }
}
