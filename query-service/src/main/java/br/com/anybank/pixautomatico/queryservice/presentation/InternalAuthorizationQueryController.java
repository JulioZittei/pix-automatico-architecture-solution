package br.com.anybank.pixautomatico.queryservice.presentation;

import br.com.anybank.pixautomatico.query.application.AuthorizationQueryService;
import br.com.anybank.pixautomatico.query.application.dto.AuthorizationOutput;
import br.com.anybank.pixautomatico.query.application.dto.AuthorizationSummaryOutput;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/internal/v1/queries")
@RequiredArgsConstructor
public class InternalAuthorizationQueryController {

    private final AuthorizationQueryService queryService;

    @GetMapping("/authorizations/{recurrenceId}")
    public AuthorizationOutput getAuthorization(
            @PathVariable String recurrenceId,
            @RequestParam(required = false) String branch,
            @RequestParam(required = false) String accountNumber
    ) {
        if (accountNumber != null && !accountNumber.isBlank()) {
            return queryService.findByRecurrenceAndAccount(recurrenceId, branch, accountNumber);
        }
        return queryService.findByRecurrenceId(recurrenceId);
    }

    @GetMapping("/payers/{payerDocument}/authorizations")
    public List<AuthorizationSummaryOutput> listByPayer(
            @PathVariable String payerDocument,
            @RequestParam(required = false) String status
    ) {
        return queryService.listByPayerDocumentAndStatus(payerDocument, status);
    }
}

