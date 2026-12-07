package org.itmo.is.lab2.repositories;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import org.itmo.is.lab2.entities.Coordinates;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class CoordinatesRepository {

    public Coordinates insert(EntityManager em, Coordinates coordinates) {
        em.persist(coordinates);
        return coordinates;
    }

    public List<Coordinates> findAll(EntityManager em) {
        return em.createQuery("SELECT c FROM Coordinates c ORDER BY c.id", Coordinates.class)
                .getResultList();
    }

    public List<Coordinates> findAll(EntityManager em, int offset, int limit) {
        return em.createQuery("SELECT c FROM Coordinates c ORDER BY c.id", Coordinates.class)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    public Optional<Coordinates> findById(EntityManager em, Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(em.find(Coordinates.class, id));
    }

    public List<Coordinates> findAllByIds(EntityManager em, Collection<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return em.createQuery("SELECT c FROM Coordinates c WHERE c.id IN :ids", Coordinates.class)
                .setParameter("ids", ids)
                .getResultList();
    }

    public boolean deleteById(EntityManager em, Integer id) {
        Coordinates coordinates = em.find(Coordinates.class, id);
        if (coordinates == null) {
            return false;
        }
        em.remove(coordinates);
        return true;
    }

    public List<Coordinates> findAllExceptId(EntityManager em, Integer excludedId) {
        return em.createQuery("SELECT c FROM Coordinates c WHERE c.id <> :excludedId ORDER BY c.id", Coordinates.class)
                .setParameter("excludedId", excludedId)
                .getResultList();
    }

    public List<Coordinates> findAllExceptId(EntityManager em, Integer excludedId, int offset, int limit) {
        return em.createQuery("SELECT c FROM Coordinates c WHERE c.id <> :excludedId ORDER BY c.id", Coordinates.class)
                .setParameter("excludedId", excludedId)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    public void insertAll(EntityManager em, List<Coordinates> coordinatesList) {
        if (coordinatesList == null || coordinatesList.isEmpty()) {
            return;
        }
        for (Coordinates coordinates : coordinatesList) {
            em.persist(coordinates);
        }
    }

    public boolean existsByXAndY(EntityManager em, Double x, int y) {
        Long count = em.createQuery(
                        "SELECT COUNT(c) FROM Coordinates c WHERE c.x = :x AND c.y = :y",
                        Long.class
                )
                .setParameter("x", x)
                .setParameter("y", y)
                .getSingleResult();
        return count != null && count > 0;
    }

    public long countAll(EntityManager em) {
        return em.createQuery("SELECT COUNT(c) FROM Coordinates c", Long.class)
                .getSingleResult();
    }
}