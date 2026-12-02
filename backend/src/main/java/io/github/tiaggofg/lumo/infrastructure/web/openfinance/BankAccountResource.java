package io.github.tiaggofg.lumo.infrastructure.web.openfinance;

import io.github.tiaggofg.lumo.application.openfinance.GetCreditCardDetailQuery;
import io.github.tiaggofg.lumo.application.openfinance.GetOpenFinanceOverviewQuery;
import io.github.tiaggofg.lumo.application.openfinance.OpenFinanceReadModelPort;
import io.github.tiaggofg.lumo.application.openfinance.UpdateBankAccountConfigUseCase;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccount;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import java.util.UUID;

@Path("/api/v1/open-finance")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class BankAccountResource {

    private final GetOpenFinanceOverviewQuery overviewQuery;
    private final GetCreditCardDetailQuery creditCardDetailQuery;
    private final UpdateBankAccountConfigUseCase updateAccountConfigUseCase;

    @Inject
    public BankAccountResource(
            GetOpenFinanceOverviewQuery overviewQuery,
            GetCreditCardDetailQuery creditCardDetailQuery,
            UpdateBankAccountConfigUseCase updateAccountConfigUseCase
    ) {
        this.overviewQuery = overviewQuery;
        this.creditCardDetailQuery = creditCardDetailQuery;
        this.updateAccountConfigUseCase = updateAccountConfigUseCase;
    }

    public record UpdateAccountConfigRequest(
            String customName,
            UUID defaultBeneficiaryId,
            boolean syncToInbox
    ) {
    }

    public record UpdatedAccountResponse(
            UUID id,
            String name,
            String customName,
            String displayName,
            UUID defaultBeneficiaryId,
            boolean syncToInbox
    ) {
    }

    @GET
    @Path("/overview")
    public OpenFinanceReadModelPort.OpenFinanceOverviewView getOverview() {
        return overviewQuery.execute();
    }

    @PATCH
    @Path("/accounts/{accountId}")
    public UpdatedAccountResponse updateAccountConfig(
            @PathParam("accountId") UUID accountId,
            @Valid UpdateAccountConfigRequest request
    ) {
        BankAccount updated = updateAccountConfigUseCase.execute(
                accountId,
                request.customName(),
                request.defaultBeneficiaryId(),
                request.syncToInbox()
        );
        return new UpdatedAccountResponse(
                updated.getId(),
                updated.getName(),
                updated.getCustomName(),
                updated.displayName(),
                updated.getDefaultBeneficiaryId(),
                updated.isSyncToInbox()
        );
    }

    @GET
    @Path("/accounts/{accountId}/credit-card")
    public OpenFinanceReadModelPort.CreditCardDetailView getCreditCardDetail(
            @PathParam("accountId") UUID accountId,
            @QueryParam("billId") UUID billId,
            @QueryParam("search") String search
    ) {
        return creditCardDetailQuery.execute(accountId, billId, search);
    }
}
