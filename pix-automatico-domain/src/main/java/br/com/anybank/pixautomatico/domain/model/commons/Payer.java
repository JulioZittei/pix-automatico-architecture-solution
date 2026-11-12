package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.FieldValidations;

import java.util.UUID;

public record Payer(Document document, PayerAccount account, Ispb ispb) {

    public Payer {
        FieldValidations.requireNonNull(document, "payer.document", RejectionReason.AP01);
        FieldValidations.requireNonNull(account, "payer.account", RejectionReason.AC01);
        FieldValidations.requireNonNull(ispb, "payer.ispb", RejectionReason.CH16);
    }

    public String documentValue() {
        return document.value();
    }

    public String branch() {
        return account.branch();
    }

    public String accountNumber() {
        return account.accountNumber();
    }

    public String ispbValue() {
        return ispb.value();
    }

    public UUID accountUuid() {
        return DeterministicUuid.fromPayerAccount(account);
    }
}

