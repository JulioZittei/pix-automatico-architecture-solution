package br.com.anybank.pixautomatico.commandservice.presentation;

import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.AuthorizationNotFoundException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.IdempotencyConflictException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.util.List;

@RestControllerAdvice
public class CommandExceptionHandler {

    public record FieldViolation(String field, String message) {
    }

    @ExceptionHandler(AuthorizationNotFoundException.class)
    public ProblemDetail handleNotFound(AuthorizationNotFoundException ex) {
        return createProblem(HttpStatus.NOT_FOUND, "Authorization Not Found", ex.getMessage());
    }

    @ExceptionHandler(AuthorizationConflictException.class)
    public ProblemDetail handleConflict(AuthorizationConflictException ex) {
        return createProblem(HttpStatus.CONFLICT, "Authorization State Conflict", ex.getMessage());
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    public ProblemDetail handleIdempotencyConflict(IdempotencyConflictException ex) {
        return createProblem(HttpStatusCode.valueOf(422), "Idempotency Conflict", ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleRequestBodyValidation(MethodArgumentNotValidException ex) {
        ProblemDetail problem = createProblem(HttpStatus.BAD_REQUEST, "Invalid Command Request", "Request body validation failed");
        List<FieldViolation> violations = ex.getBindingResult().getAllErrors().stream()
                .map(CommandExceptionHandler::toFieldViolation)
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
        return createProblem(HttpStatus.BAD_REQUEST, "Invalid Command Request", ex.getMessage());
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
