package org.itmo.is.lab2.controllers;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.itmo.is.lab2.entities.Person;
import org.itmo.is.lab2.entities.dtos.PersonDto;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto.DeleteResult;
import org.itmo.is.lab2.services.PersonService;

import java.util.List;

@Path("/person")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
public class PersonController {

    @Inject
    private PersonService personService;

    @POST
    public Response createPerson(@Valid PersonDto.Full dto) {
        Person created = personService.createPerson(dto);
        return Response.status(Response.Status.CREATED)
                .entity("created person with id=" + created.getId())
                .build();
    }

    @GET
    public Response getAllPersons(
            @QueryParam("full") @DefaultValue("false") boolean full,
            @QueryParam("offset") Integer offset,
            @QueryParam("limit") Integer limit
    ) {
        long totalCount = personService.countAllPersons();
        if (full) {
            List<PersonDto.Full> fullList = (offset != null && limit != null)
                    ? personService.getAllPersonsFull(offset, limit)
                    : personService.getAllPersonsFull();
            return Response.ok(fullList)
                    .header("total-count", totalCount)
                    .build();
        }
        List<PersonDto.Short> personList = (offset != null && limit != null)
                ? personService.getAllPersons(offset, limit)
                : personService.getAllPersons();
        return Response.ok(personList)
                .header("total-count", totalCount)
                .build();
    }

    @DELETE
    @Path("/{id}")
    public Response deletePerson(@PathParam("id") Integer id) {
        DeleteResult result = personService.deletePerson(id);

        return switch (result) {
            case DELETED -> Response.ok().build();
            case NOT_FOUND -> Response.status(Response.Status.NOT_FOUND).build();
            case IN_USE -> Response.status(Response.Status.CONFLICT).build();
        };
    }

    @PUT
    public Response updatePerson(@Valid PersonDto.Full dto) {
        Person updated = personService.updatePerson(dto);
        return Response.ok("updated person with id=" + updated.getId()).build();
    }

    @GET
    @Path("/{id}")
    public Response getPersonById(@PathParam("id") Integer id) {
        PersonDto.Full person = personService.getPersonById(id);
        if (person == null) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity("person with id=" + id + " not found")
                    .build();
        }
        return Response.ok(person).build();
    }

    @GET
    @Path("/{id}/dependencies")
    public Response getPersonDependencies(@PathParam("id") Integer id) {
        List<DependencyReferenceDto> dependencies = personService.getDependencies(id);
        return Response.ok(dependencies).build();
    }

    @GET
    @Path("/except/{id}")
    public Response getAllPersonsExcept(
            @PathParam("id") Integer id,
            @QueryParam("offset") Integer offset,
            @QueryParam("limit") Integer limit
    ) {
        List<PersonDto.Short> available = (offset != null && limit != null)
                ? personService.getAllPersonsExceptId(id, offset, limit)
                : personService.getAllPersonsExceptId(id);
        return Response.ok(available).build();
    }

    @POST
    @Path("/{id}/reassign-delete")
    public Response reassignAndDeletePerson(@PathParam("id") Integer id, List<DependencyReferenceDto> updates) {
        DeleteResult result = personService.reassignAndDelete(id, updates);

        return switch (result) {
            case DELETED -> Response.ok().build();
            case NOT_FOUND -> Response.status(Response.Status.NOT_FOUND).build();
            case IN_USE -> Response.status(Response.Status.CONFLICT).build();
        };
    }
}