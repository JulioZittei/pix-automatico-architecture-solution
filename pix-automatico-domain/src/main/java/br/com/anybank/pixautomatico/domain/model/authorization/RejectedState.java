package br.com.anybank.pixautomatico.domain.model.authorization;

public final class RejectedState implements AuthorizationState {

    public static final RejectedState INSTANCE = new RejectedState();

    private RejectedState() {
    }

    @Override
    public AuthorizationStatus status() {
        return AuthorizationStatus.REJECTED;
    }
}
