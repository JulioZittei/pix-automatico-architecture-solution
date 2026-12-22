package br.com.anybank.pixautomatico.query.application.usecase;

import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import br.com.anybank.pixautomatico.query.application.dto.AuthorizationOutput;
import br.com.anybank.pixautomatico.query.application.dto.AuthorizationSummaryOutput;

import java.util.List;

/**
 * Product-scoped query use case contract.
 */
public interface ProductAuthorizationQueryUseCase {

    ProductType supportedProductType();

    AuthorizationOutput findByRecurrenceId(String rawRecurrenceId);

    AuthorizationOutput findByRecurrenceAndRequestId(String rawRecurrenceId, String rawRequestId);

    AuthorizationOutput findByRecurrenceAndAccount(String rawRecurrenceId, String branch, String accountNumber);

    List<AuthorizationSummaryOutput> listByPayerDocumentAndStatus(String rawPayerDocument, String rawStatus);
}
