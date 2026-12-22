package br.com.anybank.pixautomatico.domain.model.authorization;

import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.commons.AmountPolicy;
import br.com.anybank.pixautomatico.domain.model.commons.CancellationReason;
import br.com.anybank.pixautomatico.domain.model.commons.CollectionDates;
import br.com.anybank.pixautomatico.domain.model.commons.ContractReference;
import br.com.anybank.pixautomatico.domain.model.commons.Creditor;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.Frequency;
import br.com.anybank.pixautomatico.domain.model.commons.Money;
import br.com.anybank.pixautomatico.domain.model.commons.Payer;
import br.com.anybank.pixautomatico.domain.model.commons.PayerAccount;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class ProductAuthorizationSubclassesTest {

    private static final Instant NOW = Instant.parse("2026-11-01T12:00:00Z");
    private static final Creditor INTERNAL_CREDITOR = new Creditor(
            "AnyBank Seguros e Credito S.A.",
            new Document("11222333000181"),
            null
    );
    private static final Payer INTERNAL_PAYER = new Payer(
            new Document("52998224725"),
            new PayerAccount("0001", "987654"),
            null
    );

    @Test
    void should_ParseProductTypeFromHeader_And_RejectBlankOrUnknownValues() {
        assertThat(ProductType.fromHeader("PIX_AUTOMATICO")).isEqualTo(ProductType.PIX_AUTOMATICO);
        assertThat(ProductType.fromHeader("dda")).isEqualTo(ProductType.DDA);
        assertThat(ProductType.fromHeader("SEGURO")).isEqualTo(ProductType.SEGURO);
        assertThat(ProductType.fromHeader("EMPRESTIMO")).isEqualTo(ProductType.EMPRESTIMO);
        assertThat(ProductType.fromCodeOrDefault(null)).isEqualTo(ProductType.PIX_AUTOMATICO);
        assertThat(ProductType.fromCodeOrDefault("  ")).isEqualTo(ProductType.PIX_AUTOMATICO);
        assertThat(ProductType.fromCodeOrDefault("SEGURO")).isEqualTo(ProductType.SEGURO);

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> ProductType.fromHeader(null));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> ProductType.fromHeader("  "));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> ProductType.fromHeader("CARTAO_CREDITO"));
    }

    @Test
    void should_CreateActiveSeguroAuthorization_When_AllSeguroInvariantsAreMet_And_RejectMissingFields() {
        Authorization auth = AuthorizationFactory.createActiveConsent(
                ProductType.SEGURO,
                new RecurrenceId("SEG-2026-APOLICE-001"),
                Frequency.MNTH,
                new CollectionDates(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)),
                new AmountPolicy(new Money(new BigDecimal("149.90")), null),
                INTERNAL_CREDITOR,
                INTERNAL_PAYER,
                null,
                new ContractReference("APOL-2026-001", "Seguro Auto Anual"),
                NOW,
                NOW
        );

        assertThat(auth).isInstanceOf(SeguroAuthorization.class);
        assertThat(auth.productType()).isEqualTo(ProductType.SEGURO);
        assertThat(auth.status()).isEqualTo(AuthorizationStatus.CONFIRMED);
        assertThat(auth.authorizedAt()).isEqualTo(NOW);
        assertThat(auth.journey()).isNull();
        assertThat(auth.creditorIspbValue()).isNull();
        assertThat(auth.payerIspbValue()).isNull();
        assertThat(auth.sortKeyValue()).startsWith("IS");

        // Missing finalCollectionDate must fail for SEGURO
        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() ->
                AuthorizationFactory.createActiveConsent(
                        ProductType.SEGURO,
                        new RecurrenceId("SEG-2026-APOLICE-002"),
                        Frequency.MNTH,
                        new CollectionDates(LocalDate.of(2026, 12, 1), null),
                        new AmountPolicy(new Money(new BigDecimal("149.90")), null),
                        INTERNAL_CREDITOR,
                        INTERNAL_PAYER,
                        null,
                        new ContractReference("APOL-2026-002", "Seguro Auto"),
                        NOW,
                        NOW
                ));

        // Missing fixedAmount must fail for SEGURO
        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() ->
                AuthorizationFactory.createActiveConsent(
                        ProductType.SEGURO,
                        new RecurrenceId("SEG-2026-APOLICE-003"),
                        Frequency.MNTH,
                        new CollectionDates(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)),
                        new AmountPolicy(null, new Money(new BigDecimal("200.00"))),
                        INTERNAL_CREDITOR,
                        INTERNAL_PAYER,
                        null,
                        new ContractReference("APOL-2026-003", "Seguro Auto"),
                        NOW,
                        NOW
                ));

        // Missing contractNumber must fail for SEGURO
        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() ->
                AuthorizationFactory.createActiveConsent(
                        ProductType.SEGURO,
                        new RecurrenceId("SEG-2026-APOLICE-004"),
                        Frequency.MNTH,
                        new CollectionDates(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)),
                        new AmountPolicy(new Money(new BigDecimal("149.90")), null),
                        INTERNAL_CREDITOR,
                        INTERNAL_PAYER,
                        null,
                        new ContractReference(null, "Seguro Auto"),
                        NOW,
                        NOW
                ));
    }

    @Test
    void should_CreateActiveEmprestimoAuthorization_And_SupportInstallmentRenegotiation() {
        Authorization auth = AuthorizationFactory.createActiveConsent(
                ProductType.EMPRESTIMO,
                new RecurrenceId("EMP-2026-CONTRATO-777"),
                Frequency.MNTH,
                new CollectionDates(LocalDate.of(2026, 12, 10), LocalDate.of(2029, 12, 10)),
                new AmountPolicy(new Money(new BigDecimal("850.00")), null),
                INTERNAL_CREDITOR,
                INTERNAL_PAYER,
                null,
                new ContractReference("CONT-EMP-777", "Credito Pessoal 36x"),
                NOW,
                NOW
        );

        assertThat(auth).isInstanceOf(EmprestimoAuthorization.class);
        assertThat(auth.productType()).isEqualTo(ProductType.EMPRESTIMO);
        assertThat(auth.status()).isEqualTo(AuthorizationStatus.CONFIRMED);
        assertThat(auth.authorizedAt()).isEqualTo(NOW);

        EmprestimoAuthorization loanAuth = (EmprestimoAuthorization) auth;
        Instant renegotiatedAt = NOW.plusSeconds(3600);
        loanAuth.renegotiateInstallments(
                new CollectionDates(LocalDate.of(2026, 12, 10), LocalDate.of(2030, 12, 10)),
                new AmountPolicy(new Money(new BigDecimal("720.00")), null),
                renegotiatedAt
        );
        assertThat(loanAuth.fixedAmountValue()).isEqualByComparingTo("720.00");
        assertThat(loanAuth.finalCollectionDate()).isEqualTo(LocalDate.of(2030, 12, 10));
        assertThat(loanAuth.updatedAt()).isEqualTo(renegotiatedAt);

        // Missing finalCollectionDate or fixedAmount or contractNumber must fail for EMPRESTIMO
        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() ->
                AuthorizationFactory.createActiveConsent(
                        ProductType.EMPRESTIMO,
                        new RecurrenceId("EMP-2026-ERR-1"),
                        Frequency.MNTH,
                        new CollectionDates(LocalDate.of(2026, 12, 10), null),
                        new AmountPolicy(new Money(new BigDecimal("850.00")), null),
                        INTERNAL_CREDITOR,
                        INTERNAL_PAYER,
                        null,
                        new ContractReference("CONT-EMP-777", null),
                        NOW,
                        NOW
                ));
    }

    @Test
    void should_CreateActiveDdaAuthorization_When_OptionalFieldsAreOmitted() {
        Authorization auth = AuthorizationFactory.createActiveConsent(
                ProductType.DDA,
                new RecurrenceId("DDA-2026-SACADO-001"),
                Frequency.MNTH,
                new CollectionDates(LocalDate.of(2026, 12, 5), null),
                null,
                INTERNAL_CREDITOR,
                INTERNAL_PAYER,
                null,
                null,
                NOW,
                NOW
        );

        assertThat(auth).isInstanceOf(DdaAuthorization.class);
        assertThat(auth.productType()).isEqualTo(ProductType.DDA);
        assertThat(auth.status()).isEqualTo(AuthorizationStatus.CONFIRMED);
        assertThat(auth.authorizedAt()).isEqualTo(NOW);
        assertThat(auth.contractNumber()).isNull();
        assertThat(auth.fixedAmountValue()).isNull();
        assertThat(auth.finalCollectionDate()).isNull();

        auth.cancelByPayer(CancellationReason.SLDB, new Document("52998224725"), NOW.plusSeconds(60));
        assertThat(auth.status()).isEqualTo(AuthorizationStatus.CANCELED);
    }

    @Test
    void should_ReconstituteCorrectSubclassInExistingBuilder_And_EnforcePixOnlyInvariants() {
        Authorization reconstitutedSeguro = Authorization.existing()
                .productType(ProductType.SEGURO)
                .id(new RecurrenceId("SEG-2026-APOLICE-999"))
                .statusInformationId(new br.com.anybank.pixautomatico.domain.model.commons.StatusInformationId(
                        "IS1111111120261101abcdef12345"
                ))
                .status(AuthorizationStatus.CONFIRMED)
                .recurrenceType(RecurrenceType.RCUR)
                .frequency(Frequency.MNTH)
                .collectionDates(new CollectionDates(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 12, 1)))
                .mandatory(false)
                .amountPolicy(new AmountPolicy(new Money(new BigDecimal("199.90")), null))
                .creditor(INTERNAL_CREDITOR)
                .payer(INTERNAL_PAYER)
                .contractReference(new ContractReference("APOL-999", "Seguro Residencial"))
                .recurrenceCreatedAt(NOW)
                .updatedAt(NOW)
                .authorizedAt(NOW)
                .version(1L)
                .build();

        assertThat(reconstitutedSeguro).isInstanceOf(SeguroAuthorization.class);

        SeguroAuthorization seguroAuth = (SeguroAuthorization) reconstitutedSeguro;
        seguroAuth.endorsePolicyCoverage(
                new CollectionDates(LocalDate.of(2026, 12, 1), LocalDate.of(2028, 12, 1)),
                new AmountPolicy(new Money(new BigDecimal("219.90")), null),
                NOW.plusSeconds(120)
        );
        assertThat(seguroAuth.fixedAmountValue()).isEqualByComparingTo("219.90");

        // Pix-specific methods on non-Pix products must fail
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> reconstitutedSeguro.confirmByReceiver(NOW));
        assertThatExceptionOfType(AuthorizationConflictException.class)
                .isThrownBy(() -> reconstitutedSeguro.rejectByReceiver(
                        br.com.anybank.pixautomatico.domain.model.commons.RejectionReason.AP13, NOW));

        // PixAutomaticoAuthorization must reject non-Bacen recurrenceId or missing ISPB
        assertThatExceptionOfType(DomainValidationException.class).isThrownBy(() ->
                Authorization.existing()
                        .productType(ProductType.PIX_AUTOMATICO)
                        .id(new RecurrenceId("SEG-NON-BACEN-ID"))
                        .journey(br.com.anybank.pixautomatico.domain.model.commons.JourneyType.JOURNEY_2)
                        .status(AuthorizationStatus.PENDING)
                        .recurrenceType(RecurrenceType.RCUR)
                        .frequency(Frequency.MNTH)
                        .collectionDates(new CollectionDates(LocalDate.of(2026, 12, 1), null))
                        .mandatory(false)
                        .amountPolicy(new AmountPolicy(new Money(new BigDecimal("50.00")), null))
                        .creditor(INTERNAL_CREDITOR)
                        .payer(INTERNAL_PAYER)
                        .contractReference(new ContractReference("CT-1", null))
                        .recurrenceCreatedAt(NOW)
                        .updatedAt(NOW)
                        .build()
        );
    }
}
