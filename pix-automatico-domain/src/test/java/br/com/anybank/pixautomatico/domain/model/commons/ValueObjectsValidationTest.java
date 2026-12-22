package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class ValueObjectsValidationTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "RR2222222220240429njua7shf40k",
            "RN1111111120261031AbCdEf12345",
            "CR0003816620250115zzzzzzzzzzz",
            "CN999999992025123100000000001"
    })
    void should_CreateRecurrenceId_When_FormatMatchesBacenPattern(String validValue) {
        RecurrenceId id = RecurrenceId.forPixAutomatico(validValue);
        assertThat(id.value()).isEqualTo(validValue);
        assertThat(id.isBacenPixFormat()).isTrue();
        assertThat(id.toString()).isEqualTo(validValue);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "   ",
            "XX2222222220240429njua7shf40k",
            "RR2222222220241329njua7shf40k",
            "RR2222222220240400njua7shf40k",
            "RR2222222220240429short"
    })
    void should_ThrowDomainValidationException_When_RecurrenceIdIsInvalid(String invalidValue) {
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> RecurrenceId.forPixAutomatico(invalidValue));
    }

    @Test
    void should_ValidateAndGenerateProtocolIdentifiers_When_ValidInputsProvided() {
        Ispb ispb = new Ispb("11111111");
        Instant now = Instant.parse("2026-10-31T20:00:00Z");

        RequestId requestId = new RequestId("SC2222222220240430np8c7shf40k");
        CancellationId generatedCancelId = CancellationId.generate(ispb, now);
        StatusInformationId generatedStatusId = StatusInformationId.generate(ispb, now);
        MessageId generatedMsgId = MessageId.generate(ispb);
        IdempotencyKey idempotencyKey = new IdempotencyKey("idem-key-001");
        IdempotencyKey compositeKey = IdempotencyKey.fromComposite("EXPIRATION", "RR2222222220240429njua7shf40k");
        IdempotencyKey concatenatedKey = new IdempotencyKey("EXPIRATION#RR2222222220240429njua7shf40k");

        assertThat(requestId.value()).hasSize(29).startsWith("SC");
        assertThat(generatedCancelId.value()).hasSize(29).startsWith("IC1111111120261031");
        assertThat(generatedStatusId.value()).hasSize(29).startsWith("IS1111111120261031");
        assertThat(generatedMsgId.value()).hasSize(32).startsWith("M11111111");
        assertThat(idempotencyKey.value()).isEqualTo("idem-key-001");
        assertThat(compositeKey.value())
                .isEqualTo(concatenatedKey.value())
                .isEqualTo(DeterministicUuid.fromCompositeKey("EXPIRATION", "RR2222222220240429njua7shf40k").toString());
    }

    @Test
    void should_RejectInvalidProtocolIdentifiers_When_Malformed() {
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new RequestId("IC2222222220240430np8c7shf40k"));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new CancellationId("SC2222222220240430np8c7shf40k"));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new StatusInformationId("SC2222222220240430np8c7shf40k"));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new MessageId("X0003816612345678901234567890123"));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new Ispb("1234567a"));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new IdempotencyKey(""));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new IdempotencyKey("a".repeat(65)));
    }

    @Test
    void should_ValidateCpfAndCnpjWithCheckDigitsAndMaskCorrectly() {
        Document cpf = new Document("52998224725");
        Document cnpj = new Document("11222333000181");
        Document alphaCnpj = new Document("12ABC34501DE35");

        assertThat(cpf.isCpf()).isTrue();
        assertThat(cpf.isCnpj()).isFalse();
        assertThat(cpf.masked()).isEqualTo("***982247**");

        assertThat(cnpj.isCnpj()).isTrue();
        assertThat(cnpj.isCpf()).isFalse();
        assertThat(cnpj.masked()).isEqualTo("**2223330001**");

        assertThat(alphaCnpj.isCnpj()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "123",
            "11111111111",
            "00000000000000",
            "52998224720",
            "11222333000180",
            "12ABC34501DE99"
    })
    void should_RejectInvalidCpfOrCnpj_When_CheckDigitsOrFormatFail(String invalidDoc) {
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new Document(invalidDoc));
    }

    @Test
    void should_ValidateMoneyAndAmountPolicyMutualExclusivity() {
        Money fixed = new Money(new BigDecimal("150.5"));
        Money floor = new Money(new BigDecimal("50.00"));

        assertThat(fixed.value()).isEqualByComparingTo("150.50");
        assertThat(fixed.add(floor).value()).isEqualByComparingTo("200.50");

        AmountPolicy fixedOnly = new AmountPolicy(fixed, null);
        AmountPolicy floorOnly = new AmountPolicy(null, floor);
        AmountPolicy openVariable = new AmountPolicy(null, null);

        assertThat(fixedOnly.hasFixedAmount()).isTrue();
        assertThat(floorOnly.hasMaximumAmountFloor()).isTrue();
        assertThat(openVariable.hasFixedAmount()).isFalse();

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new AmountPolicy(fixed, floor));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new Money(BigDecimal.ZERO));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new Money(new BigDecimal("-10.00")));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new Money(new BigDecimal("12345678901234567.89")));
    }

    @Test
    void should_ValidateCollectionDatesCreditorPayerDebtorMunicipalityAndContract() {
        LocalDate start = LocalDate.of(2026, 11, 10);
        LocalDate end = LocalDate.of(2027, 11, 10);
        CollectionDates dates = new CollectionDates(start, end);
        assertThat(dates.firstCollectionDate()).isEqualTo(start);
        assertThat(dates.finalCollectionDate()).isEqualTo(end);

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new CollectionDates(start, start));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new CollectionDates(start, start.minusDays(1)));

        Creditor creditor = new Creditor("Empresa XPTO", new Document("11222333000181"), new Ispb("22222222"));
        assertThat(creditor.name()).isEqualTo("Empresa XPTO");

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new Creditor("PF Recebedor", new Document("52998224725"), new Ispb("22222222")));

        PayerAccount account = new PayerAccount("0001", "1111108");
        assertThat(account.masked()).contains("***");
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new PayerAccount("12345", "1111108"));
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new PayerAccount("0001", "ABC"));

        Debtor debtor = new Debtor("Devedor Real", new Document("11144477735"));
        assertThat(debtor.name()).isEqualTo("Devedor Real");

        ContractReference contract = new ContractReference("CONTR-123", "Assinatura Streaming");
        assertThat(contract.contractNumber()).isEqualTo("CONTR-123");
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new ContractReference("X".repeat(36), null));

        MunicipalityCode ibge = MunicipalityCode.ofNullable(null);
        assertThat(ibge).isEqualTo(MunicipalityCode.UNKNOWN);
        assertThat(MunicipalityCode.ofNullable("3550308").value()).isEqualTo("3550308");
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> new MunicipalityCode("12345"));
    }
}

