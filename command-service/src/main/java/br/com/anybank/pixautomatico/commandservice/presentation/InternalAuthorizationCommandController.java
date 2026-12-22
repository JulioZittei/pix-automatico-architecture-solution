package br.com.anybank.pixautomatico.commandservice.presentation;

import br.com.anybank.pixautomatico.command.application.AcknowledgeAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.AuthorizationCommandUseCaseFactory;
import br.com.anybank.pixautomatico.command.application.CancelAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.ReceiveAuthorizationRequestCommandService;
import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.commandservice.presentation.dto.ConfirmCommandRequest;
import br.com.anybank.pixautomatico.commandservice.presentation.dto.PayerCancelCommandRequest;
import br.com.anybank.pixautomatico.commandservice.presentation.dto.QrCodeCommandRequest;
import br.com.anybank.pixautomatico.commandservice.presentation.dto.ReceiveAuthorizationCommandRequest;
import br.com.anybank.pixautomatico.commandservice.presentation.dto.ReceiverAcknowledgementCommandRequest;
import br.com.anybank.pixautomatico.commandservice.presentation.dto.ReceiverCancellationCommandRequest;
import br.com.anybank.pixautomatico.commandservice.presentation.dto.RejectCommandRequest;
import br.com.anybank.pixautomatico.commandservice.presentation.validation.ProductGroupSequenceSupport;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1/commands")
@RequiredArgsConstructor
public class InternalAuthorizationCommandController {

    private static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    private static final String REPLAY_HEADER = "X-Idempotent-Replay";

    private final ReceiveAuthorizationRequestCommandService receiveService;
    private final AuthorizationCommandUseCaseFactory commandUseCaseFactory;
    private final CancelAuthorizationCommandService cancelService;
    private final AcknowledgeAuthorizationCommandService acknowledgeService;

    @PostMapping("/authorization-requests")
    public ResponseEntity<AuthorizationCommandOutput> receiveAuthorizationRequest(
            @Valid @RequestBody ReceiveAuthorizationCommandRequest request
    ) {
        return toResponse(receiveService.execute(request.toInput()), HttpStatus.CREATED);
    }

    @PostMapping("/authorizations")
    public ResponseEntity<AuthorizationCommandOutput> upsertQrCode(
            @RequestHeader(ProductGroupSequenceSupport.PRODUCT_TYPE_HEADER) String productType,
            @RequestHeader(IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody QrCodeCommandRequest request
    ) {
        ProductType resolvedProduct = ProductType.fromHeader(productType);
        return toResponse(
                commandUseCaseFactory.forCreation(resolvedProduct).execute(request.toInput(idempotencyKey)),
                HttpStatus.CREATED
        );
    }

    @PostMapping("/authorizations/{recurrenceId}/confirm")
    public ResponseEntity<AuthorizationCommandOutput> confirmAuthorization(
            @PathVariable String recurrenceId,
            @RequestHeader(ProductGroupSequenceSupport.PRODUCT_TYPE_HEADER) String productType,
            @RequestHeader(IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody ConfirmCommandRequest request
    ) {
        ProductType resolvedProduct = ProductType.fromHeader(productType);
        return toResponse(
                commandUseCaseFactory.forConfirmation(resolvedProduct).execute(request.toInput(idempotencyKey, recurrenceId)),
                HttpStatus.OK
        );
    }

    @PostMapping("/authorizations/{recurrenceId}/reject")
    public ResponseEntity<AuthorizationCommandOutput> rejectAuthorization(
            @PathVariable String recurrenceId,
            @RequestHeader(ProductGroupSequenceSupport.PRODUCT_TYPE_HEADER) String productType,
            @RequestHeader(IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody RejectCommandRequest request
    ) {
        ProductType resolvedProduct = ProductType.fromHeader(productType);
        return toResponse(
                commandUseCaseFactory.forRejection(resolvedProduct).execute(request.toInput(idempotencyKey, recurrenceId)),
                HttpStatus.OK
        );
    }

    @PostMapping("/authorizations/{recurrenceId}/cancel")
    public ResponseEntity<AuthorizationCommandOutput> cancelByPayer(
            @PathVariable String recurrenceId,
            @RequestHeader(ProductGroupSequenceSupport.PRODUCT_TYPE_HEADER) String productType,
            @RequestHeader(IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody PayerCancelCommandRequest request
    ) {
        ProductType resolvedProduct = ProductType.fromHeader(productType);
        return toResponse(
                commandUseCaseFactory.forPayerCancellation(resolvedProduct).cancelByPayer(request.toInput(idempotencyKey, recurrenceId)),
                HttpStatus.OK
        );
    }

    @PostMapping("/receiver-cancellations")
    public ResponseEntity<AuthorizationCommandOutput> cancelByReceiver(
            @Valid @RequestBody ReceiverCancellationCommandRequest request
    ) {
        return toResponse(cancelService.cancelByReceiver(request.toInput()), HttpStatus.CREATED);
    }

    @PostMapping("/receiver-acknowledgements")
    public ResponseEntity<AuthorizationCommandOutput> acknowledgeByReceiver(
            @Valid @RequestBody ReceiverAcknowledgementCommandRequest request
    ) {
        return toResponse(acknowledgeService.execute(request.toInput()), HttpStatus.CREATED);
    }

    private static ResponseEntity<AuthorizationCommandOutput> toResponse(
            CommandExecutionResult<AuthorizationCommandOutput> result,
            HttpStatus status
    ) {
        return ResponseEntity.status(status)
                .header(REPLAY_HEADER, Boolean.toString(result.replayedFromIdempotency()))
                .body(result.output());
    }
}
