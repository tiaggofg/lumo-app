package io.github.tiaggofg.lumo.infrastructure.web.openfinance;

import io.github.tiaggofg.lumo.application.openfinance.ManagePluggyCategoryMappingUseCase;
import io.github.tiaggofg.lumo.application.openfinance.OpenFinanceReadModelPort;
import io.github.tiaggofg.lumo.application.openfinance.SyncPluggyCategoriesUseCase;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMapping;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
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

@Path("/api/v1/open-finance")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PluggyCategoryMappingResource {

    private final ManagePluggyCategoryMappingUseCase mappingUseCase;
    private final SyncPluggyCategoriesUseCase syncCategoriesUseCase;

    @Inject
    public PluggyCategoryMappingResource(
            ManagePluggyCategoryMappingUseCase mappingUseCase,
            SyncPluggyCategoriesUseCase syncCategoriesUseCase
    ) {
        this.mappingUseCase = mappingUseCase;
        this.syncCategoriesUseCase = syncCategoriesUseCase;
    }

    public record UpsertCategoryMappingRequest(
            @NotNull UUID lumoCategoryId
    ) {
    }

    public record SyncCategoriesResponse(
            int syncedCount
    ) {
    }

    @GET
    @Path("/category-mappings")
    public List<OpenFinanceReadModelPort.CategoryMappingView> list(@QueryParam("search") String search) {
        return mappingUseCase.list(search);
    }

    @POST
    @Path("/categories/sync")
    @Consumes(MediaType.WILDCARD)
    public SyncCategoriesResponse syncCategories() {
        int count = syncCategoriesUseCase.execute();
        return new SyncCategoriesResponse(count);
    }

    @PUT
    @Path("/category-mappings/{pluggyCategoryId}")
    public PluggyCategoryMapping upsert(
            @PathParam("pluggyCategoryId") String pluggyCategoryId,
            @Valid UpsertCategoryMappingRequest request
    ) {
        return mappingUseCase.upsert(pluggyCategoryId, request.lumoCategoryId());
    }

    @DELETE
    @Path("/category-mappings/{pluggyCategoryId}")
    public Response delete(@PathParam("pluggyCategoryId") String pluggyCategoryId) {
        mappingUseCase.delete(pluggyCategoryId);
        return Response.noContent().build();
    }
}
