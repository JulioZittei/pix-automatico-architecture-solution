package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CancelAuthorizationByPayerInput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.application.dto.CreditorData;
import br.com.anybank.pixautomatico.command.application.dto.PayerData;
import br.com.anybank.pixautomatico.command.application.dto.UpsertQrCodeAuthorizationInput;
import br.com.anybank.pixautomatico.command.infrastructure.messaging.OutboundMessageFactory;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandOutcome;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandUnitOfWork;
import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.authorization.OutboundDestination;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductCommandServicesAndFactoryTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-11-01T15:00:00Z");

    @Mock
    private Authorizations authorizations;

    @Mock
    private CommandUnitOfWork unitOfWork;

    private AuthorizationCommandUseCaseFactory factory;
    private CommandOutcome lastOutcome;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        OutboundMessageFactory messageFactory = new OutboundMessageFactory(JsonMapper.builder().build());

        lenient().when(unitOfWork.executeIdempotent(any(UUID.class), any(IdempotencyKey.class), any(), any()))
                .thenAnswer(invocation -> {
                    Supplier<CommandOutcome> supplier = invocation.getArgument(3);
                    lastOutcome = supplier.get();
                    return new CommandExecutionResult<>(lastOutcome.output(), false);
                });

        UpsertQrCodeAuthorizationCommandService pixCreate =
                new UpsertQrCodeAuthorizationCommandService(authorizations, unitOfWork, clock);
        DdaCreateAuthorizationCommandService ddaCreate =
                new DdaCreateAuthorizationCommandService(authorizations, unitOfWork, clock);
        SeguroCreateAuthorizationCommandService seguroCreate =
                new SeguroCreateAuthorizationCommandService(authorizations, unitOfWork, clock);
        EmprestimoCreateAuthorizationCommandService emprestimoCreate =
                new EmprestimoCreateAuthorizationCommandService(authorizations, unitOfWork, clock);

        CancelAuthorizationCommandService pixCancel =
                new CancelAuthorizationCommandService(authorizations, unitOfWork, messageFactory, clock);
        DdaCancelAuthorizationCommandService ddaCancel =
                new DdaCancelAuthorizationCommandService(authorizations, unitOfWork, clock);
        SeguroCancelAuthorizationCommandService seguroCancel =
                new SeguroCancelAuthorizationCommandService(authorizations, unitOfWork, clock);
        EmprestimoCancelAuthorizationCommandService emprestimoCancel =
                new EmprestimoCancelAuthorizationCommandService(authorizations, unitOfWork, clock);

        ConfirmAuthorizationCommandService pixConfirm =
                new ConfirmAuthorizationCommandService(authorizations, unitOfWork, messageFactory, clock);
        RejectAuthorizationCommandService pixReject =
                new RejectAuthorizationCommandService(authorizations, unitOfWork, messageFactory, clock);

        factory = new AuthorizationCommandUseCaseFactory(
                List.of(pixCreate, ddaCreate, seguroCreate, emprestimoCreate),
                List.of(pixCancel, ddaCancel, seguroCancel, emprestimoCancel),
                List.of(pixConfirm),
                List.of(pixReject)
        );
    }

    @Test
    void should_CreateActiveConfirmedAuthorizationsForSeguroEmprestimoAndDda_WithoutOutboundSqs() {
        when(authorizations.ofId(any(RecurrenceId.class))).thenReturn(Optional.empty());

        UpsertQrCodeAuthorizationInput seguroInput = UpsertQrCodeAuthorizationInput.builder()
                .idempotencyKey("idem-seg-1")
                .recurrenceId("SEG-2026-0001")
                .recurrenceType("RCUR")
                .frequency("MNTH")
                .firstCollectionDate(LocalDate.of(2026, 12, 1))
                .finalCollectionDate(LocalDate.of(2027, 12, 1))
                .amount(new BigDecimal("199.90"))
                .creditor(new CreditorData("AnyBank Seguros S.A.", "11222333000181", null))
                .payer(new PayerData("52998224725", "0001", "987654", null))
                .contractNumber("APOL-0001")
                .description("Seguro Vida")
                .build();

        CommandExecutionResult<AuthorizationCommandOutput> seguroResult =
                factory.forCreation(ProductType.SEGURO).execute(seguroInput);

        assertThat(seguroResult.output().productType()).isEqualTo("SEGURO");
        assertThat(seguroResult.output().status()).isEqualTo("CONFIRMED");
        assertThat(seguroResult.output().authorizedAt()).isEqualTo(FIXED_NOW);
        assertThat(lastOutcome.outboundDestination()).isEqualTo(OutboundDestination.NONE);
        assertThat(lastOutcome.eventType()).isEqualTo("SEGURO_AUTHORIZATION_CREATED");

        UpsertQrCodeAuthorizationInput emprestimoInput = UpsertQrCodeAuthorizationInput.builder()
                .idempotencyKey("idem-emp-1")
                .recurrenceId("EMP-2026-0001")
                .recurrenceType("RCUR")
                .frequency("MNTH")
                .firstCollectionDate(LocalDate.of(2026, 12, 10))
                .finalCollectionDate(LocalDate.of(2029, 12, 10))
                .amount(new BigDecimal("750.00"))
                .creditor(new CreditorData("AnyBank Credito S.A.", "11222333000181", null))
                .payer(new PayerData("52998224725", "0001", "987654", null))
                .contractNumber("EMP-CONT-01")
                .description("Emprestimo Pessoal")
                .build();

        CommandExecutionResult<AuthorizationCommandOutput> empResult =
                factory.forCreation(ProductType.EMPRESTIMO).execute(emprestimoInput);

        assertThat(empResult.output().productType()).isEqualTo("EMPRESTIMO");
        assertThat(empResult.output().status()).isEqualTo("CONFIRMED");
        assertThat(lastOutcome.outboundDestination()).isEqualTo(OutboundDestination.NONE);
        assertThat(lastOutcome.eventType()).isEqualTo("EMPRESTIMO_AUTHORIZATION_CREATED");

        UpsertQrCodeAuthorizationInput ddaInput = UpsertQrCodeAuthorizationInput.builder()
                .idempotencyKey("idem-dda-1")
                .recurrenceId("DDA-2026-0001")
                .recurrenceType("RCUR")
                .frequency("MNTH")
                .firstCollectionDate(LocalDate.of(2026, 12, 5))
                .creditor(new CreditorData("Concessionaria Energia S.A.", "11444777000161", null))
                .payer(new PayerData("52998224725", "0001", "987654", null))
                .build();

        CommandExecutionResult<AuthorizationCommandOutput> ddaResult =
                factory.forCreation(ProductType.DDA).execute(ddaInput);

        assertThat(ddaResult.output().productType()).isEqualTo("DDA");
        assertThat(ddaResult.output().status()).isEqualTo("CONFIRMED");
        assertThat(lastOutcome.outboundDestination()).isEqualTo(OutboundDestination.NONE);
        assertThat(lastOutcome.eventType()).isEqualTo("DDA_AUTHORIZATION_CREATED");
    }

    @Test
    void should_CancelInternalProductsWithoutSqs_And_RejectProductMismatchOrDuplicateCreation() {
        UpsertQrCodeAuthorizationInput seguroInput = UpsertQrCodeAuthorizationInput.builder()
                .idempotencyKey("idem-seg-1")
                .recurrenceId("SEG-2026-0001")
                .recurrenceType("RCUR")
                .frequency("MNTH")
                .firstCollectionDate(LocalDate.of(2026, 12, 1))
                .finalCollectionDate(LocalDate.of(2027, 12, 1))
                .amount(new BigDecimal("199.90"))
                .creditor(new CreditorData("AnyBank Seguros S.A.", "11222333000181", null))
                .payer(new PayerData("52998224725", "0001", "987654", null))
                .contractNumber("APOL-0001")
                .build();

        when(authorizations.ofId(new RecurrenceId("SEG-2026-0001"))).thenReturn(Optional.empty());
        factory.forCreation(ProductType.SEGURO).execute(seguroInput);
        Authorization createdSeguro = lastOutcome.authorization();

        // Duplicate creation for already CONFIRMED SEGURO must throw 409 Conflict
        when(authorizations.ofId(new RecurrenceId("SEG-2026-0001"))).thenReturn(Optional.of(createdSeguro));
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> factory.forCreation(ProductType.SEGURO).execute(seguroInput));

        // Canceling with wrong product type (e.g. EMPRESTIMO on a SEGURO authorization) must fail
        CancelAuthorizationByPayerInput cancelInput = new CancelAuthorizationByPayerInput(
                "idem-cancel-seg-1",
                "SEG-2026-0001",
                "SLDB",
                "52998224725"
        );
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> factory.forPayerCancellation(ProductType.EMPRESTIMO).cancelByPayer(cancelInput));

        // Canceling with matching product type SEGURO transitions to CANCELED with OutboundDestination.NONE
        CommandExecutionResult<AuthorizationCommandOutput> cancelResult =
                factory.forPayerCancellation(ProductType.SEGURO).cancelByPayer(cancelInput);

        assertThat(cancelResult.output().status()).isEqualTo("CANCELED");
        assertThat(lastOutcome.outboundDestination()).isEqualTo(OutboundDestination.NONE);
        assertThat(lastOutcome.eventType()).isEqualTo("SEGURO_AUTHORIZATION_CANCELED_BY_PAYER");

        // Second cancellation on already CANCELED SEGURO is idempotent 200 OK no-op
        CommandExecutionResult<AuthorizationCommandOutput> secondCancel =
                factory.forPayerCancellation(ProductType.SEGURO).cancelByPayer(cancelInput);
        assertThat(secondCancel.output().status()).isEqualTo("CANCELED");
        assertThat(lastOutcome.eventType()).isEqualTo("AUTHORIZATION_CANCEL_IDEMPOTENT_NOOP");

        // Confirm and Reject are not applicable for products that are created active
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> factory.forConfirmation(ProductType.SEGURO));
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> factory.forRejection(ProductType.DDA));
    }
}
