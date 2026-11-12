package br.com.anybank.pixautomatico.domain.model.commons;

import br.com.anybank.pixautomatico.domain.model.authorization.OutboundDestination;

public final class OutboundMessageSample {

    public static final OutboundDestination DEST_RESPONSE = OutboundDestination.AUTHORIZATION_RESPONSE_OUTBOUND;

    private OutboundMessageSample() {
    }
}

