package br.com.anybank.pixautomatico.domain.model;

import java.util.Optional;

public interface Repository<T extends AggregateRoot<ID>, ID> {
    Optional<T> ofId(ID id);

    boolean exists(ID id);

    void add(T aggregateRoot);
}

