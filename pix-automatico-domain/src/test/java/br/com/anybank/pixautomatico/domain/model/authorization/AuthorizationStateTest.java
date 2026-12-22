package br.com.anybank.pixautomatico.domain.model.authorization;

import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.commons.Ispb;
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.MunicipalityCode;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import br.com.anybank.pixautomatico.domain.model.commons.StatusInformationId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class AuthorizationStateTest {

    private static final Instant NOW = Instant.parse("2026-11-01T10:00:00Z");
    private static final Instant FUTURE_EXPIRATION = Instant.parse("2026-11-10T10:00:00Z");
    private static final Instant PAST_EXPIRATION = Instant.parse("2026-10-31T10:00:00Z");
    private static final StatusInformationId CONFIRMATION_ID =
            StatusInformationId.generate(new Ispb("11111111"), NOW);

    @Test
    void should_ReconstituteExpectedStateFromStatusAndConfirmationId() {
        assertThat(AuthorizationState.of(AuthorizationStatus.PENDING, null)).isSameAs(PendingState.INSTANCE);
        assertThat(AuthorizationState.of(AuthorizationStatus.PENDING, CONFIRMATION_ID))
                .isSameAs(ConfirmationDispatchedState.INSTANCE);
        assertThat(AuthorizationState.of(AuthorizationStatus.CONFIRMED, null)).isSameAs(ConfirmedState.INSTANCE);
        assertThat(AuthorizationState.of(AuthorizationStatus.CONFIRMED, CONFIRMATION_ID))
                .isSameAs(ConfirmedState.INSTANCE);
        assertThat(AuthorizationState.of(AuthorizationStatus.REJECTED, null)).isSameAs(RejectedState.INSTANCE);
        assertThat(AuthorizationState.of(AuthorizationStatus.CANCELED, null)).isSameAs(CanceledState.INSTANCE);
        assertThat(AuthorizationState.of(AuthorizationStatus.EXPIRED, null)).isSameAs(ExpiredState.INSTANCE);

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> AuthorizationState.of(null, null));
    }

    @Test
    void should_AllowValidTransitionsFromPendingState_And_RejectExpiredOrPrematureExpiration() {
        AuthorizationState pending = PendingState.INSTANCE;

        assertThat(pending.status()).isEqualTo(AuthorizationStatus.PENDING);
        assertThat(pending.isActive()).isTrue();
        assertThat(pending.isPending()).isTrue();
        assertThat(pending.isConfirmed()).isFalse();
        assertThat(pending.isCanceled()).isFalse();
        assertThat(pending.isConfirmationDispatched()).isFalse();

        assertThat(pending.refreshQrCode()).isSameAs(PendingState.INSTANCE);
        assertThat(pending.dispatchConfirmation(NOW, FUTURE_EXPIRATION)).isSameAs(ConfirmationDispatchedState.INSTANCE);
        assertThat(pending.dispatchConfirmation(NOW, null)).isSameAs(ConfirmationDispatchedState.INSTANCE);
        assertThat(pending.confirmByReceiver()).isSameAs(ConfirmedState.INSTANCE);
        assertThat(pending.reject(NOW, FUTURE_EXPIRATION)).isSameAs(RejectedState.INSTANCE);
        assertThat(pending.reject(NOW, null)).isSameAs(RejectedState.INSTANCE);
        assertThat(pending.rejectByReceiver()).isSameAs(RejectedState.INSTANCE);
        assertThat(pending.cancel()).isSameAs(CanceledState.INSTANCE);
        assertThat(pending.expire(NOW, PAST_EXPIRATION)).isSameAs(ExpiredState.INSTANCE);
        assertThat(pending.expire(NOW, NOW)).isSameAs(ExpiredState.INSTANCE);
        assertThat(pending.expire(NOW, null)).isSameAs(ExpiredState.INSTANCE);

        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> pending.dispatchConfirmation(NOW, PAST_EXPIRATION))
                .extracting(AuthorizationConflictException::rejectionReason)
                .isEqualTo(RejectionReason.AP08);

        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> pending.dispatchConfirmation(NOW, NOW))
                .extracting(AuthorizationConflictException::rejectionReason)
                .isEqualTo(RejectionReason.AP08);

        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> pending.reject(NOW, PAST_EXPIRATION))
                .extracting(AuthorizationConflictException::rejectionReason)
                .isEqualTo(RejectionReason.AP08);

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> pending.expire(NOW, FUTURE_EXPIRATION));
    }

    @Test
    void should_EnforceConfirmationDispatchedStateRules_WithOptionAExpireAllowed() {
        AuthorizationState dispatched = ConfirmationDispatchedState.INSTANCE;

        assertThat(dispatched.status()).isEqualTo(AuthorizationStatus.PENDING);
        assertThat(dispatched.isActive()).isTrue();
        assertThat(dispatched.isPending()).isTrue();
        assertThat(dispatched.isConfirmed()).isFalse();
        assertThat(dispatched.isCanceled()).isFalse();
        assertThat(dispatched.isConfirmationDispatched()).isTrue();

        assertThat(dispatched.confirmByReceiver()).isSameAs(ConfirmedState.INSTANCE);
        assertThat(dispatched.rejectByReceiver()).isSameAs(RejectedState.INSTANCE);
        assertThat(dispatched.cancel()).isSameAs(CanceledState.INSTANCE);
        assertThat(dispatched.expire(NOW, PAST_EXPIRATION)).isSameAs(ExpiredState.INSTANCE);
        assertThat(dispatched.expire(NOW, null)).isSameAs(ExpiredState.INSTANCE);

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> dispatched.expire(NOW, FUTURE_EXPIRATION));

        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(dispatched::refreshQrCode);
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> dispatched.dispatchConfirmation(NOW, FUTURE_EXPIRATION));
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> dispatched.reject(NOW, FUTURE_EXPIRATION));
    }

    @Test
    void should_OnlyAllowCancelFromConfirmedState() {
        AuthorizationState confirmed = ConfirmedState.INSTANCE;

        assertThat(confirmed.status()).isEqualTo(AuthorizationStatus.CONFIRMED);
        assertThat(confirmed.isActive()).isTrue();
        assertThat(confirmed.isPending()).isFalse();
        assertThat(confirmed.isConfirmed()).isTrue();
        assertThat(confirmed.isCanceled()).isFalse();
        assertThat(confirmed.isConfirmationDispatched()).isFalse();

        assertThat(confirmed.cancel()).isSameAs(CanceledState.INSTANCE);

        assertThatExceptionOfType(AuthorizationConflictException.class).isThrownBy(confirmed::refreshQrCode);
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> confirmed.dispatchConfirmation(NOW, FUTURE_EXPIRATION));
        assertThatExceptionOfType(AuthorizationConflictException.class).isThrownBy(confirmed::confirmByReceiver);
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> confirmed.reject(NOW, FUTURE_EXPIRATION));
        assertThatExceptionOfType(AuthorizationConflictException.class).isThrownBy(confirmed::rejectByReceiver);
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> confirmed.expire(NOW, PAST_EXPIRATION));
    }

    @Test
    void should_RejectAllTransitionsFromTerminalStates() {
        List<AuthorizationState> terminals = List.of(
                RejectedState.INSTANCE,
                CanceledState.INSTANCE,
                ExpiredState.INSTANCE
        );

        assertThat(RejectedState.INSTANCE.status()).isEqualTo(AuthorizationStatus.REJECTED);
        assertThat(RejectedState.INSTANCE.isCanceled()).isFalse();
        assertThat(CanceledState.INSTANCE.status()).isEqualTo(AuthorizationStatus.CANCELED);
        assertThat(CanceledState.INSTANCE.isCanceled()).isTrue();
        assertThat(ExpiredState.INSTANCE.status()).isEqualTo(AuthorizationStatus.EXPIRED);
        assertThat(ExpiredState.INSTANCE.isCanceled()).isFalse();

        for (AuthorizationState terminal : terminals) {
            assertThat(terminal.isActive()).isFalse();
            assertThat(terminal.isPending()).isFalse();
            assertThat(terminal.isConfirmed()).isFalse();
            assertThat(terminal.isConfirmationDispatched()).isFalse();

            assertThatExceptionOfType(AuthorizationConflictException.class).isThrownBy(terminal::refreshQrCode);
            assertThatExceptionOfType(AuthorizationConflictException.class)
                    .isThrownBy(() -> terminal.dispatchConfirmation(NOW, FUTURE_EXPIRATION));
            assertThatExceptionOfType(AuthorizationConflictException.class).isThrownBy(terminal::confirmByReceiver);
            assertThatExceptionOfType(AuthorizationConflictException.class)
                    .isThrownBy(() -> terminal.reject(NOW, FUTURE_EXPIRATION));
            assertThatExceptionOfType(AuthorizationConflictException.class).isThrownBy(terminal::rejectByReceiver);
            assertThatExceptionOfType(AuthorizationConflictException.class)
                    .isThrownBy(terminal::cancel)
                    .extracting(AuthorizationConflictException::rejectionReason)
                    .isEqualTo(RejectionReason.AP02);
            assertThatExceptionOfType(AuthorizationConflictException.class)
                    .isThrownBy(() -> terminal.expire(NOW, PAST_EXPIRATION));
        }
    }

    @Test
    void should_TransitionAggregateToExpiredWhenConfirmationOrRejectionAttemptedAfterDeadline() {
        Instant deadline = Instant.parse("2026-11-10T10:00:00Z");
        Instant afterDeadline = deadline.plusSeconds(10);

        Authorization forConfirm = AuthorizationTestDataBuilder.brandNewPendingJourney1();
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> forConfirm.requestConfirmation(MunicipalityCode.UNKNOWN, JourneyType.JOURNEY_1, afterDeadline))
                .extracting(AuthorizationConflictException::rejectionReason)
                .isEqualTo(RejectionReason.AP08);
        assertThat(forConfirm.status()).isEqualTo(AuthorizationStatus.EXPIRED);
        assertThat(forConfirm.updatedAt()).isEqualTo(afterDeadline);

        Authorization forReject = AuthorizationTestDataBuilder.brandNewPendingJourney1();
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> forReject.reject(RejectionReason.AP13, JourneyType.JOURNEY_1, afterDeadline))
                .extracting(AuthorizationConflictException::rejectionReason)
                .isEqualTo(RejectionReason.AP08);
        assertThat(forReject.status()).isEqualTo(AuthorizationStatus.EXPIRED);
        assertThat(forReject.updatedAt()).isEqualTo(afterDeadline);
    }
}
