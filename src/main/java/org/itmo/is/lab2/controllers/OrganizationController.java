package org.itmo.is.lab2.controllers;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.itmo.is.lab2.entities.Organization;
import org.itmo.is.lab2.entities.dtos.OrganizationDto;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto.DeleteResult;
import org.itmo.is.lab2.services.OrganizationService;

import java.util.List;

@Path("/organization")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
public class OrganizationController {

    @Inject
    private OrganizationService organizationService;

    @POST
    public Response createOrganization(@Valid OrganizationDto.Full dto) {
        Organization created = organizationService.createOrganization(dto);
        return Response.status(Response.Status.CREATED)
                .entity("created organization with id=" + created.getId())
                .build();
    }

    @GET
    public Response getAllOrganizations(
            @QueryParam("full") @DefaultValue("false") boolean full,
            @QueryParam("offset") Integer offset,
            @QueryParam("limit") Integer limit
    ) {
        long totalCount = organizationService.countAllOrganizations();
        if (full) {
            List<OrganizationDto.Full> fullList = (offset != null && limit != null)
                    ? organizationService.getAllOrganizationsFull(offset, limit)
                    : organizationService.getAllOrganizationsFull();
            return Response.ok(fullList)
                    .header("total-count", totalCount)
                    .build();
        }
        List<OrganizationDto.Short> organizationList = (offset != null && limit != null)
                ? organizationService.getAllOrganizations(offset, limit)
                : organizationService.getAllOrganizations();
        return Response.ok(organizationList)
                .header("total-count", totalCount)
                .build();
    }

    @DELETE
    @Path("/{id}")
    public Response deleteOrganization(@PathParam("id") Integer id) {
        DeleteResult result = organizationService.deleteOrganization(id);

        return switch (result) {
            case DELETED -> Response.ok().build();
            case NOT_FOUND -> Response.status(Response.Status.NOT_FOUND).build();
            case IN_USE -> Response.status(Response.Status.CONFLICT).build();
        };
    }

    @PUT
    public Response updateOrganization(@Valid OrganizationDto.Full dto) {
        Organization updated = organizationService.updateOrganization(dto);
        return Response.ok("updated organization with id=" + updated.getId()).build();
    }

    @GET
    @Path("/average-rating")
    public Response getAverageRating() {
        double averageRating = organizationService.getAverageRating();
        return Response.ok(averageRating).build();
    }

    @GET
    @Path("/{id}")
    public Response getOrganizationById(@PathParam("id") Integer id) {
        OrganizationDto.Full organization = organizationService.getOrganizationById(id);
        if (organization == null) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity("organization with id=" + id + " not found")
                    .build();
        }
        return Response.ok(organization).build();
    }

    @GET
    @Path("/{id}/dependencies")
    public Response getOrganizationDependencies(@PathParam("id") Integer id) {
        List<DependencyReferenceDto> dependencies = organizationService.getDependencies(id);
        return Response.ok(dependencies).build();
    }

    @GET
    @Path("/except/{id}")
    public Response getAllOrganizationsExcept(
            @PathParam("id") Integer id,
            @QueryParam("offset") Integer offset,
            @QueryParam("limit") Integer limit
    ) {
        List<OrganizationDto.Short> available = (offset != null && limit != null)
                ? organizationService.getAllOrganizationsExceptId(id, offset, limit)
                : organizationService.getAllOrganizationsExceptId(id);
        return Response.ok(available).build();
    }

    @POST
    @Path("/{id}/reassign-delete")
    public Response reassignAndDeleteOrganization(@PathParam("id") Integer id, List<DependencyReferenceDto> updates) {
        DeleteResult result = organizationService.reassignAndDelete(id, updates);

        return switch (result) {
            case DELETED -> Response.ok().build();
            case NOT_FOUND -> Response.status(Response.Status.NOT_FOUND).build();
            case IN_USE -> Response.status(Response.Status.CONFLICT).build();
        };
    }
}