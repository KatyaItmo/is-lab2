package org.itmo.is.lab2.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;
import org.itmo.is.lab2.entities.Address;
import org.itmo.is.lab2.entities.Organization;
import org.itmo.is.lab2.entities.dtos.OrganizationDto;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto.DeleteResult;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto.EntityType;
import org.itmo.is.lab2.repositories.AddressRepository;
import org.itmo.is.lab2.repositories.OrganizationRepository;
import org.itmo.is.lab2.repositories.WorkerRepository;
import org.itmo.is.lab2.websockets.UpdateWebSocketEndpoint;

import java.util.List;

@ApplicationScoped
public class OrganizationService {

    public static final long MIN_TURNOVER = 100_000L;
    public static final long MAX_TURNOVER = 100_000_000_000L;
    public static final long MIN_RATING = 1L;
    public static final long MAX_RATING = 10L;

    @PersistenceUnit(unitName = "myAppPU")
    private EntityManagerFactory entityManagerFactory;

    @Inject
    private OrganizationRepository organizationRepository;

    @Inject
    private AddressRepository addressRepository;

    @Inject
    private WorkerRepository workerRepository;

    @Inject
    private WorkerService workerService;

    public Organization createOrganization(OrganizationDto.Full dto) {
        validateOrganizationDto(dto, false);

        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ").executeUpdate();

            Address officialAddress = null;
            if (dto.getOfficialAddressId() != null) {
                officialAddress = addressRepository.findById(em, dto.getOfficialAddressId())
                        .orElseThrow(() -> new IllegalArgumentException("official address with id=" + dto.getOfficialAddressId() + " not found"));
            }

            Address postalAddress = addressRepository.findById(em, dto.getPostalAddressId())
                    .orElseThrow(() -> new IllegalArgumentException("postal address with id=" + dto.getPostalAddressId() + " not found"));

            Organization organization = new Organization(
                    officialAddress,
                    dto.getAnnualTurnover(),
                    null,
                    dto.getRating(),
                    dto.getType(),
                    postalAddress
            );
            validateOrganization(organization);

            Organization newOrganization = organizationRepository.insert(em, organization);
            em.getTransaction().commit();

            UpdateWebSocketEndpoint.broadcast("ORGANIZATION");
            return newOrganization;
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("cannot create organization", e);
        } finally {
            em.close();
        }
    }

    public Organization updateOrganization(OrganizationDto.Full dto) {
        validateOrganizationDto(dto, true);

        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ").executeUpdate();

            Organization existing = organizationRepository.findById(em, dto.getId())
                    .orElseThrow(() -> new IllegalArgumentException("organization with id=" + dto.getId() + " not found"));

            Address officialAddress = null;
            if (dto.getOfficialAddressId() != null) {
                officialAddress = addressRepository.findById(em, dto.getOfficialAddressId())
                        .orElseThrow(() -> new IllegalArgumentException("official address with id=" + dto.getOfficialAddressId() + " not found"));
            }

            Address postalAddress = addressRepository.findById(em, dto.getPostalAddressId())
                    .orElseThrow(() -> new IllegalArgumentException("postal address with id=" + dto.getPostalAddressId() + " not found"));

            existing.setOfficialAddress(officialAddress);
            existing.setAnnualTurnover(dto.getAnnualTurnover());
            existing.setRating(dto.getRating());
            existing.setType(dto.getType());
            existing.setPostalAddress(postalAddress);

            validateOrganization(existing);

            Organization updatedOrganization = organizationRepository.update(em, existing);
            em.getTransaction().commit();

            UpdateWebSocketEndpoint.broadcast("ORGANIZATION");
            return updatedOrganization;
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("cannot update organization", e);
        } finally {
            em.close();
        }
    }

    public void validateOrganizationDto(OrganizationDto.Full dto, boolean isUpdate) {
        if (dto == null) {
            throw new IllegalArgumentException("organization data cannot be null");
        }
        if (isUpdate && dto.getId() == null) {
            throw new IllegalArgumentException("organization id cannot be null for update");
        }
        if (dto.getAnnualTurnover() < MIN_TURNOVER || dto.getAnnualTurnover() > MAX_TURNOVER) {
            throw new IllegalArgumentException("annual turnover must be between " + MIN_TURNOVER + " and " + MAX_TURNOVER);
        }
        if (dto.getRating() == null || dto.getRating() < MIN_RATING || dto.getRating() > MAX_RATING) {
            throw new IllegalArgumentException("organization rating must be between " + MIN_RATING + " and " + MAX_RATING);
        }
        if (dto.getPostalAddressId() == null) {
            throw new IllegalArgumentException("postal address id cannot be null");
        }
    }

    public void validateOrganization(Organization org) {
        if (org == null) {
            throw new IllegalArgumentException("organization cannot be null");
        }
        if (org.getAnnualTurnover() < MIN_TURNOVER || org.getAnnualTurnover() > MAX_TURNOVER) {
            throw new IllegalArgumentException("annual turnover must be between " + MIN_TURNOVER + " and " + MAX_TURNOVER);
        }
        if (org.getEmployeesCount() != null && org.getEmployeesCount() < 1) {
            throw new IllegalArgumentException("employees count must be null or >= 1");
        }
        if (org.getRating() == null || org.getRating() < MIN_RATING || org.getRating() > MAX_RATING) {
            throw new IllegalArgumentException("organization rating must be between " + MIN_RATING + " and " + MAX_RATING);
        }
        if (org.getPostalAddress() == null) {
            throw new IllegalArgumentException("postal address cannot be null");
        }
    }

    public void incrementEmployeesCount(EntityManager em, Organization organization) {
        if (organization == null) {
            return;
        }
        Integer current = organization.getEmployeesCount();
        organization.setEmployeesCount(current == null ? 1 : current + 1);
        organizationRepository.update(em, organization);
    }

    public void decrementEmployeesCount(EntityManager em, Organization organization) {
        if (organization == null) {
            return;
        }
        Integer current = organization.getEmployeesCount();
        if (current == null || current <= 1) {
            organization.setEmployeesCount(null);
        } else {
            organization.setEmployeesCount(current - 1);
        }
        organizationRepository.update(em, organization);
    }

    public List<OrganizationDto.Short> getAllOrganizations() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return organizationRepository.findAll(em)
                    .stream()
                    .map(this::toShortDto)
                    .toList();
        }
    }

    public List<OrganizationDto.Short> getAllOrganizations(int offset, int limit) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return organizationRepository.findAll(em, offset, limit)
                    .stream()
                    .map(this::toShortDto)
                    .toList();
        }
    }

    public OrganizationDto.Full getOrganizationById(Integer id) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return organizationRepository.findById(em, id)
                    .map(this::toFullDto)
                    .orElse(null);
        }
    }

    public double getAverageRating() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return organizationRepository.getAverageRating(em);
        }
    }

    private DeleteResult deleteOrganizationInTx(EntityManager em, Integer id) {
        long workersCount = workerRepository.countByOrganizationId(em, id);
        if (workersCount > 0) {
            return DeleteResult.IN_USE;
        }

        boolean deleted = organizationRepository.deleteById(em, id);
        return deleted ? DeleteResult.DELETED : DeleteResult.NOT_FOUND;
    }

    public void updateOrganizationOfficialAddress(EntityManager em, Integer organizationId, Integer newAddressId) {
        Organization organization = organizationRepository.findById(em, organizationId)
                .orElseThrow(() -> new IllegalArgumentException("organization with id=" + organizationId + " not found"));

        Address newAddress = newAddressId != null
                ? addressRepository.findById(em, newAddressId)
                  .orElseThrow(() -> new IllegalArgumentException("address with id=" + newAddressId + " not found"))
                : null;

        organization.setOfficialAddress(newAddress);
        organizationRepository.update(em, organization);
    }

    public void updateOrganizationPostalAddress(EntityManager em, Integer organizationId, Integer newAddressId) {
        if (newAddressId == null) {
            throw new IllegalArgumentException("postal address cannot be null for organization");
        }

        Organization organization = organizationRepository.findById(em, organizationId)
                .orElseThrow(() -> new IllegalArgumentException("organization with id=" + organizationId + " not found"));

        Address newAddress = addressRepository.findById(em, newAddressId)
                .orElseThrow(() -> new IllegalArgumentException("address with id=" + newAddressId + " not found"));

        organization.setPostalAddress(newAddress);
        organizationRepository.update(em, organization);
    }

    public List<DependencyReferenceDto> getDependencies(Integer organizationId) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return workerRepository.findIdsByOrganizationId(em, organizationId)
                    .stream()
                    .map(workerId -> new DependencyReferenceDto(EntityType.WORKER, workerId))
                    .toList();
        }
    }

    public List<OrganizationDto.Short> getAllOrganizationsExceptId(Integer excludedId) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return organizationRepository.findAllExceptId(em, excludedId)
                    .stream()
                    .map(this::toShortDto)
                    .toList();
        }
    }

    public List<OrganizationDto.Short> getAllOrganizationsExceptId(Integer excludedId, int offset, int limit) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return organizationRepository.findAllExceptId(em, excludedId, offset, limit)
                    .stream()
                    .map(this::toShortDto)
                    .toList();
        }
    }

    public DeleteResult deleteOrganization(Integer id) {
        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            DeleteResult result = deleteOrganizationInTx(em, id);
            em.getTransaction().commit();

            if (result == DeleteResult.DELETED) {
                UpdateWebSocketEndpoint.broadcast("ORGANIZATION");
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
            throw new RuntimeException("cannot delete organization with id=" + id, e);
        } finally {
            em.close();
        }
    }

    public DeleteResult reassignAndDelete(Integer organizationId, List<DependencyReferenceDto> updates) {
        EntityManager em = entityManagerFactory.createEntityManager();
        boolean workersUpdated = false;
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            if (updates != null && !updates.isEmpty()) {
                for (DependencyReferenceDto item : updates) {
                    if (item.getReplacementId() != null && item.getReplacementId().equals(organizationId)) {
                        throw new IllegalArgumentException("replacement organization cannot be equal to deleted");
                    }

                    if (item.getEntityType() == EntityType.WORKER) {
                        workerService.updateWorkerOrganization(em, item.getEntityId(), item.getReplacementId());
                        workersUpdated = true;
                    }
                }
            }

            DeleteResult result = deleteOrganizationInTx(em, organizationId);
            if (result != DeleteResult.DELETED) {
                em.getTransaction().rollback();
                return result;
            }

            em.getTransaction().commit();

            if (workersUpdated) {
                UpdateWebSocketEndpoint.broadcast("WORKER");
            }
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
            throw new RuntimeException("cannot reassign and delete organization with id=" + organizationId, e);
        } finally {
            em.close();
        }
    }

    private OrganizationDto.Short toShortDto(Organization org) {
        return new OrganizationDto.Short(
                org.getId(),
                org.getType(),
                org.getAnnualTurnover()
        );
    }

    private OrganizationDto.Full toFullDto(Organization org) {
        return new OrganizationDto.Full(
                org.getId(),
                org.getOfficialAddress() != null ? org.getOfficialAddress().getId() : null,
                org.getAnnualTurnover(),
                org.getEmployeesCount(),
                org.getRating(),
                org.getType(),
                org.getPostalAddress() != null ? org.getPostalAddress().getId() : null
        );
    }

    public List<OrganizationDto.Full> getAllOrganizationsFull() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return organizationRepository.findAll(em)
                    .stream()
                    .map(this::toFullDto)
                    .toList();
        }
    }

    public List<OrganizationDto.Full> getAllOrganizationsFull(int offset, int limit) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return organizationRepository.findAll(em, offset, limit)
                    .stream()
                    .map(this::toFullDto)
                    .toList();
        }
    }

    public long countAllOrganizations() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return organizationRepository.countAll(em);
        }
    }
}