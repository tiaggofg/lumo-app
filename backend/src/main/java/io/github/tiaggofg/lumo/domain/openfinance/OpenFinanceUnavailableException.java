package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.shared.DomainException;

public final class OpenFinanceUnavailableException extends DomainException {

    public OpenFinanceUnavailableException(String message) {
        super(message);
    }

    public OpenFinanceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
