package br.com.anybank.pixautomatico.domain.model.authorization;

public final class CanceledState implements AuthorizationState {

    public static final CanceledState INSTANCE = new CanceledState();

    private CanceledState() {
    }

    @Override
    public AuthorizationStatus status() {
        return AuthorizationStatus.CANCELED;
    }

    @Override
    public boolean isCanceled() {
        return true;
    }
}
