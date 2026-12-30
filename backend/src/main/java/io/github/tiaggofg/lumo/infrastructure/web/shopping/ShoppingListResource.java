package io.github.tiaggofg.lumo.infrastructure.web.shopping;

import io.github.tiaggofg.lumo.application.shopping.CompleteShoppingListUseCase;
import io.github.tiaggofg.lumo.application.shopping.CreateShoppingListUseCase;
import io.github.tiaggofg.lumo.application.shopping.DeleteShoppingListUseCase;
import io.github.tiaggofg.lumo.application.shopping.GetShoppingListDetailUseCase;
import io.github.tiaggofg.lumo.application.shopping.ListShoppingListsUseCase;
import io.github.tiaggofg.lumo.application.shopping.ReopenShoppingListUseCase;
import io.github.tiaggofg.lumo.application.shopping.ShoppingListReadModelPort;
import io.github.tiaggofg.lumo.application.shopping.UpdateShoppingListUseCase;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListStatus;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.UUID;

@Path("/api/v1/shopping-lists")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ShoppingListResource {

    private final ListShoppingListsUseCase listShoppingListsUseCase;
    private final GetShoppingListDetailUseCase getShoppingListDetailUseCase;
    private final CreateShoppingListUseCase createShoppingListUseCase;
    private final UpdateShoppingListUseCase updateShoppingListUseCase;
    private final DeleteShoppingListUseCase deleteShoppingListUseCase;
    private final CompleteShoppingListUseCase completeShoppingListUseCase;
    private final ReopenShoppingListUseCase reopenShoppingListUseCase;

    @Inject
    public ShoppingListResource(
            ListShoppingListsUseCase listShoppingListsUseCase,
            GetShoppingListDetailUseCase getShoppingListDetailUseCase,
            CreateShoppingListUseCase createShoppingListUseCase,
            UpdateShoppingListUseCase updateShoppingListUseCase,
            DeleteShoppingListUseCase deleteShoppingListUseCase,
            CompleteShoppingListUseCase completeShoppingListUseCase,
            ReopenShoppingListUseCase reopenShoppingListUseCase
    ) {
        this.listShoppingListsUseCase = listShoppingListsUseCase;
        this.getShoppingListDetailUseCase = getShoppingListDetailUseCase;
        this.createShoppingListUseCase = createShoppingListUseCase;
        this.updateShoppingListUseCase = updateShoppingListUseCase;
        this.deleteShoppingListUseCase = deleteShoppingListUseCase;
        this.completeShoppingListUseCase = completeShoppingListUseCase;
        this.reopenShoppingListUseCase = reopenShoppingListUseCase;
    }

    public record CreateShoppingListRequest(String title, String notes) {
    }

    public record UpdateShoppingListRequest(String title, String notes) {
    }

    @GET
    public List<ShoppingListReadModelPort.ShoppingListSummaryOutput> list(@QueryParam("status") String status) {
        ShoppingListStatus parsed = (status == null || status.isBlank()) ? null : ShoppingListStatus.parse(status);
        return listShoppingListsUseCase.execute(parsed);
    }

    @POST
    public Response create(@Valid CreateShoppingListRequest request) {
        ShoppingListReadModelPort.ShoppingListSummaryOutput created =
                createShoppingListUseCase.execute(request.title(), request.notes());
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @GET
    @Path("/{id}")
    public ShoppingListReadModelPort.ShoppingListDetailOutput getDetail(@PathParam("id") UUID id) {
        return getShoppingListDetailUseCase.execute(id);
    }

    @PUT
    @Path("/{id}")
    public ShoppingListReadModelPort.ShoppingListSummaryOutput update(
            @PathParam("id") UUID id,
            @Valid UpdateShoppingListRequest request
    ) {
        return updateShoppingListUseCase.execute(id, request.title(), request.notes());
    }

    @DELETE
    @Path("/{id}")
    public Response delete(@PathParam("id") UUID id) {
        deleteShoppingListUseCase.execute(id);
        return Response.noContent().build();
    }

    @PATCH
    @Path("/{id}/complete")
    public ShoppingListReadModelPort.ShoppingListSummaryOutput complete(@PathParam("id") UUID id) {
        return completeShoppingListUseCase.execute(id);
    }

    @PATCH
    @Path("/{id}/reopen")
    public ShoppingListReadModelPort.ShoppingListSummaryOutput reopen(@PathParam("id") UUID id) {
        return reopenShoppingListUseCase.execute(id);
    }
}
