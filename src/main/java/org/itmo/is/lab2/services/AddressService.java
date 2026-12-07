package org.itmo.is.lab2.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;
import org.itmo.is.lab2.entities.Address;
import org.itmo.is.lab2.entities.Location;
import org.itmo.is.lab2.entities.dtos.AddressDto;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto.DeleteResult;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto.EntityType;
import org.itmo.is.lab2.repositories.AddressRepository;
import org.itmo.is.lab2.repositories.LocationRepository;
import org.itmo.is.lab2.repositories.OrganizationRepository;
import org.itmo.is.lab2.websockets.UpdateWebSocketEndpoint;

import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class AddressService {

    @PersistenceUnit(unitName = "myAppPU")
    private EntityManagerFactory entityManagerFactory;

    @Inject
    private AddressRepository addressRepository;

    @Inject
    private LocationRepository locationRepository;

    @Inject
    private OrganizationRepository organizationRepository;

    @Inject
    private OrganizationService organizationService;

    public Address createAddress(AddressDto dto) {
        validateAddressDto(dto, false);

        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ").executeUpdate();

            Location town = null;
            if (dto.getTownId() != null) {
                town = locationRepository.findById(em, dto.getTownId())
                        .orElseThrow(() -> new IllegalArgumentException("location with id=" + dto.getTownId() + " not found"));
            }

            Address address = new Address(dto.getStreet().trim(), town);
            validateAddress(address);

            Address newAddress = addressRepository.insert(em, address);
            em.getTransaction().commit();

            UpdateWebSocketEndpoint.broadcast("ADDRESS");
            return newAddress;
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("cannot create address", e);
        } finally {
            em.close();
        }
    }

    public Address updateAddress(AddressDto dto) {
        validateAddressDto(dto, true);

        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ").executeUpdate();

            Address existing = addressRepository.findById(em, dto.getId())
                    .orElseThrow(() -> new IllegalArgumentException("address with id=" + dto.getId() + " not found"));

            Location town = null;
            if (dto.getTownId() != null) {
                town = locationRepository.findById(em, dto.getTownId())
                        .orElseThrow(() -> new IllegalArgumentException("location with id=" + dto.getTownId() + " not found"));
            }

            existing.setStreet(dto.getStreet().trim());
            existing.setTown(town);
            validateAddress(existing);

            Address updatedAddress = addressRepository.update(em, existing);
            em.getTransaction().commit();

            UpdateWebSocketEndpoint.broadcast("ADDRESS");
            return updatedAddress;
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("cannot update address", e);
        } finally {
            em.close();
        }
    }

    public void validateAddressDto(AddressDto dto, boolean isUpdate) {
        if (dto == null) {
            throw new IllegalArgumentException("address data cannot be null");
        }
        if (isUpdate && dto.getId() == null) {
            throw new IllegalArgumentException("address id cannot be null for update");
        }
        if (dto.getStreet() == null || dto.getStreet().isBlank()) {
            throw new IllegalArgumentException("street cannot be blank");
        }
    }

    public void validateAddress(Address address) {
        if (address == null) {
            throw new IllegalArgumentException("address cannot be null");
        }
        if (address.getStreet() == null || address.getStreet().isBlank()) {
            throw new IllegalArgumentException("street cannot be blank");
        }
    }

    public List<AddressDto> getAllAddresses() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return addressRepository.findAll(em)
                    .stream()
                    .map(this::toDto)
                    .toList();
        }
    }

    public List<AddressDto> getAllAddresses(int offset, int limit) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return addressRepository.findAll(em, offset, limit)
                    .stream()
                    .map(this::toDto)
                    .toList();
        }
    }

    private DeleteResult deleteAddressInTx(EntityManager em, Integer id) {
        long organizationsCount = organizationRepository.countByAddressId(em, id);
        if (organizationsCount > 0) {
            return DeleteResult.IN_USE;
        }

        boolean deleted = addressRepository.deleteById(em, id);
        return deleted ? DeleteResult.DELETED : DeleteResult.NOT_FOUND;
    }

    public void updateAddressLocation(EntityManager em, Integer addressId, Integer newLocationId) {
        Address address = addressRepository.findById(em, addressId)
                .orElseThrow(() -> new IllegalArgumentException("address with id=" + addressId + " not found"));

        Location newTown = newLocationId != null
                ? locationRepository.findById(em, newLocationId)
                  .orElseThrow(() -> new IllegalArgumentException("location with id=" + newLocationId + " not found"))
                : null;

        address.setTown(newTown);
        addressRepository.update(em, address);
    }

    public List<DependencyReferenceDto> getDependencies(Integer addressId) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            List<DependencyReferenceDto> dependencies = new ArrayList<>();

            organizationRepository.findIdsByOfficialAddressId(em, addressId)
                    .forEach(orgId -> dependencies.add(new DependencyReferenceDto(EntityType.ORGANIZATION_OFFICIAL_ADDRESS, orgId)));

            organizationRepository.findIdsByPostalAddressId(em, addressId)
                    .forEach(orgId -> dependencies.add(new DependencyReferenceDto(EntityType.ORGANIZATION_POSTAL_ADDRESS, orgId)));

            return dependencies;
        }
    }

    public List<AddressDto> getAllAddressesExceptId(Integer excludedId) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return addressRepository.findAllExceptId(em, excludedId)
                    .stream()
                    .map(this::toDto)
                    .toList();
        }
    }

    public List<AddressDto> getAllAddressesExceptId(Integer excludedId, int offset, int limit) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return addressRepository.findAllExceptId(em, excludedId, offset, limit)
                    .stream()
                    .map(this::toDto)
                    .toList();
        }
    }

    public DeleteResult deleteAddress(Integer id) {
        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            DeleteResult result = deleteAddressInTx(em, id);
            em.getTransaction().commit();

            if (result == DeleteResult.DELETED) {
                UpdateWebSocketEndpoint.broadcast("ADDRESS");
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
            throw new RuntimeException("cannot delete address with id=" + id, e);
        } finally {
            em.close();
        }
    }

    public DeleteResult reassignAndDelete(Integer addressId, List<DependencyReferenceDto> updates) {
        EntityManager em = entityManagerFactory.createEntityManager();
        boolean organizationsUpdated = false;
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            if (updates != null && !updates.isEmpty()) {
                for (DependencyReferenceDto item : updates) {
                    if (item.getReplacementId() != null && item.getReplacementId().equals(addressId)) {
                        throw new IllegalArgumentException("replacement address cannot be equal to deleted");
                    }

                    if (item.getEntityType() == EntityType.ORGANIZATION_OFFICIAL_ADDRESS) {
                        organizationService.updateOrganizationOfficialAddress(em, item.getEntityId(), item.getReplacementId());
                        organizationsUpdated = true;
                    } else if (item.getEntityType() == EntityType.ORGANIZATION_POSTAL_ADDRESS) {
                        if (item.getReplacementId() == null) {
                            throw new IllegalArgumentException("replacement address cannot be null for organization postal address");
                        }
                        organizationService.updateOrganizationPostalAddress(em, item.getEntityId(), item.getReplacementId());
                        organizationsUpdated = true;
                    }
                }
            }

            DeleteResult result = deleteAddressInTx(em, addressId);
            if (result != DeleteResult.DELETED) {
                em.getTransaction().rollback();
                return result;
            }

            em.getTransaction().commit();

            if (organizationsUpdated) {
                UpdateWebSocketEndpoint.broadcast("ORGANIZATION");
            }
            UpdateWebSocketEndpoint.broadcast("ADDRESS");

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
            throw new RuntimeException("cannot reassign and delete address with id=" + addressId, e);
        } finally {
            em.close();
        }
    }

    private AddressDto toDto(Address address) {
        return new AddressDto(
                address.getId(),
                address.getStreet(),
                address.getTown() != null ? address.getTown().getId() : null
        );
    }

    public long countAllAddresses() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return addressRepository.countAll(em);
        }
    }
}