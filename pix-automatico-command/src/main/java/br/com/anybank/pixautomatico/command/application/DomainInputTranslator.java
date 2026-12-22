package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.CreditorData;
import br.com.anybank.pixautomatico.command.application.dto.DebtorData;
import br.com.anybank.pixautomatico.command.application.dto.PayerData;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;
import br.com.anybank.pixautomatico.domain.model.commons.AmountPolicy;
import br.com.anybank.pixautomatico.domain.model.commons.CollectionDates;
import br.com.anybank.pixautomatico.domain.model.commons.ContractReference;
import br.com.anybank.pixautomatico.domain.model.commons.Creditor;
import br.com.anybank.pixautomatico.domain.model.commons.Debtor;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.Ispb;
import br.com.anybank.pixautomatico.domain.model.commons.Money;
import br.com.anybank.pixautomatico.domain.model.commons.Payer;
import br.com.anybank.pixautomatico.domain.model.commons.PayerAccount;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;

import java.math.BigDecimal;
import java.time.LocalDate;

final class DomainInputTranslator {

    private DomainInputTranslator() {
    }

    static AmountPolicy toAmountPolicy(BigDecimal amount, BigDecimal maximumAmountFloor) {
        Money fixed = amount == null ? null : new Money(amount);
        Money floor = maximumAmountFloor == null ? null : new Money(maximumAmountFloor);
        return new AmountPolicy(fixed, floor);
    }

    static Creditor toCreditor(CreditorData data) {
        FieldValidations.requireNonNull(data, "creditor", RejectionReason.AP03);
        Ispb ispb = (data.ispb() == null || data.ispb().isBlank()) ? null : new Ispb(data.ispb());
        return new Creditor(
                data.name(),
                new Document(FieldValidations.requireNonBlank(data.document(), "creditor.document", RejectionReason.AP04)),
                ispb
        );
    }

    static Payer toPayer(PayerData data) {
        FieldValidations.requireNonNull(data, "payer", RejectionReason.AP01);
        Ispb ispb = (data.ispb() == null || data.ispb().isBlank()) ? null : new Ispb(data.ispb());
        return new Payer(
                new Document(data.document()),
                new PayerAccount(data.branch(), data.accountNumber()),
                ispb
        );
    }

    static Debtor toDebtor(DebtorData data) {
        if (data == null) {
            return null;
        }
        return new Debtor(data.name(), new Document(data.document()));
    }

    static CollectionDates toCollectionDates(LocalDate first, LocalDate last) {
        return new CollectionDates(first, last);
    }

    static ContractReference toContractReference(String contractNumber, String description) {
        return new ContractReference(contractNumber, description);
    }
}

