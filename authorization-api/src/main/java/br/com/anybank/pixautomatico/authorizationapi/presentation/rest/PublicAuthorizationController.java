package br.com.anybank.pixautomatico.authorizationapi.presentation.rest;

import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.CommandServiceClient;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.QueryServiceClient;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationDetailResponse;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationRequest;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationSummaryResponse;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.CancelAuthorizationRequest;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.CommandResultResponse;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.ConfirmAuthorizationRequest;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.RejectAuthorizationRequest;
import br.com.anybank.pixautomatico.authorizationapi.presentation.validation.ProductGroupSequenceSupport;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
public class PublicAuthorizationController {

    private static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    private static final String REPLAY_HEADER = "X-Idempotent-Replay";

    private final CommandServiceClient commandClient;
    private final QueryServiceClient queryClient;

    @GetMapping("/payers/{payerDocument}/authorizations")
    public List<AuthorizationSummaryResponse> listByPayer(
            @RequestHeader(ProductGroupSequenceSupport.PRODUCT_TYPE_HEADER) String productType,
            @PathVariable String payerDocument,
            @RequestParam(required = false) String status
    ) {
        ProductType validatedProduct = ProductType.fromHeader(productType);
        return queryClient.listByPayer(validatedProduct.name(), payerDocument, status);
    }

    @GetMapping("/authorizations/{recurrenceId}")
    public AuthorizationDetailResponse getAuthorization(
            @RequestHeader(ProductGroupSequenceSupport.PRODUCT_TYPE_HEADER) String productType,
            @PathVariable String recurrenceId,
            @RequestParam(required = false) String requestId
    ) {
        ProductType validatedProduct = ProductType.fromHeader(productType);
        return queryClient.getAuthorization(validatedProduct.name(), recurrenceId, requestId);
    }

    @PostMapping("/authorizations")
    public ResponseEntity<CommandResultResponse> createAuthorization(
            @RequestHeader(ProductGroupSequenceSupport.PRODUCT_TYPE_HEADER) String productType,
            @RequestHeader(IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody AuthorizationRequest request
    ) {
        ProductType validatedProduct = ProductType.fromHeader(productType);
        IdempotencyKey validatedKey = new IdempotencyKey(idempotencyKey);
        return forwardResponse(
                commandClient.upsertQrCode(validatedProduct.name(), validatedKey.value(), request),
                HttpStatus.CREATED
        );
    }

    @PostMapping("/authorizations/{recurrenceId}/confirm")
    public ResponseEntity<CommandResultResponse> confirmAuthorization(
            @RequestHeader(ProductGroupSequenceSupport.PRODUCT_TYPE_HEADER) String productType,
            @PathVariable String recurrenceId,
            @RequestHeader(IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody ConfirmAuthorizationRequest request
    ) {
        ProductType validatedProduct = ProductType.fromHeader(productType);
        IdempotencyKey validatedKey = new IdempotencyKey(idempotencyKey);
        return forwardResponse(
                commandClient.confirmAuthorization(validatedProduct.name(), recurrenceId, validatedKey.value(), request),
                HttpStatus.OK
        );
    }

    @PostMapping("/authorizations/{recurrenceId}/reject")
    public ResponseEntity<CommandResultResponse> rejectAuthorization(
            @RequestHeader(ProductGroupSequenceSupport.PRODUCT_TYPE_HEADER) String productType,
            @PathVariable String recurrenceId,
            @RequestHeader(IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody RejectAuthorizationRequest request
    ) {
        ProductType validatedProduct = ProductType.fromHeader(productType);
        IdempotencyKey validatedKey = new IdempotencyKey(idempotencyKey);
        return forwardResponse(
                commandClient.rejectAuthorization(validatedProduct.name(), recurrenceId, validatedKey.value(), request),
                HttpStatus.OK
        );
    }

    @PostMapping("/authorizations/{recurrenceId}/cancel")
    public ResponseEntity<CommandResultResponse> cancelAuthorization(
            @RequestHeader(ProductGroupSequenceSupport.PRODUCT_TYPE_HEADER) String productType,
            @PathVariable String recurrenceId,
            @RequestHeader(IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody CancelAuthorizationRequest request
    ) {
        ProductType validatedProduct = ProductType.fromHeader(productType);
        IdempotencyKey validatedKey = new IdempotencyKey(idempotencyKey);
        return forwardResponse(
                commandClient.cancelByPayer(validatedProduct.name(), recurrenceId, validatedKey.value(), request),
                HttpStatus.OK
        );
    }

    private static ResponseEntity<CommandResultResponse> forwardResponse(
            ResponseEntity<CommandResultResponse> downstream,
            HttpStatus status
    ) {
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(status);
        String replayHeader = downstream.getHeaders().getFirst(REPLAY_HEADER);
        if (replayHeader != null) {
            builder.header(REPLAY_HEADER, replayHeader);
        }
        return builder.body(downstream.getBody());
    }
}
