package org.itmo.is.lab2.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;
import org.itmo.is.lab2.entities.Location;
import org.itmo.is.lab2.entities.Person;
import org.itmo.is.lab2.entities.dtos.PersonDto;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto.DeleteResult;
import org.itmo.is.lab2.entities.dtos.delete.DependencyReferenceDto.EntityType;
import org.itmo.is.lab2.repositories.LocationRepository;
import org.itmo.is.lab2.repositories.PersonRepository;
import org.itmo.is.lab2.repositories.WorkerRepository;
import org.itmo.is.lab2.websockets.UpdateWebSocketEndpoint;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.regex.Pattern;

@ApplicationScoped
public class PersonService {

    public static final int MIN_AGE_YEARS = 18;
    public static final int MAX_AGE_YEARS = 100;
    public static final int MIN_HEIGHT = 50;
    public static final int MAX_HEIGHT = 250;
    private static final Pattern PASSPORT_PATTERN = Pattern.compile("^[A-Za-z0-9-]{8,20}$");

    @PersistenceUnit(unitName = "myAppPU")
    private EntityManagerFactory entityManagerFactory;

    @Inject
    private PersonRepository personRepository;

    @Inject
    private LocationRepository locationRepository;

    @Inject
    private WorkerRepository workerRepository;

    @Inject
    private WorkerService workerService;

    public Person createPerson(PersonDto.Full dto) {
        validatePersonDto(dto, false);

        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            String passportId = dto.getPassportId().trim();
            if (personRepository.existsByPassportID(em, passportId)) {
                throw new IllegalArgumentException("person with passportID='" + passportId + "' already exists");
            }

            Location location = locationRepository.findById(em, dto.getLocationId())
                    .orElseThrow(() -> new IllegalArgumentException("location with id=" + dto.getLocationId() + " not found"));

            Person person = new Person(
                    dto.getEyeColor(),
                    dto.getHairColor(),
                    location,
                    dto.getBirthday().toZonedDateTime(),
                    dto.getHeight(),
                    passportId,
                    dto.getNationality()
            );
            validatePerson(person);

            Person newPerson = personRepository.insert(em, person);
            em.getTransaction().commit();

            UpdateWebSocketEndpoint.broadcast("PERSON");
            return newPerson;
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("failed to create person", e);
        } finally {
            em.close();
        }
    }

    public Person updatePerson(PersonDto.Full dto) {
        validatePersonDto(dto, true);

        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            Person existing = personRepository.findById(em, dto.getId())
                    .orElseThrow(() -> new IllegalArgumentException("person with id=" + dto.getId() + " not found"));

            String passportId = dto.getPassportId().trim();
            if (personRepository.existsByPassportIDAndIdNot(em, passportId, dto.getId())) {
                throw new IllegalArgumentException("person with passportID='" + passportId + "' already exists");
            }

            Location location = locationRepository.findById(em, dto.getLocationId())
                    .orElseThrow(() -> new IllegalArgumentException("location with id=" + dto.getLocationId() + " not found"));

            existing.setEyeColor(dto.getEyeColor());
            existing.setHairColor(dto.getHairColor());
            existing.setLocation(location);
            existing.setBirthday(dto.getBirthday().toZonedDateTime());
            existing.setHeight(dto.getHeight());
            existing.setPassportID(passportId);
            existing.setNationality(dto.getNationality());

            validatePerson(existing);

            Person updatedPerson = personRepository.update(em, existing);
            em.getTransaction().commit();

            UpdateWebSocketEndpoint.broadcast("PERSON");
            return updatedPerson;
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("failed to update person", e);
        } finally {
            em.close();
        }
    }

    public void validatePersonDto(PersonDto.Full dto, boolean isUpdate) {
        if (dto == null) {
            throw new IllegalArgumentException("person data cannot be null");
        }
        if (isUpdate && dto.getId() == null) {
            throw new IllegalArgumentException("person id cannot be null for update");
        }
        if (dto.getEyeColor() == null) {
            throw new IllegalArgumentException("eye color cannot be null");
        }
        if (dto.getLocationId() == null) {
            throw new IllegalArgumentException("location ID cannot be null");
        }
        if (dto.getBirthday() == null) {
            throw new IllegalArgumentException("birthday cannot be null");
        }
        if (dto.getHeight() == null || dto.getHeight() < MIN_HEIGHT || dto.getHeight() > MAX_HEIGHT) {
            throw new IllegalArgumentException("height must be between " + MIN_HEIGHT + " and " + MAX_HEIGHT);
        }
        if (dto.getPassportId() == null || !PASSPORT_PATTERN.matcher(dto.getPassportId().trim()).matches()) {
            throw new IllegalArgumentException("passport ID must be 8-20 alphanumeric characters or hyphens");
        }
    }

    public void validatePerson(Person person) {
        if (person == null) {
            throw new IllegalArgumentException("person cannot be null");
        }
        if (person.getEyeColor() == null) {
            throw new IllegalArgumentException("eye color cannot be null");
        }
        if (person.getLocation() == null) {
            throw new IllegalArgumentException("location cannot be null");
        }
        if (person.getBirthday() == null) {
            throw new IllegalArgumentException("birthday cannot be null");
        }
        ZonedDateTime now = ZonedDateTime.now();
        ZonedDateTime maxBirthday = now.minusYears(MIN_AGE_YEARS);
        ZonedDateTime minBirthday = now.minusYears(MAX_AGE_YEARS);
        if (person.getBirthday().isAfter(maxBirthday) || person.getBirthday().isBefore(minBirthday)) {
            throw new IllegalArgumentException("person age must be between " + MIN_AGE_YEARS + " and " + MAX_AGE_YEARS + " years");
        }
        if (person.getHeight() == null || person.getHeight() < MIN_HEIGHT || person.getHeight() > MAX_HEIGHT) {
            throw new IllegalArgumentException("height must be between " + MIN_HEIGHT + " and " + MAX_HEIGHT);
        }
        if (person.getPassportID() == null || !PASSPORT_PATTERN.matcher(person.getPassportID().trim()).matches()) {
            throw new IllegalArgumentException("passport ID must be 8-20 alphanumeric characters or hyphens");
        }
    }

    public List<PersonDto.Short> getAllPersons() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return personRepository.findAll(em)
                    .stream()
                    .map(this::toShortDto)
                    .toList();
        }
    }

    public List<PersonDto.Short> getAllPersons(int offset, int limit) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return personRepository.findAll(em, offset, limit)
                    .stream()
                    .map(this::toShortDto)
                    .toList();
        }
    }

    public PersonDto.Full getPersonById(Integer id) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return personRepository.findById(em, id)
                    .map(this::toFullDto)
                    .orElse(null);
        }
    }

    private DeleteResult deletePersonInTx(EntityManager em, Integer id) {
        long workersCount = workerRepository.countByPersonId(em, id);
        if (workersCount > 0) {
            return DeleteResult.IN_USE;
        }

        boolean deleted = personRepository.deleteById(em, id);
        return deleted ? DeleteResult.DELETED : DeleteResult.NOT_FOUND;
    }

    public void updatePersonLocation(EntityManager em, Integer personId, Integer newLocationId) {
        if (newLocationId == null) {
            throw new IllegalArgumentException("location cannot be null for person");
        }

        Person person = personRepository.findById(em, personId)
                .orElseThrow(() -> new IllegalArgumentException("person with id=" + personId + " not found"));

        Location newLocation = locationRepository.findById(em, newLocationId)
                .orElseThrow(() -> new IllegalArgumentException("location with id=" + newLocationId + " not found"));

        person.setLocation(newLocation);
        personRepository.update(em, person);
    }

    public List<DependencyReferenceDto> getDependencies(Integer personId) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return workerRepository.findIdsByPersonId(em, personId)
                    .stream()
                    .map(workerId -> new DependencyReferenceDto(EntityType.WORKER, workerId))
                    .toList();
        }
    }

    public List<PersonDto.Short> getAllPersonsExceptId(Integer excludedId) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return personRepository.findAllExceptId(em, excludedId)
                    .stream()
                    .map(this::toShortDto)
                    .toList();
        }
    }

    public List<PersonDto.Short> getAllPersonsExceptId(Integer excludedId, int offset, int limit) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return personRepository.findAllExceptId(em, excludedId, offset, limit)
                    .stream()
                    .map(this::toShortDto)
                    .toList();
        }
    }

    public DeleteResult deletePerson(Integer id) {
        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            DeleteResult result = deletePersonInTx(em, id);
            em.getTransaction().commit();

            if (result == DeleteResult.DELETED) {
                UpdateWebSocketEndpoint.broadcast("PERSON");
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
            throw new RuntimeException("cannot delete person with id=" + id, e);
        } finally {
            em.close();
        }
    }

    public DeleteResult reassignAndDelete(Integer personId, List<DependencyReferenceDto> updates) {
        EntityManager em = entityManagerFactory.createEntityManager();
        boolean workersUpdated = false;
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            if (updates != null && !updates.isEmpty()) {
                for (DependencyReferenceDto item : updates) {
                    if (item.getReplacementId() == null) {
                        throw new IllegalArgumentException("replacement person cannot be null for worker");
                    }
                    if (item.getReplacementId().equals(personId)) {
                        throw new IllegalArgumentException("replacement person cannot be equal to deleted");
                    }

                    if (item.getEntityType() == EntityType.WORKER) {
                        workerService.updateWorkerPerson(em, item.getEntityId(), item.getReplacementId());
                        workersUpdated = true;
                    }
                }
            }

            DeleteResult result = deletePersonInTx(em, personId);
            if (result != DeleteResult.DELETED) {
                em.getTransaction().rollback();
                return result;
            }

            em.getTransaction().commit();

            if (workersUpdated) {
                UpdateWebSocketEndpoint.broadcast("WORKER");
            }
            UpdateWebSocketEndpoint.broadcast("PERSON");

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
            throw new RuntimeException("cannot reassign and delete person with id=" + personId, e);
        } finally {
            em.close();
        }
    }

    private PersonDto.Short toShortDto(Person person) {
        return new PersonDto.Short(person.getId(), person.getPassportID());
    }

    private PersonDto.Full toFullDto(Person person) {
        return new PersonDto.Full(
                person.getId(),
                person.getEyeColor(),
                person.getHairColor(),
                person.getLocation() != null ? person.getLocation().getId() : null,
                person.getBirthday() != null ? person.getBirthday().toOffsetDateTime() : null,
                person.getHeight(),
                person.getPassportID(),
                person.getNationality()
        );
    }

    public List<PersonDto.Full> getAllPersonsFull() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return personRepository.findAll(em)
                    .stream()
                    .map(this::toFullDto)
                    .toList();
        }
    }

    public List<PersonDto.Full> getAllPersonsFull(int offset, int limit) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return personRepository.findAll(em, offset, limit)
                    .stream()
                    .map(this::toFullDto)
                    .toList();
        }
    }

    public long countAllPersons() {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return personRepository.countAll(em);
        }
    }
}