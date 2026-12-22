package br.com.anybank.pixautomatico.domain.model.authorization;

import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;

import java.time.Instant;

public final class PendingState implements AuthorizationState {

    public static final PendingState INSTANCE = new PendingState();

    private PendingState() {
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
    public AuthorizationState refreshQrCode() {
        return this;
    }

    @Override
    public AuthorizationState dispatchConfirmation(Instant requestedAt, Instant requestExpiresAt) {
        verifyNotExpired(requestedAt, requestExpiresAt);
        return ConfirmationDispatchedState.INSTANCE;
    }

    @Override
    public AuthorizationState confirmByReceiver() {
        return ConfirmedState.INSTANCE;
    }

    @Override
    public AuthorizationState reject(Instant rejectedAt, Instant requestExpiresAt) {
        verifyNotExpired(rejectedAt, requestExpiresAt);
        return RejectedState.INSTANCE;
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

    private static void verifyNotExpired(Instant currentTime, Instant requestExpiresAt) {
        if (requestExpiresAt != null && !currentTime.isBefore(requestExpiresAt)) {
            throw new AuthorizationConflictException("Authorization request has expired", RejectionReason.AP08);
        }
    }
}
