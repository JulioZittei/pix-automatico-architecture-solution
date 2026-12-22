package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.FieldValidations;

public record ContractReference(String contractNumber, String description) {

    private static final int MAX_LENGTH = 35;

    public ContractReference {
        if (contractNumber != null && !contractNumber.trim().isEmpty()) {
            contractNumber = FieldValidations.requireMaxLength(contractNumber, MAX_LENGTH, "contractNumber");
        }
        if (contractNumber != null && contractNumber.trim().isEmpty()) {
            contractNumber = null;
        }
        if (description != null && !description.trim().isEmpty()) {
            description = FieldValidations.requireMaxLength(description, MAX_LENGTH, "description");
        }
        if (description != null && description.trim().isEmpty()) {
            description = null;
        }
    }

    public boolean hasContractNumber() {
        return contractNumber != null && !contractNumber.isEmpty();
    }
}
