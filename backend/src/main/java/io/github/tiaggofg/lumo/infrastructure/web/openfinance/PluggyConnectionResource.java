package io.github.tiaggofg.lumo.infrastructure.web.openfinance;

import io.github.tiaggofg.lumo.application.openfinance.CreatePluggyConnectTokenUseCase;
import io.github.tiaggofg.lumo.application.openfinance.LinkBankItemUseCase;
import io.github.tiaggofg.lumo.application.openfinance.ManagePluggyConnectionUseCase;
import io.github.tiaggofg.lumo.application.openfinance.SyncAllBankItemsUseCase;
import io.github.tiaggofg.lumo.application.openfinance.SyncBankItemUseCase;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.UUID;

@Path("/api/v1/open-finance")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PluggyConnectionResource {

    private final ManagePluggyConnectionUseCase manageConnectionUseCase;
    private final CreatePluggyConnectTokenUseCase connectTokenUseCase;
    private final LinkBankItemUseCase linkBankItemUseCase;
    private final SyncBankItemUseCase syncBankItemUseCase;
    private final SyncAllBankItemsUseCase syncAllBankItemsUseCase;

    @Inject
    public PluggyConnectionResource(
            ManagePluggyConnectionUseCase manageConnectionUseCase,
            CreatePluggyConnectTokenUseCase connectTokenUseCase,
            LinkBankItemUseCase linkBankItemUseCase,
            SyncBankItemUseCase syncBankItemUseCase,
            SyncAllBankItemsUseCase syncAllBankItemsUseCase
    ) {
        this.manageConnectionUseCase = manageConnectionUseCase;
        this.connectTokenUseCase = connectTokenUseCase;
        this.linkBankItemUseCase = linkBankItemUseCase;
        this.syncBankItemUseCase = syncBankItemUseCase;
        this.syncAllBankItemsUseCase = syncAllBankItemsUseCase;
    }

    public record CreateConnectionRequest(
            @NotBlank String label,
            @NotNull UUID clientId,
            @NotBlank String clientSecret,
            String webhookSecret,
            UUID defaultBeneficiaryId
    ) {
    }

    public record UpdateConnectionRequest(
            @NotBlank String label,
            UUID clientId,
            String clientSecret,
            String webhookSecret,
            boolean clearWebhookSecret,
            UUID defaultBeneficiaryId
    ) {
    }

    public record LinkItemRequest(
            @NotBlank String itemId
    ) {
    }

    @GET
    @Path("/connections")
    public ManagePluggyConnectionUseCase.ConnectionsListView listConnections() {
        return manageConnectionUseCase.list();
    }

    @POST
    @Path("/connections")
    public Response createConnection(@Valid CreateConnectionRequest request) {
        var created = manageConnectionUseCase.create(new ManagePluggyConnectionUseCase.CreateConnectionCommand(
                request.label(),
                request.clientId(),
                request.clientSecret(),
                request.webhookSecret(),
                request.defaultBeneficiaryId()
        ));
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @PUT
    @Path("/connections/{id}")
    public ManagePluggyConnectionUseCase.ConnectionView updateConnection(
            @PathParam("id") UUID id,
            @Valid UpdateConnectionRequest request
    ) {
        return manageConnectionUseCase.update(id, new ManagePluggyConnectionUseCase.UpdateConnectionCommand(
                request.label(),
                request.clientId(),
                request.clientSecret(),
                request.webhookSecret(),
                request.clearWebhookSecret(),
                request.defaultBeneficiaryId()
        ));
    }

    @DELETE
    @Path("/connections/{id}")
    public Response deleteConnection(@PathParam("id") UUID id) {
        manageConnectionUseCase.delete(id);
        return Response.noContent().build();
    }

    @POST
    @Path("/connections/{id}/connect-token")
    @Consumes(MediaType.WILDCARD)
    public CreatePluggyConnectTokenUseCase.ConnectTokenResult createConnectToken(
            @PathParam("id") UUID connectionId,
            @QueryParam("itemId") UUID bankItemId
    ) {
        return connectTokenUseCase.execute(connectionId, bankItemId);
    }

    @POST
    @Path("/connections/{id}/items")
    public Response linkItem(
            @PathParam("id") UUID connectionId,
            @Valid LinkItemRequest request
    ) {
        var linked = linkBankItemUseCase.link(connectionId, request.itemId());
        return Response.status(Response.Status.CREATED).entity(linked).build();
    }

    @DELETE
    @Path("/items/{itemId}")
    public Response unlinkItem(@PathParam("itemId") UUID itemId) {
        linkBankItemUseCase.unlink(itemId);
        return Response.noContent().build();
    }

    @POST
    @Path("/items/{itemId}/sync")
    @Consumes(MediaType.WILDCARD)
    public SyncBankItemUseCase.SyncSummary syncItem(
            @PathParam("itemId") UUID itemId,
            @QueryParam("remoteRefresh") @DefaultValue("true") boolean remoteRefresh
    ) {
        return syncBankItemUseCase.syncItem(itemId, remoteRefresh);
    }

    @POST
    @Path("/sync")
    @Consumes(MediaType.WILDCARD)
    public SyncAllBankItemsUseCase.SyncAllResult syncAll(
            @QueryParam("remoteRefresh") @DefaultValue("false") boolean remoteRefresh
    ) {
        return syncAllBankItemsUseCase.execute(remoteRefresh);
    }
}
