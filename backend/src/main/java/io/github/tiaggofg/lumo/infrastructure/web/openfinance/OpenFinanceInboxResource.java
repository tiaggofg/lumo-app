package io.github.tiaggofg.lumo.infrastructure.web.openfinance;

import io.github.tiaggofg.lumo.application.openfinance.BatchOpenFinanceInboxUseCase;
import io.github.tiaggofg.lumo.application.openfinance.FindReconciliationCandidatesQuery;
import io.github.tiaggofg.lumo.application.openfinance.IgnoreAndRestoreInboxItemUseCase;
import io.github.tiaggofg.lumo.application.openfinance.ImportInboxItemUseCase;
import io.github.tiaggofg.lumo.application.openfinance.ListInboxItemsQuery;
import io.github.tiaggofg.lumo.application.openfinance.OpenFinanceReadModelPort;
import io.github.tiaggofg.lumo.application.openfinance.ReconcileInboxItemUseCase;
import io.github.tiaggofg.lumo.domain.openfinance.InboxSourceType;
import io.github.tiaggofg.lumo.domain.openfinance.InboxStatus;
import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;
import io.github.tiaggofg.lumo.domain.transaction.TransactionType;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Path("/api/v1/open-finance/inbox")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class OpenFinanceInboxResource {

    private final ListInboxItemsQuery listInboxItemsQuery;
    private final FindReconciliationCandidatesQuery candidatesQuery;
    private final ImportInboxItemUseCase importInboxItemUseCase;
    private final ReconcileInboxItemUseCase reconcileInboxItemUseCase;
    private final IgnoreAndRestoreInboxItemUseCase ignoreAndRestoreUseCase;
    private final BatchOpenFinanceInboxUseCase batchUseCase;

    @Inject
    public OpenFinanceInboxResource(
            ListInboxItemsQuery listInboxItemsQuery,
            FindReconciliationCandidatesQuery candidatesQuery,
            ImportInboxItemUseCase importInboxItemUseCase,
            ReconcileInboxItemUseCase reconcileInboxItemUseCase,
            IgnoreAndRestoreInboxItemUseCase ignoreAndRestoreUseCase,
            BatchOpenFinanceInboxUseCase batchUseCase
    ) {
        this.listInboxItemsQuery = listInboxItemsQuery;
        this.candidatesQuery = candidatesQuery;
        this.importInboxItemUseCase = importInboxItemUseCase;
        this.reconcileInboxItemUseCase = reconcileInboxItemUseCase;
        this.ignoreAndRestoreUseCase = ignoreAndRestoreUseCase;
        this.batchUseCase = batchUseCase;
    }

    public record ImportInboxRequest(
            String competenceMonth,
            TransactionType type,
            String description,
            BigDecimal amount,
            TransactionStatus status,
            LocalDate dueDate,
            LocalDate paymentDate,
            UUID categoryId,
            UUID beneficiaryId,
            UUID originId,
            String notes
    ) {
    }

    public record ReconcileInboxRequest(
            @NotNull UUID transactionId
    ) {
    }

    public record BatchItemsRequest(
            @NotEmpty List<@Valid BatchItemDto> items
    ) {
    }

    public record BatchItemDto(
            @NotNull InboxSourceType sourceType,
            @NotNull UUID id
    ) {
    }

    @GET
    public OpenFinanceReadModelPort.InboxPageView list(
            @QueryParam("status") InboxStatus status,
            @QueryParam("accountId") UUID accountId,
            @QueryParam("sourceType") InboxSourceType sourceType,
            @QueryParam("competenceMonth") String competenceMonth,
            @QueryParam("search") String search
    ) {
        return listInboxItemsQuery.execute(new OpenFinanceReadModelPort.InboxFilter(
                status, accountId, sourceType, competenceMonth, search
        ));
    }

    @GET
    @Path("/{sourceType}/{id}/candidates")
    public FindReconciliationCandidatesQuery.CandidatesResult findCandidates(
            @PathParam("sourceType") InboxSourceType sourceType,
            @PathParam("id") UUID id,
            @QueryParam("competenceMonth") String competenceMonth
    ) {
        return candidatesQuery.execute(sourceType, id, competenceMonth);
    }

    @POST
    @Path("/{sourceType}/{id}/import")
    public Response importSingle(
            @PathParam("sourceType") InboxSourceType sourceType,
            @PathParam("id") UUID id,
            ImportInboxRequest request
    ) {
        ImportInboxItemUseCase.ImportCommand command = request != null
                ? new ImportInboxItemUseCase.ImportCommand(
                        request.competenceMonth(),
                        request.type(),
                        request.description(),
                        request.amount(),
                        request.status(),
                        request.dueDate(),
                        request.paymentDate(),
                        request.categoryId(),
                        request.beneficiaryId(),
                        request.originId(),
                        request.notes()
                )
                : null;
        var result = importInboxItemUseCase.importSingle(sourceType, id, command);
        return Response.status(Response.Status.CREATED).entity(result).build();
    }

    @POST
    @Path("/batch-import")
    public BatchOpenFinanceInboxUseCase.BatchResult batchImport(@Valid BatchItemsRequest request) {
        List<BatchOpenFinanceInboxUseCase.BatchItemRef> refs = request.items().stream()
                .map(i -> new BatchOpenFinanceInboxUseCase.BatchItemRef(i.sourceType(), i.id()))
                .toList();
        return batchUseCase.importBatch(refs);
    }

    @POST
    @Path("/{sourceType}/{id}/reconcile")
    public ReconcileInboxItemUseCase.ReconcileResult reconcile(
            @PathParam("sourceType") InboxSourceType sourceType,
            @PathParam("id") UUID id,
            @Valid ReconcileInboxRequest request
    ) {
        return reconcileInboxItemUseCase.execute(sourceType, id, request.transactionId());
    }

    @PATCH
    @Path("/{sourceType}/{id}/ignore")
    @Consumes(MediaType.WILDCARD)
    public Response ignore(
            @PathParam("sourceType") InboxSourceType sourceType,
            @PathParam("id") UUID id
    ) {
        ignoreAndRestoreUseCase.ignore(sourceType, id);
        return Response.ok().build();
    }

    @POST
    @Path("/batch-ignore")
    public BatchOpenFinanceInboxUseCase.BatchResult batchIgnore(@Valid BatchItemsRequest request) {
        List<BatchOpenFinanceInboxUseCase.BatchItemRef> refs = request.items().stream()
                .map(i -> new BatchOpenFinanceInboxUseCase.BatchItemRef(i.sourceType(), i.id()))
                .toList();
        return batchUseCase.ignoreBatch(refs);
    }

    @PATCH
    @Path("/{sourceType}/{id}/restore")
    @Consumes(MediaType.WILDCARD)
    public Response restore(
            @PathParam("sourceType") InboxSourceType sourceType,
            @PathParam("id") UUID id
    ) {
        ignoreAndRestoreUseCase.restore(sourceType, id);
        return Response.ok().build();
    }
}
