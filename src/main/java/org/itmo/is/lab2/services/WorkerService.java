package org.itmo.is.lab2.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;
import org.itmo.is.lab2.entities.*;
import org.itmo.is.lab2.entities.dtos.WorkerDto;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto.DeleteResult;
import org.itmo.is.lab2.entities.enums.Status;
import org.itmo.is.lab2.repositories.CoordinatesRepository;
import org.itmo.is.lab2.repositories.OrganizationRepository;
import org.itmo.is.lab2.repositories.PersonRepository;
import org.itmo.is.lab2.repositories.WorkerRepository;
import org.itmo.is.lab2.websockets.UpdateWebSocketEndpoint;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class WorkerService {

    public static final int MIN_SALARY = 10_000;
    public static final int MAX_SALARY = 10_000_000;
    public static final float MAX_RATING = 10.0f;

    @PersistenceUnit(unitName = "myAppPU")
    private EntityManagerFactory entityManagerFactory;

    @Inject
    private WorkerRepository workerRepository;

    @Inject
    private CoordinatesRepository coordinatesRepository;

    @Inject
    private OrganizationRepository organizationRepository;

    @Inject
    private PersonRepository personRepository;

    @Inject
    private OrganizationService organizationService;

    public Worker getWorkerById(Integer id) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            Optional<Worker> workerOpt = workerRepository.findById(em, id);
            if (workerOpt.isEmpty()) {
                return null;
            }
            Worker worker = workerOpt.get();
            if (worker.getCoordinates() != null) {
                worker.getCoordinates().getX();
            }
            if (worker.getPerson() != null) {
                worker.getPerson().getPassportID();
                if (worker.getPerson().getLocation() != null) {
                    worker.getPerson().getLocation().getX();
                }
            }
            if (worker.getOrganization() != null) {
                worker.getOrganization().getAnnualTurnover();
                if (worker.getOrganization().getOfficialAddress() != null) {
                    worker.getOrganization().getOfficialAddress().getStreet();
                    if (worker.getOrganization().getOfficialAddress().getTown() != null) {
                        worker.getOrganization().getOfficialAddress().getTown().getX();
                    }
                }
                if (worker.getOrganization().getPostalAddress() != null) {
                    worker.getOrganization().getPostalAddress().getStreet();
                    if (worker.getOrganization().getPostalAddress().getTown() != null) {
                        worker.getOrganization().getPostalAddress().getTown().getX();
                    }
                }
            }
            return worker;
        }
    }

    public List<WorkerDto> getWorkers(String filteredValue, String sortOrder, int page, int size) {
        boolean ascending = !"desc".equalsIgnoreCase(sortOrder);
        int safePage = Math.max(page, 0);
        int safeSize = size > 0 ? size : 10;
        int skip = safePage * safeSize;

        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return workerRepository.findAll(em, filteredValue, ascending, skip, safeSize)
                    .stream()
                    .map(worker -> new WorkerDto(
                            worker.getId(),
                            worker.getName(),
                            worker.getCoordinates().getId(),
                            worker.getCreationTime().toOffsetDateTime(),
                            worker.getOrganization() != null ? worker.getOrganization().getId() : null,
                            worker.getSalary(),
                            worker.getRating(),
                            worker.getStartDate().toOffsetDateTime(),
                            worker.getPosition(),
                            worker.getStatus(),
                            worker.getPerson().getId()
                    ))
                    .toList();
        }
    }

    public long countFilteredWorkers(String filteredValue) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return workerRepository.countAll(em, filteredValue);
        }
    }

    public double getAverageRating() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return workerRepository.getAverageRating(em);
        }
    }

    public long countByStatusLessThan(Status status) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return workerRepository.countByStatusLessThan(em, status);
        }
    }

    public List<Status> getDistinctStatuses() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return workerRepository.findDistinctStatuses(em);
        }
    }

    public Worker indexSalary(Integer id, int coefficient) {
        if (1 > coefficient) {
            throw new IllegalArgumentException("coefficient must be greater than 0");
        }

        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ").executeUpdate();

            Worker worker = workerRepository.findById(em, id)
                    .orElseThrow(() -> new IllegalArgumentException("worker with id=" + id + " not found"));

            if (worker.getStatus() == Status.FIRED || worker.getOrganization() == null) {
                throw new IllegalArgumentException("cannot index salary for fired worker or worker without organization");
            }

            long newSalary = (long) worker.getSalary() * coefficient;
            if (newSalary > MAX_SALARY) {
                throw new IllegalArgumentException("indexed salary exceeds maximum allowed (" + MAX_SALARY + ")");
            }

            worker.setSalary((int) newSalary);
            Worker updated = workerRepository.update(em, worker);

            em.getTransaction().commit();
            UpdateWebSocketEndpoint.broadcast("WORKER");
            return updated;
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("cannot index salary for worker with id=" + id, e);
        } finally {
            em.close();
        }
    }

    public Worker createWorker(WorkerDto dto) {
        validateWorkerDto(dto, false);

        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ").executeUpdate();

            Organization organization = organizationRepository.findById(em, dto.getOrganizationId())
                    .orElseThrow(() -> new IllegalArgumentException("organization with id=" + dto.getOrganizationId() + " not found"));

            Coordinates coordinates = coordinatesRepository.findById(em, dto.getCoordinatesId())
                    .orElseThrow(() -> new IllegalArgumentException("coordinates with id=" + dto.getCoordinatesId() + " not found"));

            Person person = personRepository.findById(em, dto.getPersonId())
                    .orElseThrow(() -> new IllegalArgumentException("person with id=" + dto.getPersonId() + " not found"));

            Worker worker = new Worker(
                    dto.getName().trim(),
                    coordinates,
                    organization,
                    dto.getSalary(),
                    dto.getRating(),
                    dto.getStartDate().toZonedDateTime(),
                    dto.getPosition(),
                    dto.getStatus(),
                    person
            );
            validateWorker(worker, true);

            Worker created = workerRepository.insert(em, worker);
            organizationService.incrementEmployeesCount(em, organization);

            em.getTransaction().commit();

            UpdateWebSocketEndpoint.broadcast("WORKER");
            UpdateWebSocketEndpoint.broadcast("ORGANIZATION");

            return created;
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("cannot create worker", e);
        } finally {
            em.close();
        }
    }

    public Worker updateWorker(WorkerDto dto) {
        validateWorkerDto(dto, true);

        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ").executeUpdate();

            Worker existingWorker = workerRepository.findById(em, dto.getId())
                    .orElseThrow(() -> new IllegalArgumentException("worker with id=" + dto.getId() + " not found"));

            if (existingWorker.getStatus() == Status.FIRED) {
                throw new IllegalArgumentException("fired worker cannot be edited");
            }
            if (existingWorker.getOrganization() == null) {
                throw new IllegalArgumentException("worker without organization cannot be edited");
            }

            Organization oldOrganization = existingWorker.getOrganization();
            Organization newOrganization = organizationRepository.findById(em, dto.getOrganizationId())
                    .orElseThrow(() -> new IllegalArgumentException("organization with id=" + dto.getOrganizationId() + " not found"));

            Coordinates coordinates = coordinatesRepository.findById(em, dto.getCoordinatesId())
                    .orElseThrow(() -> new IllegalArgumentException("coordinates with id=" + dto.getCoordinatesId() + " not found"));

            Person person = personRepository.findById(em, dto.getPersonId())
                    .orElseThrow(() -> new IllegalArgumentException("person with id=" + dto.getPersonId() + " not found"));

            existingWorker.setName(dto.getName().trim());
            existingWorker.setCoordinates(coordinates);
            existingWorker.setOrganization(newOrganization);
            existingWorker.setSalary(dto.getSalary());
            existingWorker.setRating(dto.getRating());
            existingWorker.setStartDate(dto.getStartDate().toZonedDateTime());
            existingWorker.setPosition(dto.getPosition());
            existingWorker.setStatus(dto.getStatus());
            existingWorker.setPerson(person);

            validateWorker(existingWorker, true);

            Worker updated = workerRepository.update(em, existingWorker);

            if (!oldOrganization.getId().equals(newOrganization.getId())) {
                organizationService.decrementEmployeesCount(em, oldOrganization);
                organizationService.incrementEmployeesCount(em, newOrganization);
            }

            em.getTransaction().commit();

            UpdateWebSocketEndpoint.broadcast("WORKER");
            UpdateWebSocketEndpoint.broadcast("ORGANIZATION");

            return updated;
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("cannot update worker", e);
        } finally {
            em.close();
        }
    }

    public void validateWorkerDto(WorkerDto dto, boolean isUpdate) {
        if (dto == null) {
            throw new IllegalArgumentException("worker data cannot be null");
        }
        if (isUpdate && dto.getId() == null) {
            throw new IllegalArgumentException("worker id cannot be null for update");
        }
        if (dto.getName() == null || dto.getName().isBlank()) {
            throw new IllegalArgumentException("worker name cannot be blank");
        }
        if (dto.getCoordinatesId() == null) {
            throw new IllegalArgumentException("coordinates id cannot be null");
        }
        if (dto.getPersonId() == null) {
            throw new IllegalArgumentException("person id cannot be null");
        }
        if (dto.getStartDate() == null) {
            throw new IllegalArgumentException("start date cannot be null");
        }
        if (dto.getStatus() == null) {
            throw new IllegalArgumentException("status cannot be null");
        }
        if (dto.getStatus() == Status.FIRED) {
            throw new IllegalArgumentException("cannot set status FIRED via create/update; use fire endpoint instead");
        }
        if (dto.getOrganizationId() == null) {
            throw new IllegalArgumentException("organization cannot be null when creating or updating worker");
        }
        if (MIN_SALARY > dto.getSalary() || dto.getSalary() > MAX_SALARY) {
            throw new IllegalArgumentException("salary must be between " + MIN_SALARY + " and " + MAX_SALARY);
        }
        if (Float.isNaN(dto.getRating()) || Float.isInfinite(dto.getRating()) || 0.0f >= dto.getRating() || dto.getRating() > MAX_RATING) {
            throw new IllegalArgumentException("rating must be greater than 0 and <= " + MAX_RATING);
        }
    }

    public void validateWorker(Worker worker, boolean requireActiveOrganization) {
        if (worker == null) {
            throw new IllegalArgumentException("worker cannot be null");
        }
        if (worker.getName() == null || worker.getName().isBlank()) {
            throw new IllegalArgumentException("worker name cannot be blank");
        }
        if (worker.getCoordinates() == null) {
            throw new IllegalArgumentException("coordinates cannot be null");
        }
        if (worker.getPerson() == null) {
            throw new IllegalArgumentException("person cannot be null");
        }
        if (worker.getStartDate() == null) {
            throw new IllegalArgumentException("start date cannot be null");
        }
        if (worker.getPerson().getBirthday() != null) {
            ZonedDateTime minAllowedStartDate = worker.getPerson().getBirthday().plusYears(PersonService.MIN_AGE_YEARS);
            if (worker.getStartDate().toInstant().isBefore(minAllowedStartDate.toInstant())) {
                throw new IllegalArgumentException("start date cannot be earlier than person's " + PersonService.MIN_AGE_YEARS + "th birthday");
            }
        }
        if (worker.getStatus() == null) {
            throw new IllegalArgumentException("status cannot be null");
        }
        if (requireActiveOrganization) {
            if (worker.getStatus() == Status.FIRED) {
                throw new IllegalArgumentException("active worker cannot have status FIRED");
            }
            if (worker.getOrganization() == null) {
                throw new IllegalArgumentException("active worker must have an organization");
            }
        }
        if (MIN_SALARY > worker.getSalary() || worker.getSalary() > MAX_SALARY) {
            throw new IllegalArgumentException("salary must be between " + MIN_SALARY + " and " + MAX_SALARY);
        }
        if (Float.isNaN(worker.getRating()) || Float.isInfinite(worker.getRating()) || 0.0f >= worker.getRating() || worker.getRating() > MAX_RATING) {
            throw new IllegalArgumentException("rating must be greater than 0 and <= " + MAX_RATING);
        }
    }

    public DeleteResult deleteWorker(Integer id) {
        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ").executeUpdate();

            Optional<Worker> workerOpt = workerRepository.findById(em, id);
            if (workerOpt.isEmpty()) {
                em.getTransaction().rollback();
                return DeleteResult.NOT_FOUND;
            }

            Organization organization = workerOpt.get().getOrganization();
            boolean deleted = workerRepository.deleteById(em, id);
            if (!deleted) {
                em.getTransaction().rollback();
                return DeleteResult.NOT_FOUND;
            }

            if (organization != null) {
                organizationService.decrementEmployeesCount(em, organization);
            }

            em.getTransaction().commit();

            UpdateWebSocketEndpoint.broadcast("WORKER");
            UpdateWebSocketEndpoint.broadcast("ORGANIZATION");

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
            throw new RuntimeException("cannot delete worker with id=" + id, e);
        } finally {
            em.close();
        }
    }

    public Worker fireWorker(Integer id) {
        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ").executeUpdate();

            Worker worker = workerRepository.findById(em, id)
                    .orElseThrow(() -> new IllegalArgumentException("worker with id=" + id + " not found"));

            if (worker.getStatus() == Status.FIRED && worker.getOrganization() == null) {
                em.getTransaction().commit();
                return worker;
            }

            Organization organization = worker.getOrganization();

            worker.setStatus(Status.FIRED);
            worker.setOrganization(null);

            Worker updated = workerRepository.update(em, worker);

            if (organization != null) {
                organizationService.decrementEmployeesCount(em, organization);
            }

            em.getTransaction().commit();

            UpdateWebSocketEndpoint.broadcast("WORKER");
            UpdateWebSocketEndpoint.broadcast("ORGANIZATION");

            return updated;
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("cannot fire worker with id=" + id, e);
        } finally {
            em.close();
        }
    }

    public void updateWorkerCoordinates(EntityManager em, Integer workerId, Integer newCoordinatesId) {
        Worker worker = workerRepository.findById(em, workerId)
                .orElseThrow(() -> new IllegalArgumentException("worker with id=" + workerId + " not found"));

        Coordinates newCoordinates = coordinatesRepository.findById(em, newCoordinatesId)
                .orElseThrow(() -> new IllegalArgumentException("coordinates with id=" + newCoordinatesId + " not found"));

        worker.setCoordinates(newCoordinates);
        workerRepository.update(em, worker);
    }

    public void updateWorkerOrganization(EntityManager em, Integer workerId, Integer newOrganizationId) {
        Worker worker = workerRepository.findById(em, workerId)
                .orElseThrow(() -> new IllegalArgumentException("worker with id=" + workerId + " not found"));

        Organization newOrg = null;
        if (newOrganizationId != null) {
            newOrg = organizationRepository.findById(em, newOrganizationId)
                    .orElseThrow(() -> new IllegalArgumentException("organization with id=" + newOrganizationId + " not found"));
        }

        worker.setOrganization(newOrg);
        workerRepository.update(em, worker);

        if (newOrg != null) {
            organizationService.incrementEmployeesCount(em, newOrg);
        }
    }

    public void updateWorkerPerson(EntityManager em, Integer workerId, Integer newPersonId) {
        if (newPersonId == null) {
            throw new IllegalArgumentException("person cannot be null for worker");
        }

        Worker worker = workerRepository.findById(em, workerId)
                .orElseThrow(() -> new IllegalArgumentException("worker with id=" + workerId + " not found"));

        Person newPerson = personRepository.findById(em, newPersonId)
                .orElseThrow(() -> new IllegalArgumentException("person with id=" + newPersonId + " not found"));

        if (worker.getStartDate() != null && newPerson.getBirthday() != null) {
            ZonedDateTime minAllowedStartDate = newPerson.getBirthday().plusYears(PersonService.MIN_AGE_YEARS);
            if (worker.getStartDate().toInstant().isBefore(minAllowedStartDate.toInstant())) {
                throw new IllegalArgumentException("worker start date cannot be earlier than replacement person's " + PersonService.MIN_AGE_YEARS + "th birthday");
            }
        }

        worker.setPerson(newPerson);
        workerRepository.update(em, worker);
    }
}