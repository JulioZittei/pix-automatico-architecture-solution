package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.FieldValidations;

public record Debtor(String name, Document document) {

    private static final int MAX_NAME_LENGTH = 140;

    public Debtor {
        name = FieldValidations.requireMaxLength(name, MAX_NAME_LENGTH, "debtor.name");
        FieldValidations.requireNonNull(document, "debtor.document", RejectionReason.AP01);
    }

    public String documentValue() {
        return document.value();
    }
}

