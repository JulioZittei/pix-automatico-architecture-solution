package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;

public record Creditor(String name, Document document, Ispb ispb) {

    private static final int MAX_NAME_LENGTH = 140;

    public Creditor {
        name = FieldValidations.requireMaxLength(name, MAX_NAME_LENGTH, "creditor.name");
        FieldValidations.requireNonNull(document, "creditor.document", RejectionReason.AP04);
        if (!document.isCnpj()) {
            throw new DomainValidationException("Creditor document must be a valid CNPJ", RejectionReason.AP04);
        }
        FieldValidations.requireNonNull(ispb, "creditor.ispb", RejectionReason.CH16);
    }

    public String documentValue() {
        return document.value();
    }

    public String ispbValue() {
        return ispb.value();
    }
}

