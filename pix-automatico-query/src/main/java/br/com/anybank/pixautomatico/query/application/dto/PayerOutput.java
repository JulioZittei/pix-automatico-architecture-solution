package br.com.anybank.pixautomatico.query.application.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PayerOutput(
        String document,
        String branch,
        String accountNumber,
        String ispb
) {
}

