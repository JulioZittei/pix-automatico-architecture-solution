package br.com.anybank.pixautomatico.domain.model;

public class IdempotencyConflictException extends DomainException {

    public IdempotencyConflictException(String idempotencyKey) {
        super("Idempotency key already used with a different payload: " + idempotencyKey);
    }
}

