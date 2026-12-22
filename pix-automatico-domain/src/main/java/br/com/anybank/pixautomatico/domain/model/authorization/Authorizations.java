package br.com.anybank.pixautomatico.domain.model.authorization;

import br.com.anybank.pixautomatico.domain.model.Repository;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.PayerAccount;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface Authorizations extends Repository<Authorization, RecurrenceId> {

    List<Authorization> allOfRecurrenceId(RecurrenceId recurrenceId);

    Optional<Authorization> ofRecurrenceAndRequestId(RecurrenceId recurrenceId, String requestId);

    Optional<Authorization> ofRecurrenceAndAccount(RecurrenceId recurrenceId, PayerAccount payerAccount);

    List<Authorization> byPayerDocumentAndStatus(Document payerDocument, AuthorizationStatus status);

    List<Authorization> expiredPendingBefore(Instant referenceTime, int limit);
}
