package org.itmo.is.lab2.repositories;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import org.itmo.is.lab2.entities.Location;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class LocationRepository {

    public Location insert(EntityManager em, Location location) {
        em.persist(location);
        return location;
    }

    public List<Location> findAll(EntityManager em) {
        return em.createQuery("SELECT l FROM Location l ORDER BY l.id", Location.class)
                .getResultList();
    }

    public List<Location> findAll(EntityManager em, int offset, int limit) {
        return em.createQuery("SELECT l FROM Location l ORDER BY l.id", Location.class)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    public Optional<Location> findById(EntityManager em, Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(em.find(Location.class, id));
    }

    public List<Location> findAllByIds(EntityManager em, Collection<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return em.createQuery("SELECT l FROM Location l WHERE l.id IN :ids", Location.class)
                .setParameter("ids", ids)
                .getResultList();
    }

    public boolean deleteById(EntityManager em, Integer id) {
        Location location = em.find(Location.class, id);
        if (location == null) {
            return false;
        }
        em.remove(location);
        return true;
    }

    public List<Location> findAllExceptId(EntityManager em, Integer excludedId) {
        return em.createQuery("SELECT l FROM Location l WHERE l.id <> :excludedId ORDER BY l.id", Location.class)
                .setParameter("excludedId", excludedId)
                .getResultList();
    }

    public List<Location> findAllExceptId(EntityManager em, Integer excludedId, int offset, int limit) {
        return em.createQuery("SELECT l FROM Location l WHERE l.id <> :excludedId ORDER BY l.id", Location.class)
                .setParameter("excludedId", excludedId)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    public void insertAll(EntityManager em, List<Location> locations) {
        if (locations == null || locations.isEmpty()) {
            return;
        }
        for (Location location : locations) {
            em.persist(location);
        }
    }

    public long countAll(EntityManager em) {
        return em.createQuery("SELECT COUNT(l) FROM Location l", Long.class)
                .getSingleResult();
    }
}