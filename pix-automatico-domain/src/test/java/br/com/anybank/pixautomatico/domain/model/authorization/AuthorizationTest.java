package br.com.anybank.pixautomatico.domain.model.authorization;

import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.commons.AmountPolicy;
import br.com.anybank.pixautomatico.domain.model.commons.CancellationReason;
import br.com.anybank.pixautomatico.domain.model.commons.CollectionDates;
import br.com.anybank.pixautomatico.domain.model.commons.ContractReference;
import br.com.anybank.pixautomatico.domain.model.commons.Creditor;
import br.com.anybank.pixautomatico.domain.model.commons.Debtor;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.Frequency;
import br.com.anybank.pixautomatico.domain.model.commons.Ispb;
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.Money;
import br.com.anybank.pixautomatico.domain.model.commons.MunicipalityCode;
import br.com.anybank.pixautomatico.domain.model.commons.Payer;
import br.com.anybank.pixautomatico.domain.model.commons.PayerAccount;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import br.com.anybank.pixautomatico.domain.model.commons.RequestId;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class AuthorizationTest {

    private static final Instant CREATED_AT = Instant.parse("2026-10-30T09:00:00Z");
    private static final Instant REQUEST_CREATED_AT = Instant.parse("2026-10-31T10:00:00Z");
    private static final Instant REQUEST_EXPIRES_AT = Instant.parse("2026-11-10T10:00:00Z");

    private Authorization createPendingJourney1() {
        return Authorization.receiveRequest(
                new RecurrenceId("RR2222222220261030njua7shf40k"),
                new RequestId("SC2222222220261031np8c7shf40k"),
                Frequency.MNTH,
                new CollectionDates(LocalDate.of(2026, 11, 15), LocalDate.of(2027, 11, 15)),
                false,
                new AmountPolicy(new Money(new BigDecimal("99.90")), null),
                new Creditor("Streaming S.A.", new Document("11222333000181"), new Ispb("22222222")),
                new Payer(new Document("52998224725"), new PayerAccount("0001", "1111108"), new Ispb("11111111")),
                new Debtor("Dependente Silva", new Document("11144477735")),
                new ContractReference("CONTR-001", "Plano Familia"),
                CREATED_AT,
                REQUEST_CREATED_AT,
                REQUEST_EXPIRES_AT
        );
    }

    @Test
    void should_CreatePendingAuthorization_When_ValidJourney1RequestReceived() {
        Authorization auth = createPendingJourney1();

        assertThat(auth.id()).isEqualTo(new RecurrenceId("RR2222222220261030njua7shf40k"));
        assertThat(auth.status()).isEqualTo(AuthorizationStatus.PENDING);
        assertThat(auth.journey()).isEqualTo(JourneyType.JOURNEY_1);
        assertThat(auth.isPending()).isTrue();
        assertThat(auth.isActive()).isTrue();
        assertThat(auth.payerDocumentValue()).isEqualTo("52998224725");
        assertThat(auth.creditorDocumentValue()).isEqualTo("11222333000181");
    }

    @Test
    void should_RejectCreation_When_MandatoryTrueOrExpirationBeyond30DaysOrSameDebtorAsPayer() {
        RecurrenceId recurrenceId = new RecurrenceId("RR2222222220261030njua7shf40k");
        RequestId requestId = new RequestId("SC2222222220261031np8c7shf40k");
        CollectionDates dates = new CollectionDates(LocalDate.of(2026, 11, 15), null);
        AmountPolicy amounts = new AmountPolicy(new Money(new BigDecimal("50.00")), null);
        Creditor creditor = new Creditor("Streaming S.A.", new Document("11222333000181"), new Ispb("22222222"));
        Payer payer = new Payer(new Document("52998224725"), new PayerAccount("0001", "1111108"), new Ispb("11111111"));
        ContractReference contract = new ContractReference("CONTR-001", null);

        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() ->
                Authorization.receiveRequest(recurrenceId, requestId, Frequency.MNTH, dates, true, amounts,
                        creditor, payer, null, contract, CREATED_AT, REQUEST_CREATED_AT, REQUEST_EXPIRES_AT));

        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() ->
                Authorization.receiveRequest(recurrenceId, requestId, Frequency.MNTH, dates, false, amounts,
                        creditor, payer, null, contract, CREATED_AT, REQUEST_CREATED_AT,
                        REQUEST_CREATED_AT.plusSeconds(31L * 24 * 3600)));

        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() ->
                Authorization.receiveRequest(recurrenceId, requestId, Frequency.MNTH, dates, false, amounts,
                        creditor, payer, new Debtor("Mesmo Pagador", new Document("52998224725")),
                        contract, CREATED_AT, REQUEST_CREATED_AT, REQUEST_EXPIRES_AT));
    }

    @Test
    void should_RequestConfirmationKeepingPending_And_TransitionToConfirmedOrRejectedWhenReceiverResponds() {
        Authorization auth = createPendingJourney1();
        Instant requestedAt = Instant.parse("2026-10-31T12:00:00Z");
        Instant receiverRespondedAt = requestedAt.plusSeconds(30);

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> auth.requestConfirmation(null, null, requestedAt));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> auth.requestConfirmation(null, JourneyType.JOURNEY_2, requestedAt));

        auth.requestConfirmation(null, JourneyType.JOURNEY_1, requestedAt);

        assertThat(auth.status()).isEqualTo(AuthorizationStatus.PENDING);
        assertThat(auth.authorizedAt()).isNull();
        assertThat(auth.payerMunicipalityCode()).isEqualTo(MunicipalityCode.UNKNOWN);
        assertThat(auth.updatedAt()).isEqualTo(requestedAt);

        auth.confirmByReceiver(receiverRespondedAt);

        assertThat(auth.status()).isEqualTo(AuthorizationStatus.CONFIRMED);
        assertThat(auth.authorizedAt()).isEqualTo(receiverRespondedAt);
        assertThat(auth.updatedAt()).isEqualTo(receiverRespondedAt);

        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> auth.confirmByReceiver(receiverRespondedAt.plusSeconds(10)));
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> auth.rejectByReceiver(RejectionReason.AM05, receiverRespondedAt.plusSeconds(10)));

        Authorization rejectedByReceiver = createPendingJourney1();
        rejectedByReceiver.requestConfirmation(new MunicipalityCode("3550308"), JourneyType.JOURNEY_1, requestedAt);
        rejectedByReceiver.rejectByReceiver(RejectionReason.CH16, receiverRespondedAt);

        assertThat(rejectedByReceiver.status()).isEqualTo(AuthorizationStatus.REJECTED);
        assertThat(rejectedByReceiver.rejectionReason()).isEqualTo(RejectionReason.CH16);
        assertThat(rejectedByReceiver.updatedAt()).isEqualTo(receiverRespondedAt);
    }

    @Test
    void should_RejectPendingJourney1_When_ReasonIsAp13OrAp14_And_ForbidInvalidReasonOrJourney() {
        Authorization auth = createPendingJourney1();
        Instant rejectedAt = Instant.parse("2026-10-31T11:30:00Z");

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> auth.reject(RejectionReason.AM05, JourneyType.JOURNEY_1, rejectedAt));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> auth.reject(RejectionReason.AP13, null, rejectedAt));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> auth.reject(RejectionReason.AP13, JourneyType.JOURNEY_2, rejectedAt));

        auth.reject(RejectionReason.AP13, JourneyType.JOURNEY_1, rejectedAt);

        assertThat(auth.status()).isEqualTo(AuthorizationStatus.REJECTED);
        assertThat(auth.rejectionReason()).isEqualTo(RejectionReason.AP13);
        assertThat(auth.payerMunicipalityCode()).isNull();
        assertThat(auth.isActive()).isFalse();
        assertThat(auth.isCanceled()).isFalse();
    }

    @Test
    void should_ExpirePendingAuthorization_When_NowIsAfterExpiration() {
        Authorization auth = createPendingJourney1();

        auth.expire(REQUEST_EXPIRES_AT.plusSeconds(1));

        assertThat(auth.status()).isEqualTo(AuthorizationStatus.EXPIRED);
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> auth.requestConfirmation(MunicipalityCode.UNKNOWN, JourneyType.JOURNEY_1, REQUEST_EXPIRES_AT.plusSeconds(2)));
    }

    @Test
    void should_ScanAndRefreshQrCodeForJourneys2To4_When_Pending_And_ThrowConflict_When_Confirmed() {
        Authorization qrAuth = Authorization.scanQrCode(
                new RecurrenceId("RR2222222220261031qr000000002"),
                JourneyType.JOURNEY_2,
                Frequency.MNTH,
                new CollectionDates(LocalDate.of(2026, 11, 20), null),
                new AmountPolicy(new Money(new BigDecimal("49.90")), null),
                new Creditor("Academia Fit", new Document("11444777000161"), new Ispb("22222222")),
                new Payer(new Document("52998224725"), new PayerAccount("0001", "1111108"), new Ispb("11111111")),
                null,
                new ContractReference("MATR-77", "Plano Mensal"),
                CREATED_AT,
                REQUEST_CREATED_AT
        );

        assertThat(qrAuth.requestId()).isNull();
        assertThat(qrAuth.statusInformationId()).isNotNull();
        assertThat(qrAuth.requestIdValue()).startsWith("IS1111111120261031");
        assertThat(qrAuth.sortKeyValue()).isEqualTo(qrAuth.requestIdValue());
        assertThat(qrAuth.replacedSortKeyValue()).isNull();
        assertThat(qrAuth.status()).isEqualTo(AuthorizationStatus.PENDING);
        assertThat(qrAuth.journey()).isEqualTo(JourneyType.JOURNEY_2);

        String initialQrSortKey = qrAuth.sortKeyValue();
        Instant refreshedAt = REQUEST_CREATED_AT.plusSeconds(120);
        qrAuth.refreshFromQrCode(
                JourneyType.JOURNEY_3,
                Frequency.YEAR,
                new CollectionDates(LocalDate.of(2026, 12, 1), LocalDate.of(2028, 12, 1)),
                new AmountPolicy(new Money(new BigDecimal("499.00")), null),
                new Creditor("Academia Fit", new Document("11444777000161"), new Ispb("22222222")),
                new Payer(new Document("52998224725"), new PayerAccount("0001", "1111108"), new Ispb("11111111")),
                null,
                new ContractReference("MATR-77-ANUAL", "Plano Anual"),
                refreshedAt
        );

        assertThat(qrAuth.journey()).isEqualTo(JourneyType.JOURNEY_3);
        assertThat(qrAuth.frequency()).isEqualTo(Frequency.YEAR);
        assertThat(qrAuth.contractNumber()).isEqualTo("MATR-77-ANUAL");
        assertThat(qrAuth.sortKeyValue()).startsWith("IS1111111120261031").isNotEqualTo(initialQrSortKey);
        assertThat(qrAuth.replacedSortKeyValue()).isEqualTo(initialQrSortKey);

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> qrAuth.reject(RejectionReason.AP13, JourneyType.JOURNEY_1, refreshedAt));

        Instant confirmedAt = refreshedAt.plusSeconds(60);
        qrAuth.requestConfirmation(new MunicipalityCode("3304557"), JourneyType.JOURNEY_3, confirmedAt);
        assertThat(qrAuth.status()).isEqualTo(AuthorizationStatus.PENDING);
        qrAuth.confirmByReceiver(confirmedAt.plusSeconds(5));
        assertThat(qrAuth.status()).isEqualTo(AuthorizationStatus.CONFIRMED);

        assertThatExceptionOfType(AuthorizationConflictException.class).isThrownBy(() ->
                qrAuth.refreshFromQrCode(
                        JourneyType.JOURNEY_3,
                        Frequency.MNTH,
                        new CollectionDates(LocalDate.of(2026, 12, 1), null),
                        new AmountPolicy(new Money(new BigDecimal("59.90")), null),
                        new Creditor("Academia Fit", new Document("11444777000161"), new Ispb("22222222")),
                        new Payer(new Document("52998224725"), new PayerAccount("0001", "1111108"), new Ispb("11111111")),
                        null,
                        new ContractReference("MATR-77", null),
                        confirmedAt.plusSeconds(30)
                ));
    }

    @Test
    void should_CancelByPayerAndByReceiver_When_Active_And_RejectDoubleCancellation() {
        Authorization byPayer = createPendingJourney1();
        Instant confirmedAt = Instant.parse("2026-10-31T12:00:00Z");
        byPayer.requestConfirmation(MunicipalityCode.UNKNOWN, JourneyType.JOURNEY_1, confirmedAt);
        byPayer.confirmByReceiver(confirmedAt.plusSeconds(2));

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> byPayer.cancelByPayer(CancellationReason.SLCR, new Document("52998224725"), confirmedAt.plusSeconds(10)));

        byPayer.cancelByPayer(CancellationReason.SLDB, new Document("52998224725"), confirmedAt.plusSeconds(60));
        assertThat(byPayer.status()).isEqualTo(AuthorizationStatus.CANCELED);
        assertThat(byPayer.isCanceled()).isTrue();
        assertThat(byPayer.cancellationReason()).isEqualTo(CancellationReason.SLDB);
        assertThat(byPayer.canceledAt()).isEqualTo(confirmedAt.plusSeconds(60));

        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> byPayer.cancelByPayer(CancellationReason.SLDB, new Document("52998224725"), confirmedAt.plusSeconds(120)));

        Authorization byReceiver = createPendingJourney1();
        byReceiver.cancelByReceiver(CancellationReason.SLCR, new Document("11222333000181"), confirmedAt);
        assertThat(byReceiver.status()).isEqualTo(AuthorizationStatus.CANCELED);
        assertThat(byReceiver.cancellationReason()).isEqualTo(CancellationReason.SLCR);
    }

    @Test
    void should_EvaluateIdentityEqualityByRecurrenceIdAndSortKey() {
        Authorization first = createPendingJourney1();
        Authorization sameKey = createPendingJourney1();
        sameKey.reject(RejectionReason.AP14, JourneyType.JOURNEY_1, Instant.parse("2026-10-31T11:00:00Z"));

        Authorization differentRequestKey = Authorization.receiveRequest(
                new RecurrenceId("RR2222222220261030njua7shf40k"),
                new RequestId("SC2222222220261031np8c7shf99z"),
                Frequency.MNTH,
                new CollectionDates(LocalDate.of(2026, 11, 15), LocalDate.of(2027, 11, 15)),
                false,
                new AmountPolicy(new Money(new BigDecimal("99.90")), null),
                new Creditor("Streaming S.A.", new Document("11222333000181"), new Ispb("22222222")),
                new Payer(new Document("52998224725"), new PayerAccount("0001", "1111108"), new Ispb("11111111")),
                null,
                new ContractReference("CONTR-001", "Plano Familia"),
                CREATED_AT,
                REQUEST_CREATED_AT,
                REQUEST_EXPIRES_AT
        );

        assertThat(first).isEqualTo(sameKey);
        assertThat(first.hashCode()).isEqualTo(sameKey.hashCode());
        assertThat(first).isNotEqualTo(differentRequestKey);
    }
}

