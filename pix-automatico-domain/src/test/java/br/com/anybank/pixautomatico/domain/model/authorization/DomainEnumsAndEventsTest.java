package br.com.anybank.pixautomatico.domain.model.authorization;

import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.AuthorizationNotFoundException;
import br.com.anybank.pixautomatico.domain.model.DomainException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.IdempotencyConflictException;
import br.com.anybank.pixautomatico.domain.model.commons.CancellationReason;
import br.com.anybank.pixautomatico.domain.model.commons.Frequency;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.MandateStatus;
import br.com.anybank.pixautomatico.domain.model.commons.MunicipalityCode;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceType;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class DomainEnumsAndEventsTest {

    @Test
    void should_CreateAuthorizationEventWithSevenDayTtl() {
        Instant now = Instant.parse("2026-10-31T15:00:00Z");
        UUID recurrenceUuid = UUID.randomUUID();
        AuthorizationEvent event = AuthorizationEvent.create(
                recurrenceUuid,
                new IdempotencyKey("SC2222222220261031np8c7shf40k"),
                "AUTHORIZATION_REQUEST_ACCEPTED",
                AuthorizationTestDataBuilder.DEFAULT_RECURRENCE_ID,
                "sha256-hash",
                "{\"status\":\"PENDING\"}",
                "{\"recurrenceId\":\"" + AuthorizationTestDataBuilder.DEFAULT_RECURRENCE_ID + "\",\"status\":\"PENDING\"}",
                OutboundDestination.AUTHORIZATION_RESPONSE_OUTBOUND,
                "{\"accepted\":true}",
                now
        );

        assertThat(event.recurrenceUuid()).isEqualTo(recurrenceUuid);
        assertThat(event.stateSnapshot()).contains("PENDING");
        assertThat(event.ttl()).isEqualTo(now.plusSeconds(7L * 24 * 3600).getEpochSecond());
        assertThat(event.outboundDestination()).isEqualTo(OutboundDestination.AUTHORIZATION_RESPONSE_OUTBOUND);
    }

    @Test
    void should_ReconstituteExistingAuthorizationAndExposeLawOfDemeterAccessors() {
        Authorization auth = AuthorizationTestDataBuilder.existingAuthorization().build();

        assertThat(auth.recurrenceUuid()).isNotNull();
        assertThat(auth.accountUuid()).isNotNull();
        assertThat(auth.requestIdValue()).isEqualTo(AuthorizationTestDataBuilder.DEFAULT_REQUEST_ID);
        assertThat(auth.recurrenceType()).isEqualTo(RecurrenceType.RCUR);
        assertThat(auth.firstCollectionDate()).isNotNull();
        assertThat(auth.finalCollectionDate()).isNotNull();
        assertThat(auth.mandatory()).isFalse();
        assertThat(auth.amountPolicy()).isNotNull();
        assertThat(auth.fixedAmountValue()).isEqualByComparingTo("99.90");
        assertThat(auth.maximumAmountFloorValue()).isNull();
        assertThat(auth.creditor()).isNotNull();
        assertThat(auth.creditorName()).isEqualTo("Streaming S.A.");
        assertThat(auth.creditorIspbValue()).isEqualTo("22222222");
        assertThat(auth.payer()).isNotNull();
        assertThat(auth.payerBranch()).isEqualTo("0001");
        assertThat(auth.payerAccountNumber()).isEqualTo("1111108");
        assertThat(auth.payerIspbValue()).isEqualTo("11111111");
        assertThat(auth.debtor()).isNotNull();
        assertThat(auth.debtorName()).isEqualTo("Dependente Silva");
        assertThat(auth.debtorDocumentValue()).isEqualTo(AuthorizationTestDataBuilder.DEFAULT_DEBTOR_CPF);
        assertThat(auth.contractReference()).isNotNull();
        assertThat(auth.description()).isEqualTo("Plano Familia");
        assertThat(auth.payerMunicipalityCodeValue()).isNull();
        assertThat(auth.cancelerDocument()).isNull();
        assertThat(auth.cancelerDocumentValue()).isNull();
        assertThat(auth.recurrenceCreatedAt()).isNotNull();
        assertThat(auth.requestCreatedAt()).isNotNull();
        assertThat(auth.requestExpiresAt()).isNotNull();
        assertThat(auth.updatedAt()).isNotNull();
        assertThat(auth.version()).isEqualTo(1L);
        assertThat(auth).isEqualTo(auth).isNotEqualTo("other");
    }

    @Test
    void should_ValidateEnumsAndDomainExceptions() {
        assertThat(Frequency.fromCode("MNTH")).isEqualTo(Frequency.MNTH);
        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() -> Frequency.fromCode("INVALID"));
        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() -> Frequency.fromCode(""));

        assertThat(RecurrenceType.fromCode("RCUR")).isEqualTo(RecurrenceType.RCUR);
        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() -> RecurrenceType.fromCode("OOFF"));

        assertThat(JourneyType.fromNumber(1)).isEqualTo(JourneyType.JOURNEY_1);
        assertThat(JourneyType.fromQrCodeJourneyNumber(2).number()).isEqualTo(2);
        assertThat(JourneyType.fromQrCodeJourneyNumber(4).isQrCodeJourney()).isTrue();
        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() -> JourneyType.fromQrCodeJourneyNumber(1));
        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() -> JourneyType.fromNumber(9));

        assertThat(RejectionReason.fromCode("AP13")).isEqualTo(RejectionReason.AP13);
        assertThat(RejectionReason.AP14.isAllowedForUserRejection()).isTrue();
        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() -> RejectionReason.fromCode(""));
        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() -> RejectionReason.fromCode("XXXX"));

        assertThat(CancellationReason.fromCode("SLDB")).isEqualTo(CancellationReason.SLDB);
        assertThat(CancellationReason.SLDB.isAllowedForPayer()).isTrue();
        assertThat(CancellationReason.SLCR.isAllowedForPayer()).isFalse();
        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() -> CancellationReason.fromCode(""));
        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() -> CancellationReason.fromCode("XXXX"));

        assertThat(MandateStatus.values()).containsExactly(MandateStatus.PDNG, MandateStatus.CFDB, MandateStatus.CCLD);

        DomainException wrapped = new DomainException("err", new RuntimeException("cause"));
        AuthorizationNotFoundException notFound = new AuthorizationNotFoundException("RR123");
        IdempotencyConflictException idemConflict = new IdempotencyConflictException("key-1");
        AuthorizationConflictException conflict = new AuthorizationConflictException("dup", RejectionReason.AM05);

        assertThat(wrapped).hasMessage("err");
        assertThat(notFound.getMessage()).contains("RR123");
        assertThat(idemConflict.getMessage()).contains("key-1");
        assertThat(conflict.rejectionReason()).isEqualTo(RejectionReason.AM05);

        Authorization auth = AuthorizationTestDataBuilder.brandNewPendingJourney1();
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> auth.requestConfirmation(MunicipalityCode.UNKNOWN, JourneyType.JOURNEY_2, Instant.parse("2026-10-31T12:00:00Z")));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> auth.expire(Instant.parse("2026-10-31T12:00:00Z")));
    }
}

