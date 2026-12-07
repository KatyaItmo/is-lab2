package org.itmo.is.lab2.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;
import org.itmo.is.lab2.entities.Location;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto.DeleteResult;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto.EntityType;
import org.itmo.is.lab2.repositories.AddressRepository;
import org.itmo.is.lab2.repositories.LocationRepository;
import org.itmo.is.lab2.repositories.PersonRepository;
import org.itmo.is.lab2.websockets.UpdateWebSocketEndpoint;

import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class LocationService {

    @PersistenceUnit(unitName = "myAppPU")
    private EntityManagerFactory entityManagerFactory;

    @Inject
    private LocationRepository locationRepository;

    @Inject
    private AddressRepository addressRepository;

    @Inject
    private PersonRepository personRepository;

    @Inject
    private AddressService addressService;

    @Inject
    private PersonService personService;

    public Location createLocation(Location location) {
        validateLocation(location);

        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            Location newLocation = locationRepository.insert(em, location);
            em.getTransaction().commit();

            UpdateWebSocketEndpoint.broadcast("LOCATION");
            return newLocation;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("cannot create location", e);
        } finally {
            em.close();
        }
    }

    public void validateLocation(Location location) {
        if (location == null) {
            throw new IllegalArgumentException("location cannot be null");
        }
        if (location.getX() == null) {
            throw new IllegalArgumentException("location x cannot be null");
        }
        if (location.getY() == null) {
            throw new IllegalArgumentException("location y cannot be null");
        }
        if (location.getZ() == null) {
            throw new IllegalArgumentException("location z cannot be null");
        }
    }

    public List<Location> getAllLocations() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return locationRepository.findAll(em);
        }
    }

    public List<Location> getAllLocations(int offset, int limit) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return locationRepository.findAll(em, offset, limit);
        }
    }

    private DeleteResult deleteLocationInTx(EntityManager em, Integer id) {
        long addressesCount = addressRepository.countByLocationId(em, id);
        long personsCount = personRepository.countByLocationId(em, id);

        if (addressesCount > 0 || personsCount > 0) {
            return DeleteResult.IN_USE;
        }

        boolean deleted = locationRepository.deleteById(em, id);
        return deleted ? DeleteResult.DELETED : DeleteResult.NOT_FOUND;
    }

    public List<DependencyReferenceDto> getDependencies(Integer locationId) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            List<DependencyReferenceDto> dependencies = new ArrayList<>();

            addressRepository.findIdsByLocationId(em, locationId)
                    .forEach(addressId -> dependencies.add(new DependencyReferenceDto(EntityType.ADDRESS, addressId)));

            personRepository.findIdsByLocationId(em, locationId)
                    .forEach(personId -> dependencies.add(new DependencyReferenceDto(EntityType.PERSON, personId)));

            return dependencies;
        }
    }

    public List<Location> getAllLocationsExceptId(Integer excludedId) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return locationRepository.findAllExceptId(em, excludedId);
        }
    }

    public List<Location> getAllLocationsExceptId(Integer excludedId, int offset, int limit) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return locationRepository.findAllExceptId(em, excludedId, offset, limit);
        }
    }

    public DeleteResult deleteLocation(Integer id) {
        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            DeleteResult result = deleteLocationInTx(em, id);
            em.getTransaction().commit();

            if (result == DeleteResult.DELETED) {
                UpdateWebSocketEndpoint.broadcast("LOCATION");
            }
            return result;
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("cannot delete location with id=" + id, e);
        } finally {
            em.close();
        }
    }

    public DeleteResult reassignAndDelete(Integer locationId, List<DependencyReferenceDto> updates) {
        EntityManager em = entityManagerFactory.createEntityManager();
        boolean addressesUpdated = false;
        boolean personsUpdated = false;
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            if (updates != null && !updates.isEmpty()) {
                for (DependencyReferenceDto item : updates) {
                    if (item.getReplacementId() != null && item.getReplacementId().equals(locationId)) {
                        throw new IllegalArgumentException("replacement location (town) cannot be equal to deleted");
                    }

                    if (item.getEntityType() == EntityType.ADDRESS) {
                        addressService.updateAddressLocation(em, item.getEntityId(), item.getReplacementId());
                        addressesUpdated = true;
                    } else if (item.getEntityType() == EntityType.PERSON) {
                        if (item.getReplacementId() == null) {
                            throw new IllegalArgumentException("replacement location cannot be null for person");
                        }
                        personService.updatePersonLocation(em, item.getEntityId(), item.getReplacementId());
                        personsUpdated = true;
                    }
                }
            }

            DeleteResult result = deleteLocationInTx(em, locationId);
            if (result != DeleteResult.DELETED) {
                em.getTransaction().rollback();
                return result;
            }

            em.getTransaction().commit();

            if (addressesUpdated) {
                UpdateWebSocketEndpoint.broadcast("ADDRESS");
            }
            if (personsUpdated) {
                UpdateWebSocketEndpoint.broadcast("PERSON");
            }
            UpdateWebSocketEndpoint.broadcast("LOCATION");

            return DeleteResult.DELETED;
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("cannot reassign and delete location with id=" + locationId, e);
        } finally {
            em.close();
        }
    }

    public long countAllLocations() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return locationRepository.countAll(em);
        }
    }
}
