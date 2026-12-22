package br.com.anybank.pixautomatico.domain.model.authorization;

public final class ExpiredState implements AuthorizationState {

    public static final ExpiredState INSTANCE = new ExpiredState();

    private ExpiredState() {
    }

    @Override
    public AuthorizationStatus status() {
        return AuthorizationStatus.EXPIRED;
    }
}
