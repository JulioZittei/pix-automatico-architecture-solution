package br.com.anybank.pixautomatico.command.application;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.application.dto.UpsertQrCodeAuthorizationInput;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;

public interface CreateAuthorizationUseCase {

    ProductType supportedProductType();

    CommandExecutionResult<AuthorizationCommandOutput> execute(UpsertQrCodeAuthorizationInput input);
}
