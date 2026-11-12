package br.com.anybank.pixautomatico.domain.model.authorization;

import br.com.anybank.pixautomatico.domain.model.commons.AmountPolicy;
import br.com.anybank.pixautomatico.domain.model.commons.CollectionDates;
import br.com.anybank.pixautomatico.domain.model.commons.ContractReference;
import br.com.anybank.pixautomatico.domain.model.commons.Creditor;
import br.com.anybank.pixautomatico.domain.model.commons.Debtor;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.Frequency;
import br.com.anybank.pixautomatico.domain.model.commons.Ispb;
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.Money;
import br.com.anybank.pixautomatico.domain.model.commons.Payer;
import br.com.anybank.pixautomatico.domain.model.commons.PayerAccount;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceType;
import br.com.anybank.pixautomatico.domain.model.commons.RequestId;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class AuthorizationTestDataBuilder {

    public static final String DEFAULT_RECURRENCE_ID = "RR2222222220261030njua7shf40k";
    public static final String DEFAULT_REQUEST_ID = "SC2222222220261031np8c7shf40k";
    public static final String DEFAULT_CREDITOR_CNPJ = "11222333000181";
    public static final String DEFAULT_PAYER_CPF = "52998224725";
    public static final String DEFAULT_DEBTOR_CPF = "11144477735";

    private AuthorizationTestDataBuilder() {
    }

    public static Authorization brandNewPendingJourney1() {
        return Authorization.receiveRequest(
                new RecurrenceId(DEFAULT_RECURRENCE_ID),
                new RequestId(DEFAULT_REQUEST_ID),
                Frequency.MNTH,
                new CollectionDates(LocalDate.of(2026, 11, 15), LocalDate.of(2027, 11, 15)),
                false,
                new AmountPolicy(new Money(new BigDecimal("99.90")), null),
                new Creditor("Streaming S.A.", new Document(DEFAULT_CREDITOR_CNPJ), new Ispb("22222222")),
                new Payer(new Document(DEFAULT_PAYER_CPF), new PayerAccount("0001", "1111108"), new Ispb("11111111")),
                new Debtor("Dependente Silva", new Document(DEFAULT_DEBTOR_CPF)),
                new ContractReference("CONTR-001", "Plano Familia"),
                Instant.parse("2026-10-30T09:00:00Z"),
                Instant.parse("2026-10-31T10:00:00Z"),
                Instant.parse("2026-11-10T10:00:00Z")
        );
    }

    public static Authorization.ExistingAuthorizationBuilder existingAuthorization() {
        return Authorization.existing()
                .id(new RecurrenceId(DEFAULT_RECURRENCE_ID))
                .requestId(new RequestId(DEFAULT_REQUEST_ID))
                .journey(JourneyType.JOURNEY_1)
                .status(AuthorizationStatus.PENDING)
                .recurrenceType(RecurrenceType.RCUR)
                .frequency(Frequency.MNTH)
                .collectionDates(new CollectionDates(LocalDate.of(2026, 11, 15), LocalDate.of(2027, 11, 15)))
                .mandatory(false)
                .amountPolicy(new AmountPolicy(new Money(new BigDecimal("99.90")), null))
                .creditor(new Creditor("Streaming S.A.", new Document(DEFAULT_CREDITOR_CNPJ), new Ispb("22222222")))
                .payer(new Payer(new Document(DEFAULT_PAYER_CPF), new PayerAccount("0001", "1111108"), new Ispb("11111111")))
                .debtor(new Debtor("Dependente Silva", new Document(DEFAULT_DEBTOR_CPF)))
                .contractReference(new ContractReference("CONTR-001", "Plano Familia"))
                .recurrenceCreatedAt(Instant.parse("2026-10-30T09:00:00Z"))
                .requestCreatedAt(Instant.parse("2026-10-31T10:00:00Z"))
                .requestExpiresAt(Instant.parse("2026-11-10T10:00:00Z"))
                .updatedAt(Instant.parse("2026-10-31T10:00:00Z"))
                .version(1L);
    }
}

