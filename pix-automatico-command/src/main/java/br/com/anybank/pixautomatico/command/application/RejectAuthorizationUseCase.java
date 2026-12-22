package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.application.dto.RejectAuthorizationInput;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;

public interface RejectAuthorizationUseCase {

    ProductType supportedProductType();

    CommandExecutionResult<AuthorizationCommandOutput> execute(RejectAuthorizationInput input);
}
