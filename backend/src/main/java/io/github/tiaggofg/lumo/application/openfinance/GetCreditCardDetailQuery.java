package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.stereotype.Query;
import jakarta.inject.Inject;

import java.util.Objects;
import java.util.UUID;

@Query
public class GetCreditCardDetailQuery {

    private final OpenFinanceReadModelPort readModel;

    @Inject
    public GetCreditCardDetailQuery(OpenFinanceReadModelPort readModel) {
        this.readModel = Objects.requireNonNull(readModel);
    }

    public OpenFinanceReadModelPort.CreditCardDetailView execute(UUID accountId, UUID billIdOrNull, String searchOrNull) {
        return readModel.getCreditCardDetail(accountId, billIdOrNull, searchOrNull);
    }
}
