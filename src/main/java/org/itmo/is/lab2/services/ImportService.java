package org.itmo.is.lab2.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.itmo.is.lab2.entities.*;
import org.itmo.is.lab2.entities.dtos.ImportHistoryDto;
import org.itmo.is.lab2.entities.enums.*;
import org.itmo.is.lab2.repositories.*;
import org.itmo.is.lab2.websockets.UpdateWebSocketEndpoint;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

@ApplicationScoped
public class ImportService {

    private static final String[] EXPECTED_HEADERS = {
            "name", "salary", "rating", "startDate", "position", "status",
            "coord_id", "coord_x", "coord_y",
            "person_id", "person_eyeColor", "person_hairColor",
            "person_loc_id", "person_loc_x", "person_loc_y", "person_loc_z",
            "person_birthday", "person_height", "person_passportID", "person_nationality",
            "org_id", "org_annualTurnover", "org_rating", "org_type",
            "org_offAddr_id", "org_offAddr_street",
            "org_offAddr_town_id", "org_offAddr_town_x", "org_offAddr_town_y", "org_offAddr_town_z",
            "org_postAddr_id", "org_postAddr_street",
            "org_postAddr_town_id", "org_postAddr_town_x", "org_postAddr_town_y", "org_postAddr_town_z"
    };

    private record CoordKey(Double x, int y) {}

    @PersistenceUnit(unitName = "myAppPU")
    private EntityManagerFactory entityManagerFactory;

    @Inject
    private WorkerRepository workerRepository;

    @Inject
    private CoordinatesRepository coordinatesRepository;

    @Inject
    private PersonRepository personRepository;

    @Inject
    private OrganizationRepository organizationRepository;

    @Inject
    private AddressRepository addressRepository;

    @Inject
    private LocationRepository locationRepository;

    @Inject
    private UserRepository userRepository;

    @Inject
    private ImportHistoryRepository importHistoryRepository;

    @Inject
    private WorkerService workerService;

    @Inject
    private CoordinatesService coordinatesService;

    @Inject
    private PersonService personService;

    @Inject
    private OrganizationService organizationService;

    @Inject
    private AddressService addressService;

    @Inject
    private LocationService locationService;

    public ImportHistoryDto importWorkersFromCsv(InputStream csvStream, Integer userId) {
        if (csvStream == null) {
            throw new IllegalArgumentException("csv file stream cannot be null");
        }
        if (userId == null) {
            throw new IllegalArgumentException("user id cannot be null");
        }

        EntityManager em = entityManagerFactory.createEntityManager();
        List<Location> newLocations = new ArrayList<>();
        List<Address> newAddresses = new ArrayList<>();
        List<Coordinates> newCoordinates = new ArrayList<>();
        List<Person> newPersons = new ArrayList<>();
        List<Organization> newOrganizations = new ArrayList<>();
        List<Worker> newWorkers = new ArrayList<>();
        List<Organization> orgsToIncrement = new ArrayList<>();

        Set<String> seenPassports = new HashSet<>();
        Set<CoordKey> seenCoordinates = new HashSet<>();

        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            User initiator = userRepository.findById(em, userId)
                    .orElseThrow(() -> new IllegalArgumentException("user with id=" + userId + " not found"));

            CSVFormat format = CSVFormat.DEFAULT.builder()
                    .setDelimiter(';')
                    .setHeader()
                    .setSkipHeaderRecord(true)
                    .setTrim(true)
                    .setIgnoreEmptyLines(true)
                    .build();

            try (Reader reader = new InputStreamReader(csvStream, StandardCharsets.UTF_8);
                 CSVParser parser = new CSVParser(reader, format)) {

                validateHeaders(parser.getHeaderNames());

                List<CSVRecord> records = parser.getRecords();
                if (records.isEmpty()) {
                    throw new IllegalArgumentException("csv file contains no data records");
                }

                for (CSVRecord record : records) {
                    long rowNum = record.getRecordNumber() + 1;
                    Worker worker = parseAndResolveWorker(
                            em, record, rowNum,
                            newLocations, newAddresses, newCoordinates, newPersons, newOrganizations,
                            orgsToIncrement, seenPassports, seenCoordinates
                    );
                    newWorkers.add(worker);
                }
            }

            locationRepository.insertAll(em, newLocations);
            addressRepository.insertAll(em, newAddresses);
            coordinatesRepository.insertAll(em, newCoordinates);
            personRepository.insertAll(em, newPersons);
            organizationRepository.insertAll(em, newOrganizations);
            workerRepository.insertAll(em, newWorkers);

            for (Organization org : orgsToIncrement) {
                organizationService.incrementEmployeesCount(em, org);
            }

            em.getTransaction().commit();

            ImportHistory savedHistory = saveHistoryRecord(initiator.getId(), ImportStatus.SUCCESS, newWorkers.size());
            broadcastImportedEntities(newLocations, newAddresses, newCoordinates, newPersons, newOrganizations, newWorkers);

            return new ImportHistoryDto(
                    savedHistory.getId(),
                    savedHistory.getStatus(),
                    initiator.getUsername(),
                    savedHistory.getAddedCount(),
                    savedHistory.getCreatedAt().toOffsetDateTime()
            );
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            saveHistoryRecord(userId, ImportStatus.FAILED, null);
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            saveHistoryRecord(userId, ImportStatus.FAILED, null);
            throw new IllegalArgumentException("csv import failed: " + e.getMessage(), e);
        } finally {
            em.close();
        }
    }

    public List<ImportHistoryDto> getImportHistory(Integer userId, Role role, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size > 0 ? size : 10;
        int skip = safePage * safeSize;

        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            List<ImportHistory> records = (role == Role.ADMIN)
                    ? importHistoryRepository.findAll(em, skip, safeSize)
                    : importHistoryRepository.findAllByUserId(em, userId, skip, safeSize);

            if (records.isEmpty()) {
                return Collections.emptyList();
            }

            Set<Integer> userIds = records.stream()
                    .map(ih -> ih.getUser().getId())
                    .collect(Collectors.toSet());

            Map<Integer, String> usernamesById = userRepository.findAllByIds(em, userIds)
                    .stream()
                    .collect(Collectors.toMap(User::getId, User::getUsername));

            return records.stream()
                    .map(ih -> new ImportHistoryDto(
                            ih.getId(),
                            ih.getStatus(),
                            usernamesById.getOrDefault(ih.getUser().getId(), "unknown"),
                            ih.getAddedCount(),
                            ih.getCreatedAt().toOffsetDateTime()
                    ))
                    .toList();
        }
    }

    public long countImportHistory(Integer userId, Role role) {
        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            return (role == Role.ADMIN)
                    ? importHistoryRepository.countAll(em)
                    : importHistoryRepository.countAllByUserId(em, userId);
        }
    }

    private void validateHeaders(List<String> actualHeaders) {
        if (actualHeaders == null || actualHeaders.size() != EXPECTED_HEADERS.length) {
            throw new IllegalArgumentException("invalid csv header count: expected " + EXPECTED_HEADERS.length + " columns");
        }
        for (int i = 0; i != EXPECTED_HEADERS.length; i++) {
            String actual = actualHeaders.get(i).replace("\uFEFF", "").trim();
            if (!EXPECTED_HEADERS[i].equals(actual)) {
                throw new IllegalArgumentException("invalid csv header at column " + (i + 1)
                        + ": expected '" + EXPECTED_HEADERS[i] + "', got '" + actual + "'");
            }
        }
    }

    private Worker parseAndResolveWorker(
            EntityManager em,
            CSVRecord record,
            long rowNum,
            List<Location> newLocations,
            List<Address> newAddresses,
            List<Coordinates> newCoordinates,
            List<Person> newPersons,
            List<Organization> newOrganizations,
            List<Organization> orgsToIncrement,
            Set<String> seenPassports,
            Set<CoordKey> seenCoordinates
    ) {
        String name = getRequiredString(record, "name", rowNum);
        int salary = parseRequiredInt(record, "salary", rowNum);
        float rating = parseRequiredFloat(record, rowNum);
        ZonedDateTime startDate = parseRequiredDateTime(record, "startDate", rowNum);
        Position position = parseOptionalEnum(record, "position", Position.class, rowNum);
        Status status = parseRequiredEnum(record, "status", Status.class, rowNum);

        Coordinates coordinates = resolveCoordinates(em, record, rowNum, newCoordinates, seenCoordinates);
        Person person = resolvePerson(em, record, rowNum, newLocations, newPersons, seenPassports);
        Organization organization = resolveOrganization(em, record, rowNum, newLocations, newAddresses, newOrganizations);

        Worker worker = new Worker(
                name,
                coordinates,
                organization,
                salary,
                rating,
                startDate,
                position,
                status,
                person
        );

        try {
            workerService.validateWorker(worker, true);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("row " + rowNum + ": " + e.getMessage());
        }

        if (organization != null) {
            orgsToIncrement.add(organization);
        }

        return worker;
    }

    private Coordinates resolveCoordinates(
            EntityManager em,
            CSVRecord record,
            long rowNum,
            List<Coordinates> newCoordinates,
            Set<CoordKey> seenCoordinates
    ) {
        Integer id = parseOptionalInt(record, "coord_id", rowNum);
        String xRaw = getRaw(record, "coord_x");
        String yRaw = getRaw(record, "coord_y");

        if (id != null) {
            Coordinates existing = coordinatesRepository.findById(em, id)
                    .orElseThrow(() -> new IllegalArgumentException("row " + rowNum + ": coordinates with id=" + id + " not found"));

            if (xRaw == null && yRaw == null) {
                return existing;
            }
            if (xRaw == null || yRaw == null) {
                throw new IllegalArgumentException("row " + rowNum + ": when coord_id is specified, specify either all coordinates fields or none");
            }

            Double x = parseRequiredDouble(record, rowNum);
            int y = parseRequiredInt(record, "coord_y", rowNum);
            if (!Objects.equals(existing.getX(), x) || existing.getY() != y) {
                throw new IllegalArgumentException("row " + rowNum + ": coordinates fields do not match existing record id=" + id);
            }
            return existing;
        }

        Double x = parseRequiredDouble(record, rowNum);
        int y = parseRequiredInt(record, "coord_y", rowNum);

        CoordKey key = new CoordKey(x, y);
        if (seenCoordinates.contains(key) || coordinatesRepository.existsByXAndY(em, x, y)) {
            throw new IllegalArgumentException("row " + rowNum + ": duplicate coordinates (x=" + x + ", y=" + y + ")");
        }

        Coordinates coordinates = new Coordinates(x, y);
        try {
            coordinatesService.validateCoordinates(coordinates);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("row " + rowNum + ": " + e.getMessage());
        }

        seenCoordinates.add(key);
        newCoordinates.add(coordinates);
        return coordinates;
    }

    private Person resolvePerson(
            EntityManager em,
            CSVRecord record,
            long rowNum,
            List<Location> newLocations,
            List<Person> newPersons,
            Set<String> seenPassports
    ) {
        Integer id = parseOptionalInt(record, "person_id", rowNum);
        boolean hasAnyField = hasAnyNonBlank(record,
                "person_eyeColor", "person_hairColor",
                "person_loc_id", "person_loc_x", "person_loc_y", "person_loc_z",
                "person_birthday", "person_height", "person_passportID", "person_nationality"
        );

        if (id != null) {
            Person existing = personRepository.findById(em, id)
                    .orElseThrow(() -> new IllegalArgumentException("row " + rowNum + ": person with id=" + id + " not found"));

            if (!hasAnyField) {
                return existing;
            }

            Color eyeColor = parseRequiredEnum(record, "person_eyeColor", Color.class, rowNum);
            Color hairColor = parseOptionalEnum(record, "person_hairColor", Color.class, rowNum);
            Location location = resolveLocation(em, record, "person_loc_", true, rowNum, newLocations);
            ZonedDateTime birthday = parseRequiredDateTime(record, "person_birthday", rowNum);
            Integer height = parseRequiredInt(record, "person_height", rowNum);
            String passportID = getRequiredString(record, "person_passportID", rowNum);
            Country nationality = parseOptionalEnum(record, "person_nationality", Country.class, rowNum);

            boolean sameLocation = existing.getLocation() != null && location != null
                    && Objects.equals(existing.getLocation().getId(), location.getId());
            boolean sameBirthday = existing.getBirthday() != null && existing.getBirthday().toInstant().equals(birthday.toInstant());

            if (existing.getEyeColor() != eyeColor
                    || existing.getHairColor() != hairColor
                    || !sameLocation
                    || !sameBirthday
                    || !Objects.equals(existing.getHeight(), height)
                    || !Objects.equals(existing.getPassportID(), passportID)
                    || existing.getNationality() != nationality) {
                throw new IllegalArgumentException("row " + rowNum + ": person fields do not match existing record id=" + id);
            }
            return existing;
        }

        Color eyeColor = parseRequiredEnum(record, "person_eyeColor", Color.class, rowNum);
        Color hairColor = parseOptionalEnum(record, "person_hairColor", Color.class, rowNum);
        Location location = resolveLocation(em, record, "person_loc_", true, rowNum, newLocations);
        ZonedDateTime birthday = parseRequiredDateTime(record, "person_birthday", rowNum);
        Integer height = parseRequiredInt(record, "person_height", rowNum);
        String passportID = getRequiredString(record, "person_passportID", rowNum);
        Country nationality = parseOptionalEnum(record, "person_nationality", Country.class, rowNum);

        if (seenPassports.contains(passportID) || personRepository.existsByPassportID(em, passportID)) {
            throw new IllegalArgumentException("row " + rowNum + ": duplicate passport ID '" + passportID + "'");
        }

        Person person = new Person(eyeColor, hairColor, location, birthday, height, passportID, nationality);
        try {
            personService.validatePerson(person);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("row " + rowNum + ": " + e.getMessage());
        }

        seenPassports.add(passportID);
        newPersons.add(person);
        return person;
    }

    private Organization resolveOrganization(
            EntityManager em,
            CSVRecord record,
            long rowNum,
            List<Location> newLocations,
            List<Address> newAddresses,
            List<Organization> newOrganizations
    ) {
        Integer id = parseOptionalInt(record, "org_id", rowNum);
        boolean hasAnyField = hasAnyNonBlank(record,
                "org_annualTurnover", "org_rating", "org_type",
                "org_offAddr_id", "org_offAddr_street",
                "org_offAddr_town_id", "org_offAddr_town_x", "org_offAddr_town_y", "org_offAddr_town_z",
                "org_postAddr_id", "org_postAddr_street",
                "org_postAddr_town_id", "org_postAddr_town_x", "org_postAddr_town_y", "org_postAddr_town_z"
        );

        if (id == null && !hasAnyField) {
            return null;
        }

        if (id != null) {
            Organization existing = organizationRepository.findById(em, id)
                    .orElseThrow(() -> new IllegalArgumentException("row " + rowNum + ": organization with id=" + id + " not found"));

            if (!hasAnyField) {
                return existing;
            }

            long annualTurnover = parseRequiredLong(record, "org_annualTurnover", rowNum);
            Long rating = parseRequiredLong(record, "org_rating", rowNum);
            OrganizationType type = parseOptionalEnum(record, "org_type", OrganizationType.class, rowNum);
            Address officialAddress = resolveAddress(em, record, "org_offAddr_", false, rowNum, newLocations, newAddresses);
            Address postalAddress = resolveAddress(em, record, "org_postAddr_", true, rowNum, newLocations, newAddresses);

            boolean sameOfficial = (existing.getOfficialAddress() == null && officialAddress == null)
                    || (existing.getOfficialAddress() != null && officialAddress != null
                    && Objects.equals(existing.getOfficialAddress().getId(), officialAddress.getId()));
            boolean samePostal = existing.getPostalAddress() != null && postalAddress != null
                    && Objects.equals(existing.getPostalAddress().getId(), postalAddress.getId());

            if (existing.getAnnualTurnover() != annualTurnover
                    || !Objects.equals(existing.getRating(), rating)
                    || existing.getType() != type
                    || !sameOfficial
                    || !samePostal) {
                throw new IllegalArgumentException("row " + rowNum + ": organization fields do not match existing record id=" + id);
            }
            return existing;
        }

        long annualTurnover = parseRequiredLong(record, "org_annualTurnover", rowNum);
        Long rating = parseRequiredLong(record, "org_rating", rowNum);
        OrganizationType type = parseOptionalEnum(record, "org_type", OrganizationType.class, rowNum);
        Address officialAddress = resolveAddress(em, record, "org_offAddr_", false, rowNum, newLocations, newAddresses);
        Address postalAddress = resolveAddress(em, record, "org_postAddr_", true, rowNum, newLocations, newAddresses);

        Organization organization = new Organization(officialAddress, annualTurnover, null, rating, type, postalAddress);
        try {
            organizationService.validateOrganization(organization);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("row " + rowNum + ": " + e.getMessage());
        }

        newOrganizations.add(organization);
        return organization;
    }

    private Address resolveAddress(
            EntityManager em,
            CSVRecord record,
            String prefix,
            boolean required,
            long rowNum,
            List<Location> newLocations,
            List<Address> newAddresses
    ) {
        Integer id = parseOptionalInt(record, prefix + "id", rowNum);
        boolean hasAnyField = hasAnyNonBlank(record,
                prefix + "street",
                prefix + "town_id", prefix + "town_x", prefix + "town_y", prefix + "town_z"
        );

        if (id == null && !hasAnyField) {
            if (required) {
                throw new IllegalArgumentException("row " + rowNum + ": required address (" + prefix + ") is missing");
            }
            return null;
        }

        if (id != null) {
            Address existing = addressRepository.findById(em, id)
                    .orElseThrow(() -> new IllegalArgumentException("row " + rowNum + ": address with id=" + id + " not found"));

            if (!hasAnyField) {
                return existing;
            }

            String street = getRequiredString(record, prefix + "street", rowNum);
            Location town = resolveLocation(em, record, prefix + "town_", false, rowNum, newLocations);

            boolean sameTown = (existing.getTown() == null && town == null)
                    || (existing.getTown() != null && town != null
                    && Objects.equals(existing.getTown().getId(), town.getId()));

            if (!Objects.equals(existing.getStreet(), street) || !sameTown) {
                throw new IllegalArgumentException("row " + rowNum + ": address fields do not match existing record id=" + id);
            }
            return existing;
        }

        String street = getRequiredString(record, prefix + "street", rowNum);
        Location town = resolveLocation(em, record, prefix + "town_", false, rowNum, newLocations);

        Address address = new Address(street, town);
        try {
            addressService.validateAddress(address);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("row " + rowNum + ": " + e.getMessage());
        }

        newAddresses.add(address);
        return address;
    }

    private Location resolveLocation(
            EntityManager em,
            CSVRecord record,
            String prefix,
            boolean required,
            long rowNum,
            List<Location> newLocations
    ) {
        Integer id = parseOptionalInt(record, prefix + "id", rowNum);
        boolean hasAnyField = hasAnyNonBlank(record, prefix + "x", prefix + "y", prefix + "z");

        if (id == null && !hasAnyField) {
            if (required) {
                throw new IllegalArgumentException("row " + rowNum + ": required location (" + prefix + ") is missing");
            }
            return null;
        }

        if (id != null) {
            Location existing = locationRepository.findById(em, id)
                    .orElseThrow(() -> new IllegalArgumentException("row " + rowNum + ": location with id=" + id + " not found"));

            if (!hasAnyField) {
                return existing;
            }

            Long x = parseRequiredLong(record, prefix + "x", rowNum);
            Integer y = parseRequiredInt(record, prefix + "y", rowNum);
            Integer z = parseRequiredInt(record, prefix + "z", rowNum);

            if (!Objects.equals(existing.getX(), x)
                    || !Objects.equals(existing.getY(), y)
                    || !Objects.equals(existing.getZ(), z)) {
                throw new IllegalArgumentException("row " + rowNum + ": location fields do not match existing record id=" + id);
            }
            return existing;
        }

        Long x = parseRequiredLong(record, prefix + "x", rowNum);
        Integer y = parseRequiredInt(record, prefix + "y", rowNum);
        Integer z = parseRequiredInt(record, prefix + "z", rowNum);

        Location location = new Location(x, y, z);
        try {
            locationService.validateLocation(location);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("row " + rowNum + ": " + e.getMessage());
        }

        newLocations.add(location);
        return location;
    }

    private ImportHistory saveHistoryRecord(Integer userId, ImportStatus status, Integer addedCount) {
        EntityManager historyEm = entityManagerFactory.createEntityManager();
        try {
            historyEm.getTransaction().begin();
            User user = userRepository.findById(historyEm, userId)
                    .orElseThrow(() -> new IllegalStateException("user with id=" + userId + " not found for import history"));

            ImportHistory history = new ImportHistory(status, user, addedCount);
            importHistoryRepository.insert(historyEm, history);
            historyEm.getTransaction().commit();

            UpdateWebSocketEndpoint.broadcast("IMPORT");
            return history;
        } catch (Exception e) {
            if (historyEm.getTransaction().isActive()) {
                historyEm.getTransaction().rollback();
            }
            throw new RuntimeException("cannot save import history", e);
        } finally {
            historyEm.close();
        }
    }

    private void broadcastImportedEntities(
            List<Location> locations,
            List<Address> addresses,
            List<Coordinates> coordinates,
            List<Person> persons,
            List<Organization> organizations,
            List<Worker> workers
    ) {
        if (!locations.isEmpty()) UpdateWebSocketEndpoint.broadcast("LOCATION");
        if (!addresses.isEmpty()) UpdateWebSocketEndpoint.broadcast("ADDRESS");
        if (!coordinates.isEmpty()) UpdateWebSocketEndpoint.broadcast("COORDINATES");
        if (!persons.isEmpty()) UpdateWebSocketEndpoint.broadcast("PERSON");
        if (!organizations.isEmpty()) UpdateWebSocketEndpoint.broadcast("ORGANIZATION");
        if (!workers.isEmpty()) UpdateWebSocketEndpoint.broadcast("WORKER");
    }

    private String getRaw(CSVRecord record, String column) {
        String val = record.get(column);
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    private boolean hasAnyNonBlank(CSVRecord record, String... columns) {
        for (String col : columns) {
            if (getRaw(record, col) != null) {
                return true;
            }
        }
        return false;
    }

    private String getRequiredString(CSVRecord record, String column, long rowNum) {
        String val = getRaw(record, column);
        if (val == null) {
            throw new IllegalArgumentException("row " + rowNum + ": column '" + column + "' is required");
        }
        return val;
    }

    private Integer parseOptionalInt(CSVRecord record, String column, long rowNum) {
        String val = getRaw(record, column);
        if (val == null) return null;
        try {
            return Integer.parseInt(val);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("row " + rowNum + ": invalid integer in column '" + column + "'");
        }
    }

    private int parseRequiredInt(CSVRecord record, String column, long rowNum) {
        Integer val = parseOptionalInt(record, column, rowNum);
        if (val == null) {
            throw new IllegalArgumentException("row " + rowNum + ": column '" + column + "' is required");
        }
        return val;
    }

    private Long parseRequiredLong(CSVRecord record, String column, long rowNum) {
        String val = getRaw(record, column);
        if (val == null) {
            throw new IllegalArgumentException("row " + rowNum + ": column '" + column + "' is required");
        }
        try {
            return Long.parseLong(val);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("row " + rowNum + ": invalid long in column '" + column + "'");
        }
    }

    private Double parseRequiredDouble(CSVRecord record, long rowNum) {
        String val = getRaw(record, "coord_x");
        if (val == null) {
            throw new IllegalArgumentException("row " + rowNum + ": column '" + "coord_x" + "' is required");
        }
        try {
            return Double.parseDouble(val);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("row " + rowNum + ": invalid double in column '" + "coord_x" + "'");
        }
    }

    private float parseRequiredFloat(CSVRecord record, long rowNum) {
        String val = getRaw(record, "rating");
        if (val == null) {
            throw new IllegalArgumentException("row " + rowNum + ": column '" + "rating" + "' is required");
        }
        try {
            return Float.parseFloat(val);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("row " + rowNum + ": invalid float in column '" + "rating" + "'");
        }
    }

    private ZonedDateTime parseRequiredDateTime(CSVRecord record, String column, long rowNum) {
        String val = getRaw(record, column);
        if (val == null) {
            throw new IllegalArgumentException("row " + rowNum + ": column '" + column + "' is required");
        }
        try {
            return OffsetDateTime.parse(val).toZonedDateTime();
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("row " + rowNum + ": invalid date-time in column '" + column + "'");
        }
    }

    private <E extends Enum<E>> E parseOptionalEnum(CSVRecord record, String column, Class<E> enumClass, long rowNum) {
        String val = getRaw(record, column);
        if (val == null) return null;
        try {
            return Enum.valueOf(enumClass, val.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("row " + rowNum + ": invalid value '" + val + "' for column '" + column + "'");
        }
    }

    private <E extends Enum<E>> E parseRequiredEnum(CSVRecord record, String column, Class<E> enumClass, long rowNum) {
        E val = parseOptionalEnum(record, column, enumClass, rowNum);
        if (val == null) {
            throw new IllegalArgumentException("row " + rowNum + ": column '" + column + "' is required");
        }
        return val;
    }
}