package org.itmo.is.lab2.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;
import org.itmo.is.lab2.entities.Coordinates;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto.DeleteResult;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto.EntityType;
import org.itmo.is.lab2.repositories.CoordinatesRepository;
import org.itmo.is.lab2.repositories.WorkerRepository;
import org.itmo.is.lab2.websockets.UpdateWebSocketEndpoint;

import java.util.List;

@ApplicationScoped
public class CoordinatesService {

    @PersistenceUnit(unitName = "myAppPU")
    private EntityManagerFactory entityManagerFactory;

    @Inject
    private CoordinatesRepository coordinatesRepository;

    @Inject
    private WorkerRepository workerRepository;

    @Inject
    private WorkerService workerService;

    public Coordinates createCoordinates(Coordinates coordinates) {
        validateCoordinates(coordinates);

        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            if (coordinatesRepository.existsByXAndY(em, coordinates.getX(), coordinates.getY())) {
                throw new IllegalArgumentException("coordinates with x=" + coordinates.getX() + " and y=" + coordinates.getY() + " already exist");
            }

            Coordinates newCoordinates = coordinatesRepository.insert(em, coordinates);
            em.getTransaction().commit();

            UpdateWebSocketEndpoint.broadcast("COORDINATES");
            return newCoordinates;
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("failed to create coordinates", e);
        } finally {
            em.close();
        }
    }


    public void validateCoordinates(Coordinates coordinates) {
        if (coordinates == null) {
            throw new IllegalArgumentException("coordinates cannot be null");
        }
        if (coordinates.getX() == null || coordinates.getX().isNaN() || coordinates.getX().isInfinite()) {
            throw new IllegalArgumentException("coordinates x must be a valid number");
        }
    }

    public List<Coordinates> getAllCoordinates() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return coordinatesRepository.findAll(em);
        }
    }

    public List<Coordinates> getAllCoordinates(int offset, int limit) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return coordinatesRepository.findAll(em, offset, limit);
        }
    }

    private DeleteResult deleteCoordinatesInTx(EntityManager em, Integer id) {
        long workersCount = workerRepository.countByCoordinatesId(em, id);
        if (workersCount > 0) {
            return DeleteResult.IN_USE;
        }

        boolean deleted = coordinatesRepository.deleteById(em, id);
        return deleted ? DeleteResult.DELETED : DeleteResult.NOT_FOUND;
    }

    public List<DependencyReferenceDto> getDependencies(Integer coordinatesId) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return workerRepository.findIdsByCoordinatesId(em, coordinatesId)
                    .stream()
                    .map(workerId -> new DependencyReferenceDto(EntityType.WORKER, workerId))
                    .toList();
        }
    }

    public List<Coordinates> getAllCoordinatesExceptId(Integer excludedId) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return coordinatesRepository.findAllExceptId(em, excludedId);
        }
    }

    public List<Coordinates> getAllCoordinatesExceptId(Integer excludedId, int offset, int limit) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return coordinatesRepository.findAllExceptId(em, excludedId, offset, limit);
        }
    }

    public DeleteResult deleteCoordinates(Integer id) {
        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            DeleteResult result = deleteCoordinatesInTx(em, id);
            em.getTransaction().commit();

            if (result == DeleteResult.DELETED) {
                UpdateWebSocketEndpoint.broadcast("COORDINATES");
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
            throw new RuntimeException("cannot delete coordinates with id=" + id, e);
        } finally {
            em.close();
        }
    }

    public DeleteResult reassignAndDelete(Integer coordinatesId, List<DependencyReferenceDto> updates) {
        EntityManager em = entityManagerFactory.createEntityManager();
        boolean workersUpdated = false;
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            if (updates != null && !updates.isEmpty()) {
                for (DependencyReferenceDto item : updates) {
                    if (item.getReplacementId() == null) {
                        throw new IllegalArgumentException("replacement coordinates cannot be null");
                    }
                    if (item.getReplacementId().equals(coordinatesId)) {
                        throw new IllegalArgumentException("replacement coordinates cannot be equal to deleted");
                    }

                    if (item.getEntityType() == EntityType.WORKER) {
                        workerService.updateWorkerCoordinates(em, item.getEntityId(), item.getReplacementId());
                        workersUpdated = true;
                    }
                }
            }

            DeleteResult result = deleteCoordinatesInTx(em, coordinatesId);
            if (result != DeleteResult.DELETED) {
                em.getTransaction().rollback();
                return result;
            }

            em.getTransaction().commit();

            if (workersUpdated) {
                UpdateWebSocketEndpoint.broadcast("WORKER");
            }
            UpdateWebSocketEndpoint.broadcast("COORDINATES");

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
            throw new RuntimeException("cannot reassign and delete coordinates with id=" + coordinatesId, e);
        } finally {
            em.close();
        }
    }

    public long countAllCoordinates() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return coordinatesRepository.countAll(em);
        }
    }
}