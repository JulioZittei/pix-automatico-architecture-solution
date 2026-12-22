package br.com.anybank.pixautomatico.queryservice.presentation;

import br.com.anybank.pixautomatico.query.application.AuthorizationQueryUseCaseFactory;
import br.com.anybank.pixautomatico.query.application.dto.AuthorizationOutput;
import br.com.anybank.pixautomatico.query.application.dto.AuthorizationSummaryOutput;
import br.com.anybank.pixautomatico.query.application.usecase.ProductAuthorizationQueryUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/internal/v1/queries")
@RequiredArgsConstructor
public class InternalAuthorizationQueryController {

    private static final String PRODUCT_TYPE_HEADER = "X-Product-Type";

    private final AuthorizationQueryUseCaseFactory queryUseCaseFactory;

    @GetMapping("/authorizations/{recurrenceId}")
    public AuthorizationOutput getAuthorization(
            @RequestHeader(PRODUCT_TYPE_HEADER) String productType,
            @PathVariable String recurrenceId,
            @RequestParam(required = false) String requestId,
            @RequestParam(required = false) String branch,
            @RequestParam(required = false) String accountNumber
    ) {
        ProductAuthorizationQueryUseCase queryService = queryUseCaseFactory.resolve(productType);
        if (requestId != null && !requestId.isBlank()) {
            return queryService.findByRecurrenceAndRequestId(recurrenceId, requestId);
        }
        if (accountNumber != null && !accountNumber.isBlank()) {
            return queryService.findByRecurrenceAndAccount(recurrenceId, branch, accountNumber);
        }
        return queryService.findByRecurrenceId(recurrenceId);
    }

    @GetMapping("/payers/{payerDocument}/authorizations")
    public List<AuthorizationSummaryOutput> listByPayer(
            @RequestHeader(PRODUCT_TYPE_HEADER) String productType,
            @PathVariable String payerDocument,
            @RequestParam(required = false) String status
    ) {
        return queryUseCaseFactory.resolve(productType)
                .listByPayerDocumentAndStatus(payerDocument, status);
    }
}
