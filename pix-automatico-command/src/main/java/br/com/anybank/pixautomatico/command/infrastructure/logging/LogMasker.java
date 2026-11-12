package br.com.anybank.pixautomatico.command.infrastructure.logging;

public final class LogMasker {

    private LogMasker() {
    }

    public static String maskDocument(String document) {
        if (document == null || document.length() < 5) {
            return "***";
        }
        if (document.length() == 11) {
            return "***" + document.substring(3, 9) + "**";
        }
        if (document.length() == 14) {
            return "**" + document.substring(2, 12) + "**";
        }
        return "***" + document.substring(document.length() - 2);
    }

    public static String maskAccount(String branch, String accountNumber) {
        String branchPart = (branch == null || branch.isBlank()) ? "----" : branch;
        if (accountNumber == null || accountNumber.length() <= 2) {
            return branchPart + ":***";
        }
        return branchPart + ":***" + accountNumber.substring(accountNumber.length() - 2);
    }
}

