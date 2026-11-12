package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client;

import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationRequestPayload;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationResponseInboundPayload;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.CancelAuthorizationRequest;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.CommandResultResponse;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.ConfirmAuthorizationRequest;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.QrCodeScanRequest;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.ReceiverCancellationCommandDto;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.RejectAuthorizationRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class CommandServiceClient {

    private static final String IDEMPOTENCY_HEADER = "Idempotency-Key";

    private final RestClient restClient;

    public CommandServiceClient(@Qualifier("commandRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public ResponseEntity<CommandResultResponse> receiveAuthorizationRequest(AuthorizationRequestPayload payload) {
        return restClient.post()
                .uri("/internal/v1/commands/authorization-requests")
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toEntity(CommandResultResponse.class);
    }

    public ResponseEntity<CommandResultResponse> upsertQrCode(
            String idempotencyKey,
            QrCodeScanRequest request
    ) {
        return restClient.post()
                .uri("/internal/v1/commands/authorizations")
                .header(IDEMPOTENCY_HEADER, idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toEntity(CommandResultResponse.class);
    }

    public ResponseEntity<CommandResultResponse> confirmAuthorization(
            String recurrenceId,
            String idempotencyKey,
            ConfirmAuthorizationRequest request
    ) {
        return restClient.post()
                .uri("/internal/v1/commands/authorizations/{recurrenceId}/confirm", recurrenceId)
                .header(IDEMPOTENCY_HEADER, idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toEntity(CommandResultResponse.class);
    }

    public ResponseEntity<CommandResultResponse> rejectAuthorization(
            String recurrenceId,
            String idempotencyKey,
            RejectAuthorizationRequest request
    ) {
        return restClient.post()
                .uri("/internal/v1/commands/authorizations/{recurrenceId}/reject", recurrenceId)
                .header(IDEMPOTENCY_HEADER, idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .toEntity(CommandResultResponse.class);
    }

    public ResponseEntity<CommandResultResponse> cancelByPayer(
            String recurrenceId,
            String idempotencyKey,
            CancelAuthorizationRequest request
    ) {
        return restClient.post()
                .uri("/internal/v1/commands/authorizations/{recurrenceId}/cancel", recurrenceId)
                .header(IDEMPOTENCY_HEADER, idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(request.normalized())
                .retrieve()
                .toEntity(CommandResultResponse.class);
    }

    public ResponseEntity<CommandResultResponse> cancelByReceiver(ReceiverCancellationCommandDto payload) {
        return restClient.post()
                .uri("/internal/v1/commands/receiver-cancellations")
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toEntity(CommandResultResponse.class);
    }

    public ResponseEntity<CommandResultResponse> acknowledgeByReceiver(AuthorizationResponseInboundPayload payload) {
        return restClient.post()
                .uri("/internal/v1/commands/receiver-acknowledgements")
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toEntity(CommandResultResponse.class);
    }
}
