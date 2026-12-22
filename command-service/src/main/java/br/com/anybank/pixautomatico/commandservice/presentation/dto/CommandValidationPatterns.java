package br.com.anybank.pixautomatico.commandservice.presentation.dto;

final class CommandValidationPatterns {

    static final String RECURRENCE_ID =
            "^[RC][RN][0-9A-Z]{8}[0-9]{4}(0[1-9]|1[0-2])(0[1-9]|[12][0-9]|3[01])[a-zA-Z0-9]{11}$";
    static final String GENERIC_RECURRENCE_ID = "^[a-zA-Z0-9_-]{1,64}$";
    static final String CPF_OR_CNPJ = "^([0-9]{11}|[0-9A-Z]{12}[0-9]{2})$";
    static final String CNPJ = "^[0-9A-Z]{12}[0-9]{2}$";
    static final String ISPB = "^[0-9A-Z]{8}$";
    static final String BRANCH_OPTIONAL = "^([0-9]{1,4})?$";
    static final String ACCOUNT_NUMBER = "^[0-9]{1,20}$";
    static final String MUNICIPALITY_OPTIONAL = "^([0-9]{7})?$";
    static final String RECURRENCE_TYPE = "^RCUR$";
    static final String FREQUENCY = "^(WEEK|MNTH|QURT|MIAN|YEAR)$";
    static final String USER_REJECTION_REASON = "^(AP13|AP14)$";
    static final String PAYER_CANCELLATION_REASON =
            "^(ACCL|CPCL|DCSD|ERSL|FRUD|NRES|OTHS|PCFD|SJUD|SLDB)$";
    static final String MESSAGE_ID = "^M[0-9A-Z]{8}[a-zA-Z0-9]{23}$";
    static final String REQUEST_ID =
            "^SC[0-9A-Z]{8}[0-9]{4}(0[1-9]|1[0-2])(0[1-9]|[12][0-9]|3[01])[a-zA-Z0-9]{11}$";
    static final String STATUS_INFORMATION_ID =
            "^IS[0-9A-Z]{8}[0-9]{4}(0[1-9]|1[0-2])(0[1-9]|[12][0-9]|3[01])[a-zA-Z0-9]{11}$";
    static final String CONFIRM_REQUEST_OR_STATUS_ID =
            "^(SC|IS)[0-9A-Z]{8}[0-9]{4}(0[1-9]|1[0-2])(0[1-9]|[12][0-9]|3[01])[a-zA-Z0-9]{11}$";

    private CommandValidationPatterns() {
    }
}
