package br.com.anybank.pixautomatico.authorizationapi.presentation.rest;

import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.CommandServiceClient;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.QueryServiceClient;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationDetailResponse;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationSummaryResponse;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.CancelAuthorizationRequest;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.CommandResultResponse;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.ConfirmAuthorizationRequest;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.QrCodeScanRequest;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.RejectAuthorizationRequest;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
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
            @PathVariable String payerDocument,
            @RequestParam(required = false) String status
    ) {
        return queryClient.listByPayer(payerDocument, status);
    }

    @GetMapping("/authorizations/{recurrenceId}")
    public AuthorizationDetailResponse getAuthorization(@PathVariable String recurrenceId) {
        return queryClient.getAuthorization(recurrenceId);
    }

    @PostMapping("/authorizations")
    public ResponseEntity<CommandResultResponse> createOrUpdateQrCodeAuthorization(
            @RequestHeader(IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody QrCodeScanRequest request
    ) {
        IdempotencyKey validatedKey = new IdempotencyKey(idempotencyKey);
        return forwardResponse(commandClient.upsertQrCode(validatedKey.value(), request), HttpStatus.CREATED);
    }

    @PostMapping("/authorizations/{recurrenceId}/confirm")
    public ResponseEntity<CommandResultResponse> confirmAuthorization(
            @PathVariable String recurrenceId,
            @RequestHeader(IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody ConfirmAuthorizationRequest request
    ) {
        IdempotencyKey validatedKey = new IdempotencyKey(idempotencyKey);
        return forwardResponse(commandClient.confirmAuthorization(recurrenceId, validatedKey.value(), request), HttpStatus.OK);
    }

    @PostMapping("/authorizations/{recurrenceId}/reject")
    public ResponseEntity<CommandResultResponse> rejectAuthorization(
            @PathVariable String recurrenceId,
            @RequestHeader(IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody RejectAuthorizationRequest request
    ) {
        IdempotencyKey validatedKey = new IdempotencyKey(idempotencyKey);
        return forwardResponse(commandClient.rejectAuthorization(recurrenceId, validatedKey.value(), request), HttpStatus.OK);
    }

    @PostMapping("/authorizations/{recurrenceId}/cancel")
    public ResponseEntity<CommandResultResponse> cancelAuthorization(
            @PathVariable String recurrenceId,
            @RequestHeader(IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody CancelAuthorizationRequest request
    ) {
        IdempotencyKey validatedKey = new IdempotencyKey(idempotencyKey);
        return forwardResponse(commandClient.cancelByPayer(recurrenceId, validatedKey.value(), request), HttpStatus.OK);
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
