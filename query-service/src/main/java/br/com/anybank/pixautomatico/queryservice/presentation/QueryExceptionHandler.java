package br.com.anybank.pixautomatico.queryservice.presentation;

import br.com.anybank.pixautomatico.domain.model.AuthorizationNotFoundException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;

@RestControllerAdvice
public class QueryExceptionHandler {

    @ExceptionHandler(AuthorizationNotFoundException.class)
    public ProblemDetail handleNotFound(AuthorizationNotFoundException ex) {
        return createProblem(HttpStatus.NOT_FOUND, "Authorization Not Found", ex.getMessage());
    }

    @ExceptionHandler({DomainValidationException.class, MissingRequestHeaderException.class})
    public ProblemDetail handleBadRequest(Exception ex) {
        return createProblem(HttpStatus.BAD_REQUEST, "Invalid Query Request", ex.getMessage());
    }

    private static ProblemDetail createProblem(HttpStatusCode status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("https://anybank.com.br/problems/" + status.value()));
        return problem;
    }
}
