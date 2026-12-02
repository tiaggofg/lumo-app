package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.shared.DomainException;

public final class InvalidWebhookSignatureException extends DomainException {

    public InvalidWebhookSignatureException(String message) {
        super(message);
    }
}
