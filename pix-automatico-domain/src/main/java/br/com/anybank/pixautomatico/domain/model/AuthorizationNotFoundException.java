package br.com.anybank.pixautomatico.domain.model;

public class AuthorizationNotFoundException extends DomainException {

    public AuthorizationNotFoundException(String recurrenceId) {
        super("Authorization not found for recurrenceId: " + recurrenceId);
    }
}

