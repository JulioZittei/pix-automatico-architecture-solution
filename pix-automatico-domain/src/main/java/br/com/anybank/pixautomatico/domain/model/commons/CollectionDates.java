package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;

import java.time.LocalDate;

public record CollectionDates(LocalDate firstCollectionDate, LocalDate finalCollectionDate) {

    public CollectionDates {
        FieldValidations.requireNonNull(firstCollectionDate, "firstCollectionDate", RejectionReason.AP08);
        if (finalCollectionDate != null && !finalCollectionDate.isAfter(firstCollectionDate)) {
            throw new DomainValidationException(
                    "finalCollectionDate must be strictly after firstCollectionDate",
                    RejectionReason.AP08
            );
        }
    }
}

