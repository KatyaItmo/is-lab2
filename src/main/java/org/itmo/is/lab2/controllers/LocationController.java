package org.itmo.is.lab2.controllers;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.itmo.is.lab2.entities.Location;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto.DeleteResult;
import org.itmo.is.lab2.services.LocationService;

import java.util.List;

@Path("/location")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
public class LocationController {

    @Inject
    private LocationService locationService;

    @POST
    public Response createLocation(@Valid Location dto) {
        Location created = locationService.createLocation(dto);
        return Response.status(Response.Status.CREATED)
                .entity("created location with id=" + created.getId())
                .build();
    }

    @GET
    public Response getAllLocations(@QueryParam("offset") Integer offset, @QueryParam("limit") Integer limit) {
        List<Location> locationList = (offset != null && limit != null)
                ? locationService.getAllLocations(offset, limit)
                : locationService.getAllLocations();
        long totalCount = locationService.countAllLocations();
        return Response.ok(locationList)
                .header("total-count", totalCount)
                .build();
    }

    @DELETE
    @Path("/{id}")
    public Response deleteLocation(@PathParam("id") Integer id) {
        DeleteResult result = locationService.deleteLocation(id);

        return switch (result) {
            case DELETED -> Response.ok().build();
            case NOT_FOUND -> Response.status(Response.Status.NOT_FOUND).build();
            case IN_USE -> Response.status(Response.Status.CONFLICT).build();
        };
    }

    @GET
    @Path("/{id}/dependencies")
    public Response getLocationDependencies(@PathParam("id") Integer id) {
        List<DependencyReferenceDto> dependencies = locationService.getDependencies(id);
        return Response.ok(dependencies).build();
    }

    @GET
    @Path("/except/{id}")
    public Response getAllLocationsExcept(
            @PathParam("id") Integer id,
            @QueryParam("offset") Integer offset,
            @QueryParam("limit") Integer limit
    ) {
        List<Location> available = (offset != null && limit != null)
                ? locationService.getAllLocationsExceptId(id, offset, limit)
                : locationService.getAllLocationsExceptId(id);
        return Response.ok(available).build();
    }

    @POST
    @Path("/{id}/reassign-delete")
    public Response reassignAndDeleteLocation(@PathParam("id") Integer id, List<DependencyReferenceDto> updates) {
        DeleteResult result = locationService.reassignAndDelete(id, updates);

        return switch (result) {
            case DELETED -> Response.ok().build();
            case NOT_FOUND -> Response.status(Response.Status.NOT_FOUND).build();
            case IN_USE -> Response.status(Response.Status.CONFLICT).build();
        };
    }
}