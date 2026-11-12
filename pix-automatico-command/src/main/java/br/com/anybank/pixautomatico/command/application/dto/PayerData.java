package br.com.anybank.pixautomatico.command.application.dto;

public record PayerData(
        String document,
        String branch,
        String accountNumber,
        String ispb
) {
}

