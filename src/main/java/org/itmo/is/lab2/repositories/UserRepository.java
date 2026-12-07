package org.itmo.is.lab2.repositories;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import org.itmo.is.lab2.entities.User;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class UserRepository {

    public User insert(EntityManager em, User user) {
        em.persist(user);
        return user;
    }

    public Optional<User> findById(EntityManager em, Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(em.find(User.class, id));
    }

    public Optional<User> findByUsername(EntityManager em, String username) {
        List<User> users = em.createQuery("SELECT u FROM User u WHERE u.username = :username", User.class)
                .setParameter("username", username)
                .getResultList();
        return users.stream().findFirst();
    }

    public boolean existsByUsername(EntityManager em, String username) {
        Long count = em.createQuery("SELECT COUNT(u) FROM User u WHERE u.username = :username", Long.class)
                .setParameter("username", username)
                .getSingleResult();
        return count != null && count > 0;
    }

    public List<User> findAllByIds(EntityManager em, java.util.Collection<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return em.createQuery("SELECT u FROM User u WHERE u.id IN :ids", User.class)
                .setParameter("ids", ids)
                .getResultList();
    }
}