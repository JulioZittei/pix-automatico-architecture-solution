package br.com.anybank.pixautomatico.domain.model.authorization;

import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import br.com.anybank.pixautomatico.domain.model.commons.StatusInformationId;

import java.time.Instant;

public sealed interface AuthorizationState
        permits PendingState, ConfirmationDispatchedState,
                ConfirmedState, RejectedState, CanceledState, ExpiredState {

    AuthorizationStatus status();

    default boolean isActive() {
        return false;
    }

    default boolean isPending() {
        return false;
    }

    default boolean isConfirmed() {
        return false;
    }

    default boolean isCanceled() {
        return false;
    }

    default boolean isConfirmationDispatched() {
        return false;
    }

    default AuthorizationState refreshQrCode() {
        throw new AuthorizationConflictException(
                "Cannot refresh QR Code for authorization in status " + status()
        );
    }

    default AuthorizationState dispatchConfirmation(Instant requestedAt, Instant requestExpiresAt) {
        throw new AuthorizationConflictException(
                "Authorization is not PENDING (current: " + status() + ")"
        );
    }

    default AuthorizationState confirmByReceiver() {
        throw new AuthorizationConflictException(
                "Cannot confirm authorization by receiver in status " + status()
        );
    }

    default AuthorizationState reject(Instant rejectedAt, Instant requestExpiresAt) {
        throw new AuthorizationConflictException(
                "Authorization is not PENDING (current: " + status() + ")"
        );
    }

    default AuthorizationState rejectByReceiver() {
        throw new AuthorizationConflictException(
                "Cannot reject authorization by receiver in status " + status()
        );
    }

    default AuthorizationState cancel() {
        throw new AuthorizationConflictException(
                "Authorization cannot be canceled from status " + status(),
                RejectionReason.AP02
        );
    }

    default AuthorizationState expire(Instant currentTime, Instant requestExpiresAt) {
        throw new AuthorizationConflictException("Only PENDING authorizations can expire");
    }

    static AuthorizationState of(
            AuthorizationStatus status,
            StatusInformationId confirmationStatusInformationId
    ) {
        FieldValidations.requireNonNull(status, "status");
        return switch (status) {
            case PENDING -> confirmationStatusInformationId != null
                    ? ConfirmationDispatchedState.INSTANCE
                    : PendingState.INSTANCE;
            case CONFIRMED -> ConfirmedState.INSTANCE;
            case REJECTED -> RejectedState.INSTANCE;
            case CANCELED -> CanceledState.INSTANCE;
            case EXPIRED -> ExpiredState.INSTANCE;
        };
    }
}
