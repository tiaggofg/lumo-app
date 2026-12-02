package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.stereotype.Query;
import jakarta.inject.Inject;

import java.util.Objects;

@Query
public class ListInboxItemsQuery {

    private final OpenFinanceReadModelPort readModel;

    @Inject
    public ListInboxItemsQuery(OpenFinanceReadModelPort readModel) {
        this.readModel = Objects.requireNonNull(readModel);
    }

    public OpenFinanceReadModelPort.InboxPageView execute(OpenFinanceReadModelPort.InboxFilter filter) {
        return readModel.listInboxItems(filter);
    }
}
