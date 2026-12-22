package br.com.anybank.pixautomatico.domain.model.authorization;

public final class ConfirmedState implements AuthorizationState {

    public static final ConfirmedState INSTANCE = new ConfirmedState();

    private ConfirmedState() {
    }

    @Override
    public AuthorizationStatus status() {
        return AuthorizationStatus.CONFIRMED;
    }

    @Override
    public boolean isActive() {
        return true;
    }

    @Override
    public boolean isConfirmed() {
        return true;
    }

    @Override
    public AuthorizationState cancel() {
        return CanceledState.INSTANCE;
    }
}
