package br.com.anybank.pixautomatico.domain.model.authorization;

import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;

import java.time.Instant;

public final class ConfirmationDispatchedState implements AuthorizationState {

    public static final ConfirmationDispatchedState INSTANCE = new ConfirmationDispatchedState();

    private ConfirmationDispatchedState() {
    }

    @Override
    public AuthorizationStatus status() {
        return AuthorizationStatus.PENDING;
    }

    @Override
    public boolean isActive() {
        return true;
    }

    @Override
    public boolean isPending() {
        return true;
    }

    @Override
    public boolean isConfirmationDispatched() {
        return true;
    }

    @Override
    public AuthorizationState dispatchConfirmation(Instant requestedAt, Instant requestExpiresAt) {
        throw new AuthorizationConflictException("Confirmation was already dispatched for this authorization");
    }

    @Override
    public AuthorizationState confirmByReceiver() {
        return ConfirmedState.INSTANCE;
    }

    @Override
    public AuthorizationState reject(Instant rejectedAt, Instant requestExpiresAt) {
        throw new AuthorizationConflictException("Cannot reject authorization while confirmation is in progress");
    }

    @Override
    public AuthorizationState rejectByReceiver() {
        return RejectedState.INSTANCE;
    }

    @Override
    public AuthorizationState cancel() {
        return CanceledState.INSTANCE;
    }

    @Override
    public AuthorizationState expire(Instant currentTime, Instant requestExpiresAt) {
        if (requestExpiresAt != null && currentTime.isBefore(requestExpiresAt)) {
            throw new DomainValidationException("Authorization has not reached requestExpiresAt yet");
        }
        return ExpiredState.INSTANCE;
    }
}
