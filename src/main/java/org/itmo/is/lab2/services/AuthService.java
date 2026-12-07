package org.itmo.is.lab2.services;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnit;
import org.itmo.is.lab2.entities.User;
import org.itmo.is.lab2.entities.dtos.UserDto;
import org.itmo.is.lab2.entities.enums.Role;
import org.itmo.is.lab2.repositories.UserRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class AuthService {

    private static final Duration SESSION_TTL = Duration.ofHours(2);
    private static final String PEPPER = Optional.ofNullable(System.getenv("AUTH_PEPPER"))
            .filter(s -> !s.isBlank())
            .orElse("cheremsha-67-pepper");

    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, SessionInfo> activeSessions = new ConcurrentHashMap<>();

    private static final String ADMIN_SECRET_CODE = "cheremsha";

    @PersistenceUnit(unitName = "myAppPU")
    private EntityManagerFactory entityManagerFactory;

    @Inject
    private UserRepository userRepository;

    public record SessionInfo(Integer userId, String username, Role role, Instant expiresAt) {}

    public record AuthResult(String token, UserDto.UserInfo user) {}

    public AuthResult register(UserDto.RegisterRequest dto) {
        if (dto == null || dto.getUsername() == null || dto.getUsername().isBlank()) {
            throw new IllegalArgumentException("username cannot be blank");
        }
        if (dto.getPassword() == null || dto.getPassword().isBlank()) {
            throw new IllegalArgumentException("password cannot be blank");
        }

        String cleanUsername = dto.getUsername().trim();
        Role role = dto.getRole() != null ? dto.getRole() : Role.USER;

        if (role == Role.ADMIN) {
            if (dto.getAdminSecret() == null || !ADMIN_SECRET_CODE.equals(dto.getAdminSecret().trim())) {
                throw new IllegalArgumentException("invalid admin secret code");
            }
        }

        EntityManager em = entityManagerFactory.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();

            if (userRepository.existsByUsername(em, cleanUsername)) {
                throw new IllegalArgumentException("username " + cleanUsername + " is already taken");
            }

            String saltedHash = createSaltedPasswordHash(dto.getPassword());
            User user = new User(cleanUsername, saltedHash, role);
            User created = userRepository.insert(em, user);

            em.getTransaction().commit();

            String token = createSession(created);
            UserDto.UserInfo userInfo = new UserDto.UserInfo(created.getId(), created.getUsername(), created.getRole());
            return new AuthResult(token, userInfo);
        } catch (IllegalArgumentException | jakarta.persistence.PersistenceException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw new RuntimeException("cannot register user", e);
        } finally {
            em.close();
        }
    }

    public AuthResult login(UserDto.LoginRequest dto) {
        if (dto == null || dto.getUsername() == null || dto.getUsername().isBlank()) {
            throw new IllegalArgumentException("username cannot be blank");
        }
        if (dto.getPassword() == null || dto.getPassword().isBlank()) {
            throw new IllegalArgumentException("password cannot be blank");
        }

        String cleanUsername = dto.getUsername().trim();

        try (EntityManager em = entityManagerFactory.createEntityManager()) {
            User user = userRepository.findByUsername(em, cleanUsername)
                    .orElseThrow(() -> new IllegalArgumentException("username " + cleanUsername + " not registered yet"));

            if (!verifyPassword(dto.getPassword(), user.getPasswordHash())) {
                throw new IllegalArgumentException("invalid password");
            }

            String token = createSession(user);
            UserDto.UserInfo userInfo = new UserDto.UserInfo(user.getId(), user.getUsername(), user.getRole());
            return new AuthResult(token, userInfo);
        }
    }

    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            activeSessions.remove(token);
        }
    }

    public boolean isTokenValid(String token) {
        return getSessionInfo(token).isPresent();
    }

    public Optional<SessionInfo> getSessionInfo(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }

        SessionInfo session = activeSessions.get(token);
        if (session == null) {
            return Optional.empty();
        }

        if (Instant.now().isAfter(session.expiresAt())) {
            activeSessions.remove(token);
            return Optional.empty();
        }

        return Optional.of(session);
    }

    private String createSession(User user) {
        String token = UUID.randomUUID().toString();
        SessionInfo sessionInfo = new SessionInfo(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                Instant.now().plus(SESSION_TTL)
        );
        activeSessions.put(token, sessionInfo);
        return token;
    }

    private String createSaltedPasswordHash(String rawPassword) {
        byte[] saltBytes = new byte[16];
        secureRandom.nextBytes(saltBytes);
        String salt = HexFormat.of().formatHex(saltBytes);
        String hash = hashWithSaltAndPepper(salt, rawPassword);
        return salt + ":" + hash;
    }

    private boolean verifyPassword(String rawPassword, String storedValue) {
        if (storedValue == null || !storedValue.contains(":")) {
            return false;
        }
        String[] parts = storedValue.split(":", 2);
        String salt = parts[0];
        String expectedHash = parts[1];
        String actualHash = hashWithSaltAndPepper(salt, rawPassword);

        return MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.UTF_8),
                actualHash.getBytes(StandardCharsets.UTF_8)
        );
    }

    private String hashWithSaltAndPepper(String salt, String rawPassword) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String payload = salt + rawPassword + PEPPER;
            byte[] hashBytes = digest.digest(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("error hashing password", e);
        }
    }
}