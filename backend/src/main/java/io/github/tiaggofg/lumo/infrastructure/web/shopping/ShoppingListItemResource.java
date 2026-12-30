package io.github.tiaggofg.lumo.infrastructure.web.shopping;

import io.github.tiaggofg.lumo.application.shopping.AddShoppingListItemUseCase;
import io.github.tiaggofg.lumo.application.shopping.DeleteShoppingListItemUseCase;
import io.github.tiaggofg.lumo.application.shopping.SetShoppingListItemPurchasedUseCase;
import io.github.tiaggofg.lumo.application.shopping.ShoppingListReadModelPort;
import io.github.tiaggofg.lumo.application.shopping.UpdateShoppingListItemUseCase;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingItemUnit;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.math.BigDecimal;
import java.util.UUID;

@Path("/api/v1/shopping-lists/{listId}/items")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ShoppingListItemResource {

    private final AddShoppingListItemUseCase addShoppingListItemUseCase;
    private final UpdateShoppingListItemUseCase updateShoppingListItemUseCase;
    private final DeleteShoppingListItemUseCase deleteShoppingListItemUseCase;
    private final SetShoppingListItemPurchasedUseCase setShoppingListItemPurchasedUseCase;

    @Inject
    public ShoppingListItemResource(
            AddShoppingListItemUseCase addShoppingListItemUseCase,
            UpdateShoppingListItemUseCase updateShoppingListItemUseCase,
            DeleteShoppingListItemUseCase deleteShoppingListItemUseCase,
            SetShoppingListItemPurchasedUseCase setShoppingListItemPurchasedUseCase
    ) {
        this.addShoppingListItemUseCase = addShoppingListItemUseCase;
        this.updateShoppingListItemUseCase = updateShoppingListItemUseCase;
        this.deleteShoppingListItemUseCase = deleteShoppingListItemUseCase;
        this.setShoppingListItemPurchasedUseCase = setShoppingListItemPurchasedUseCase;
    }

    public record AddItemRequest(
            String name,
            BigDecimal quantity,
            String unit,
            String section,
            BigDecimal unitPrice,
            String notes
    ) {
    }

    public record UpdateItemRequest(
            String name,
            BigDecimal quantity,
            String unit,
            String section,
            BigDecimal unitPrice,
            String notes
    ) {
    }

    public record SetPurchasedRequest(@NotNull Boolean purchased) {
    }

    @POST
    public Response add(
            @PathParam("listId") UUID listId,
            @NotNull @Valid AddItemRequest request
    ) {
        ShoppingItemUnit unit = (request.unit() == null || request.unit().isBlank())
                ? null
                : ShoppingItemUnit.parse(request.unit());
        ShoppingListReadModelPort.ShoppingListItemOutput created = addShoppingListItemUseCase.execute(
                new AddShoppingListItemUseCase.Input(
                        listId,
                        request.name(),
                        request.quantity(),
                        unit,
                        request.section(),
                        request.unitPrice(),
                        request.notes()
                )
        );
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @PUT
    @Path("/{itemId}")
    public ShoppingListReadModelPort.ShoppingListItemOutput update(
            @PathParam("listId") UUID listId,
            @PathParam("itemId") UUID itemId,
            @NotNull @Valid UpdateItemRequest request
    ) {
        ShoppingItemUnit unit = ShoppingItemUnit.parse(request.unit());
        return updateShoppingListItemUseCase.execute(
                new UpdateShoppingListItemUseCase.Input(
                        listId,
                        itemId,
                        request.name(),
                        request.quantity(),
                        unit,
                        request.section(),
                        request.unitPrice(),
                        request.notes()
                )
        );
    }

    @DELETE
    @Path("/{itemId}")
    public Response delete(
            @PathParam("listId") UUID listId,
            @PathParam("itemId") UUID itemId
    ) {
        deleteShoppingListItemUseCase.execute(listId, itemId);
        return Response.noContent().build();
    }

    @PATCH
    @Path("/{itemId}/purchased")
    public ShoppingListReadModelPort.ShoppingListItemOutput setPurchased(
            @PathParam("listId") UUID listId,
            @PathParam("itemId") UUID itemId,
            @NotNull @Valid SetPurchasedRequest request
    ) {
        return setShoppingListItemPurchasedUseCase.execute(listId, itemId, request.purchased());
    }
}
