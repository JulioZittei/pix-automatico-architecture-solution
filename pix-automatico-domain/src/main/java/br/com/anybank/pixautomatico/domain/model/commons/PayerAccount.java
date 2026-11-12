package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.FieldValidations;

import java.util.regex.Pattern;

public record PayerAccount(String branch, String accountNumber) {

    private static final Pattern BRANCH_PATTERN = Pattern.compile("^[0-9]{1,4}$");
    private static final Pattern ACCOUNT_PATTERN = Pattern.compile("^[0-9]{1,20}$");

    public PayerAccount {
        if (branch != null && !branch.trim().isEmpty()) {
            branch = FieldValidations.requirePattern(branch, BRANCH_PATTERN, "branch", RejectionReason.AC01);
        }
        if (branch != null && branch.trim().isEmpty()) {
            branch = null;
        }
        accountNumber = FieldValidations.requirePattern(accountNumber, ACCOUNT_PATTERN, "accountNumber", RejectionReason.AC01);
    }

    public String normalizedKey() {
        String normalizedBranch = branch == null ? "" : branch;
        return normalizedBranch + ":" + accountNumber;
    }

    public String masked() {
        String suffix = accountNumber.length() <= 2
                ? accountNumber
                : accountNumber.substring(accountNumber.length() - 2);
        return (branch == null ? "----" : branch) + ":***" + suffix;
    }

    @Override
    public String toString() {
        return masked();
    }
}

