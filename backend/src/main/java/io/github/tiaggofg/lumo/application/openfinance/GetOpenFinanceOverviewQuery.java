package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.stereotype.Query;
import jakarta.inject.Inject;

import java.util.Objects;

@Query
public class GetOpenFinanceOverviewQuery {

    private final OpenFinanceReadModelPort readModel;

    @Inject
    public GetOpenFinanceOverviewQuery(OpenFinanceReadModelPort readModel) {
        this.readModel = Objects.requireNonNull(readModel);
    }

    public OpenFinanceReadModelPort.OpenFinanceOverviewView execute() {
        return readModel.getOverview();
    }
}
