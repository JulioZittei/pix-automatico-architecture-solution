package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.FieldValidations;

import java.util.regex.Pattern;

public record Document(String value) {

    private static final Pattern CPF_PATTERN = Pattern.compile("^[0-9]{11}$");
    private static final Pattern CNPJ_PATTERN = Pattern.compile("^[0-9A-Z]{12}[0-9]{2}$");
    private static final int[] CNPJ_WEIGHTS_1 = {5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
    private static final int[] CNPJ_WEIGHTS_2 = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};

    public Document {
        String trimmed = FieldValidations.requireNonBlank(value, "document", RejectionReason.AP01);
        validateDocument(trimmed);
        value = trimmed;
    }

    public boolean isCpf() {
        return value.length() == 11;
    }

    public boolean isCnpj() {
        return value.length() == 14;
    }

    public String masked() {
        if (isCpf()) {
            return "***" + value.substring(3, 9) + "**";
        }
        return "**" + value.substring(2, 12) + "**";
    }

    @Override
    public String toString() {
        return masked();
    }

    private static void validateDocument(String candidate) {
        if (CPF_PATTERN.matcher(candidate).matches()) {
            validateCpf(candidate);
            return;
        }
        if (CNPJ_PATTERN.matcher(candidate).matches()) {
            validateCnpj(candidate);
            return;
        }
        throw new DomainValidationException("Invalid CPF/CNPJ format", RejectionReason.AP01);
    }

    private static void validateCpf(String cpf) {
        if (hasAllIdenticalChars(cpf)) {
            throw new DomainValidationException("CPF cannot have identical digits", RejectionReason.AP01);
        }
        int firstCheck = calculateCpfDigit(cpf, 9, 10);
        int secondCheck = calculateCpfDigit(cpf, 10, 11);
        if ((cpf.charAt(9) - '0') != firstCheck || (cpf.charAt(10) - '0') != secondCheck) {
            throw new DomainValidationException("CPF check digits are invalid", RejectionReason.AP01);
        }
    }

    private static int calculateCpfDigit(String cpf, int length, int initialWeight) {
        int sum = 0;
        for (int index = 0; index < length; index++) {
            sum += (cpf.charAt(index) - '0') * (initialWeight - index);
        }
        int remainder = sum % 11;
        return remainder < 2 ? 0 : 11 - remainder;
    }

    private static void validateCnpj(String cnpj) {
        if (hasAllIdenticalChars(cnpj)) {
            throw new DomainValidationException("CNPJ cannot have identical characters", RejectionReason.AP04);
        }
        int firstCheck = calculateCnpjDigit(cnpj, CNPJ_WEIGHTS_1);
        int secondCheck = calculateCnpjDigit(cnpj, CNPJ_WEIGHTS_2);
        if ((cnpj.charAt(12) - '0') != firstCheck || (cnpj.charAt(13) - '0') != secondCheck) {
            throw new DomainValidationException("CNPJ check digits are invalid", RejectionReason.AP04);
        }
    }

    private static int calculateCnpjDigit(String cnpj, int[] weights) {
        int sum = 0;
        for (int index = 0; index < weights.length; index++) {
            sum += (cnpj.charAt(index) - '0') * weights[index];
        }
        int remainder = sum % 11;
        return remainder < 2 ? 0 : 11 - remainder;
    }

    private static boolean hasAllIdenticalChars(String text) {
        return text.chars().distinct().count() == 1;
    }
}

