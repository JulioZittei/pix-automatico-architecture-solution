package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CancelAuthorizationByPayerInput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;

public interface CancelAuthorizationByPayerUseCase {

    ProductType supportedProductType();

    CommandExecutionResult<AuthorizationCommandOutput> cancelByPayer(CancelAuthorizationByPayerInput input);
}
