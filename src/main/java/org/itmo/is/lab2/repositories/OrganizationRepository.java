package org.itmo.is.lab2.repositories;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import org.itmo.is.lab2.entities.Organization;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class OrganizationRepository {

    public Organization insert(EntityManager em, Organization organization) {
        em.persist(organization);
        return organization;
    }

    public Organization update(EntityManager em, Organization organization) {
        return em.merge(organization);
    }

    public List<Organization> findAll(EntityManager em) {
        return em.createQuery("SELECT o FROM Organization o ORDER BY o.id", Organization.class)
                .getResultList();
    }

    public List<Organization> findAll(EntityManager em, int offset, int limit) {
        return em.createQuery("SELECT o FROM Organization o ORDER BY o.id", Organization.class)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    public Optional<Organization> findById(EntityManager em, Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(em.find(Organization.class, id));
    }

    public List<Organization> findAllByIds(EntityManager em, Collection<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return em.createQuery("SELECT o FROM Organization o WHERE o.id IN :ids", Organization.class)
                .setParameter("ids", ids)
                .getResultList();
    }

    public boolean deleteById(EntityManager em, Integer id) {
        Organization organization = em.find(Organization.class, id);
        if (organization == null) {
            return false;
        }
        em.remove(organization);
        return true;
    }

    public double getAverageRating(EntityManager em) {
        Double result = em.createQuery("SELECT AVG(o.rating) FROM Organization o", Double.class)
                .getSingleResult();
        return result != null ? result : 0.0;
    }

    public long countByAddressId(EntityManager em, Integer addressId) {
        return em.createQuery(
                        "SELECT COUNT(o) FROM Organization o " +
                                "WHERE o.officialAddress.id = :addressId OR o.postalAddress.id = :addressId",
                        Long.class
                )
                .setParameter("addressId", addressId)
                .getSingleResult();
    }

    public List<Integer> findIdsByOfficialAddressId(EntityManager em, Integer addressId) {
        return em.createQuery("SELECT o.id FROM Organization o WHERE o.officialAddress.id = :addressId", Integer.class)
                .setParameter("addressId", addressId)
                .getResultList();
    }

    public List<Integer> findIdsByPostalAddressId(EntityManager em, Integer addressId) {
        return em.createQuery("SELECT o.id FROM Organization o WHERE o.postalAddress.id = :addressId", Integer.class)
                .setParameter("addressId", addressId)
                .getResultList();
    }

    public List<Organization> findAllExceptId(EntityManager em, Integer excludedId) {
        return em.createQuery("SELECT o FROM Organization o WHERE o.id <> :excludedId ORDER BY o.id", Organization.class)
                .setParameter("excludedId", excludedId)
                .getResultList();
    }

    public List<Organization> findAllExceptId(EntityManager em, Integer excludedId, int offset, int limit) {
        return em.createQuery("SELECT o FROM Organization o WHERE o.id <> :excludedId ORDER BY o.id", Organization.class)
                .setParameter("excludedId", excludedId)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    public void insertAll(EntityManager em, List<Organization> organizations) {
        if (organizations == null || organizations.isEmpty()) {
            return;
        }
        for (Organization organization : organizations) {
            em.persist(organization);
        }
    }

    public long countAll(EntityManager em) {
        return em.createQuery("SELECT COUNT(o) FROM Organization o", Long.class)
                .getSingleResult();
    }
}