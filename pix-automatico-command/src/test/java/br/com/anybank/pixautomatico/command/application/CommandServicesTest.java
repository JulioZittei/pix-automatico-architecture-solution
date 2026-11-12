package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AcknowledgeAuthorizationInput;
import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CancelAuthorizationByPayerInput;
import br.com.anybank.pixautomatico.command.application.dto.CancelAuthorizationByReceiverInput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.application.dto.ConfirmAuthorizationInput;
import br.com.anybank.pixautomatico.command.application.dto.CreditorData;
import br.com.anybank.pixautomatico.command.application.dto.DebtorData;
import br.com.anybank.pixautomatico.command.application.dto.ExpireAuthorizationInput;
import br.com.anybank.pixautomatico.command.application.dto.PayerData;
import br.com.anybank.pixautomatico.command.application.dto.ReceiveAuthorizationRequestInput;
import br.com.anybank.pixautomatico.command.application.dto.RejectAuthorizationInput;
import br.com.anybank.pixautomatico.command.application.dto.UpsertQrCodeAuthorizationInput;
import br.com.anybank.pixautomatico.command.infrastructure.logging.LogMasker;
import br.com.anybank.pixautomatico.command.infrastructure.messaging.OutboundMessageFactory;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandOutcome;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandUnitOfWork;
import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.AuthorizationNotFoundException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.AuthorizationStatus;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.authorization.OutboundDestination;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.MunicipalityCode;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommandServicesTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-10-31T14:00:00Z");

    @Mock
    private Authorizations authorizations;

    @Mock
    private CommandUnitOfWork unitOfWork;

    private Clock clock;
    private OutboundMessageFactory messageFactory;
    private ReceiveAuthorizationRequestCommandService receiveService;
    private UpsertQrCodeAuthorizationCommandService qrCodeService;
    private ConfirmAuthorizationCommandService confirmService;
    private RejectAuthorizationCommandService rejectService;
    private CancelAuthorizationCommandService cancelService;
    private AcknowledgeAuthorizationCommandService ackService;
    private ExpireAuthorizationCommandService expireService;

    private CommandOutcome lastOutcome;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        JsonMapper jsonMapper = JsonMapper.builder().build();
        messageFactory = new OutboundMessageFactory(jsonMapper);

        lenient().when(unitOfWork.executeIdempotent(any(UUID.class), any(IdempotencyKey.class), any(), any()))
                .thenAnswer(invocation -> {
                    Supplier<CommandOutcome> supplier = invocation.getArgument(3);
                    lastOutcome = supplier.get();
                    return new CommandExecutionResult<>(lastOutcome.output(), false);
                });

        receiveService = new ReceiveAuthorizationRequestCommandService(authorizations, unitOfWork, messageFactory, clock);
        qrCodeService = new UpsertQrCodeAuthorizationCommandService(authorizations, unitOfWork, clock);
        confirmService = new ConfirmAuthorizationCommandService(authorizations, unitOfWork, messageFactory, clock);
        rejectService = new RejectAuthorizationCommandService(authorizations, unitOfWork, messageFactory, clock);
        cancelService = new CancelAuthorizationCommandService(authorizations, unitOfWork, messageFactory, clock);
        ackService = new AcknowledgeAuthorizationCommandService(authorizations, unitOfWork, messageFactory, clock);
        expireService = new ExpireAuthorizationCommandService(authorizations, unitOfWork, clock);
    }

    private ReceiveAuthorizationRequestInput validReceiveInput() {
        return ReceiveAuthorizationRequestInput.builder()
                .messageId("M0003816612345678901234567890123")
                .senderIspb("22222222")
                .recurrenceId("RR2222222220261030njua7shf40k")
                .requestId("SC2222222220261031np8c7shf40k")
                .recurrenceType("RCUR")
                .frequency("MNTH")
                .firstCollectionDate(LocalDate.of(2026, 11, 15))
                .finalCollectionDate(LocalDate.of(2027, 11, 15))
                .mandatory(false)
                .amount(new BigDecimal("120.00"))
                .creditor(new CreditorData("Streaming S.A.", "11222333000181", "22222222"))
                .payer(new PayerData("52998224725", "0001", "1111108", "11111111"))
                .debtor(new DebtorData("Dependente Silva", "11144477735"))
                .contractNumber("CONTR-001")
                .description("Assinatura")
                .recurrenceCreatedAt(Instant.parse("2026-10-30T09:00:00Z"))
                .requestCreatedAt(Instant.parse("2026-10-31T10:00:00Z"))
                .requestExpiresAt(Instant.parse("2026-11-10T10:00:00Z"))
                .build();
    }

    @Test
    void should_AcceptValidJourney1RequestAndProducePendingResponseEvent() {
        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.empty());

        CommandExecutionResult<AuthorizationCommandOutput> result = receiveService.execute(validReceiveInput());

        assertThat(result.output().accepted()).isTrue();
        assertThat(result.output().status()).isEqualTo("PENDING");
        assertThat(result.output().mandateStatus()).isEqualTo("PDNG");
        assertThat(lastOutcome.authorization()).isNotNull();
        assertThat(lastOutcome.outboundDestination()).isEqualTo(OutboundDestination.AUTHORIZATION_RESPONSE_OUTBOUND);
        assertThat(lastOutcome.outboundPayload()).contains("\"mandateStatus\":\"PDNG\"");
    }

    @Test
    void should_RejectJourney1RequestWithAm05WithoutMutatingState_When_ActiveAuthorizationAlreadyExists() {
        ReceiveAuthorizationRequestInput input = validReceiveInput();
        receiveService.execute(input);
        Authorization existingActive = lastOutcome.authorization();
        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.of(existingActive));

        ReceiveAuthorizationRequestInput duplicateRecurrence = ReceiveAuthorizationRequestInput.builder()
                .messageId("M0003816699999999999999999999999")
                .senderIspb("22222222")
                .recurrenceId(input.recurrenceId())
                .requestId("SC2222222220261031secondreq01")
                .recurrenceType("RCUR")
                .frequency("MNTH")
                .firstCollectionDate(LocalDate.of(2026, 11, 15))
                .mandatory(false)
                .amount(new BigDecimal("120.00"))
                .creditor(input.creditor())
                .payer(input.payer())
                .contractNumber("CONTR-001")
                .recurrenceCreatedAt(input.recurrenceCreatedAt())
                .requestCreatedAt(input.requestCreatedAt())
                .requestExpiresAt(input.requestExpiresAt())
                .build();

        CommandExecutionResult<AuthorizationCommandOutput> result = receiveService.execute(duplicateRecurrence);

        assertThat(result.output().accepted()).isFalse();
        assertThat(result.output().rejectionReason()).isEqualTo("AM05");
        assertThat(lastOutcome.authorization()).isNull();
        assertThat(lastOutcome.outboundPayload()).contains("\"accepted\":false").contains("\"rejectionReason\":\"AM05\"");
    }

    @Test
    void should_RejectJourney1RequestWithReasonWithoutCreatingState_When_DomainValidationFails() {
        ReceiveAuthorizationRequestInput invalid = ReceiveAuthorizationRequestInput.builder()
                .messageId("M0003816612345678901234567890123")
                .senderIspb("22222222")
                .recurrenceId("RR2222222220261030njua7shf40k")
                .requestId("SC2222222220261031np8c7shf40k")
                .recurrenceType("RCUR")
                .frequency("MNTH")
                .firstCollectionDate(LocalDate.of(2026, 11, 15))
                .mandatory(false)
                .amount(new BigDecimal("100.00"))
                .creditor(new CreditorData("Credor Invalido", "52998224725", "22222222"))
                .payer(new PayerData("52998224725", "0001", "1111108", "11111111"))
                .contractNumber("CONTR-001")
                .recurrenceCreatedAt(Instant.parse("2026-10-30T09:00:00Z"))
                .requestCreatedAt(Instant.parse("2026-10-31T10:00:00Z"))
                .requestExpiresAt(Instant.parse("2026-11-10T10:00:00Z"))
                .build();

        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.empty());

        CommandExecutionResult<AuthorizationCommandOutput> result = receiveService.execute(invalid);

        assertThat(result.output().accepted()).isFalse();
        assertThat(result.output().rejectionReason()).isEqualTo("AP04");
        assertThat(lastOutcome.authorization()).isNull();
    }

    @Test
    void should_CreateAndRefreshQrCodeAuthorizationForJourneys2To4_And_FailConflictWhenConfirmed() {
        UpsertQrCodeAuthorizationInput createInput = UpsertQrCodeAuthorizationInput.builder()
                .idempotencyKey("qr-idem-1")
                .journey(2)
                .recurrenceId("RR2222222220261031qr000000002")
                .recurrenceType("RCUR")
                .frequency("MNTH")
                .firstCollectionDate(LocalDate.of(2026, 11, 20))
                .maximumAmountFloor(new BigDecimal("80.00"))
                .creditor(new CreditorData("Academia Fit", "11444777000161", "22222222"))
                .payer(new PayerData("52998224725", "0001", "1111108", "11111111"))
                .contractNumber("MATR-10")
                .description("Mensalidade")
                .recurrenceCreatedAt(Instant.parse("2026-10-31T13:00:00Z"))
                .build();

        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.empty());
        CommandExecutionResult<AuthorizationCommandOutput> created = qrCodeService.execute(createInput);
        assertThat(created.output().status()).isEqualTo("PENDING");
        assertThat(created.output().journey()).isEqualTo(2);
        assertThat(lastOutcome.outboundDestination()).isEqualTo(OutboundDestination.NONE);

        Authorization pendingAuth = lastOutcome.authorization();
        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.of(pendingAuth));

        UpsertQrCodeAuthorizationInput refreshInput = UpsertQrCodeAuthorizationInput.builder()
                .idempotencyKey("qr-idem-2")
                .journey(3)
                .recurrenceId("RR2222222220261031qr000000002")
                .recurrenceType("RCUR")
                .frequency("YEAR")
                .firstCollectionDate(LocalDate.of(2026, 12, 1))
                .amount(new BigDecimal("600.00"))
                .creditor(new CreditorData("Academia Fit", "11444777000161", "22222222"))
                .payer(new PayerData("52998224725", "0001", "1111108", "11111111"))
                .contractNumber("MATR-10-ANUAL")
                .recurrenceCreatedAt(Instant.parse("2026-10-31T13:00:00Z"))
                .build();

        CommandExecutionResult<AuthorizationCommandOutput> refreshed = qrCodeService.execute(refreshInput);
        assertThat(refreshed.output().journey()).isEqualTo(3);

        pendingAuth.requestConfirmation(MunicipalityCode.UNKNOWN, JourneyType.JOURNEY_3, FIXED_NOW);
        pendingAuth.confirmByReceiver(FIXED_NOW);
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> qrCodeService.execute(refreshInput));
    }

    @Test
    void should_ConfirmRejectCancelAcknowledgeAndExpireAuthorizations() {
        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.empty());
        receiveService.execute(validReceiveInput());
        Authorization pending = lastOutcome.authorization();
        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.of(pending));

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> confirmService.execute(
                        new ConfirmAuthorizationInput("idem-conf-null", pending.id().value(), null, null)
                ));

        CommandExecutionResult<AuthorizationCommandOutput> confirmed = confirmService.execute(
                new ConfirmAuthorizationInput("idem-conf-1", pending.id().value(), 1, null)
        );
        assertThat(confirmed.output().status()).isEqualTo("PENDING");
        assertThat(confirmed.output().mandateStatus()).isEqualTo("CFDB");
        assertThat(lastOutcome.eventType()).isEqualTo("AUTHORIZATION_CONFIRMATION_SENT");
        assertThat(lastOutcome.stateSnapshot().status()).isEqualTo("PENDING");
        assertThat(lastOutcome.outboundPayload()).contains("\"payerMunicipalityCode\":\"0000000\"");

        CommandExecutionResult<AuthorizationCommandOutput> acked = ackService.execute(
                new AcknowledgeAuthorizationInput(
                        "M2222222212345678901234567890123",
                        "22222222",
                        "IS2222222220261031ptlo9svr65k",
                        "IS1111111120261031quaj8slg30i",
                        pending.id().value(),
                        true,
                        null
                )
        );
        assertThat(acked.output().status()).isEqualTo("CONFIRMED");
        assertThat(lastOutcome.eventType()).isEqualTo("AUTHORIZATION_CONFIRMED");

        CommandExecutionResult<AuthorizationCommandOutput> payerCanceled = cancelService.cancelByPayer(
                new CancelAuthorizationByPayerInput("idem-canc-1", pending.id().value(), "SLDB", "52998224725")
        );
        assertThat(payerCanceled.output().status()).isEqualTo("CANCELED");
        assertThat(lastOutcome.outboundDestination()).isEqualTo(OutboundDestination.CANCELLATION_REQUEST_OUTBOUND);

        CommandExecutionResult<AuthorizationCommandOutput> repeatCancel = cancelService.cancelByPayer(
                new CancelAuthorizationByPayerInput("idem-canc-2", pending.id().value(), "SLDB", "52998224725")
        );
        assertThat(repeatCancel.output().status()).isEqualTo("CANCELED");
        assertThat(lastOutcome.authorization()).isNull();
        assertThat(lastOutcome.outboundDestination()).isEqualTo(OutboundDestination.NONE);

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> cancelService.cancelByPayer(
                        new CancelAuthorizationByPayerInput("idem-canc-bad", pending.id().value(), "SLCR", "52998224725")
                ));

        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.empty());
        assertThatExceptionOfType(AuthorizationNotFoundException.class)
                .isThrownBy(() -> cancelService.cancelByPayer(
                        new CancelAuthorizationByPayerInput("idem-canc-404", pending.id().value(), "SLDB", "52998224725")
                ));

        receiveService.execute(validReceiveInput());
        Authorization pendingToReject = lastOutcome.authorization();
        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.of(pendingToReject));

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> rejectService.execute(
                        new RejectAuthorizationInput("idem-rej-null", pendingToReject.id().value(), null, "AP13")
                ));

        CommandExecutionResult<AuthorizationCommandOutput> rejected = rejectService.execute(
                new RejectAuthorizationInput("idem-rej-1", pendingToReject.id().value(), 1, "AP13")
        );
        assertThat(rejected.output().status()).isEqualTo("REJECTED");
        assertThat(rejected.output().accepted()).isFalse();
        assertThat(lastOutcome.outboundPayload()).doesNotContain("payerMunicipalityCode");

        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> cancelService.cancelByPayer(
                        new CancelAuthorizationByPayerInput("idem-canc-409", pendingToReject.id().value(), "SLDB", "52998224725")
                ));

        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.empty());
        receiveService.execute(validReceiveInput());
        Authorization pendingToExpire = lastOutcome.authorization();
        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.of(pendingToExpire));

        ExpireAuthorizationCommandService futureExpireService = new ExpireAuthorizationCommandService(
                authorizations,
                unitOfWork,
                Clock.fixed(Instant.parse("2026-11-20T00:00:00Z"), ZoneOffset.UTC)
        );
        when(authorizations.expiredPendingBefore(any(Instant.class), any(Integer.class)))
                .thenReturn(java.util.List.of(pendingToExpire));

        int expiredCount = futureExpireService.expireOverduePending(50);
        assertThat(expiredCount).isEqualTo(1);
        assertThat(pendingToExpire.status()).isEqualTo(AuthorizationStatus.EXPIRED);

        int concurrentSkipCount = futureExpireService.expireOverduePending(50);
        assertThat(concurrentSkipCount).isZero();
    }

    @Test
    void should_HandleReceiverCancellationSuccessAndNotFoundOrConflictRejections() {
        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.empty());

        CancelAuthorizationByReceiverInput cancelInput = new CancelAuthorizationByReceiverInput(
                "M2222222212345678901234567890123",
                "22222222",
                "IC22222222202610312njua7shf40",
                "RR2222222220261030njua7shf40k",
                "SLCR",
                "11222333000181",
                FIXED_NOW
        );

        CommandExecutionResult<AuthorizationCommandOutput> missingResult = cancelService.cancelByReceiver(cancelInput);
        assertThat(missingResult.output().accepted()).isFalse();
        assertThat(missingResult.output().rejectionReason()).isEqualTo("MD01");
        assertThat(lastOutcome.authorization()).isNull();

        receiveService.execute(validReceiveInput());
        Authorization activeAuth = lastOutcome.authorization();
        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.of(activeAuth));

        CommandExecutionResult<AuthorizationCommandOutput> canceledByReceiver = cancelService.cancelByReceiver(cancelInput);
        assertThat(canceledByReceiver.output().accepted()).isTrue();
        assertThat(canceledByReceiver.output().mandateStatus()).isEqualTo("CCLD");
        assertThat(canceledByReceiver.output().status()).isEqualTo("CANCELED");

        CommandExecutionResult<AuthorizationCommandOutput> alreadyCanceled = cancelService.cancelByReceiver(
                new CancelAuthorizationByReceiverInput(
                        "M2222222212345678901234567890999",
                        "22222222",
                        "IC22222222202610312njua7shf99",
                        "RR2222222220261030njua7shf40k",
                        "SLCR",
                        "11222333000181",
                        FIXED_NOW
                )
        );
        assertThat(alreadyCanceled.output().accepted()).isFalse();
        assertThat(alreadyCanceled.output().rejectionReason()).isEqualTo("AP02");
    }

    @Test
    void should_ThrowNotFoundAndMaskSensitiveDataCorrectly() {
        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.empty());

        assertThatExceptionOfType(AuthorizationNotFoundException.class)
                .isThrownBy(() -> confirmService.execute(
                        new ConfirmAuthorizationInput("idem-1", "RR2222222220261030njua7shf40k", 1, "3550308")
                ));

        assertThat(LogMasker.maskDocument("52998224725")).isEqualTo("***982247**");
        assertThat(LogMasker.maskDocument("11222333000181")).isEqualTo("**2223330001**");
        assertThat(LogMasker.maskDocument(null)).isEqualTo("***");
        assertThat(LogMasker.maskAccount("0001", "1111108")).isEqualTo("0001:***08");
    }

    @Test
    void should_RejectPendingAuthorizationByReceiver_And_HandleCancellationAcknowledgements() {
        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.empty());
        receiveService.execute(validReceiveInput());
        Authorization pending = lastOutcome.authorization();
        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.of(pending));

        ackService.execute(new AcknowledgeAuthorizationInput(
                "M2222222212345678901234567890123", "22222222", "IS2222222220261031rej00000001",
                "IS1111111120261031quaj8slg30i", pending.id().value(), false, null));
        assertThat(lastOutcome.eventType()).isEqualTo("AUTHORIZATION_REJECTED_BY_RECEIVER");
        assertThat(pending.status()).isEqualTo(AuthorizationStatus.REJECTED);

        assertThatExceptionOfType(AuthorizationConflictException.class).isThrownBy(() -> ackService.execute(
                new AcknowledgeAuthorizationInput(
                        "M2222222212345678901234567890123", "22222222", "IS2222222220261031rej00000002",
                        "IS1111111120261031quaj8slg30i", pending.id().value(), true, null)));

        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.empty());
        receiveService.execute(validReceiveInput());
        Authorization toCancel = lastOutcome.authorization();
        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.of(toCancel));
        cancelService.cancelByPayer(new CancelAuthorizationByPayerInput("idem-c-x", toCancel.id().value(), "SLDB", "52998224725"));

        ackService.execute(new AcknowledgeAuthorizationInput(
                "M2222222212345678901234567890123", "22222222", "IS2222222220261031can00000001",
                "IS1111111120261031quaj8slg30i", toCancel.id().value(), true, null));
        assertThat(lastOutcome.eventType()).isEqualTo("CANCELLATION_ACKNOWLEDGED_BY_RECEIVER");
        assertThat(lastOutcome.authorization()).isNull();
        assertThat(lastOutcome.stateSnapshot().status()).isEqualTo("CANCELED");

        ackService.execute(new AcknowledgeAuthorizationInput(
                "M2222222212345678901234567890123", "22222222", "IS2222222220261031can00000002",
                "IS1111111120261031quaj8slg30i", toCancel.id().value(), false, "AP10"));
        assertThat(lastOutcome.eventType()).isEqualTo("CANCELLATION_RESENT_TO_RECEIVER");
        assertThat(lastOutcome.outboundDestination()).isEqualTo(OutboundDestination.CANCELLATION_REQUEST_OUTBOUND);
        assertThat(lastOutcome.outboundPayload()).contains("cancellationId");
    }
}
