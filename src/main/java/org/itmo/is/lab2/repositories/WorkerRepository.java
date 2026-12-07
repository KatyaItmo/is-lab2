package org.itmo.is.lab2.repositories;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.itmo.is.lab2.entities.Worker;
import org.itmo.is.lab2.entities.enums.Status;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class WorkerRepository {

    public Worker insert(EntityManager em, Worker worker) {
        em.persist(worker);
        return worker;
    }

    public void insertAll(EntityManager em, List<Worker> workers) {
        if (workers == null || workers.isEmpty()) {
            return;
        }
        for (Worker worker : workers) {
            em.persist(worker);
        }
    }

    public Worker update(EntityManager em, Worker worker) {
        return em.merge(worker);
    }

    public List<Worker> findAll(EntityManager em, String nameFilter, boolean ascending, int skip, int limit) {
        String direction = ascending ? "ASC" : "DESC";
        StringBuilder jpql = new StringBuilder("SELECT w FROM Worker w");

        boolean hasFilter = nameFilter != null && !nameFilter.isBlank();
        if (hasFilter) {
            jpql.append(" WHERE w.name = :nameFilter");
        }

        jpql.append(" ORDER BY w.name ").append(direction).append(", w.id ASC");

        TypedQuery<Worker> query = em.createQuery(jpql.toString(), Worker.class);

        if (hasFilter) {
            query.setParameter("nameFilter", nameFilter.trim());
        }
        query.setFirstResult(skip);
        query.setMaxResults(limit);

        return query.getResultList();
    }

    public long countAll(EntityManager em, String nameFilter) {
        StringBuilder jpql = new StringBuilder("SELECT COUNT(w) FROM Worker w");

        boolean hasFilter = nameFilter != null && !nameFilter.isBlank();
        if (hasFilter) {
            jpql.append(" WHERE w.name = :nameFilter");
        }

        TypedQuery<Long> query = em.createQuery(jpql.toString(), Long.class);

        if (hasFilter) {
            query.setParameter("nameFilter", nameFilter.trim());
        }

        return query.getSingleResult();
    }

    public Optional<Worker> findById(EntityManager em, Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(em.find(Worker.class, id));
    }

    public boolean deleteById(EntityManager em, Integer id) {
        Worker worker = em.find(Worker.class, id);
        if (worker == null) {
            return false;
        }
        em.remove(worker);
        return true;
    }

    public double getAverageRating(EntityManager em) {
        Double result = em.createQuery("SELECT AVG(w.rating) FROM Worker w", Double.class)
                .getSingleResult();
        return result != null ? result : 0.0;
    }

    public long countByStatusLessThan(EntityManager em, Status status) {
        List<Status> lessStatuses = Arrays.stream(Status.values())
                .filter(s -> s.ordinal() < status.ordinal())
                .toList();

        if (lessStatuses.isEmpty()) {
            return 0L;
        }

        return em.createQuery("SELECT COUNT(w) FROM Worker w WHERE w.status IN :statuses", Long.class)
                .setParameter("statuses", lessStatuses)
                .getSingleResult();
    }

    public List<org.itmo.is.lab2.entities.enums.Status> findDistinctStatuses(EntityManager em) {
        return em.createQuery("SELECT DISTINCT w.status FROM Worker w", Status.class)
                .getResultList();
    }

    public long countByCoordinatesId(EntityManager em, Integer coordinatesId) {
        return em.createQuery("SELECT COUNT(w) FROM Worker w WHERE w.coordinates.id = :coordinatesId", Long.class)
                .setParameter("coordinatesId", coordinatesId)
                .getSingleResult();
    }

    public long countByOrganizationId(EntityManager em, Integer organizationId) {
        return em.createQuery("SELECT COUNT(w) FROM Worker w WHERE w.organization.id = :organizationId", Long.class)
                .setParameter("organizationId", organizationId)
                .getSingleResult();
    }

    public long countByPersonId(EntityManager em, Integer personId) {
        return em.createQuery("SELECT COUNT(w) FROM Worker w WHERE w.person.id = :personId", Long.class)
                .setParameter("personId", personId)
                .getSingleResult();
    }

    public List<Integer> findIdsByCoordinatesId(EntityManager em, Integer coordinatesId) {
        return em.createQuery("SELECT w.id FROM Worker w WHERE w.coordinates.id = :coordinatesId", Integer.class)
                .setParameter("coordinatesId", coordinatesId)
                .getResultList();
    }

    public List<Integer> findIdsByOrganizationId(EntityManager em, Integer organizationId) {
        return em.createQuery("SELECT w.id FROM Worker w WHERE w.organization.id = :organizationId", Integer.class)
                .setParameter("organizationId", organizationId)
                .getResultList();
    }

    public List<Integer> findIdsByPersonId(EntityManager em, Integer personId) {
        return em.createQuery("SELECT w.id FROM Worker w WHERE w.person.id = :personId", Integer.class)
                .setParameter("personId", personId)
                .getResultList();
    }
}